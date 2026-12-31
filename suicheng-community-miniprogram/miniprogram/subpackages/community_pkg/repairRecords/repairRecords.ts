import { repairsApi, type RepairFilter, type RepairSummary, type Ticket } from '../../../api/modules/repairs'
import { userStore } from '../../../store/userStore'
import { navigateTo } from '../../../utils/router'

const PAGE_SIZE = 5
const TAB_DEFS: Array<{ key: RepairFilter; title: string }> = [
  { key: 'all', title: '全部' },
  { key: 'processing', title: '进行中' },
  { key: 'completed', title: '已完工' },
]

function buildTabs(summary: RepairSummary) {
  return [
    { key: 'all' as RepairFilter, title: '全部', count: summary.total },
    { key: 'processing' as RepairFilter, title: '进行中', count: summary.processing },
    { key: 'completed' as RepairFilter, title: '已完工', count: summary.completed },
  ]
}

Page({
  data: {
    tabs: buildTabs({ total: 0, processing: 0, completed: 0 }),
    active: 0,
    rows: [] as Ticket[],
    loading: true,
    loadingMore: false,
    hasMore: false,
    failed: false,
  },
  page: 1,
  version: 0,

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

  async load(activeIndex: number, reset: boolean) {
    const version = ++this.version
    const token = userStore.token
    const nextPage = reset ? 1 : this.page + 1
    const status = TAB_DEFS[activeIndex]?.key || 'all'
    if (reset) {
      this.setData({ active: activeIndex, loading: true, loadingMore: false, failed: false, rows: [], hasMore: false })
    } else {
      this.setData({ loadingMore: true })
    }
    try {
      const res = await repairsApi.page({ status, page: nextPage, size: PAGE_SIZE })
      if (version !== this.version || token !== userStore.token) return
      this.page = nextPage
      const rows = reset ? res.rows : this.data.rows.concat(res.rows)
      this.setData({
        tabs: buildTabs(res.summary),
        rows,
        hasMore: res.hasMore,
        failed: false,
      })
    } catch {
      if (version !== this.version) return
      if (reset) this.setData({ rows: [], failed: true })
      else wx.showToast({ title: '加载失败，请稍后重试', icon: 'none' })
    } finally {
      if (version === this.version) {
        this.setData({ loading: false, loadingMore: false })
      }
    }
  },

  switchTab(e: WechatMiniprogram.BaseEvent) {
    const active = Number(e.currentTarget.dataset.index)
    if (active === this.data.active && !this.data.failed) return
    void this.load(active, true)
  },

  retry() {
    void this.load(this.data.active, true)
  },

  openTicket(e: WechatMiniprogram.BaseEvent) {
    navigateTo('/subpackages/community_pkg/repair/repair?id=' + encodeURIComponent(e.currentTarget.dataset.id))
  },
})
