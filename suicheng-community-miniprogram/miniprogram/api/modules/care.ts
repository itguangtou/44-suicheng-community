import { request, resolveMediaUrl } from '../request'
export interface Profile {
  id: string; userId: string; name: string; room: string; ability: string; collect: boolean; share: boolean
  visitLimit: number; monthLimit: number; benefitUntil: string
}
export interface Item {
  id: string; category: string; name: string; price: number; minutes: number; capacity: number
  risky: boolean; levels: string; enabled: boolean
}
export interface Visit {
  id: string; state: string; room: string; category: string; person: string; staff: string; scheduled: string
  price: number; benefit: number; name: string; profileId: string; risky: boolean; remark: string
  stars: number; complaint: string; selfOk: boolean; contactOk: boolean
  events: Array<{ note: string; time: string; photo: string }>
}
export interface Worker { id: string; name: string; skills: string; workload: number; qualification: string; gender: string }
export interface Alert { id: string; name: string; room: string; note: string; time: string; resolution: string }
export interface Reading { metric: string; value: number; time: string; flagged: boolean }
const states: Record<string,string> = {
  unpaid: '待付款', pending: '待派单', assigned: '已派单', serving: '服务中',
  delivered: '待确认', completed: '已完成', closed: '已关闭', aborted: '异常中止',
}
export const care = {
  grants: (id: string) => request<Array<{scope:string; delegate:string}>>({url: '/care/grants/'+id}),
  profiles: () => request<Profile[]>({ url: '/care/mine' }),
  items: async () => (await request<Item[]>({ url: '/care/items' })).filter(i => i.enabled),
  workers: () => request<Worker[]>({ url: '/care/workers' }),
  alerts: () => request<Alert[]>({ url: '/care/alerts' }),
  readings: (id: string, days: number) => request<Reading[]>({ url: '/care/readings/'+id, data: { days } }),
  write: (path: string, data: object, method: 'PUT' | 'POST' | 'DELETE' = 'PUT') =>
    request({ url: '/care/' + path, method, data, showLoading: true }),
  async visits(desk = false) {
    const rows = await request<Visit[]>({ url: desk ? '/care/desk' : '/care/visits' })
    return rows.map(v => ({ ...v, label: states[v.state], net: ((v.price-v.benefit)/100).toFixed(2),
      events: v.events.map(e => ({ ...e, photo: resolveMediaUrl(e.photo) })) }))
  },
}
export async function homeServices() {
  return (await care.items()).filter(i => i.category === '上门服务').map(i => ({
    ...i, tag: i.category, dur: i.minutes + ' 分钟', sold: 0,
    cover: '/assets/images/svc_cleaning.jpg', icon: 'service', desc: '上门服务 · 每时段最多 ' + i.capacity + ' 单',
    priceText: i.price ? '¥' + (i.price / 100).toFixed(2) : '免费',
  }))
}
