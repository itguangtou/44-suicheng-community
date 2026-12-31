import { workerApi, type RepairWorkerSummary, type WorkerTicket } from '../../../api/modules/worker'
import { userStore } from '../../../store/userStore'
import { navigateTo } from '../../../utils/router'

const PAGE_SIZE = 5
const TABS: Array<{ key: 'assigned' | 'serving' | 'completed'; label: string }> = [
  { key: 'assigned', label: '待到场' },
  { key: 'serving', label: '处理中' },
  { key: 'completed', label: '已完工' },
]

Page({
  page: 1,
  seq: 0,

  data: {
    tabs: TABS,
    active: 'assigned' as 'assigned' | 'serving' | 'completed',
    summary: { workerId: '', name: '', skill: '', assigned: 0, serving: 0, monthCompleted: 0, avgScore: '—' } as RepairWorkerSummary,
    rows: [] as WorkerTicket[],
    loading: true,
    loadingMore: false,
    hasMore: false,
    failed: false,
  },

  onShow() {
    void this.load(this.data.active, true)
  },

  async onPullDownRefresh() {
    try {
      await this.load(this.data.active, true)
    } finally {
      wx.stopPullDownRefresh()
    }
  },

  onReachBottom() {
    if (!this.data.hasMore || this.data.loadingMore || this.data.loading) return
    void this.load(this.data.active, false)
  },

  async load(status: 'assigned' | 'serving' | 'completed', reset: boolean) {
    const seq = ++this.seq
    const nextPage = reset ? 1 : this.page + 1
    if (reset) {
      this.setData({ active: status, loading: true, loadingMore: false, failed: false, rows: [], hasMore: false })
    } else {
      this.setData({ loadingMore: true })
    }
    try {
      const res = await workerApi.repair.page({ status, page: nextPage, size: PAGE_SIZE })
      if (seq !== this.seq) return
      this.page = nextPage
      this.setData({
        summary: res.summary,
        rows: reset ? res.rows : this.data.rows.concat(res.rows),
        hasMore: res.hasMore,
        failed: false,
      })
    } catch {
      if (seq !== this.seq) return
      if (reset) this.setData({ failed: true })
      else wx.showToast({ title: '加载失败，请重试', icon: 'none' })
    } finally {
      if (seq === this.seq) this.setData({ loading: false, loadingMore: false })
    }
  },

  switchTab(e: WechatMiniprogram.TouchEvent) {
    const key = e.currentTarget.dataset.key as 'assigned' | 'serving' | 'completed'
    if (key === this.data.active && !this.data.failed) return
    void this.load(key, true)
  },

  retry() {
    void this.load(this.data.active, true)
  },

  openIdentity() {
    this.selectComponent('#identities')?.open()
  },

  openDetail(e: WechatMiniprogram.TouchEvent) {
    const id = String(e.currentTarget.dataset.id || '')
    if (id) navigateTo(`/subpackages/worker_pkg/repairDetail/repairDetail?id=${encodeURIComponent(id)}`)
  },

  callOwner(e: WechatMiniprogram.TouchEvent) {
    const phone = String(e.currentTarget.dataset.phone || '')
    if (!phone) {
      wx.showToast({ title: '业主未留联系电话', icon: 'none' })
      return
    }
    if (userStore.demo) {
      wx.showToast({ title: '演示模式不拨打电话', icon: 'none' })
      return
    }
    wx.makePhoneCall({ phoneNumber: phone }).catch(() => {})
  },

  async arrive(e: WechatMiniprogram.TouchEvent) {
    const id = String(e.currentTarget.dataset.id || '')
    if (!id) return
    const res = await wx.showModal({ title: '确认已到场', content: '确认已抵达报修现场并开始维修？' })
    if (!res.confirm) return
    try {
      await workerApi.repair.act(id, { action: 'arrive' })
      wx.showToast({ title: '已签到到场', icon: 'success' })
      await this.load('serving', true)
    } catch { /* 请求层提示 */ }
  },

  previewPhoto(e: WechatMiniprogram.TouchEvent) {
    const { src, id } = e.currentTarget.dataset
    const row = this.data.rows.find((r) => r.id === String(id))
    if (row && src) wx.previewImage({ current: String(src), urls: row.photoUrls?.length ? row.photoUrls : [String(src)] })
  },
})
