import { authApi } from '../../../api/modules/auth'
import { communityStore, yuan } from '../../../store/communityStore'
import { userStore } from '../../../store/userStore'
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
    roleBadgeText: '未登录',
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
    const realUser = userStore.isLoggedIn && userStore.userInfo ? userStore.userInfo : null
    const roleBadgeText = realUser
      ? (realUser.roleLabel || (realUser.verified ? '已认证业主' : '未认证用户'))
      : '未登录'
    this.setData({
      items,
      address: realUser?.address || (mainHouse ? mainHouse.name : userStore.communityName || '荷香东苑'),
      userName: realUser ? realUser.name : '请先微信登录',
      userPhone: realUser ? realUser.phone : '',
      roleBadgeText,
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

  onAddress(e: WechatMiniprogram.Input) {
    this.setData({ address: e.detail.value })
  },

  onPhone(e: WechatMiniprogram.Input) {
    this.setData({ userPhone: e.detail.value })
  },

  async onGetPhone(e: WechatMiniprogram.ButtonGetPhoneNumber) {
    if (!e.detail.code) return
    try {
      const user = await authApi.bindWxPhone(e.detail.code)
      this.setData({ userPhone: user.phone || '' })
      wx.showToast({ title: '手机号已授权', icon: 'success' })
    } catch {
      // request 层已提示
    }
  },

  async pay() {
    if (this.data.paying) return
    const checked = communityStore.cartDetailed().filter((i) => i.checked)
    if (!checked.length) return
    const addr = this.data.address.trim()
    const phone = this.data.userPhone.trim()
    if (this.data.deliveryType === 'delivery' && !addr) {
      wx.showToast({ title: '请填写收货地址', icon: 'none' })
      return
    }
    if (!/^1[3-9]\d{9}$/.test(phone)) {
      wx.showToast({ title: '请授权或填写11位联系电话', icon: 'none' })
      return
    }
    if (userStore.isLoggedIn && (phone !== (userStore.userInfo?.phone || '') || addr !== (userStore.userInfo?.address || ''))) {
      try {
        await authApi.updateProfile({ phone, address: addr || undefined })
      } catch {
        return
      }
    }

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
