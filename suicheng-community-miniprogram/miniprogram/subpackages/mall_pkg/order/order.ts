import { communityStore, yuan } from '../../../store/communityStore'
import { navigateTo } from '../../../utils/router'
import type { MerchantItem, OrderItem, OrderStatus } from '../../../types/entity'

const STATUS_TEXT: Record<OrderStatus, string> = {
  pending: '待商家接单',
  accepted: '商家已接单',
  delivering: '配送中',
  delivered: '待业主确认',
  completed: '已完成',
  refunding: '退款处理中',
  refunded: '已退款',
  closed: '已关闭',
}

interface ReviewView {
  score: number
  content: string
  tags: string[]
  time: string
  reply?: string
}

Page({
  data: {
    mode: 'owner' as 'owner' | 'merchant',
    order: null as OrderItem | null,
    merchant: {} as Partial<MerchantItem>,
    isService: false,
    pickup: false,
    waitConfirm: false,
    deliverLabel: '标记送达',
    startLabel: '开始配送',
    statusText: '',
    canRefund: false,
    confirmLabel: '确认收货',
    itemsTotal: '0.00',
    deliveryFeeText: '0.00',
    discountText: '0.00',
    payText: '0.00',
    items: [] as Array<{ goodsId: string; name: string; icon: string; cover: string; qty: number; price: string }>,
    review: null as ReviewView | null,
  },

  orderId: '',

  onLoad(query: Record<string, string | undefined>) {
    this.orderId = query.id || ''
    this.setData({ mode: query.role === 'merchant' ? 'merchant' : 'owner' })
    if (query.paid === '1') {
      wx.showToast({ title: '支付成功', icon: 'success', duration: 1200 })
    }
  },

  onShow() {
    this.refresh()
  },

  refresh() {
    const o = communityStore.orderById(this.orderId)
    if (!o) {
      wx.showToast({ title: '订单不存在', icon: 'none' })
      return
    }
    const m = communityStore.merchantById(o.merchantId) || {}
    const review = o.reviewId ? communityStore.data.reviews.find((r) => r.id === o.reviewId) : undefined
    const isService = o.type === 'service'
    const pickup = String(o.delivery || '').indexOf('自提') > -1
    const waitConfirm = o.status === 'delivered'

    this.setData({
      order: o,
      merchant: m,
      isService,
      pickup,
      waitConfirm,
      deliverLabel: isService ? '服务完成' : pickup ? '备货完成' : '标记送达',
      startLabel: isService ? '技师出发' : pickup ? '通知自提' : '开始配送',
      statusText: waitConfirm ? '待业主确认' : STATUS_TEXT[o.status] || o.status,
      canRefund: o.status === 'accepted' || o.status === 'delivering' || waitConfirm,
      confirmLabel: isService ? '确认服务完成' : '确认收货',
      itemsTotal: yuan(o.goodsAmount),
      deliveryFeeText: yuan(o.deliveryFee),
      discountText: yuan(o.discount),
      payText: yuan(o.payAmount),
      items: o.items.map((i) => ({
        goodsId: i.goodsId,
        name: i.name,
        icon: communityStore.goodsById(i.goodsId)?.icon || 'shop',
        cover: i.cover || communityStore.coverOf(i.goodsId),
        qty: i.qty,
        price: yuan(i.price),
      })),
      review: review
        ? {
            score: review.score,
            content: review.content,
            tags: review.tags,
            time: review.time,
            reply: review.reply,
          }
        : null,
    })
  },

  confirmDone() {
    if (!this.data.order) return
    const isService = this.data.order.type === 'service'
    wx.showModal({
      title: isService ? '确认服务完成' : '确认收货',
      content: isService ? '确认本次上门服务已完成？' : '确认商品已收到且无误？',
      confirmText: '确认完成',
      cancelText: '再等等',
      success: (res) => {
        if (!res.confirm) return
        const r = communityStore.confirmOrder(this.orderId)
        if (!r.ok) {
          wx.showToast({ title: r.msg || '操作失败', icon: 'none' })
          return
        }
        this.refresh()
        wx.showToast({ title: '订单已完成', icon: 'success' })
      },
    })
  },

  goReview() {
    navigateTo(`/subpackages/mall_pkg/review/review?id=${this.orderId}`)
  },

  applyRefund() {
    wx.showModal({
      title: '申请售后',
      content: '确认发起退款申请？商家需在 24 小时内处理。',
      success: (res) => {
        if (!res.confirm) return
        communityStore.updateOrderStatus(this.orderId, 'refunding', '业主申请退款')
        this.refresh()
        wx.showToast({ title: '已提交申请', icon: 'none' })
      },
    })
  },

  callMerchant() {
    wx.makePhoneCall({ phoneNumber: '4001008899' }).catch(() => undefined)
  },

  accept() {
    communityStore.updateOrderStatus(this.orderId, 'accepted', '商家已接单')
    this.refresh()
    wx.showToast({ title: '已接单', icon: 'success' })
  },

  startDelivery() {
    const o = this.data.order
    if (!o) return
    const pickup = String(o.delivery || '').indexOf('自提') > -1
    const text = o.type === 'service' ? '技师已出发' : pickup ? '已备货，请到店自提' : '订单已出库配送中'
    communityStore.updateOrderStatus(this.orderId, 'delivering', text)
    this.refresh()
    wx.showToast({ title: '状态已更新', icon: 'success' })
  },

  finish() {
    const o = this.data.order
    if (!o) return
    const isService = o.type === 'service'
    const r = communityStore.deliverOrder(this.orderId)
    if (!r.ok) {
      wx.showToast({ title: r.msg || '操作失败', icon: 'none' })
      return
    }
    this.refresh()
    wx.showToast({ title: isService ? '等待业主确认' : '已标记送达', icon: 'none' })
  },

  agreeRefund() {
    wx.showModal({
      title: '同意退款',
      content: '款项将原路退回业主账户，确认同意退款？',
      success: (res) => {
        if (!res.confirm) return
        communityStore.updateOrderStatus(this.orderId, 'refunded', '商家同意退款，原路退回')
        this.refresh()
        wx.showToast({ title: '已退款', icon: 'success' })
      },
    })
  },
})
