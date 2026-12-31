import { resolveMediaUrl } from '../../../api/request'
import { staffCan } from '../../../utils/staff'
import { settlement, governance } from '../../../api/modules/operations'
import { labels } from '../../../api/modules/trade'

const tabs = [
  { key: 'merchant', name: '商家审核' },{ key: 'orders', name: '订单仲裁' },
  { key: 'settle', name: '结算中心' },{ key: 'review', name: '评价治理' },
] as const
type Tab = typeof tabs[number]['key']
interface Row {id:string;shop:string;label:string;detail:string;image?:string;photos?:string[];info?:string;pending:boolean;handled?:boolean}
const money=(v:number)=>(v/100).toFixed(2)
async function fetchRows(tab:Tab):Promise<Row[]> {
  switch(tab) {
    case 'merchant': {
      const [apps,stats]=await Promise.all([governance.merchant(),settlement.profiles()])
      return apps.map(m=>{
        const s=stats.find(x=>String(x.id)===String(m.id))
        const info=s?[
          (s.category||'主营未登记')+' · 服务费 '+(s.rateBps==null?'未配置':s.rateBps/100+'%'),
          '资质 '+(m.license?'已上传营业执照':'待补')+' · 账户 '+(s.tail?s.bank+' 尾号 '+s.tail:'未登记'),
          (m.status==='approved'?'入驻 '+s.reviewed:'申请 '+s.submitted),
          '在售 '+s.products+' 件 · 累计订单 '+s.orders+' · 评分 '+(s.score==null?'—':s.score.toFixed(1)),
        ].join('\n'):''
        return {id:m.id,shop:m.shop,label:m.status==='pending'?'待审核':m.status==='approved'?'已通过':'已驳回',
          detail:[m.contact,m.phone,m.location,m.reason].filter(Boolean).join(' · '),info,
          image:resolveMediaUrl(m.license),pending:m.status==='pending'}
      })
    }
    case 'orders': return (await governance.orders()).filter(o=>['refunding','arbitrating','refund_pending','refunded'].includes(o.state)).map(o=>({
      id:o.id,shop:o.shop,label:labels[o.state],detail:o.created+' · ¥'+money(o.amount)+' · '+(o.reason||'未填写说明'),pending:o.state==='arbitrating',
    }))
    case 'settle': return []
    case 'review': return (await governance.review()).map(r=>({
      id:r.orderId,shop:r.shop,photos:(r.images||[]).map(resolveMediaUrl),label:r.stars+' 星'+(r.visibility==='checking'?' · 图片检测中':r.visibility==='rejected'?' · 需修改':r.visibility==='pending'?' · 待复核':r.visibility==='hidden'?' · 已隐藏':''),info:[r.time,r.tags].filter(Boolean).join(' · '),detail:[r.content,r.reply&&'商家回复 '+r.reply,r.handling&&'物业跟进 '+r.handling].filter(Boolean).join(' · '),handled:!!r.handling||r.visibility!=='approved',pending:r.visibility==='approved'&&r.stars<=3&&!r.handling,
    }))
  }
}
Page({
  data:{onlyPending:false,total:0,tabs:tabs.slice(),active:'merchant' as Tab,rows:[] as Row[],busy:false,failed:false},
  onLoad(options) {
    const allowed = tabs.filter(t => staffCan(t.key === 'settle' ? 'settle' : 'mall'))
    this.setData({ onlyPending:options.pending==="1", tabs: allowed, active: allowed.find(t=>t.key===options.tab)?.key || allowed[0]?.key || 'merchant' })
  },
  onShow() { this.load() },
  photos(e:WechatMiniprogram.TouchEvent) {
    const urls=this.data.rows.find(row=>row.id===e.currentTarget.dataset.id)?.photos
    if(urls?.length)wx.previewImage({urls,current:urls[0]})
  },
  filter(){this.setData({onlyPending:!this.data.onlyPending})},
  change(e:WechatMiniprogram.TouchEvent) { this.setData({active:e.currentTarget.dataset.tab,onlyPending:false}); this.load() },
  async load() {
    const tab=this.data.active
    if(tab==="settle"||!this.data.tabs.length)return
    this.setData({total:0,busy:true,failed:false,rows:[]})
    try {
      const rows=await fetchRows(tab)
      if (this.data.active===tab) this.setData({total:rows.filter(r=>r.pending).length,rows:rows.sort((a,b)=>Number(b.pending)-Number(a.pending))})
    } catch { if (this.data.active===tab) this.setData({failed:true}) }
    finally { if (this.data.active===tab) this.setData({busy:false}) }
  },
  preview(e:WechatMiniprogram.TouchEvent) { wx.previewImage({urls:[e.currentTarget.dataset.url]}) },
  async decide(e:WechatMiniprogram.TouchEvent) {
    const {id,approve}=e.currentTarget.dataset
    const tab=this.data.active
    const yes=approve===true
    const editable=!(tab==='merchant'&&yes)
    const result=await wx.showModal({
      title:tab==='review'?'填写跟进记录':tab==='orders'?(yes?'支持退款并填写仲裁依据':'驳回并恢复履约'):(yes?'资质已核实，确认通过？':'驳回申请'),
      editable,placeholderText:'请填写说明',
    })
    if (!result.confirm || (editable&&!result.content?.trim())) return
    await governance.decide(tab,id,yes,result.content||'')
    await this.load()
  },
})
