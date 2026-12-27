import type { Fee } from '../../../api/modules/fees'

// All PDF objects are ASCII, including text encoded as UCS-2 hex. This keeps
// cross-reference offsets byte-accurate when written via the WeChat filesystem.
const money = (fen:number) => (fen/100).toFixed(2)
function hex(text:string) {
  return Array.from(text.replace(/[\r\n\t]/g,' ')).map(c=>
    (c.length===1 ? c.charCodeAt(0) : 0x25a1).toString(16).padStart(4,'0')).join('')
}
function label(x:number,y:number,size:number,text:string) {
  return 'BT /F1 '+size+' Tf '+x+' '+y+' Td ['+Array.from(text).map(c=>'<'+hex(c)+'>'+ (c.charCodeAt(0)<128?' 440 ':' ')).join('')+'] TJ ET\n'
}

export function receiptPdf(rows:Fee[]) {
  const first=rows[0]
  if(!first?.receiptNo || rows.some(r=>r.receiptNo!==first.receiptNo || r.status!=='paid')) throw Error('收据状态已改变')
  const gross=rows.reduce((n,r)=>n+r.amount,0)
  const paid=first.receiptAmount??gross
  const pages=Math.ceil(rows.length/12)
  const objects=[
    '<< /Type /Catalog /Pages 2 0 R >>',
    '<< /Type /Pages /Count '+pages+' /Kids ['+Array.from({length:pages},(_,i)=>(6+i*2)+' 0 R').join(' ')+'] >>',
    '<< /Type /Font /Subtype /Type0 /BaseFont /STSong-Light /Encoding /UniGB-UCS2-H /DescendantFonts [4 0 R] >>',
    '<< /Type /Font /Subtype /CIDFontType0 /BaseFont /STSong-Light /CIDSystemInfo << /Registry (Adobe) /Ordering (GB1) /Supplement 4 >> /FontDescriptor 5 0 R >>',
    '<< /Type /FontDescriptor /FontName /STSong-Light /Flags 6 /FontBBox [-25 -254 1000 880] /ItalicAngle 0 /Ascent 880 /Descent -120 /CapHeight 700 /StemV 80 >>',
  ]
  for(let i=0;i<pages;i++){
    const sim=first.method==='模拟支付'
    let stream='1 1 1 rg 0 0 595 842 re f 0.07 0.24 0.38 rg\n'+label(42,786,21,sim?'物业缴费 · 模拟收据':'物业缴费 · 电子收据')
    stream+=label(42,751,11,'绥城生活   /   收款方  小区物业   /   '+first.payTime)
    stream+=label(42,730,10,'收据号   '+first.receiptNo)
    stream+='0.93 0.96 0.99 rg 40 681 515 30 re f 0.10 0.19 0.28 rg\n'
    stream+=label(48,692,11,'账期')+label(140,692,11,'收费项目及房屋')+label(468,692,11,'金额（元）')
    rows.slice(i*12,i*12+12).forEach((row,j)=>{
      const y=660-41*j
      stream+=label(48,y,10,row.cycleText)+label(140,y,10,row.item.slice(0,30))+label(468,y,10,money(row.amount))
      stream+=label(140,y-15,9,row.room.slice(0,34))+'0.87 0.90 0.93 RG 40 '+(y-24)+' m 555 '+(y-24)+' l S\n'
    })
    stream+=label(43,151,11,'可见明细合计  '+money(gross)+' 元      物业券抵扣  '+money(gross-paid)+' 元')
    stream+=label(43,118,16,(sim?'模拟付款':'实缴金额')+'  '+money(paid)+' 元')
    stream+=label(43,78,10,sim?'仅供测试，未实际扣款，不作为发票。':'仅列当前授权房屋的缴费明细，不作为发票。')
    stream+=label(461,78,10,'第 '+(i+1)+' / '+pages+' 页')
    objects.push('<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 3 0 R >> >> /Contents '+(objects.length+2)+' 0 R >>')
    objects.push('<< /Length '+stream.length+' >>\nstream\n'+stream+'endstream')
  }
  let text='%PDF-1.4\n'
  const offsets=objects.map((body,i)=>{
    const offset=text.length
    text+=(i+1)+' 0 obj\n'+body+'\nendobj\n'
    return String(offset).padStart(10,'0')+' 00000 n \n'
  })
  const start=text.length
  const count=objects.length+1
  return text+'xref\n0 '+count+'\n0000000000 65535 f \n'+offsets.join('')+'trailer\n<< /Root 1 0 R /Size '+count+' >>\nstartxref\n'+start+'\n%%EOF\n'
}
