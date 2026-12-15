import { communityStore, yuan } from '../../../store/communityStore'
import { navigateTo, redirectTo } from '../../../utils/router'
import type { MerchantItem, OrderStatus } from '../../../types/entity'

const TABS = [
  { key: 'pending', name: '待接单' },
  { key: 'serving', name: '进行中' },
  { key: 'done', name: '已完成' },
] as const

const STATUS_TEXT: Record<OrderStatus, string> = {
  pending: '待接单',
  accepted: '已接单',
  delivering: '配送中',
  delivered: '待业主确认',
  completed: '已完成',
  refunding: '申请售后',
  refunded: '已退款',
  closed: '已关闭',
}

interface MerchantOrderView {
  id: string
  no: string
  typeText: string
  status: OrderStatus
  statusText: string
  waitConfirm: boolean
  startLabel: string
  deliverLabel: string
  items: Array<{ goodsId: string; name: string; icon: string; qty: number; price: string }>
  delivery: string
  address: string
  remark: string
  payAmount: string
}

Page({
  data: {
    tabs: TABS,
    active: 'pending' as 'pending' | 'serving' | 'done',
    merchant: {} as Partial<MerchantItem>,
    score: '5.0',
    rateText: '',
    todayAmount: '0.00',
    pendingSettle: '0.00',
    stat: { pending: 0, serving: 0 },
    list: [] as MerchantOrderView[],
  },

  onShow() {
    if (!communityStore.isMerchantLogged()) {
      redirectTo('/subpackages/merchant_pkg/login/login')
      return
    }
    this.refresh()
  },

  refresh() {
    const mid = communityStore.data.currentMerchantId
    const merchant = communityStore.merchantById(mid)
    const sc = communityStore.merchantScore(mid)
    const settle = communityStore.settlementSummary(mid)
    const allOrders = communityStore.data.orders.filter((o) => o.merchantId === mid)
    const todayGross = allOrders
      .filter((o) => o.status !== 'refunded' && o.status !== 'closed')
      .reduce((a, o) => a + o.payAmount, 0)

    const stat = {
      pending: allOrders.filter((o) => o.status === 'pending').length,
      serving: allOrders.filter(
        (o) => o.status === 'accepted' || o.status === 'delivering' || o.status === 'delivered' || o.status === 'refunding',
      ).length,
    }

    const active = this.data.active
    const list: MerchantOrderView[] = allOrders
      .filter((o) => {
        if (active === 'pending') return o.status === 'pending'
        if (active === 'serving') {
          return o.status === 'accepted' || o.status === 'delivering' || o.status === 'delivered' || o.status === 'refunding'
        }
        return o.status === 'completed' || o.status === 'refunded' || o.status === 'closed'
      })
      .map((o) => {
        const isService = o.type === 'service'
        const pickup = String(o.delivery || '').indexOf('自提') > -1
        return {
          id: o.id,
          no: o.no,
          typeText: isService ? '上门服务' : '商品订单',
          status: o.status,
          statusText: STATUS_TEXT[o.status] || o.status,
          waitConfirm: o.status === 'delivered',
          startLabel: isService ? '技师出发' : pickup ? '通知自提' : '开始配送',
          deliverLabel: isService ? '服务完成' : pickup ? '备货完成' : '标记送达',
          items: o.items.map((g) => ({
            goodsId: g.goodsId,
            name: g.name,
            icon: communityStore.goodsById(g.goodsId)?.icon || 'shop',
            cover: g.cover || communityStore.coverOf(g.goodsId),
            qty: g.qty,
            price: yuan(g.price),
          })),
          delivery: o.delivery,
          address: o.address,
          remark: o.remark,
          payAmount: yuan(o.payAmount),
        }
      })

    this.setData({
      merchant,
      score: sc.score.toFixed(1),
      rateText: settle.rateText,
      todayAmount: yuan(todayGross),
      pendingSettle: yuan(settle.pendingNet),
      stat,
      list,
    })
  },

  onTab(e: WechatMiniprogram.BaseEvent) {
    this.setData({ active: e.currentTarget.dataset.key as 'pending' | 'serving' | 'done' }, () => this.refresh())
  },

  switchShop() {
    navigateTo('/subpackages/merchant_pkg/login/login')
  },

  openOrder(e: WechatMiniprogram.BaseEvent) {
    navigateTo(`/subpackages/mall_pkg/order/order?id=${e.currentTarget.dataset.id}&role=merchant`)
  },

  accept(e: WechatMiniprogram.BaseEvent) {
    communityStore.updateOrderStatus(String(e.currentTarget.dataset.id), 'accepted', '商家已接单')
    this.refresh()
    wx.showToast({ title: '已接单', icon: 'success' })
  },

  deliver(e: WechatMiniprogram.BaseEvent) {
    const id = String(e.currentTarget.dataset.id)
    const o = communityStore.orderById(id)
    if (!o) return
    const pickup = String(o.delivery || '').indexOf('自提') > -1
    const msg = o.type === 'service' ? '技师已出发' : pickup ? '已备货，待业主自提' : '已出库配送中'
    communityStore.updateOrderStatus(id, 'delivering', msg)
    this.refresh()
    wx.showToast({ title: '已更新配送状态', icon: 'success' })
  },

  finish(e: WechatMiniprogram.BaseEvent) {
    const res = communityStore.deliverOrder(String(e.currentTarget.dataset.id))
    if (!res.ok) {
      wx.showToast({ title: res.msg || '操作失败', icon: 'none' })
      return
    }
    this.refresh()
    wx.showToast({ title: '已标记完成，待业主确认', icon: 'none' })
  },
})
