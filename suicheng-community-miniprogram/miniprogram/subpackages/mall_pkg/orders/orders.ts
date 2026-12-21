import { groupOf, trade } from '../../../api/modules/trade'
import { navigateTo, switchTab } from '../../../utils/router'

const FILTERS = [
  { key: 'all', name: '全部' },
  { key: 'unpaid', name: '待付款' },
  { key: 'pending', name: '待接单' },
  { key: 'serving', name: '进行中' },
  { key: 'review', name: '待评价' },
  { key: 'aftersale', name: '售后' },
]

Page({
  data: {
    groups: [] as Awaited<ReturnType<typeof trade.list>>,
    filters: FILTERS,
    active: 'all',
  },

  onLoad(query: Record<string, string | undefined>) {
    if (query.filter) {
      this.setData({ active: query.filter })
    }
  },

  onShow() {
    this.refresh()
  },

  async refresh() {
    const active = this.data.active
    const orders = await trade.list('mine').catch(() => [])
    if (active !== this.data.active) return
    const groups = orders.filter(o => active === 'all' || groupOf(o.state,o.reviewed) === active)
    this.setData({ groups })
  },

  onFilter(e: WechatMiniprogram.BaseEvent) {
    this.setData({ active: String(e.currentTarget.dataset.key) }, () => this.refresh())
  },

  openTrade(e: WechatMiniprogram.BaseEvent) {
    navigateTo('/subpackages/mall_pkg/trade/trade?id=' + e.currentTarget.dataset.id)
  },

  goMall() {
    switchTab('/pages/mall/mall')
  },
})
