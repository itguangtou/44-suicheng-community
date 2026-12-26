import { care } from '../../../api/modules/care'
import { navigateTo } from '../../../utils/router'

const filters = ['', 'unpaid', 'pending,assigned', 'serving', 'delivered', 'completed', 'cancelled,closed,aborted']
Page({
  source: [] as Awaited<ReturnType<typeof care.visits>>,
  data: { detail: '', groups: ['全部预约','便民服务','居家养老'], group: 0, status: 0,
    states: ['全部状态','待付款','待上门','服务中','待确认','已完成','已取消 / 关闭'], rows: [] as Awaited<ReturnType<typeof care.visits>>, busy: false, failed: false, all: false },
  profile: '',
  onLoad(query: Record<string,string | undefined>) {
    this.profile = query.profile || ''
    this.setData({ all: !this.profile, detail: query.id || '' })
  },
  async onShow() {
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
        title: action === 'cancel' ? '确定取消本次预约？' : action === 'confirm' ? '确认本次服务已完成？' : '提交投诉',
        editable: action === 'complain', placeholderText: '请描述问题',
      })
      if (!res.confirm) return
      note = res.content || ''
    }
    await care.write('visits/'+id,{ action, stars, note })
    await this.onShow()
  },
  preview(e: WechatMiniprogram.TouchEvent) { wx.previewImage({ urls: [e.currentTarget.dataset.url] }) },
})
