import { communityStore, yuan } from '../../../store/communityStore'
import type { MerchantItem } from '../../../types/entity'

const TABS = [
  { key: 'merchant', name: '商家审核' },
  { key: 'orders', name: '订单仲裁' },
  { key: 'settle', name: '结算中心' },
  { key: 'review', name: '评价治理' },
] as const

type ShopTab = 'merchant' | 'orders' | 'settle' | 'review'

interface MerchantRowView extends MerchantItem {
  statusText: string
  rateText: string
  goodsCount: number
  orderCount: number
}

interface ArbitrateView {
  id: string
  no: string
  status: string
  statusText: string
  merchant: string
  merchantShort: string
  amountText: string
  reason: string
  lastText: string
  canAct: boolean
}

Page({
  data: {
    tabs: TABS,
    active: 'merchant' as ShopTab,
    pendingCount: 0,
    merchants: [] as MerchantRowView[],
    arbitrates: [] as ArbitrateView[],
    minSettleText: '10.00',
    settleText: { gross: '0.00', commission: '0.00', net: '0.00', paid: '0.00' },
    rows: [] as Array<{
      merchantId: string
      name: string
      shortName: string
      rateText: string
      count: number
      grossText: string
      commissionText: string
      netText: string
      bank: string
      canSettle: boolean
    }>,
    pendingList: [] as Array<{
      id: string
      name: string
      createTime: string
      count: number
      grossText: string
      commissionText: string
      netText: string
      bank: string
    }>,
    reviews: [] as Array<{
      id: string
      merchant: string
      user: string
      time: string
      score: number
      tags: string
      content: string
      reply?: string
      handled?: boolean
      handleNote?: string
      needHandle: boolean
    }>,
    badCount: 0,
  },

  onLoad(query: Record<string, string | undefined>) {
    if (query.tab === 'merchant' || query.tab === 'orders' || query.tab === 'settle' || query.tab === 'review') {
      this.setData({ active: query.tab })
    }
  },

  onShow() {
    this.refresh()
  },

  refresh() {
    const s = communityStore.data
    const merchants: MerchantRowView[] = s.merchants.map((m) => ({
      ...m,
      statusText: m.status === 'approved' ? '已认证' : m.status === 'rejected' ? '已驳回' : '待审核',
      rateText: m.rate === 0 ? '自营' : `${Math.round(m.rate * 100)}%`,
      goodsCount: s.goods.filter((g) => g.merchantId === m.id && g.status === 'on').length,
      orderCount: s.orders.filter((o) => o.merchantId === m.id).length,
    }))

    const arbitrates: ArbitrateView[] = s.orders
      .filter((o) => o.status === 'refunding' || o.status === 'refunded' || o.timeline.some((t) => t.text.indexOf('仲裁') > -1))
      .map((o) => {
        const m = communityStore.merchantById(o.merchantId)
        const last = o.timeline[o.timeline.length - 1]
        return {
          id: o.id,
          no: o.no,
          status: o.status,
          statusText: o.status === 'refunding' ? '待仲裁' : o.status === 'refunded' ? '已退款' : '已裁决',
          merchant: m.name,
          merchantShort: m.shortName || '商',
          amountText: yuan(o.payAmount),
          reason: o.refundReason || '品质争议 / 售后处理中',
          lastText: last ? `${last.time} ${last.text}` : '',
          canAct: o.status === 'refunding',
        }
      })

    const board = communityStore.settlementBoard()
    const rows = board.rows.map((r) => ({
      merchantId: r.merchantId,
      name: r.name,
      shortName: r.shortName,
      rateText: r.rateText,
      count: r.count,
      grossText: yuan(r.gross),
      commissionText: yuan(r.commission),
      netText: yuan(r.net),
      bank: r.bank,
      canSettle: r.canSettle,
    }))
    const pendingList = board.pendingList.map((st) => ({
      id: st.id,
      name: communityStore.merchantById(st.merchantId).name,
      createTime: st.createTime,
      count: st.orderCount,
      grossText: yuan(st.gross),
      commissionText: yuan(st.commission),
      netText: yuan(st.net),
      bank: st.bank,
    }))

    const reviews = s.reviews.map((r) => ({
      id: r.id,
      merchant: communityStore.merchantById(r.merchantId).name,
      user: r.anonymous ? '匿名业主' : r.user,
      time: r.time,
      score: r.score,
      tags: r.tags.join(' · '),
      content: r.content,
      reply: r.reply,
      handled: r.handled,
      handleNote: r.handleNote,
      needHandle: r.score <= 3 && !r.handled,
    }))

    this.setData({
      pendingCount: merchants.filter((m) => m.status === 'pending').length,
      merchants,
      arbitrates,
      minSettleText: yuan(s.minSettle),
      settleText: {
        gross: yuan(board.totalGross),
        commission: yuan(board.totalCommission),
        net: yuan(board.totalNet),
        paid: yuan(board.paidAmount),
      },
      rows,
      pendingList,
      reviews,
      badCount: reviews.filter((r) => r.needHandle).length,
    })
  },

  onTab(e: WechatMiniprogram.BaseEvent) {
    this.setData({ active: e.currentTarget.dataset.key as ShopTab })
  },

  approveMerchant(e: WechatMiniprogram.BaseEvent) {
    communityStore.approveMerchant(String(e.currentTarget.dataset.id))
    this.refresh()
    wx.showToast({ title: '已审核通过', icon: 'success' })
  },

  rejectMerchant(e: WechatMiniprogram.BaseEvent) {
    const id = String(e.currentTarget.dataset.id)
    wx.showModal({
      title: '驳回入驻申请',
      editable: true,
      placeholderText: '请输入驳回原因',
      success: (res) => {
        if (!res.confirm) return
        communityStore.rejectMerchant(id, (res.content || '').trim() || '请补充有效资质证件后重新提交')
        this.refresh()
        wx.showToast({ title: '已驳回', icon: 'none' })
      },
    })
  },

  arbitrateRefund(e: WechatMiniprogram.BaseEvent) {
    const id = String(e.currentTarget.dataset.id)
    const amount = String(e.currentTarget.dataset.amount)
    wx.showModal({
      title: '裁决支持退款',
      content: `确认支持业主退款 ¥${amount}？款项将原路退回业主。`,
      success: (res) => {
        if (!res.confirm) return
        communityStore.arbitrateOrder(id, 'refund', '经核实支持退款')
        this.refresh()
        wx.showToast({ title: '已裁决退款', icon: 'success' })
      },
    })
  },

  arbitrateReject(e: WechatMiniprogram.BaseEvent) {
    const id = String(e.currentTarget.dataset.id)
    wx.showModal({
      title: '驳回售后申请',
      editable: true,
      placeholderText: '请填写驳回理由',
      success: (res) => {
        if (!res.confirm) return
        communityStore.arbitrateOrder(id, 'reject', (res.content || '').trim() || '商家举证完备，维持交易')
        this.refresh()
        wx.showToast({ title: '已驳回售后', icon: 'none' })
      },
    })
  },

  genSettlement(e: WechatMiniprogram.BaseEvent) {
    const id = String(e.currentTarget.dataset.id)
    const name = String(e.currentTarget.dataset.name)
    communityStore.generateSettlement(id)
    this.refresh()
    wx.showToast({ title: `已为${name}生成结算单`, icon: 'success' })
  },

  doPay(e: WechatMiniprogram.BaseEvent) {
    const id = String(e.currentTarget.dataset.id)
    const amount = String(e.currentTarget.dataset.amount)
    wx.showModal({
      title: '确认分账打款',
      content: `确认向商户打款 ¥${amount}？`,
      success: (res) => {
        if (!res.confirm) return
        communityStore.paySettlement(id)
        this.refresh()
        wx.showToast({ title: '已完成分账确认', icon: 'success' })
      },
    })
  },

  handleReview(e: WechatMiniprogram.BaseEvent) {
    const id = String(e.currentTarget.dataset.id)
    wx.showModal({
      title: '标记评价已治理',
      editable: true,
      placeholderText: '记录回访或整改情况…',
      success: (res) => {
        if (!res.confirm) return
        communityStore.handleReview(id, (res.content || '').trim())
        this.refresh()
        wx.showToast({ title: '已归档处理', icon: 'success' })
      },
    })
  },
})
