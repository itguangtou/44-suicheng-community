import { request } from '../../api/request'
import { forShop } from '../../api/modules/branch'
import { yuan } from '../../store/communityStore'
import dayjs from 'dayjs'

interface Visit {
  id:string; name:string; slot:string; worker:string; partner:string; status:string
  amount:number; paidAt:string; stars:number
}
const labels:Record<string,string>={pending:'待派单',assigned:'待上门',serving:'服务中',delivered:'待确认',completed:'已完成',refunding:'退款中',arbitrating:'仲裁中',refunded:'已退款'}
export async function appointments(){
  const list=await request<Visit[]>({url:forShop('/care/merchant/visits')})
  return list.map(v=>({...v,time:dayjs(v.slot).format('YYYY-MM-DD HH:mm'),label:labels[v.status]||v.status,
    people:[v.worker,v.partner].filter(Boolean).join('、')||'待安排',yuan:yuan(v.amount)}))
}
