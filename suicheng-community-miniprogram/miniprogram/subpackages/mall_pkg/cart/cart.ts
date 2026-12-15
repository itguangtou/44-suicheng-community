import { communityStore, yuan } from '../../../store/communityStore'
import { navigateTo, redirectTo, switchTab } from '../../../utils/router'

interface CartViewItem {
  goodsId: string
  name: string
  icon: string
  cover: string
  price: string
  priceNum: number
  qty: number
  checked: boolean
  spec: string
  amount: string
  merchantId: string
}

Page({
  data: {
    items: [] as CartViewItem[],
    checkedCount: 0,
    goodsAmount: '0.00',
    discount: '0.00',
    deliveryFee: '0.00',
    payAmount: '0.00',
    rawPay: 0,
    showCheckout: false,
    deliveryType: 'delivery' as 'delivery' | 'pickup',
    remark: '',
    address: '',
    userName: '',
    userPhone: '',
    hasDiscount: false,
    paying: false,
  },

  directOpen: false,

  onLoad(query: Record<string, string | undefined>) {
    this.directOpen = query.direct === '1'
  },

  onShow() {
    this.refresh()
    if (this.directOpen && this.data.checkedCount > 0) {
      this.directOpen = false
      this.setData({ showCheckout: true })
    }
  },

  refresh() {
    const s = communityStore.data
    const mainHouse = communityStore.mainHouse()
    const items: CartViewItem[] = communityStore.cartDetailed().map((i) => ({
      goodsId: i.goodsId,
      name: i.name,
      icon: communityStore.goodsById(i.goodsId)?.icon || 'shop',
      cover: i.cover || communityStore.coverOf(i.goodsId),
      price: yuan(i.price),
      priceNum: i.price,
      qty: i.qty,
      checked: i.checked,
      spec: i.spec,
      amount: yuan(i.amount),
      merchantId: i.merchantId,
    }))
    this.setData({
      items,
      address: mainHouse ? mainHouse.name : '荷香东苑',
      userName: s.user.name,
      userPhone: s.user.phone,
    })
    this.calc()
  },

  calc() {
    let amount = 0
    let count = 0
    this.data.items.forEach((i) => {
      if (i.checked) {
        amount += i.priceNum * i.qty
        count += i.qty
      }
    })
    const hasDiscount = amount >= 5000
    const discount = hasDiscount ? 1000 : 0
    const fee = this.data.deliveryType === 'delivery' && amount > 0 ? 200 : 0
    const pay = Math.max(amount + fee - discount, 0)

    this.setData({
      checkedCount: count,
      goodsAmount: yuan(amount),
      discount: yuan(discount),
      deliveryFee: yuan(fee),
      payAmount: yuan(pay),
      rawPay: pay,
      hasDiscount,
    })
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

  goHouses() {
    navigateTo('/subpackages/community_pkg/house/house')
  },

  openCheckout() {
    if (this.data.checkedCount === 0) return
    this.setData({ showCheckout: true })
  },

  closeCheckout() {
    this.setData({ showCheckout: false })
  },

  chooseDelivery(e: WechatMiniprogram.BaseEvent) {
    const type = e.currentTarget.dataset.type as 'delivery' | 'pickup'
    this.setData({ deliveryType: type }, () => this.calc())
  },

  onRemark(e: WechatMiniprogram.Input) {
    this.setData({ remark: e.detail.value })
  },

  pay() {
    if (this.data.paying) return
    const checked = communityStore.cartDetailed().filter((i) => i.checked)
    if (!checked.length) return

    this.setData({ paying: true })
    setTimeout(() => {
      const fee = this.data.deliveryType === 'delivery' ? 200 : 0
      const goodsTotal = checked.reduce((sum, i) => sum + i.price * i.qty, 0)
      const discount = goodsTotal >= 5000 ? 1000 : 0
      const order = communityStore.createOrder({
        type: 'goods',
        merchantId: checked[0].merchantId,
        items: checked.map((i) => ({
          goodsId: i.goodsId,
          name: i.name,
          price: i.price,
          qty: i.qty,
          cat: i.cat,
          cover: i.cover,
        })),
        deliveryFee: fee,
        discount,
        delivery: this.data.deliveryType === 'delivery' ? '物业送货上门' : '到店自提',
        address: this.data.address,
        remark: this.data.remark,
      })

      checked.forEach((i) => communityStore.setCartQty(i.goodsId, 0))
      this.setData({ paying: false, showCheckout: false })
      wx.showToast({ title: '下单成功', icon: 'success' })
      redirectTo(`/subpackages/mall_pkg/order/order?id=${order.id}&paid=1`)
    }, 500)
  },
})
