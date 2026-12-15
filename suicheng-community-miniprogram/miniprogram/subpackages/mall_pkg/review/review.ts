import { communityStore } from '../../../store/communityStore'
import { navigateBack } from '../../../utils/router'
import type { MerchantItem, OrderItem } from '../../../types/entity'

const TAGS = ['味道好', '送得快', '分量足', '价格实惠', '包装完好', '服务专业']
const SCORE_LABELS = ['', '很不满意', '不太满意', '一般', '满意', '非常满意']

Page({
  data: {
    order: null as OrderItem | null,
    merchant: {} as Partial<MerchantItem>,
    score: 5,
    scoreText: '非常满意',
    tags: TAGS.map((t) => ({ name: t, on: false })),
    picked: [] as string[],
    content: '',
    anonymous: false,
    submitting: false,
  },

  orderId: '',

  onLoad(query: Record<string, string | undefined>) {
    this.orderId = query.id || ''
    const o = communityStore.orderById(this.orderId)
    if (!o) return
    const existing = o.reviewId ? communityStore.data.reviews.find((r) => r.id === o.reviewId) : undefined
    const picked = existing ? existing.tags.slice() : []
    const score = existing ? existing.score : 5
    this.setData({
      order: o,
      merchant: communityStore.merchantById(o.merchantId) || {},
      score,
      scoreText: SCORE_LABELS[score] || '',
      picked,
      tags: TAGS.map((t) => ({ name: t, on: picked.indexOf(t) > -1 })),
      content: existing ? existing.content : '',
      anonymous: existing ? existing.anonymous : false,
    })
  },

  onStar(e: WechatMiniprogram.BaseEvent) {
    const n = Number(e.currentTarget.dataset.n)
    this.setData({ score: n, scoreText: SCORE_LABELS[n] || '' })
  },

  onTag(e: WechatMiniprogram.BaseEvent) {
    const t = String(e.currentTarget.dataset.tag)
    const picked = this.data.picked.slice()
    const idx = picked.indexOf(t)
    if (idx > -1) {
      picked.splice(idx, 1)
    } else {
      picked.push(t)
    }
    this.setData({
      picked,
      tags: TAGS.map((name) => ({ name, on: picked.indexOf(name) > -1 })),
    })
  },

  onContent(e: WechatMiniprogram.Input) {
    this.setData({ content: e.detail.value })
  },

  toggleAnon(e: WechatMiniprogram.SwitchChange) {
    this.setData({ anonymous: e.detail.value })
  },

  submit() {
    if (this.data.submitting || !this.data.order) return
    if (this.data.score === 0) {
      wx.showToast({ title: '请选择评分', icon: 'none' })
      return
    }
    this.setData({ submitting: true })
    const o = this.data.order
    communityStore.addReview({
      orderId: o.id,
      merchantId: o.merchantId,
      score: this.data.score,
      tags: this.data.picked,
      content: this.data.content,
      anonymous: this.data.anonymous,
    })
    wx.showToast({ title: '评价已提交', icon: 'success' })
    setTimeout(() => {
      navigateBack(1)
    }, 700)
  },
})
