import { userStore } from '../../../store/userStore'
import { pay, simulation } from '../../../api/modules/simulation'
import { care } from '../../../api/modules/care'
import { navigateTo } from '../../../utils/router'

const filters = ['', 'unpaid', 'pending,assigned', 'serving', 'delivered', 'completed', 'cancelled,closed,aborted','refunding,arbitrating,refunded']
Page({
  source: [] as Awaited<ReturnType<typeof care.visits>>,
  data: { simulation, detail: '', groups: ['全部预约','便民服务','居家养老'], group: 0, status: 0,
    states: ['全部状态','待付款','待上门','服务中','待确认','已完成','已取消 / 关闭','售后'], rows: [] as Awaited<ReturnType<typeof care.visits>>, busy: false, failed: false, all: false },
  profile: '',
  onLoad(query: Record<string,string | undefined>) {
    this.profile = query.profile || ''
    this.setData({ all: !this.profile, detail: query.id || '' })
  },
  async simulate(e:WechatMiniprogram.TouchEvent) {
    const row = this.data.rows.find(v => v.id === this.data.detail)
    if (!row?.canCancel || row.state !== 'unpaid' || this.data.busy) return
    this.setData({ busy:true })
    try {
      if (e.currentTarget.dataset.pack && row.packDue) await pay('pack',row.id,row.packDue,'合并支付服务包内全部待付款工单，按次结算')
      else await pay('visit', row.id, row.price-row.benefit-(row.discount||0), row.name + ' · 由预约人支付给签约服务商') }
    catch { /* 请求层提示 */ }
    finally { await this.onShow() }
  },
  async onShow() {
    this.setData({simulation:simulation || !!userStore.demo})
    this.setData({ busy: true, failed: false })
    try {
      const rows = await care.visits(false, this.data.detail)
      this.source = this.data.detail || this.data.all ? rows : rows.filter(v => v.profileId === this.profile)
      this.applyFilters()
    } catch { this.source = []; this.setData({ failed: true, rows: [] }) }
    finally { this.setData({ busy: false }) }
  },
  applyFilters() {
    const { group, status } = this.data
    this.setData({rows:this.source.filter(v => (!group || v.serviceType === (group === 1 ? 'NORMAL' : 'ELDER'))
      && (!status || filters[status].split(',').includes(v.state)))})
  },
  chooseGroup(e: WechatMiniprogram.TouchEvent) {
    this.setData({group:Number(e.currentTarget.dataset.index)})
    this.applyFilters()
  },
  chooseStatus(e: WechatMiniprogram.TouchEvent) {
    this.setData({status:Number(e.currentTarget.dataset.index)})
    this.applyFilters()
  },
  openDetail(e: WechatMiniprogram.TouchEvent) {
    if (!this.data.detail) navigateTo('/subpackages/elder_pkg/records/records?id=' + e.currentTarget.dataset.id)
  },
  async action(e: WechatMiniprogram.TouchEvent) {
    const { id, action } = e.currentTarget.dataset
    let stars: number | undefined
    let note = ''
    if (action === 'rate') {
      const pick = await wx.showActionSheet({ itemList: ['5 星','4 星','3 星','2 星','1 星'] }).catch(() => null)
      if (!pick) return
      stars = 5 - pick.tapIndex
    } else {
      const res = await wx.showModal({
        title: action === 'cancel' ? '确定取消本次预约？' : action === 'confirm' ? '确认本次服务已完成？' : action === 'refund' ? '申请本次服务退款' : '提交投诉',
        editable: action === 'complain' || action==='refund',
        placeholderText: action==='refund'?'原因将提供给服务商，勿填健康或证件信息':'请描述问题',
      })
      if (!res.confirm) return
      note = (res.content || '').trim()
      if (action==='refund' && (!note || note.length>180))
        return void wx.showToast({title:'请填写 1 至 180 字退款原因',icon:'none'})
    }
    await care.write('visits/'+id,{ action, stars, note })
    await this.onShow()
  },
  preview(e: WechatMiniprogram.TouchEvent) { wx.previewImage({ urls: [e.currentTarget.dataset.url] }) },
})
