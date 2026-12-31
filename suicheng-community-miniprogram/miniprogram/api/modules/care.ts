import { elderCards, serviceCover } from '../../utils/serviceCover'
import { browse, request, resolveMediaUrl } from '../request'
export interface Profile {
  id: string; userId: string; name: string; room: string; ability: string; collect: boolean; share: boolean
  visitLimit: number; monthLimit: number; benefitUntil: string
}
export interface Item {
  extras?: Array<{name:string;price:number}>
  serviceType: 'NORMAL' | 'ELDER'; coverUrl: string; recommendUrl: string; description: string
  detail: string; unit: string; sortOrder: number; recommended: boolean
  id: string; category: string; name: string; price: number; minutes: number; capacity: number
  risky: boolean; levels: string; enabled: boolean
}
export interface Recipient { id: string; name: string; room: string; self: boolean; subsidy: number }
export interface AvailablePerson { id:string; name:string; gender:string; completed:number; score:number|null }
export interface Agency { id:string; name:string; people:AvailablePerson[] }
export interface BookingOptions {
  item: Item
  recipients: Recipient[]
  hours: string[]
  reason: '' | 'profile' | 'permission' | 'ability' | 'house'
}
export interface Plan {metric:string; atTime:string; weekday:number}
export interface Visit {
  providerShopId?:string; providerName?:string
  pairRequired?:boolean; preferredGender?:string
  packId?: string; total?:number; positionNo?:number; remaining?:number; packDue?:number; followed?:boolean
  serviceType: 'NORMAL' | 'ELDER'; contact: string; phone: string; coverUrl: string; minutes: number
  canRefund: boolean; canCancel: boolean; discount: number; reviewDue: boolean
  id: string; state: string; room: string; category: string; person: string; staff: string; scheduled: string
  price: number; benefit: number; name: string; profileId: string; risky: boolean; remark: string
  stars: number; complaint: string; selfOk: boolean; contactOk: boolean
  events: Array<{ note: string; time: string; photo: string }>
}
export interface Worker { shopId?:string; userId?:string; serviceScope?:string; id: string; name: string; skills: string; workload: number; qualification: string; gender: string }
export interface Alert { id: string; name: string; room: string; note: string; time: string; resolution: string }
export interface Reading { phase?:string; metric: string; value: number; time: string; flagged: boolean }
const states: Record<string,string> = {
  unpaid: '待付款', pending: '待派单', assigned: '待上门', serving: '服务中',
  refunding:'退款申请中', arbitrating:'物业仲裁中', refunded:'已退款',
  delivered: '待确认', completed: '已完成', cancelled: '已取消', closed: '已关闭', aborted: '异常中止',
}
export const care = {
  book: (path:'visits'|'packs',data:object) => request<string>({url:'/care/'+path,method:'POST',data,showLoading:true}),
  quote: (data: object) => request<{gross:number;subsidy:number;net:number;count:number}>({url:'/care/packs/quote',method:'POST',data}),
  response: (id:string) => request<string>({url:'/care/sos/'+id,silent:true}),
  plans: (id:string) => request<Plan[]>({url:'/care/plans/'+id}),
  availableStaff: (data:Record<string, string|number|boolean>) =>
    request<Agency[]>({ url:'/care/available-staff', data }),
  bookingOptions: (itemId: string, date: string, profileId?: string) =>
    request<BookingOptions>({ url: '/care/booking-options', data: { itemId, date, ...(profileId ? { profileId } : {}) } }),
  grants: (id: string) => request<Array<{scope:string; delegate:string; ceiling?:number}>>({url: '/care/grants/'+id}),
  profiles: () => request<Profile[]>({ url: '/care/mine' }),
  items: async () => (await browse<Item[]>('/care/items')).filter(i => i.enabled),
  workers: () => request<Worker[]>({ url: '/care/workers' }),
  alerts: () => request<Alert[]>({ url: '/care/alerts' }),
  baths:(id:string)=>request<Array<{id:string;name:string;scheduled:string;status:string}>>({url:'/care/baths/'+id}),
  readings: (id: string, days: number) => request<Reading[]>({ url: '/care/readings/'+id, data: { days } }),
  write: (path: string, data: object, method: 'PUT' | 'POST' | 'DELETE' = 'PUT') =>
    request({ url: '/care/' + path, method, data, showLoading: true }),
  async visits(desk = false, id = '') {
    const rows = id ? [await request<Visit>({url:'/care/visits/'+id})]
      : await request<Visit[]>({ url: desk ? '/care/desk' : '/care/visits' })
    return rows.map(v => ({ ...v, coverUrl: resolveMediaUrl(v.coverUrl) || serviceCover(v.category),
      packText: ((v.packDue||0)/100).toFixed(2), label: states[v.state] || v.state, net: ((v.price-v.benefit-(v.discount || 0))/100).toFixed(2),
      events: v.events.map(e => ({ ...e, photo: resolveMediaUrl(e.photo) })) }))
  },
}
export async function homeServices(layout: 'recommendation' | 'list' = 'recommendation') {
  const items = await care.items()
  const recommended = items.filter(i => i.recommended)
  return (layout === 'recommendation' && recommended.length ? recommended : items).map(item => {
    const card = elderCards.find(c => c.category === item.category)
    const elder = item.serviceType === 'ELDER'
    return {
      ...item, tag: item.risky ? '双确认' : elder ? '居家养老' : item.price ? '便民服务' : '业主免费',
      dur: item.minutes + ' 分钟', sold: 0,
      cover: resolveMediaUrl(layout === 'recommendation' && item.recommendUrl ? item.recommendUrl : item.coverUrl) || serviceCover(item.category),
      icon: elder ? 'heart' : 'service',
      desc: item.description || (card?.name === item.name ? card.desc : item.category),
      priceText: item.price ? '¥' + (item.price / 100).toFixed(2) : '免费',
    }
  })
}
