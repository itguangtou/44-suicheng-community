import { care } from '../../../api/modules/care'
import { trade } from '../../../api/modules/trade'
import { userStore } from '../../../store/userStore'
import { navigateTo, redirectTo } from '../../../utils/router'

const titles = { health: '养老档案', records: '养老记录', reviews: '我的评价' }
type Kind = keyof typeof titles
interface Row {
  id: string
  title: string
  detail: string
  label: string
  date?: string
  cover?: string
  url: string
}

async function loadRows(kind: Kind): Promise<Row[]> {
  if (kind === 'reviews') {
    const orders = await trade.list('mine')
    return orders.filter(order => order.reviewed).map(order => ({
      id: order.id,
      title: order.shop,
      detail: order.lines.map(line => line.name).join('、'),
      label: '已评价',
      date: order.created.slice(0, 10),
      cover: order.lines[0]?.cover,
      url: '/subpackages/mall_pkg/trade/trade?id=' + encodeURIComponent(order.tradeId),
    }))
  }
  const profiles = await care.profiles()
  const path = kind === 'health' ? 'health/health?id=' : 'records/records?profile='
  return profiles.map(profile => ({
    id: profile.id,
    title: profile.name,
    detail: [profile.room, profile.ability].filter(Boolean).join(' · '),
    label: profile.userId ? '本人' : '家属授权',
    url: '/subpackages/elder_pkg/' + path + encodeURIComponent(profile.id),
  }))
}

Page({
  data: {
    kind: 'health' as Kind,
    title: titles.health,
    loading: true,
    failed: false,
    rows: [] as Row[],
  },
  version: 0,

  onLoad(query) {
    const kind = query.kind === 'reviews' || query.kind === 'records' ? query.kind : 'health'
    this.setData({ kind, title: titles[kind] })
  },

  onShow() { this.load() },
  onHide() { this.version++ },
  onUnload() { this.version++ },

  async load() {
    const version = ++this.version
    const token = userStore.token
    const kind = this.data.kind
    this.setData({ loading: true, failed: false, rows: [] })
    try {
      const rows = await loadRows(kind)
      if (version !== this.version) return
      if (token !== userStore.token) {
        this.setData({ loading: false, failed: true })
        return
      }
      this.setData({ rows, loading: false })
      if (kind !== 'reviews' && rows.length === 1) redirectTo(rows[0].url)
    } catch {
      if (version === this.version) this.setData({ failed: true, loading: false })
    }
  },

  openRow(e: WechatMiniprogram.BaseEvent) {
    const row = this.data.rows[Number(e.currentTarget.dataset.index)]
    if (row) navigateTo(row.url)
  },
})
