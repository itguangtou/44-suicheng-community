import { trade } from '../../../api/modules/trade'

Page({
  data: {
    rows: [] as Awaited<ReturnType<typeof trade.list>>,
    scope: 'mine' as 'mine' | 'shop',
    busy: false, failed: false,
  },
  tradeId: '',
  onLoad(query: Record<string,string | undefined>) {
    this.tradeId = query.id || ''
    this.setData({ scope: query.scope === 'shop' ? 'shop' : 'mine' })
  },
  async onShow() {
    this.setData({ busy: true, failed: false })
    try {
      const rows = await trade.list(this.data.scope)
      this.setData({ rows: rows.filter(o => !this.tradeId || o.tradeId === this.tradeId) })
    } catch { this.setData({ rows: [], failed: true }) }
    finally { this.setData({ busy: false }) }
  },
  async act(e: WechatMiniprogram.TouchEvent) {
    if (this.data.busy) return
    const { id, action, label } = e.currentTarget.dataset
    const res = await wx.showModal({
      title: label, editable: action === 'refund', placeholderText: '请填写售后原因',
      content: action === 'confirm' ? '确认收到商品后，该商家订单将进入结算。' : '',
    })
    if (!res.confirm) return
    this.setData({ busy: true })
    try { await trade.act(this.data.scope, id, action, res.content || '') }
    catch { /* 请求层提示 */ }
    finally { await this.onShow() }
  },
})
