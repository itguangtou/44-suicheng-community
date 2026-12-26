import { repairsApi, type Ticket } from '../../../api/modules/repairs'
import { userStore } from '../../../store/userStore'
import { navigateTo } from '../../../utils/router'

const tabs = ['全部', '进行中', '已完工']

function visibleRows(rows: Ticket[], tab: number) {
  if (tab === 0) return rows
  return rows.filter(row => (row.status === 'completed') === (tab === 2))
}

Page({
  data: {
    tabs,
    active: 0,
    rows: [] as Ticket[],
    loading: true,
    failed: false,
  },
  tickets: [] as Ticket[],
  version: 0,

  onShow() {
    this.load()
  },

  async onPullDownRefresh() {
    try { await this.load() } finally { wx.stopPullDownRefresh() }
  },

  async load() {
    const version = ++this.version
    const token = userStore.token
    this.setData({ loading: true, failed: false })
    try {
      const tickets = await repairsApi.list('mine')
      if (version !== this.version || token !== userStore.token) return
      this.tickets = tickets
      this.setData({ rows: visibleRows(tickets, this.data.active), loading: false })
    } catch {
      if (version !== this.version) return
      this.tickets = []
      this.setData({ rows: [], failed: true, loading: false })
    }
  },

  switchTab(e: WechatMiniprogram.BaseEvent) {
    const active = Number(e.currentTarget.dataset.index)
    this.setData({ active, rows: visibleRows(this.tickets, active) })
  },

  openTicket(e: WechatMiniprogram.BaseEvent) {
    navigateTo('/subpackages/community_pkg/repair/repair?id=' + encodeURIComponent(e.currentTarget.dataset.id))
  },
})
