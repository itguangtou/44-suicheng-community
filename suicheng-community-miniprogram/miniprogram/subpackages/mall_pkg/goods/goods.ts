import { resolveMediaUrl } from '../../../utils/media'
import { operations } from '../../../api/modules/operations'
import { catalog } from '../../../api/modules/catalog'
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
    defaultCover: resolveMediaUrl('/api/uploads/banners/banner_market.jpg'),
    goods: null as GoodsItem | null,
    merchant: {} as Partial<MerchantItem>,
    score: '—',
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
    catalog.load().catch(() => []).then(() => this.refresh())
  },

  async refresh() {
    const g = catalog.rows.find(row => row.id === this.goodsId)
    if (!g) {
      this.setData({goods:null,reviews:[]})
      wx.showToast({ title: '商品不存在或已下架', icon: 'none' })
      return
    }
    const m = { id: g.merchantId, name: g.shop }
    const rows=await operations.storefront(g.merchantId).catch(()=>[])
    const reviews:ReviewView[]=rows.slice(0,2).map((r,i)=>({
      id:String(i),score:r.stars,content:r.content,user:'已购业主',time:r.time.slice(0,10),tags:r.tags.split(/[,，、]/).filter(Boolean),
    }))
    this.setData({
      goods: { ...g, status: 'on' },
      merchant: m,
      score: rows.length ? (rows.reduce((s,r)=>s+r.stars,0)/rows.length).toFixed(1) : '—',
      reviews,
      cartCount: cartStore.totalCount,
      priceText: yuan(g.price),
      sold: g.sales,
    })
  },

  addCart() {
    if (!this.data.goods?.stock) return
    communityStore.addCart(this.goodsId, 1)
    this.setData({cartCount:cartStore.totalCount})
    wx.showToast({ title: '已加入购物车', icon: 'none', duration: 900 })
  },

  buyNow() {
    if (!this.data.goods?.stock) return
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
