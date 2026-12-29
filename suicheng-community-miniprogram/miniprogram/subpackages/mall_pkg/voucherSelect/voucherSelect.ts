import type { MyCouponItem } from '../../../types/entity'
import { yuan } from '../../../store/communityStore'

interface Options {
  eligible: MyCouponItem[]
  unavailable: MyCouponItem[]
  selected: string
  total: number
  promoSaving: number
}

function ticket(c: MyCouponItem, total: number) {
  return {
    id: c.id, name: c.name, amount: yuan(c.amount), expire: c.expire, note: c.note,
    threshold: c.threshold ? '满' + yuan(c.threshold) + '可用' : '无门槛',
    reason: c.threshold > total ? '还差 ¥' + yuan(c.threshold - total) + ' 可用'
      : c.amount >= total ? '商品金额须高于券面额' : '',
  }
}
type Ticket = ReturnType<typeof ticket>

Page({
  data: {
    available: [] as Ticket[], blocked: [] as Ticket[], showBlocked: false,
    selected: '', saving: '', promo: '', ready: false,
  },
  onLoad() {
    const channel = this.getOpenerEventChannel?.()
    channel?.on?.('options', (options: Options) => {
      this.setData({
        available: options.eligible.map(c => ticket(c, options.total)),
        blocked: options.unavailable.map(c => ticket(c, options.total)),
        promo: options.promoSaving ? yuan(options.promoSaving) : '',
        ready: true,
      })
      this.select(options.selected)
    })
  },
  switchList(e: WechatMiniprogram.BaseEvent) {
    this.setData({ showBlocked: e.currentTarget.dataset.tab === 'blocked' })
  },
  choose(e: WechatMiniprogram.BaseEvent) {
    this.select(e.currentTarget.dataset.id)
  },
  select(id: string) {
    const coupon = this.data.available.find(c => c.id === id)
    this.setData({ selected: coupon?.id || '', saving: coupon?.amount || this.data.promo || '0.00' })
  },
  confirm() {
    const channel = this.getOpenerEventChannel?.()
    channel?.emit?.('selected', this.data.selected)
    wx.navigateBack()
  },
})
