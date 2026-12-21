import { request } from '../../../api/request'
import { trade } from '../../../api/modules/trade'
import { navigateBack } from '../../../utils/router'
import type { MerchantItem } from '../../../types/entity'

const TAGS = ['味道好', '送得快', '分量足', '价格实惠', '包装完好', '服务专业']
const SCORE_LABELS = ['', '很不满意', '不太满意', '一般', '满意', '非常满意']

Page({
  data: {
    busy:true,
    real: false,
    names: '',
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

  async onLoad(query: Record<string, string | undefined>) {
    this.orderId = query.id || ''
    const rows = await trade.list('mine').catch(()=>[])
    const row=rows.find(r=>r.id===this.orderId && r.state==='completed' && !r.reviewed)
    if (row) this.setData({real:true,merchant:{name:row.shop},names:row.lines.map(l=>l.name).join('、')})
    this.setData({busy:false})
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

  async submit() {
    if (this.data.submitting) return
    if (this.data.real) {
      this.setData({ submitting: true })
      try {
        await request({ url: '/operations/reviews', method: 'POST', data: {
          orderId: this.orderId, stars: this.data.score, tags: this.data.picked.join('、'),
          content: this.data.content, anonymous: this.data.anonymous,
        } })
        navigateBack()
      } catch { this.setData({ submitting: false }) }
      return
    }
  },
})
