import { cartStore } from '../../../store/cartStore'
import { communityStore, yuan } from '../../../store/communityStore'
import { navigateTo } from '../../../utils/router'
import type { GoodsItem, MerchantItem } from '../../../types/entity'

interface ReviewView {
  id: string
  score: number
  content: string
  user: string
  time: string
  tags: string[]
}

Page({
  data: {
    goods: null as GoodsItem | null,
    merchant: {} as Partial<MerchantItem>,
    score: '5.0',
    reviews: [] as ReviewView[],
    cartCount: 0,
    priceText: '0.00',
    sold: 0,
  },

  goodsId: '',

  onLoad(query: Record<string, string | undefined>) {
    this.goodsId = query.id || ''
  },

  onShow() {
    this.refresh()
  },

  refresh() {
    const g = communityStore.goodsById(this.goodsId)
    if (!g) {
      wx.showToast({ title: '商品不存在或已下架', icon: 'none' })
      return
    }
    const m = communityStore.merchantById(g.merchantId) || {}
    const sc = communityStore.merchantScore(g.merchantId)
    const reviews: ReviewView[] = communityStore.data.reviews
      .filter((r) => r.merchantId === g.merchantId)
      .slice(0, 2)
      .map((r) => ({
        id: r.id,
        score: r.score,
        content: r.content,
        user: r.anonymous ? '匿名业主' : r.user,
        time: r.time.slice(0, 10),
        tags: r.tags,
      }))

    this.setData({
      goods: g,
      merchant: m,
      score: sc.score.toFixed(1),
      reviews,
      cartCount: cartStore.totalCount,
      priceText: yuan(g.price),
      sold: g.sales,
    })
  },

  addCart() {
    if (!this.goodsId) return
    communityStore.addCart(this.goodsId, 1)
    this.refresh()
    wx.showToast({ title: '已加入购物车', icon: 'none', duration: 900 })
  },

  buyNow() {
    if (!this.goodsId) return
    communityStore.addCart(this.goodsId, 1)
    navigateTo('/subpackages/mall_pkg/cart/cart?direct=1')
  },

  goCart() {
    navigateTo('/subpackages/mall_pkg/cart/cart')
  },

  seeAllReview() {
    if (!this.data.goods) return
    navigateTo(`/subpackages/merchant_pkg/reviews/reviews?id=${this.data.goods.merchantId}&view=1`)
  },

  onShareAppMessage() {
    return {
      title: this.data.goods ? this.data.goods.name : '绥城智慧社区',
      path: `/subpackages/mall_pkg/goods/goods?id=${this.goodsId}`,
    }
  },
})
