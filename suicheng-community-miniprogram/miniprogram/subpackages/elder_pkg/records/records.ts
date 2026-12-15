import { communityStore, yuanShort } from '../../../store/communityStore'
import type { ElderOrderItem } from '../../../types/entity'

const STAR_LABELS = ['', '不满意', '待改进', '一般', '比较满意', '非常满意']
const REVIEW_TAGS = ['准时上门', '态度亲切', '照护细致', '留痕规范', '老人满意']
const COMPLAIN_OPTS = ['服务未达到约定标准', '服务人员迟到', '态度有待改进', '费用或补贴扣款有疑问', '其他问题']

interface RecordView extends ElderOrderItem {
  subsidyText: string
  payText: string
  canReview: boolean
}

Page({
  data: {
    elder: communityStore.data.elderProfile.elder,
    actAs: 'family' as 'self' | 'family',
    tab: 'all' as 'all' | 'serving' | 'delivered' | 'completed',
    tabs: [] as Array<{ key: string; name: string; num: number }>,
    counts: { all: 0, delivered: 0, completed: 0 },
    list: [] as RecordView[],

    showConfirm: false,
    cur: {} as Partial<RecordView>,

    showReview: false,
    starIndexes: [1, 2, 3, 4, 5],
    reviewStars: 5,
    starText: '非常满意',
    reviewTags: REVIEW_TAGS.map((n) => ({ name: n, on: false })),
    reviewText: '',

    showTrace: false,
    trace: {} as Partial<RecordView>,

    showComplain: false,
    complainOpts: COMPLAIN_OPTS,
    complainIndex: 0,
  },

  pendingConfirmId: '',

  onLoad(query: Record<string, string | undefined>) {
    if (query.tab === 'all' || query.tab === 'serving' || query.tab === 'delivered' || query.tab === 'completed') {
      this.setData({ tab: query.tab })
    }
    if (query.confirm) {
      this.pendingConfirmId = query.confirm
    }
  },

  onShow() {
    this.refresh()
    if (this.pendingConfirmId) {
      const id = this.pendingConfirmId
      this.pendingConfirmId = ''
      const hit = this.data.list.find((x) => x.id === id)
      if (hit && hit.status === 'delivered') {
        this.setData({ showConfirm: true, cur: hit })
      }
    }
  },

  refresh() {
    const all: RecordView[] = communityStore.data.elderOrders.map((o) => ({
      ...o,
      subsidyText: yuanShort(o.subsidy),
      payText: yuanShort(o.pay),
      canReview: o.status === 'completed' && !o.reviewStars,
    }))
    const counts = {
      all: all.length,
      serving: all.filter((x) => x.status === 'pending' || x.status === 'accepted' || x.status === 'serving').length,
      delivered: all.filter((x) => x.status === 'delivered').length,
      completed: all.filter((x) => x.status === 'completed').length,
    }
    const tab = this.data.tab
    const list = all.filter((x) => {
      if (tab === 'all') return true
      if (tab === 'serving') return x.status === 'pending' || x.status === 'accepted' || x.status === 'serving'
      return x.status === tab
    })
    this.setData({
      elder: communityStore.data.elderProfile.elder,
      actAs: communityStore.elderActAs || 'family',
      counts: { all: counts.all, delivered: counts.delivered, completed: counts.completed },
      tabs: [
        { key: 'all', name: '全部', num: 0 },
        { key: 'serving', name: '进行中', num: counts.serving },
        { key: 'delivered', name: '待确认', num: counts.delivered },
        { key: 'completed', name: '已完成', num: 0 },
      ],
      list,
    })
  },

  switchTab(e: WechatMiniprogram.BaseEvent) {
    const tab = e.currentTarget.dataset.key as 'all' | 'serving' | 'delivered' | 'completed'
    this.setData({ tab }, () => this.refresh())
  },

  findItem(id: string): RecordView | undefined {
    return this.data.list.find((x) => x.id === id)
  },

  openConfirm(e: WechatMiniprogram.BaseEvent) {
    const cur = this.findItem(String(e.currentTarget.dataset.id))
    if (cur) this.setData({ showConfirm: true, cur })
  },

  closeConfirm() {
    this.setData({ showConfirm: false })
  },

  confirmAs(e: WechatMiniprogram.BaseEvent) {
    if (!this.data.cur.id) return
    const role = (e.currentTarget.dataset.role as 'self' | 'family') || 'family'
    const res = communityStore.elderConfirm(this.data.cur.id, role)
    wx.showToast({ title: res.msg, icon: res.done ? 'success' : 'none' })
    this.refresh()
    if (res.done) {
      this.setData({ showConfirm: false })
    } else {
      const updated = this.data.list.find((x) => x.id === this.data.cur.id)
      if (updated) this.setData({ cur: updated })
    }
  },

  openReview(e: WechatMiniprogram.BaseEvent) {
    const cur = this.findItem(String(e.currentTarget.dataset.id))
    if (!cur) return
    const stars = cur.reviewStars || 5
    this.setData({
      showReview: true,
      cur,
      reviewStars: stars,
      starText: STAR_LABELS[stars] || '',
      reviewTags: REVIEW_TAGS.map((n) => ({ name: n, on: false })),
      reviewText: '',
    })
  },

  closeReview() {
    this.setData({ showReview: false })
  },

  chooseStar(e: WechatMiniprogram.BaseEvent) {
    if (this.data.cur.reviewStars && this.data.cur.reviewStars > 0) return
    const stars = Number(e.currentTarget.dataset.star)
    this.setData({ reviewStars: stars, starText: STAR_LABELS[stars] || '' })
  },

  toggleTag(e: WechatMiniprogram.BaseEvent) {
    const idx = Number(e.currentTarget.dataset.index)
    const tags = this.data.reviewTags.map((t, i) => (i === idx ? { ...t, on: !t.on } : t))
    this.setData({ reviewTags: tags })
  },

  onReviewText(e: WechatMiniprogram.Input) {
    this.setData({ reviewText: e.detail.value })
  },

  submitReview() {
    if (!this.data.cur.id) return
    const picked = this.data.reviewTags.filter((t) => t.on).map((t) => t.name)
    const res = communityStore.elderReview(this.data.cur.id, this.data.reviewStars, picked, this.data.reviewText.trim())
    if (!res.ok) {
      wx.showToast({ title: res.msg || '提交失败', icon: 'none' })
      return
    }
    this.setData({ showReview: false })
    this.refresh()
    wx.showToast({ title: '已提交评价', icon: 'success' })
  },

  openTrace(e: WechatMiniprogram.BaseEvent) {
    const trace = this.findItem(String(e.currentTarget.dataset.id))
    if (trace) this.setData({ showTrace: true, trace })
  },

  closeTrace() {
    this.setData({ showTrace: false })
  },

  openComplain(e: WechatMiniprogram.BaseEvent) {
    const cur = this.findItem(String(e.currentTarget.dataset.id))
    if (cur) this.setData({ showComplain: true, cur, complainIndex: 0 })
  },

  closeComplain() {
    this.setData({ showComplain: false })
  },

  chooseComplain(e: WechatMiniprogram.BaseEvent) {
    this.setData({ complainIndex: Number(e.currentTarget.dataset.index) })
  },

  submitComplain() {
    this.setData({ showComplain: false })
    wx.showModal({
      title: '反馈已受理',
      content: `您反映的「${COMPLAIN_OPTS[this.data.complainIndex]}」已记录，物业客服将在 2 小时内联系您核实处理。`,
      showCancel: false,
      confirmText: '知道了',
    })
  },
})
