import { currentShopName } from '../../../api/modules/branch'
import {
  operations,
  settlement,
  type Review,
  type ReviewFilter,
  type ReviewSummary,
  type StoreReview,
} from '../../../api/modules/operations'

type Row = Review | StoreReview

const PAGE_SIZE = 5

const FILTER_DEFS: Array<{ key: ReviewFilter; title: string; match: (r: Row) => boolean }> = [
  { key: 'all', title: '全部', match: () => true },
  { key: 'image', title: '有图', match: (r: Row) => !!r.images?.length },
  { key: 'good', title: '好评', match: (r: Row) => r.stars >= 4 },
  { key: 'mid', title: '中评', match: (r: Row) => r.stars === 3 },
  { key: 'bad', title: '差评', match: (r: Row) => r.stars <= 2 },
]

function buildFilters(summary: ReviewSummary) {
  return [
    { title: '全部', count: summary.total },
    { title: '有图', count: summary.withImages },
    { title: '好评', count: summary.goodCount },
    { title: '中评', count: summary.midCount },
    { title: '差评', count: summary.badCount },
  ]
}

Page({
  all: [] as Row[],
  shop: '',
  productId: '',
  page: 1,
  requestSeq: 0,

  data: {
    shopName: '',
    bars: [] as { stars: number; count: number; width: number }[],
    good: '—',
    rate: '—',
    viewMode: false,
    productMode: false,
    rows: [] as Row[],
    active: 0,
    filters: [] as { title: string; count: number }[],
    rounded: 0,
    busy: true,
    loadingMore: false,
    hasMore: false,
    failed: false,
    score: '—',
  },

  onLoad(query: Record<string, string | undefined>) {
    this.shop = query.id || ''
    this.productId = query.productId || ''
    this.setData({
      viewMode: query.view === '1',
      productMode: Boolean(query.productId),
    })
  },

  onShow() {
    if (this.data.viewMode) {
      void this.loadPublic(this.data.active, true)
    } else {
      void this.loadMerchant()
    }
  },

  onReachBottom() {
    if (!this.data.viewMode || !this.data.hasMore || this.data.loadingMore || this.data.busy) return
    void this.loadPublic(this.data.active, false)
  },

  select(e: WechatMiniprogram.TouchEvent) {
    const active = Number(e.currentTarget.dataset.index)
    if (this.data.viewMode) {
      if (active === this.data.active && !this.data.failed) return
      void this.loadPublic(active, true)
      return
    }
    this.setData({ active, rows: this.all.filter(FILTER_DEFS[active].match) })
  },

  retry() {
    if (this.data.viewMode) {
      void this.loadPublic(this.data.active, true)
    } else {
      void this.loadMerchant()
    }
  },

  async loadPublic(activeIndex: number, reset: boolean) {
    const seq = ++this.requestSeq
    const nextPage = reset ? 1 : this.page + 1
    const filter = FILTER_DEFS[activeIndex]?.key || 'all'
    if (reset) {
      this.setData({ active: activeIndex, busy: true, loadingMore: false, failed: false, rows: [], hasMore: false })
    } else {
      this.setData({ loadingMore: true })
    }
    try {
      const res = await operations.storefront(this.shop, {
        productId: this.productId || undefined,
        filter,
        page: nextPage,
        size: PAGE_SIZE,
      })
      if (seq !== this.requestSeq) return
      this.page = nextPage
      const summary = res.summary
      const rows = reset ? res.rows : this.data.rows.concat(res.rows)
      const numScore = Number(summary.score)
      this.setData({
        shopName: summary.shop || this.data.shopName,
        score: summary.score || '—',
        good: summary.goodRate || '—',
        rounded: Number.isFinite(numScore) ? Math.round(numScore) : 0,
        filters: buildFilters(summary),
        rows,
        hasMore: res.hasMore,
        failed: false,
      })
    } catch {
      if (seq !== this.requestSeq) return
      if (reset) this.setData({ failed: true })
      else wx.showToast({ title: '加载失败，请稍后重试', icon: 'none' })
    } finally {
      if (seq === this.requestSeq) {
        this.setData({ busy: false, loadingMore: false })
      }
    }
  },

  async loadMerchant() {
    this.setData({
      shopName: currentShopName(),
      bars: [],
      good: '—',
      rate: '—',
      rows: [],
      busy: true,
      failed: false,
      score: '—',
    })
    try {
      const reviews = await operations.reviews()
      this.all = reviews
      const rows = this.all
      const bars = [5, 4, 3, 2, 1].map((stars) => {
        const count = rows.filter((r) => r.stars === stars).length
        return { stars, count, width: (100 * count) / (rows.length || 1) }
      })
      const good = rows.length ? Math.round((1000 * (bars[0].count + bars[1].count)) / rows.length) / 10 + '%' : '—'
      const score = rows.length ? (rows.reduce((s, r) => s + r.stars, 0) / rows.length).toFixed(1) : '—'
      this.setData({
        rows,
        bars,
        good,
        score,
        rounded: Math.round(Number(score)) || 0,
        active: 0,
        shopName: currentShopName(),
        filters: FILTER_DEFS.map((f) => ({ title: f.title, count: rows.filter(f.match).length })),
      })
      const center = await settlement.center().catch(() => null)
      const rate = center?.stores[0]?.rateBps
      this.setData({ rate: rate == null ? '未配置' : rate / 100 + '%' })
    } catch {
      this.setData({ failed: true })
    } finally {
      this.setData({ busy: false })
    }
  },

  async reply(e: WechatMiniprogram.TouchEvent) {
    const res = await wx.showModal({ title: '商家回复', editable: true, placeholderText: '填写回复内容' })
    if (!res.confirm || !res.content?.trim()) return
    const status = await operations.reply(e.currentTarget.dataset.id, res.content.trim())
    wx.showToast({ title: status === 'approved' ? '回复已发布' : '回复已提交，等待审核', icon: 'none' })
    await this.loadMerchant()
  },
})
