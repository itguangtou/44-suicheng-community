import { trade } from '../../../api/modules/trade'
import { userStore } from '../../../store/userStore'
import { redirectTo, switchTab } from '../../../utils/router'
import { detailUrl } from '../payment'

Page({
  data: { checking: true, paid: false, total: '', note: '' },
  tradeId: '',
  version: 0,
  onLoad(query: Record<string, string | undefined>) {
    this.tradeId = query.id || ''
  },
  onShow() { return this.verify() },
  onHide() { this.version++ },
  onUnload() { this.version++ },

  async verify() {
    const version = ++this.version
    const session = userStore.sessionVersion
    this.setData({ checking: true, paid: false, note: '' })
    try {
      const rows = this.tradeId ? await trade.list('mine', true, this.tradeId) : []
      if (this.version !== version || session !== userStore.sessionVersion) return
      const first = rows[0]
      if (first?.tradeState === 'unpaid' || first?.tradeState === 'closed') {
        redirectTo(detailUrl(this.tradeId))
        return
      }
      if (!first || first.tradeState !== 'paid') throw new Error('unconfirmed')
      this.setData({
        checking: false, paid: true, total: first.totalText,
        note: rows.every(row => row.state === 'pending') ? '请等待商家接单' : '请在订单详情查看最新进度',
      })
    } catch {
      if (this.version === version) this.setData({ checking: false, note: '请重新查询付款状态，避免重复支付' })
    }
  },
  viewOrder() {
    const pages = getCurrentPages()
    // 从订单列表补付，沿用原列表及其筛选条件。
    if (pages[pages.length - 2]?.route === 'subpackages/mall_pkg/orders/orders') {
      redirectTo(detailUrl(this.tradeId))
      return
    }
    redirectTo('/subpackages/mall_pkg/orders/orders?module=mall&openTrade=' + encodeURIComponent(this.tradeId))
  },
  goMall() { switchTab('/pages/mall/mall') },
})
