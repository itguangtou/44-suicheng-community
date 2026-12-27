import type { Center, ShopStats } from '../../../api/modules/operations'

const money=(v:number)=>(v/100).toFixed(2)
export const account=(s:ShopStats)=>s.tail?s.bank+' · 尾号 '+s.tail:'未登记'
export const rate=(v:number|null)=>v==null?'未配置':v/100+'%'
export function model(data:Center) {
  const stores=new Map(data.stores.map(s=>[String(s.id),s]))
  const rows=data.batches.map(b=>{
    const store=stores.get(b.shopId)!
    const open=b.state==='open',pending=b.state==='pending'
    const due=b.lines.filter(l=>l.due)
    const eligible=due.reduce((sum,l)=>sum+l.amount-(l.commission??0),0)
    const reason=b.blocked?'差评超时，暂缓结算':!open?'':b.rateBps==null?'待配置合同':
      !due.length?'未到结算日':eligible<(store.thresholdFen??0)?'未达起结金额':''
    const first=b.lines[b.lines.length-1].date,last=b.lines[0].date
    return {...b,open,pending,reason,eligible:money(eligible),dueCount:due.length,
      status:open?'待出单':pending?'待复核':'已复核',
      account:account(store),rate:rate(b.rateBps),period:first===last?first:first+' 至 '+last,
      threshold:store.thresholdFen==null?'未配置':'¥'+money(store.thresholdFen),
      gross:money(b.amount),cost:b.commission==null?'—':money(b.commission),
      net:b.commission==null?'—':money(b.amount-b.commission),
      lines:b.lines.map(l=>({...l,gross:money(l.amount),cost:l.commission==null?'—':money(l.commission)}))}
  })
  const active=rows.filter(r=>r.open||r.pending)
  const missing=active.some(r=>r.commission==null)
  const gross=active.reduce((s,b)=>s+b.amount,0)
  const cost=active.reduce((s,b)=>s+(b.commission??0),0)
  const history=rows.filter(r=>!r.open&&!r.pending)
  const byTime=(a:typeof rows[number],b:typeof rows[number])=>b.created.localeCompare(a.created)
  return {gross:money(gross),cost:missing?'—':money(cost),net:missing?'—':money(gross-cost),missing,
    shops:new Set(active.map(r=>r.shopId)).size,count:active.reduce((s,b)=>s+b.lines.length,0),
    approved:money(history.reduce((s,b)=>s+b.amount-(b.commission??0),0)),
    groups:[{title:'待出单',rows:rows.filter(r=>r.open)},{title:'待复核',rows:rows.filter(r=>r.pending).sort(byTime)},
      {title:'结算记录',rows:history.sort(byTime)}]}
}
