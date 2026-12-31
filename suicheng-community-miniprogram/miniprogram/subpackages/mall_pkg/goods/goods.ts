import { resolveMediaUrl } from '../../../utils/media'
import { operations, type StoreReview } from '../../../api/modules/operations'
import { catalog } from '../../../api/modules/catalog'
import { cartStore } from '../../../store/cartStore'
import { communityStore, yuan } from '../../../store/communityStore'
import { navigateTo } from '../../../utils/router'
import type { GoodsItem, MerchantItem } from '../../../types/entity'

Page({
  data: {
    defaultCover: resolveMediaUrl('/api/uploads/banners/banner_market.jpg'),
    pictures: [] as string[],
    pictureIndex: 0,
    goods: null as GoodsItem | null,
    merchant: {} as Partial<MerchantItem>,
    score: '—',
    reviewTotal: 0,
    goodRate: '—',
    reviews: [] as StoreReview[],
    cartCount: 0,
    priceText: '0.00',
    sold: 0,
  },

  goodsId: '',

  onLoad(query: Record<string, string | undefined>) {
    this.goodsId = query.id || ''
  },

  onShow() {
    catalog.load().catch(() => []).then(() => this.refresh())
  },

  async refresh() {
    const g = catalog.rows.find((row) => row.id === this.goodsId)
    if (!g) {
      this.setData({ goods: null, reviews: [], reviewTotal: 0, goodRate: '—', score: '—' })
      wx.showToast({ title: '商品不存在或已下架', icon: 'none' })
      return
    }
    const m = { id: g.merchantId, name: g.shop }
    const res = await operations
      .storefront(g.merchantId, { productId: g.id, page: 1, size: 2 })
      .catch(() => null)
    const summary = res?.summary
    const reviews = res?.rows || []
    const pictures = g.images?.length ? g.images : [g.cover || this.data.defaultCover]
    const previous = this.data.pictures[this.data.pictureIndex]
    this.setData({
      pictures,
      pictureIndex: Math.max(0, pictures.indexOf(previous)),
      goods: { ...g, status: 'on' },
      merchant: m,
      score: summary?.shopScore || '—',
      reviewTotal: summary?.total || 0,
      goodRate: summary?.goodRate || '—',
      reviews,
      cartCount: cartStore.totalCount,
      priceText: yuan(g.price),
      sold: g.sales,
    })
  },

  onPictureChange(e: WechatMiniprogram.SwiperChange) {
    this.setData({ pictureIndex: e.detail.current })
  },

  previewPicture(e: WechatMiniprogram.TouchEvent) {
    wx.previewImage({ urls: this.data.pictures, current: e.currentTarget.dataset.src })
  },

  addCart() {
    if (!this.data.goods?.stock) return
    communityStore.addCart(this.goodsId, 1)
    this.setData({ cartCount: cartStore.totalCount })
    wx.showToast({ title: '已加入购物车', icon: 'none', duration: 900 })
  },

  buyNow() {
    if (!this.data.goods?.stock) return
    navigateTo('/subpackages/mall_pkg/checkout/checkout?goodsId=' + encodeURIComponent(this.goodsId))
  },

  goCart() {
    navigateTo('/subpackages/mall_pkg/cart/cart')
  },

  seeStoreReviews() {
    if (!this.data.goods) return
    navigateTo(`/subpackages/merchant_pkg/reviews/reviews?id=${this.data.goods.merchantId}&view=1`)
  },

  seeAllReview() {
    if (!this.data.goods) return
    navigateTo(
      `/subpackages/merchant_pkg/reviews/reviews?id=${this.data.goods.merchantId}&view=1&productId=${encodeURIComponent(this.goodsId)}`,
    )
  },

  onShareAppMessage() {
    return {
      title: this.data.goods ? this.data.goods.name : '绥城智慧社区',
      path: `/subpackages/mall_pkg/goods/goods?id=${this.goodsId}`,
    }
  },
})
