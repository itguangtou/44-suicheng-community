import { forShop } from './branch'
import { request, resolveMediaUrl } from '../request'

export interface TradeOrder {
  id: string
  tradeId: string
  shop: string
  shopId: string
  reviewed: boolean
  actions: string[]
  state: string
  tradeState: string
  remainingSeconds: number
  created: string
  expires: string
  deadline: string
  amount: number
  total: number
  fee: number
  delivery: string
  pickupCode?: string
  shopLocation?: string
  address: string
  recipient: string
  phone: string
  remark: string
  lines: { id: string; name: string; cover: string; price: number; qty: number; spec?: string }[]
  events: { text: string; time: string; action: string }[]
}
export const labels: Record<string,string> = {
  unpaid: '待付款', pending: '待接单', accepted: '已接单', preparing: '备货中', ready: '待自提', delivering: '配送中', delivered: '待确认',
  completed: '已完成', closed: '已关闭', refunding: '申请售后', arbitrating: '物业仲裁中',
  refund_pending: '待原路退款', refunded: '已退款',
}
export const groupOf = (state: string, reviewed = false) => {
  if (reviewed) return state
  if (['accepted','preparing','ready','delivering','delivered'].includes(state)) return 'serving'
  if (['refunding','arbitrating','refund_pending','refunded'].includes(state)) return 'aftersale'
  return state === 'completed' ? 'review' : state
}
export interface Offer {id:string; name:string; rule:string; saving:number; joined:boolean}
export interface ShopDeliveryConfig {
  shopId: string
  shop: string
  location: string
  deliveryEnabled: boolean
  pickupEnabled: boolean
  fee: number
  eta: string
}
export const trade = {
  offers:(amount:number,shops:string[])=>request<Offer[]>({url:'/trade/offers',method:'POST',data:{amount,shops}}),
  async list(scope: 'mine' | 'shop', silent = false, tradeId?: string) {
    const rows = await request<TradeOrder[]>({ url: scope==='shop'?forShop('/trade/shop'):'/trade/mine', data: scope === 'mine' && tradeId ? { tradeId } : undefined, silent })
    return rows.filter(o => !tradeId || o.tradeId === tradeId).map(o => ({
      ...o, label: labels[o.state], amountText: (o.amount/100).toFixed(2),
      totalText: (o.total/100).toFixed(2), feeText: (o.fee/100).toFixed(2),
      lines: o.lines.map(l => ({ ...l, cover: resolveMediaUrl(l.cover), priceText: (l.price/100).toFixed(2) })),
    }))
  },
  rule: () => request<{ shopId: string; fee: number } | null>({ url: '/trade/delivery' }),
  deliveries: () => request<ShopDeliveryConfig[]>({ url: '/trade/deliveries' }),
  checkout: (data: object) => request<string>({ url: '/trade/checkout', method: 'POST', data }),
  act: (scope: 'mine' | 'shop', id: string, action: string, note: string, silent = false) =>
    request<void>({ url: scope==='shop'?forShop('/trade/shop/'+id):'/trade/mine/'+id, method: 'POST', data: { action, note }, silent }),
}
