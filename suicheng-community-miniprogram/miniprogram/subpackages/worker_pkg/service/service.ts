import { workerApi, type CareWorkerSummary, type CareWorkerVisit } from '../../../api/modules/worker'
import { userStore } from '../../../store/userStore'
import { navigateTo } from '../../../utils/router'

const PAGE_SIZE = 5
const TABS: Array<{ key: 'assigned' | 'serving' | 'delivered' | 'completed'; label: string }> = [
  { key: 'assigned', label: '待上门' },
  { key: 'serving', label: '服务中' },
  { key: 'delivered', label: '待确认' },
  { key: 'completed', label: '已完成' },
]

const SCOPES: Array<{ key: 'all' | 'NORMAL' | 'ELDER'; label: string }> = [
  { key: 'all', label: '全部服务' },
  { key: 'NORMAL', label: '便民上门' },
  { key: 'ELDER', label: '居家养老' },
]

const STATE_LABELS: Record<string, string> = {
  assigned: '待上门',
  serving: '服务中',
  delivered: '待业主确认',
  completed: '已完成',
  aborted: '已中止',
}

function pageTitleOf(scope?: string) {
  if (scope === 'NORMAL') return '便民服务台'
  if (scope === 'ELDER') return '养老照护台'
  return '上门服务台'
}

Page({
  page: 1,
  seq: 0,

  data: {
    pageTitle: '上门服务台',
    agency:'',
    tabs: TABS,
    scopes: SCOPES,
    scope: 'all' as 'all' | 'NORMAL' | 'ELDER',
    active: 'assigned' as 'assigned' | 'serving' | 'delivered' | 'completed',
    summary: {
      staffId: '',
      name: '',
      serviceScope: 'BOTH',
      skills: '',
      assigned: 0,
      serving: 0,
      delivered: 0,
      monthCompleted: 0,
    } as CareWorkerSummary,
    rows: [] as Array<CareWorkerVisit & { stateText: string; contactPhoneShow: string }>,
    loading: true,
    loadingMore: false,
    hasMore: false,
    failed: false,
  },

  onShow() {
    this.setData({agency:userStore.userInfo?.careStaff?.shopName || ''})
    void this.load(this.data.scope, this.data.active, true)
  },

  async onPullDownRefresh() {
    try {
      await this.load(this.data.scope, this.data.active, true)
    } finally {
      wx.stopPullDownRefresh()
    }
  },

  onReachBottom() {
    if (!this.data.hasMore || this.data.loadingMore || this.data.loading) return
    void this.load(this.data.scope, this.data.active, false)
  },

  async load(
    scope: 'all' | 'NORMAL' | 'ELDER',
    status: 'assigned' | 'serving' | 'delivered' | 'completed',
    reset: boolean,
  ) {
    const seq = ++this.seq
    const nextPage = reset ? 1 : this.page + 1
    if (reset) {
      this.setData({ scope, active: status, loading: true, loadingMore: false, failed: false, rows: [], hasMore: false })
    } else {
      this.setData({ loadingMore: true })
    }
    try {
      const res = await workerApi.care.page({ scope, status, page: nextPage, size: PAGE_SIZE })
      if (seq !== this.seq) return
      this.page = nextPage
      const mapped = res.rows.map((item) => ({
        ...item,
        stateText: STATE_LABELS[item.visit.state] || item.visit.state,
        contactPhoneShow: item.visit.serviceType === 'ELDER' ? (item.emergencyPhone || item.visit.phone || '') : (item.visit.phone || ''),
      }))
      this.setData({
        pageTitle: pageTitleOf(res.summary.serviceScope),
        summary: res.summary,
        rows: reset ? mapped : this.data.rows.concat(mapped),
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

  switchScope(e: WechatMiniprogram.TouchEvent) {
    const key = e.currentTarget.dataset.key as 'all' | 'NORMAL' | 'ELDER'
    if (key === this.data.scope) return
    void this.load(key, this.data.active, true)
  },

  switchTab(e: WechatMiniprogram.TouchEvent) {
    const key = e.currentTarget.dataset.key as 'assigned' | 'serving' | 'delivered' | 'completed'
    if (key === this.data.active && !this.data.failed) return
    void this.load(this.data.scope, key, true)
  },

  retry() {
    void this.load(this.data.scope, this.data.active, true)
  },

  openIdentity() {
    this.selectComponent('#identities')?.open()
  },

  openDetail(e: WechatMiniprogram.TouchEvent) {
    const id = String(e.currentTarget.dataset.id || '')
    if (id) navigateTo(`/subpackages/worker_pkg/serviceDetail/serviceDetail?id=${encodeURIComponent(id)}`)
  },

  callContact(e: WechatMiniprogram.TouchEvent) {
    const phone = String(e.currentTarget.dataset.phone || '')
    if (!phone) {
      wx.showToast({ title: '暂无联系电话', icon: 'none' })
      return
    }
    if (userStore.demo) {
      wx.showToast({ title: '演示模式不拨打电话', icon: 'none' })
      return
    }
    wx.makePhoneCall({ phoneNumber: phone }).catch(() => {})
  },
})
