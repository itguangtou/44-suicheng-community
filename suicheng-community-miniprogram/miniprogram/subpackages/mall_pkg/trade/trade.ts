import { userStore } from '../../../store/userStore'
import { pay, simulation } from '../../../api/modules/simulation'
import { trade } from '../../../api/modules/trade'

Page({
  data: { simulation,
    rows: [] as Awaited<ReturnType<typeof trade.list>>,
    scope: 'mine' as 'mine' | 'shop',
    busy: false, failed: false,
  },
  tradeId: '',
  onLoad(query: Record<string,string | undefined>) {
    this.tradeId = query.id || ''
    this.setData({ scope: query.scope === 'shop' ? 'shop' : 'mine' })
  },
  async simulate() {
    const row = this.data.rows[0]
    if (!row || this.data.scope !== 'mine' || !this.tradeId || this.data.busy || row.state !== 'unpaid') return
    this.setData({ busy:true })
    try { await pay('mall', row.tradeId, row.total, '合付给' + this.data.rows.map(o => o.shop).join('、')) }
    catch { /* 请求层提示 */ }
    finally { await this.onShow() }
  },
  async onShow() {
    this.setData({simulation:simulation || !!userStore.demo})
    this.setData({ busy: true, failed: false })
    try {
      const rows = await trade.list(this.data.scope)
      this.setData({ rows: rows.filter(o => !this.tradeId || o.tradeId === this.tradeId) })
    } catch { this.setData({ rows: [], failed: true }) }
    finally { this.setData({ busy: false }) }
  },
  contact(e:WechatMiniprogram.TouchEvent) {
    const item=this.data.rows.find(row=>row.id===e.currentTarget.dataset.id)
    if (userStore.demo) { wx.showToast({title:'演示模式不拨打电话',icon:'none'}); return }
    if(this.data.scope==='shop'&&item?.phone) wx.makePhoneCall({phoneNumber:item.phone})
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
