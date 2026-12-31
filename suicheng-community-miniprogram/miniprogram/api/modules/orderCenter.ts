import { request, resolveMediaUrl } from '../request'
import { labels } from './trade'

export const modules = [
  { key:'all', name:'全部订单' }, { key:'mall', name:'商城' }, { key:'fee', name:'物业缴费' },
  { key:'normal', name:'便民服务' }, { key:'elder', name:'居家养老' },
]
const names: Record<string,string> = {
  all:'全部', unpaid:'待付款', serving:'进行中', confirm:'待确认', review:'待评价', aftersale:'售后',
  completed:'已完成', closed:'已关闭', pending:'待接单', accepted:'已接单', delivering:'配送中',
  preparing:'备货中', ready:'待自提', assigned:'待上门', inService:'服务中', inspect:'待复核',
}
const choices: Record<string,string[]> = {
  all:['serving','confirm','review','aftersale'],
  mall:['pending','accepted','preparing','ready','delivering','confirm','review','aftersale'],
  normal:['pending','assigned','inService','confirm','review','aftersale'],
  elder:['pending','assigned','inService','confirm','inspect','review','aftersale'],
}
export function filtersFor(module: string) {
  if (module==='fee') return [{key:'all',name:'全部'},{key:'unpaid',name:'待缴费'},{key:'completed',name:'已缴费'}]
  return ['all','unpaid',...choices[module],'completed','closed'].map(key => ({
    key, name:key==='pending' && module!=='mall' ? '待派单' : names[key],
  }))
}

interface OrderCard {
  actions:string[]; module:string; id:string; tradeId:string; shop:string; state:string; amount:number
  scheduled:string; person:string; benefit:number; staff:string
  bills?:Array<{billId:string;room:string;cycle:string;item:string;amount:number}>
  lines:Array<{name:string;cover:string;qty:number}>
}
const statusNames:Record<string,string> = {
  ...labels, preparing:'备货中', delivering:'配送中', assigned:'待上门', serving:'服务中',
  cancelled:'已取消', aborted:'异常中止', inspect:'待复核',
}
const titles:Record<string,string> = {
  pay:'去付款', refresh:'查看支付进度', refund:'申请售后', confirm:'确认收货', pickup:'查看取货码',
  progress:'查看售后进度', review:'去评价', viewReview:'查看评价',
}
export const orderCenter = {
  counts: () => request<Record<string,number>>({url:'/trade/center/counts',silent:true}),
  async list(module:string,filter:string,page:number) {
    const result=await request<{rows:OrderCard[];more:boolean}>({url:'/trade/center',data:{module,filter,page}})
    return {more:result.more, rows:result.rows.map(o => {
      const mall=o.module==='mall'
      const fee=o.module==='fee'
      const unpaid=o.state==='unpaid'
      const bills=o.bills || []
      const rooms=[...new Set(bills.map(b=>b.room))]
      const lines=o.lines.map(l=>({...l,cover:resolveMediaUrl(l.cover)}))
      return {
        ...o, fee, unpaid,
        buttons:mall ? (o.actions || []).filter(key=>titles[key]).map(key=>({key,title:titles[key]})) : [],
        room:rooms.length>1 ? rooms[0]+' 等'+rooms.length+'套房屋' : rooms[0] || '',
        feeItems:[...new Set(bills.map(b=>b.item))].join('、'),
        cycles:[...new Set(bills.map(b=>b.cycle))].join('、'),
        key:o.module+'-'+o.id, mall, lines:lines.slice(0,3), qty:lines.reduce((n,l)=>n+l.qty,0),
        moduleName:modules.find(m=>m.key===o.module)?.name,
        label:mall && o.actions?.includes('review') ? '待评价' : mall && o.actions?.includes('refresh') ? '支付确认中' : fee ? (unpaid ? '待缴费' : '已缴费') : !mall && o.state==='pending' ? '待派单' : statusNames[o.state] || o.state,
        amountText:(o.amount/100).toFixed(2), benefitText:(o.benefit/100).toFixed(2),
        url:fee ? '/subpackages/community_pkg/feeRecord/feeRecord?bill='+encodeURIComponent(o.id) : mall ? '/subpackages/mall_pkg/trade/trade?id='+o.tradeId+'&order='+o.id : '/subpackages/elder_pkg/records/records?id='+o.id,
      }
    })}
  },
}
