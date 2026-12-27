import { marketing } from '../../../api/modules/marketing'
import type { MyCouponItem } from '../../../types/entity'
import { trade } from '../../../api/modules/trade'
import { catalog } from '../../../api/modules/catalog'
import { personalApi, type Address } from '../../../api/modules/personal'
import { myResidence } from '../../../utils/residence'
import { authApi } from '../../../api/modules/auth'
import { communityStore, yuan } from '../../../store/communityStore'
import { userStore } from '../../../store/userStore'
import { redirectTo, switchTab } from '../../../utils/router'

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
  closeLogin() { this.setData({ showAuthModal: false }) },
  afterLogin() {
    this.closeLogin()
    this.directOpen = true
    void this.onShow()
  },
  data: {
    isDemo:false,
    showAuthModal: false, loginCommunity: userStore.communityName,
    items: [] as CartViewItem[],
    checkedCount: 0,
    goodsAmount: '0.00',
    discount: '0.00',
    promoIndex:0, promoNames:['不参加活动'],
    voucherId: '',
    voucherNames: ['不使用优惠券'],
    voucherIndex: 0,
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
    deliveryAvailable: false,
    shippingPrice: '',
    shopTotals: [] as Array<{ name: string; amount: string }>,
    paying: false,
  },

  quoteVersion:0,
  offers: [] as Awaited<ReturnType<typeof trade.offers>>,
  wallet: [] as MyCouponItem[],
  eligible: [] as MyCouponItem[],
  directOpen: false,
  rule: null as { shopId: string; fee: number } | null,
  submission: { fingerprint: '', key: '' },
  account: '',
  edited: false,

  useAddress(row: Address) {
    this.edited = true
    this.setData({ address: row.detail, userName: row.recipient, userPhone: row.phone })
  },

  async loadAddress() {
    const token = userStore.token
    if (this.account !== token) {
      this.account = token
      this.edited = false
      this.setData({ address: '', userName: '', userPhone: '' })
    }
    if (!token || this.edited) return
    const profile = userStore.userInfo
    this.setData({ userName: profile?.name || '', userPhone: profile?.phone || '', address: profile?.address || '' })
    try {
      const rows = await personalApi.addresses()
      if (token !== userStore.token || this.edited) return
      const preferred = rows.find(r => r.primary)
      if (preferred) this.useAddress(preferred)
      else if (!profile?.address) {
        const home = await myResidence()
        if (home?.main && !this.edited) this.setData({ address: home.main.fullRoom })
      }
    } catch { /* 可以手动填写 */ }
  },

  onLoad(query: Record<string, string | undefined>) {
    this.directOpen = query.direct === '1'
  },

  async onShow() {
    this.setData({isDemo:!!userStore.demo})
    this.loadAddress()
    await catalog.load().catch(() => [])
    this.wallet = userStore.token ? await marketing.wallet().catch(() => []) : []
    this.rule = userStore.token ? await trade.rule().catch(() => null) : null
    this.refresh()
    if (this.directOpen && this.data.checkedCount > 0) {
      this.directOpen = false
      this.openCheckout()
    }
  },

  refresh() {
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
      roleBadgeText,
    })
    this.calc()
  },

  pickVoucher(e: WechatMiniprogram.PickerChange) {
    this.setData({ promoIndex:0, voucherId: this.eligible[Number(e.detail.value)-1]?.id || '' })
    this.calc()
  },

  pickPromo(e:WechatMiniprogram.PickerChange) {
    this.setData({promoIndex:Number(e.detail.value),voucherId:''})
    this.calc()
  },
  async loadOffers() {
    const version=++this.quoteVersion
    const items=this.data.items.filter(i=>i.checked)
    const amount=items.reduce((n,i)=>n+i.priceNum*i.qty,0)
    const shops=Array.from(new Set(items.map(i=>i.merchantId)))
    this.offers=[]
    this.setData({promoNames:['不参加活动'],promoIndex:0})
    this.calc()
    if(!amount)return
    const offers=await trade.offers(amount,shops).catch(()=>[])
    if(version!==this.quoteVersion || !this.data.showCheckout || this.data.paying)return
    this.offers=offers
    this.setData({promoNames:['不参加活动',...offers.map(p=>p.name+' · '+p.rule)]})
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
    this.eligible = this.wallet.filter(c => c.type === 'mall' && c.status === 'usable' && c.threshold <= amount && c.amount < amount)
    const voucherIndex = this.eligible.findIndex(c => c.id === this.data.voucherId) + 1
    const voucher = this.eligible[voucherIndex - 1]
    const discount = voucher?.amount || this.offers[this.data.promoIndex-1]?.saving || 0
    const byShop = new Map<string,number>()
    for (const i of this.data.items.filter(item => item.checked)) {
      byShop.set(i.merchantId,(byShop.get(i.merchantId) || 0)+i.priceNum*i.qty)
    }
    const deliveryAvailable = !!this.rule && byShop.has(this.rule.shopId)
    const deliveryType = deliveryAvailable ? this.data.deliveryType : 'pickup'
    const fee = deliveryType === 'delivery' ? this.rule?.fee || 0 : 0
    let cumulative = 0
    let applied = 0
    const shopTotals = Array.from(byShop).sort(([a],[b]) => Number(a)-Number(b)).map(([id,subtotal]) => {
      cumulative += subtotal
      const target = cumulative === amount ? discount : Math.floor(cumulative * discount / amount)
      const share = target - applied
      applied = target
      return {
      name: catalog.rows.find(r => r.merchantId === id)?.shop || '商品已下架',
      amount: yuan(subtotal - share + (this.rule?.shopId === id ? fee : 0)),
      }
    })
    const pay = Math.max(amount + fee - discount, 0)

    this.setData({
      voucherNames: ['不使用优惠券', ...this.eligible.map(c => c.name + ' -¥' + yuan(c.amount))],
      voucherId: voucher?.id || '', voucherIndex,
      checkedCount: count,
      goodsAmount: yuan(amount),
      discount: yuan(discount),
      deliveryFee: yuan(fee),
      payAmount: yuan(pay),
      rawPay: pay,
      shopTotals, deliveryAvailable, deliveryType, shippingPrice: yuan(this.rule?.fee || 0),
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
    if (!userStore.isLoggedIn) {
      wx.showToast({ title: '请先登录', icon: 'none' })
      return
    }
    wx.navigateTo({
      url: '/subpackages/community_pkg/address/address?choose=1',
      events: { address: (row: Address) => this.useAddress(row) },
    })
  },

  openCheckout() {
    if (this.data.checkedCount === 0) return
    if (!userStore.token) return this.setData({ showAuthModal: true })
    this.setData({ showCheckout: true })
    void this.loadOffers()
  },

  closeCheckout() {
    this.setData({ showCheckout: false, promoIndex:0 })
    this.calc()
  },

  chooseDelivery(e: WechatMiniprogram.BaseEvent) {
    const type = e.currentTarget.dataset.type as 'delivery' | 'pickup'
    this.setData({ deliveryType: type }, () => this.calc())
  },

  onRemark(e: WechatMiniprogram.Input) {
    this.setData({ remark: e.detail.value })
  },

  onAddress(e: WechatMiniprogram.Input) {
    this.edited = true
    this.setData({ address: e.detail.value })
  },

  onPhone(e: WechatMiniprogram.Input) {
    this.edited = true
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
    if (!userStore.token || !this.data.userName.trim()) {
      wx.showToast({ title: '请登录并填写收货人', icon: 'none' })
      return
    }
    if (checked.some(i => !i.merchantId)) {
      wx.showToast({ title: '请移除已下架商品', icon: 'none' })
      return
    }
    const data = {
      voucherId: this.data.voucherId || undefined,
      promoId: this.offers[this.data.promoIndex-1]?.id,
      items: checked.map(i => ({ id: i.goodsId, qty: i.qty })),
      delivery: this.data.deliveryType, recipient: this.data.userName.trim(), phone,
      address: addr, amount: this.data.rawPay, remark: this.data.remark,
    }
    const fingerprint = JSON.stringify(data)
    if (fingerprint !== this.submission.fingerprint) {
      this.submission = { fingerprint, key: Date.now() + '-' + Math.random().toString(36).slice(2) }
    }
    this.setData({ paying: true })
    try {
      const id = await trade.checkout({ ...data, key: this.submission.key })
      checked.forEach(i => communityStore.setCartQty(i.goodsId, 0))
      redirectTo('/subpackages/mall_pkg/trade/trade?id=' + id)
    } catch { /* 失败时保留勾选和请求编号 */ }
    finally { this.setData({ paying: false }) }
  },
  onRecipient(e: WechatMiniprogram.Input) {
    this.edited = true
    this.setData({ userName: e.detail.value })
  },
})
