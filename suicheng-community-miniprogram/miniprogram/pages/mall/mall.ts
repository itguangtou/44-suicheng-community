import { catalog } from '../../api/modules/catalog'
import { mallApi } from '../../api/modules/mall'
import { cartStore } from '../../store/cartStore'
import { communityStore, yuan } from '../../store/communityStore'
import { navigateTo } from '../../utils/router'

const CATS = ['全部', '熟食热菜', '生鲜蔬果', '时令水果', '粮油调味', '日用百货']

Page({
  data: {
    cats: CATS,
    activeCat: '全部',
    keyword: '',
    list: [] as Array<{ id: string; name: string; desc: string; icon: string; cover: string; cat: string; price: string; sales: number; merchant: string }>,
    cartCount: 0,
    cartTotal: '0.00',
  },

  onShow() {
    const tabBar = typeof this.getTabBar === 'function' ? this.getTabBar() : null
    if (tabBar) {
      tabBar.setData({ selected: 1 })
    }
    catalog.load().catch(() => []).then(() => this.refresh())
  },

  refresh() {
    const raw = mallApi.listGoods(this.data.activeCat, this.data.keyword)
    const list = raw.map((g) => ({
      id: g.id,
      name: g.name,
      desc: g.desc,
      icon: g.icon,
      cover: g.cover || communityStore.coverOf(g.id),
      cat: g.cat,
      price: yuan(g.price),
      sales: g.sales,
      merchant: g.shop,
    }))
    const cart = communityStore.cartDetailed()
    const total = cart.reduce((sum, i) => (i.checked ? sum + i.amount : sum), 0)
    this.setData({
      list,
      cartCount: cartStore.totalCount,
      cartTotal: yuan(total),
    })
  },

  onCat(e: WechatMiniprogram.TouchEvent) {
    this.setData({ activeCat: e.currentTarget.dataset.cat as string }, () => this.refresh())
  },

  onSearch(e: WechatMiniprogram.Input) {
    this.setData({ keyword: e.detail.value }, () => this.refresh())
  },

  clearSearch() {
    this.setData({ keyword: '' }, () => this.refresh())
  },

  onAdd(e: WechatMiniprogram.TouchEvent) {
    const id = e.currentTarget.dataset.id as string
    if (!catalog.rows.some(p => p.id === id && p.stock > 0)) {
      wx.showToast({ title: '已售罄或下架', icon: 'none' })
      return
    }
    communityStore.addCart(id, 1)
    this.refresh()
    wx.showToast({ title: '已加入购物车', icon: 'none', duration: 800 })
  },

  openGoods(e: WechatMiniprogram.TouchEvent) {
    navigateTo(`/subpackages/mall_pkg/goods/goods?id=${e.currentTarget.dataset.id}`)
  },

  goCart() {
    if (this.data.cartCount === 0) {
      wx.showToast({ title: '购物车还是空的', icon: 'none' })
      return
    }
    navigateTo('/subpackages/mall_pkg/cart/cart')
  },
})
