import { communityStore, yuan } from '../../../store/communityStore'
import { navigateTo, redirectTo } from '../../../utils/router'

interface MerchantGoodsView {
  id: string
  name: string
  icon: string
  cover: string
  stock: number
  unit: string
  sales: number
  price: string
  status: 'on' | 'off'
  statusText: string
}

Page({
  data: {
    list: [] as MerchantGoodsView[],
    onCount: 0,
    offCount: 0,
  },

  onShow() {
    if (!communityStore.isMerchantLogged()) {
      redirectTo('/subpackages/merchant_pkg/login/login')
      return
    }
    this.refresh()
  },

  refresh() {
    const mid = communityStore.data.currentMerchantId
    const raw = communityStore.data.goods.filter((g) => g.merchantId === mid)
    const list: MerchantGoodsView[] = raw.map((g) => ({
      id: g.id,
      name: g.name,
      icon: g.icon,
      cover: g.cover || communityStore.coverOf(g.id),
      stock: g.stock,
      unit: g.unit,
      sales: g.sales,
      price: yuan(g.price),
      status: g.status,
      statusText: g.status === 'on' ? '上架中' : '已下架',
    }))
    this.setData({
      list,
      onCount: list.filter((x) => x.status === 'on').length,
      offCount: list.filter((x) => x.status === 'off').length,
    })
  },

  add() {
    navigateTo('/subpackages/merchant_pkg/goodsEdit/goodsEdit')
  },

  edit(e: WechatMiniprogram.BaseEvent) {
    navigateTo(`/subpackages/merchant_pkg/goodsEdit/goodsEdit?id=${e.currentTarget.dataset.id}`)
  },

  toggle(e: WechatMiniprogram.BaseEvent) {
    communityStore.toggleGoods(String(e.currentTarget.dataset.id))
    this.refresh()
    wx.showToast({ title: '已更新上下架状态', icon: 'none' })
  },
})
