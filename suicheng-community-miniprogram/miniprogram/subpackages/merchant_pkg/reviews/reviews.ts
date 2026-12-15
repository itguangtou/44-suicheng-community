import { communityStore } from '../../../store/communityStore'
import { redirectTo } from '../../../utils/router'
import type { MerchantItem } from '../../../types/entity'

interface ReviewView {
  id: string
  user: string
  anonymous: boolean
  score: number
  time: string
  content: string
  tags: string[]
  reply?: string
}

Page({
  data: {
    viewMode: false,
    merchant: {} as Partial<MerchantItem>,
    score: '5.0',
    totalCount: 0,
    goodRate: '100%',
    rateText: '',
    dist: [] as Array<{ star: number; num: number; pct: number }>,
    list: [] as ReviewView[],
  },

  merchantId: '',

  onLoad(query: Record<string, string | undefined>) {
    this.setData({ viewMode: query.view === '1' })
    this.merchantId = query.id || ''
  },

  onShow() {
    if (!this.data.viewMode && !communityStore.isMerchantLogged()) {
      redirectTo('/subpackages/merchant_pkg/login/login')
      return
    }
    this.refresh()
  },

  refresh() {
    const mid = this.merchantId || communityStore.data.currentMerchantId
    const merchant = communityStore.merchantById(mid)
    const sc = communityStore.merchantScore(mid)
    const sum = communityStore.settlementSummary(mid)
    const raw = communityStore.data.reviews.filter((r) => r.merchantId === mid)
    const total = raw.length || 1
    const goodCount = raw.filter((r) => r.score >= 4).length
    const dist = [5, 4, 3, 2, 1].map((star) => {
      const num = raw.filter((r) => r.score === star).length
      return { star, num, pct: Math.round((num / total) * 100) }
    })

    const list: ReviewView[] = raw.map((r) => ({
      id: r.id,
      user: r.anonymous ? '匿名业主' : r.user,
      anonymous: r.anonymous,
      score: r.score,
      time: r.time,
      content: r.content,
      tags: r.tags,
      reply: r.reply,
    }))

    this.setData({
      merchant,
      score: sc.score.toFixed(1),
      totalCount: raw.length + (merchant.scoreCount || 0),
      goodRate: raw.length ? `${Math.round((goodCount / raw.length) * 100)}%` : '100%',
      rateText: sum.rateText,
      dist,
      list,
    })
  },

  reply(e: WechatMiniprogram.BaseEvent) {
    const id = String(e.currentTarget.dataset.id)
    wx.showModal({
      title: '回复业主评价',
      editable: true,
      placeholderText: '感谢支持，我们会持续提升服务质量…',
      success: (res) => {
        if (!res.confirm) return
        const text = (res.content || '').trim() || '感谢您的反馈，欢迎再次光临！'
        communityStore.replyReview(id, text)
        this.refresh()
        wx.showToast({ title: '已回复', icon: 'success' })
      },
    })
  },
})
