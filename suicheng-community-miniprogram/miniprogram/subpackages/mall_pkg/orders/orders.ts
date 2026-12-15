import { communityStore, yuan } from '../../../store/communityStore'
import { navigateTo, switchTab } from '../../../utils/router'
import type { OrderItem, OrderStatus } from '../../../types/entity'

const FILTERS = [
  { key: 'all', name: '全部' },
  { key: 'pending', name: '待接单' },
  { key: 'serving', name: '进行中' },
  { key: 'review', name: '待评价' },
  { key: 'aftersale', name: '售后' },
]

const STATUS_TEXT: Record<OrderStatus, string> = {
  pending: '待接单',
  accepted: '已接单',
  delivering: '配送中',
  delivered: '待业主确认',
  completed: '已完成',
  refunding: '退款中',
  refunded: '已退款',
  closed: '已关闭',
}

interface OrderListItem {
  id: string
  no: string
  type: OrderItem['type']
  typeText: string
  merchant: string
  merchantIcon: string
  status: OrderStatus
  statusText: string
  items: Array<{ goodsId: string; name: string; qty: number; icon: string; cover: string; price: string }>
  payAmount: string
  createTime: string
  canReview: boolean
  canConfirm: boolean
  confirmLabel: string
}

Page({
  data: {
    filters: FILTERS,
    active: 'all',
    list: [] as OrderListItem[],
  },

  onLoad(query: Record<string, string | undefined>) {
    if (query.filter) {
      this.setData({ active: query.filter })
    }
  },

  onShow() {
    this.refresh()
  },

  refresh() {
    const active = this.data.active
    const list: OrderListItem[] = communityStore.data.orders
      .filter((o) => {
        if (active === 'all') return true
        if (active === 'pending') return o.status === 'pending'
        if (active === 'serving') return o.status === 'accepted' || o.status === 'delivering' || o.status === 'delivered'
        if (active === 'review') return o.status === 'completed' && !o.reviewed
        if (active === 'aftersale') return o.status === 'refunding' || o.status === 'refunded'
        return true
      })
      .map((o) => {
        const m = communityStore.merchantById(o.merchantId)
        const waitConfirm = o.status === 'delivered'
        return {
          id: o.id,
          no: o.no,
          type: o.type,
          typeText: o.type === 'service' ? '上门服务' : '商城订单',
          merchant: m ? m.name : '',
          merchantIcon: 'store',
          status: o.status,
          statusText: waitConfirm
            ? o.type === 'service'
              ? '服务完成 · 待确认'
              : '已送达 · 待确认'
            : STATUS_TEXT[o.status] || o.status,
          items: o.items.map((g) => ({
            goodsId: g.goodsId,
            name: g.name,
            qty: g.qty,
            icon: communityStore.goodsById(g.goodsId)?.icon || 'shop',
            cover: g.cover || communityStore.coverOf(g.goodsId),
            price: yuan(g.price),
          })),
          payAmount: yuan(o.payAmount),
          createTime: o.createTime,
          canReview: o.status === 'completed' && !o.reviewed,
          canConfirm: waitConfirm,
          confirmLabel: o.type === 'service' ? '确认完成' : '确认收货',
        }
      })

    this.setData({ list })
  },

  onFilter(e: WechatMiniprogram.BaseEvent) {
    this.setData({ active: String(e.currentTarget.dataset.key) }, () => this.refresh())
  },

  openOrder(e: WechatMiniprogram.BaseEvent) {
    navigateTo(`/subpackages/mall_pkg/order/order?id=${e.currentTarget.dataset.id}`)
  },

  goReview(e: WechatMiniprogram.BaseEvent) {
    navigateTo(`/subpackages/mall_pkg/review/review?id=${e.currentTarget.dataset.id}`)
  },

  confirmReceive(e: WechatMiniprogram.BaseEvent) {
    const id = String(e.currentTarget.dataset.id)
    const o = communityStore.orderById(id)
    const isService = o && o.type === 'service'
    wx.showModal({
      title: isService ? '确认服务完成' : '确认收货',
      content: isService ? '确认服务已完成？确认后订单将结束。' : '确认已收到商品且无误？确认后订单将结束。',
      confirmText: '确认完成',
      success: (res) => {
        if (!res.confirm) return
        const r = communityStore.confirmOrder(id)
        if (!r.ok) {
          wx.showToast({ title: r.msg || '操作失败', icon: 'none' })
          return
        }
        this.refresh()
        wx.showToast({ title: '已确认完成', icon: 'success' })
      },
    })
  },

  goMall() {
    switchTab('/pages/mall/mall')
  },
})
