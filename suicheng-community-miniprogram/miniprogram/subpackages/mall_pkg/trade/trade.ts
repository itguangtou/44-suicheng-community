import { userStore } from '../../../store/userStore'
import { simulation } from '../../../api/modules/simulation'
import { trade } from '../../../api/modules/trade'
import { redirectTo } from '../../../utils/router'
import { checkoutPayment, resultUrl } from '../payment'
import { countdown, shopView, summaryOf } from './presentation'

Page({
  data: { simulation,
    rows: [] as ReturnType<typeof shopView>[],
    summary: null as ReturnType<typeof summaryOf> | null,
    progress: [] as { id: string; shop: string; events: { key: number; text: string; time: string }[] }[],
    remaining: '',
    scope: 'mine' as 'mine' | 'shop',
    busy: false, failed: false,
  },
  tradeId: '',
  target: '',
  initialAction: '',
  version: 0,
  timer: 0,
  onLoad(query: Record<string,string | undefined>) {
    this.tradeId = query.id || ''
    this.target = query.order || ''
    this.initialAction = query.action || ''
    this.setData({ scope: query.scope === 'shop' ? 'shop' : 'mine' })
  },
  stopTimer() {
    clearInterval(this.timer)
    this.timer = 0
  },
  startTimer(seconds: number) {
    const end = Date.now() + seconds * 1000
    this.setData({ remaining: seconds > 0 ? countdown(seconds) : '' })
    if (seconds <= 0) return
    this.timer = setInterval(() => {
      const left = Math.ceil((end - Date.now()) / 1000)
      if (left > 0) return this.setData({ remaining: countdown(left) })
      this.stopTimer()
      this.setData({ remaining: '' })
      if (!this.data.busy) void this.onShow()
    }, 1000)
  },
  onHide() { this.stopTimer(); this.version++ },
  onUnload() { this.stopTimer(); this.version++ },

  async simulate() {
    const { rows, scope, busy, remaining, summary, simulation: enabled } = this.data
    if (!enabled || scope !== 'mine' || busy || !remaining || !summary?.unpaid || !rows.length) return
    const version = this.version
    const session = userStore.sessionVersion
    this.setData({ busy: true })
    const verify = await checkoutPayment(this.tradeId, rows[0].total, rows.map(row => row.shop))
    if (version !== this.version || session !== userStore.sessionVersion) return
    if (verify) redirectTo(resultUrl(this.tradeId))
    else await this.onShow()
  },
  async onPullDownRefresh() {
    try { if (!this.data.busy) await this.onShow() }
    finally { wx.stopPullDownRefresh() }
  },
  verifyPickup(e: WechatMiniprogram.TouchEvent) {
    if (this.data.busy) return
    const row = this.data.rows.find(item => item.id === e.currentTarget.dataset.id)
    if (row?.state === 'ready' && row.delivery === 'pickup') {
      this.selectComponent('#pickupVerifier')?.open(row.id, row.shopId)
    }
  },
  async onShow() {
    const version = ++this.version
    const session = userStore.sessionVersion
    const mine = this.data.scope === 'mine'
    this.stopTimer()
    this.setData({ simulation: simulation || !!userStore.demo, busy: true, failed: false, progress: [], remaining: '' })
    try {
      const records = mine && !this.tradeId ? [] : await trade.list(this.data.scope, false, this.tradeId)
      if (version !== this.version || session !== userStore.sessionVersion) return
      const rows = records.map(shopView)
      const summary = mine && rows.length ? summaryOf(rows) : null
      this.setData({ rows, summary })
      const target = mine && rows.find(row=>row.id===this.target)
      if (target) {
        const action = this.initialAction
        this.target = this.initialAction = ''
        if (action==='progress') this.showProgress(target.id)
        else if (summary?.multi) wx.nextTick(()=>wx.pageScrollTo({selector:'#shop-'+target.id,offsetTop:-100,duration:0}))
      }
      if (summary?.unpaid) this.startTimer(rows[0].remainingSeconds)
    } catch {
      if (version === this.version) this.setData({ rows: [], summary: null, failed: true })
    } finally {
      if (version === this.version) this.setData({ busy: false })
    }
  },
  copyNumber() { wx.setClipboardData({ data: this.tradeId }) },
  openProgress(e: WechatMiniprogram.TouchEvent) {
    this.showProgress(e.currentTarget.dataset.id)
  },
  showProgress(id?:string) {
    const progress = this.data.rows.filter(row => !id || row.id === id).map(row => ({
      id: row.id, shop: row.shop,
      events: row.events.map((event, key) => {
        let text = event.text
        if (event.action === 'start') text = row.pickup ? '商家已开始备货' : '商家已开始配送'
        if (event.action === 'deliver' && row.pickup) text = '商家曾标记交付'
        if (event.action === 'create' && !this.data.summary?.multi) text = '订单已提交，等待付款'
        return { key, time: event.time, text }
      }).reverse(),
    }))
    this.setData({ progress })
  },
  closeProgress() { this.setData({ progress: [] }) },
  contact(e:WechatMiniprogram.TouchEvent) {
    const item=this.data.rows.find(row=>row.id===e.currentTarget.dataset.id)
    if (userStore.demo) { wx.showToast({title:'演示模式不拨打电话',icon:'none'}); return }
    if(this.data.scope==='shop'&&item?.phone) wx.makePhoneCall({phoneNumber:item.phone})
  },
  async act(e: WechatMiniprogram.TouchEvent) {
    if (this.data.busy) return
    const { id, action, label } = e.currentTarget.dataset
    const version = this.version
    const res = await wx.showModal({
      title: label, editable: action === 'refund', placeholderText: '请填写售后原因',
      content: action === 'confirm' ? '确认收到商品后，该商家订单将进入结算。' : action === 'ready' ? '确认后，顾客可在订单详情查看取货码。' : '',
    })
    if (!res.confirm || version !== this.version) return
    this.setData({ busy: true })
    try { await trade.act(this.data.scope, id, action, res.content || '') }
    catch { /* 请求层提示 */ }
    finally { if (version === this.version) await this.onShow() }
  },
})
