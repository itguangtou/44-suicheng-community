import { communityStore, yuan } from '../../../store/communityStore'
import { redirectTo } from '../../../utils/router'
import type { MerchantItem } from '../../../types/entity'

interface PendingOrderRow {
  id: string
  no: string
  time: string
  amount: string
  commission: string
}

interface SettlementRowView {
  id: string
  period: string
  orderCount: number
  gross: string
  commission: string
  net: string
  status: 'generated' | 'paid'
  statusText: string
  createTime: string
  paidTime: string
  bank: string
}

Page({
  data: {
    merchant: {} as Partial<MerchantItem>,
    balance: '0.00',
    rateText: '',
    minSettleText: '10.00',
    pendingCount: 0,
    pendingGross: '0.00',
    pendingCommission: '0.00',
    pendingNet: '0.00',
    canSettle: false,
    pendingOrders: [] as PendingOrderRow[],
    records: [] as SettlementRowView[],
    showRule: false,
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
    const sum = communityStore.settlementSummary(mid)
    const pendingOrders: PendingOrderRow[] = communityStore.data.orders
      .filter((o) => o.merchantId === mid && o.status === 'completed' && !o.settled)
      .map((o) => ({
        id: o.id,
        no: o.no,
        time: o.createTime,
        amount: yuan(o.payAmount),
        commission: yuan(Math.round(o.payAmount * sum.rate)),
      }))

    const records: SettlementRowView[] = communityStore.data.settlements
      .filter((s) => s.merchantId === mid)
      .map((s) => ({
        id: s.id,
        period: s.period,
        orderCount: s.orderCount,
        gross: yuan(s.gross),
        commission: yuan(s.commission),
        net: yuan(s.net),
        status: s.status,
        statusText: s.status === 'paid' ? '已打款' : '待打款',
        createTime: s.createTime,
        paidTime: s.paidTime,
        bank: s.bank,
      }))

    this.setData({
      merchant,
      balance: yuan(sum.balance),
      rateText: sum.rateText,
      minSettleText: yuan(sum.minSettle),
      pendingCount: sum.pendingCount,
      pendingGross: yuan(sum.pendingGross),
      pendingCommission: yuan(sum.pendingCommission),
      pendingNet: yuan(sum.pendingNet),
      canSettle: sum.canSettle,
      pendingOrders,
      records,
    })
  },

  toggleRule() {
    this.setData({ showRule: !this.data.showRule })
  },

  withdraw() {
    const mid = communityStore.data.currentMerchantId
    const ok = communityStore.withdraw(mid)
    if (!ok) {
      wx.showToast({ title: '暂无可提现余额', icon: 'none' })
      return
    }
    this.refresh()
    wx.showToast({ title: '提现申请已提交', icon: 'success' })
  },

  generate() {
    if (!this.data.canSettle) {
      wx.showToast({ title: `满 ¥${this.data.minSettleText} 才可生成结算单`, icon: 'none' })
      return
    }
    const st = communityStore.generateSettlement(communityStore.data.currentMerchantId)
    if (!st) return
    this.refresh()
    wx.showToast({ title: '结算单已生成', icon: 'success' })
  },

  openRecord(e: WechatMiniprogram.BaseEvent) {
    const id = String(e.currentTarget.dataset.id)
    const r = this.data.records.find((x) => x.id === id)
    if (!r) return
    wx.showModal({
      title: '结算单详情',
      content:
        `账期：${r.period}\n` +
        `订单笔数：${r.orderCount} 笔\n` +
        `成交总额：¥${r.gross}\n` +
        `平台服务费：-¥${r.commission}\n` +
        `应结净额：¥${r.net}\n` +
        `状态：${r.statusText}\n` +
        `收款账户：${r.bank}`,
      showCancel: false,
      confirmText: '知道了',
    })
  },
})
