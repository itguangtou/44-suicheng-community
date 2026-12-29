import { catalog } from '../../../api/modules/catalog'
import { communityStore, yuan } from '../../../store/communityStore'
import { navigateTo, switchTab } from '../../../utils/router'

Page({
  data: {
    items: [] as Array<ReturnType<typeof communityStore.cartDetailed>[number] & { priceText: string }>,
    checkedCount: 0,
    goodsAmount: '0.00',
    loading: true,
  },
  async onShow() {
    this.setData({ loading: true })
    await catalog.load().catch(() => [])
    this.refresh()
  },
  refresh() {
    const items = communityStore.cartDetailed().map(i => ({ ...i, priceText: yuan(i.price) }))
    const checked = items.filter(i => i.checked)
    this.setData({
      items, loading: false,
      checkedCount: checked.reduce((n,i) => n + i.qty, 0),
      goodsAmount: yuan(checked.reduce((n,i) => n + i.amount, 0)),
    })
  },
  openCheckout() {
    if (!this.data.loading && this.data.checkedCount) navigateTo('/subpackages/mall_pkg/checkout/checkout')
  },
  toggle(e: WechatMiniprogram.BaseEvent) {
    communityStore.toggleCartItem(String(e.currentTarget.dataset.id))
    this.refresh()
  },

  plus(e: WechatMiniprogram.BaseEvent) {
    const id = String(e.currentTarget.dataset.id)
    const item = this.data.items.find((i) => i.goodsId === id)
    if (!item) return
    communityStore.setCartQty(id, item.qty + 1)
    this.refresh()
  },

  minus(e: WechatMiniprogram.BaseEvent) {
    const id = String(e.currentTarget.dataset.id)
    const item = this.data.items.find((i) => i.goodsId === id)
    if (!item) return
    if (item.qty <= 1) {
      wx.showModal({
        title: '移出购物车',
        content: '确定移出这件商品吗？',
        success: (res) => {
          if (res.confirm) {
            communityStore.setCartQty(id, 0)
            this.refresh()
          }
        },
      })
      return
    }
    communityStore.setCartQty(id, item.qty - 1)
    this.refresh()
  },

  goMall() {
    switchTab('/pages/mall/mall')
  },

})
