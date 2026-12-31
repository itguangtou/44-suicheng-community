import { marketing } from '../../../api/modules/marketing'
import { trade, type Offer, type ShopDeliveryConfig } from '../../../api/modules/trade'
import { catalog } from '../../../api/modules/catalog'
import { authApi } from '../../../api/modules/auth'
import { personalApi, type Address } from '../../../api/modules/personal'
import { communityStore, yuan } from '../../../store/communityStore'
import { userStore } from '../../../store/userStore'
import { storage } from '../../../utils/storage'
import { redirectTo } from '../../../utils/router'
import { checkoutPayment, detailUrl, resultUrl } from '../payment'
import type { MyCouponItem } from '../../../types/entity'

type Contact = Pick<Address, 'recipient' | 'phone'>
type Fulfillment = 'delivery' | 'pickup'
interface Line {
  goodsId: string; merchantId: string; name: string; cover: string; spec: string
  priceNum: number; price: string; qty: number
}
interface ShopCheckoutCard {
  id: string
  name: string
  location: string
  amount: string
  lines: Line[]
  deliveryEnabled: boolean
  pickupEnabled: boolean
  canSwitch: boolean
  mode: Fulfillment
  fee: number
  feeText: string
  eta: string
}

const validPhone = (phone: string) => /^1[3-9]\d{9}$/.test(phone)
const mask = (phone: string) => phone.replace(/^(\d{3})\d{4}(\d{4})$/, '$1****$2')
const account = () => userStore.token && userStore.userInfo?.id
  ? 'checkout:' + userStore.userInfo.id + ':' + userStore.communityId : ''

function selectAddress(rows: Address[], selected: string, last: string) {
  const valid = rows.filter(r => r.id != null && r.recipient?.trim() && r.detail?.trim() && validPhone(r.phone))
  return valid.find(r => String(r.id) === selected) || valid.find(r => r.primary)
    || valid.find(r => String(r.id) === last) || valid[0] || null
}

Page({
  data: {
    ready: false, error: '', showAuthModal: false, loginCommunity: '', isDemo: false,
    addressRow: null as Address | null, addressPhone: '', addressError: false, loadingAddress: false,
    pickup: { recipient: '', phone: '' }, pickupPhone: '', editing: false,
    draftName: '', draftPhone: '', authorizing: false,
    items: [] as Line[], checkedCount: 0, goodsAmount: '', discount: '',
    promoIndex: 0, promoNames: ['不参加活动'], voucherId: '', voucherCount: 0, voucherText: '',
    hasDelivery: false, hasPickup: false, deliveryCount: 0,
    deliveryAvailable: false, deliveryType: 'pickup' as Fulfillment | 'mixed',
    deliveryFee: '', remark: '', payAmount: '', rawPay: 0, paying: false,
    shopTotals: [] as ShopCheckoutCard[],
  },
  goodsId: '', scope: '', selected: '', version: 0, addressVersion: 0, completed: false, needRefreshAddress: false,
  offers: [] as Offer[], eligible: [] as MyCouponItem[], unavailable: [] as MyCouponItem[],
  deliveryConfigs: {} as Record<string, ShopDeliveryConfig>,
  shopModes: {} as Record<string, Fulfillment>,
  submission: { fingerprint: '', key: '' },

  onLoad(query: Record<string, string | undefined>) { this.goodsId = query.goodsId || '' },
  disposed: false,
  onUnload() { this.disposed = true; this.version++; this.addressVersion++ },
  sameAccount() { return !!this.scope && this.scope === account() },
  closeLogin() {
    this.setData({ showAuthModal: false })
    if (!account()) wx.navigateBack()
  },
  afterLogin() {
    this.setData({ showAuthModal: false })
    this.onShow()
  },
  onShow() {
    if (this.completed || this.data.paying) return
    if (!this.sameAccount()) {
      this.version++
      this.addressVersion++
      this.scope = account()
      this.selected = ''
      this.needRefreshAddress = false
      this.deliveryConfigs = {}
      this.shopModes = {}
      this.setData({
        ready: false, editing: false, addressRow: null, remark: '', pickup: { recipient: '', phone: '' },
        pickupPhone: '', draftName: '', draftPhone: '', authorizing: false, deliveryType: 'pickup',
        hasDelivery: false, hasPickup: false, deliveryAvailable: false,
      })
    }
    if (!this.scope) {
      wx.switchTab({
        url: '/pages/profile/profile',
        complete: () => {
          wx.showToast({ title: '请先登录', icon: 'none' })
        },
      })
      return
    }
    if (!this.data.ready) void this.load()
    else if (this.data.hasDelivery && this.needRefreshAddress) {
      this.needRefreshAddress = false
      void this.loadAddresses()
    }
  },
  async load() {
    const version = ++this.version
    this.setData({ error: '', isDemo: !!userStore.demo })
    const saved = storage.get<Contact>(this.scope + ':pickup')
    const profile = userStore.userInfo
    const phone = profile?.phone || ''
    const pickup = saved?.recipient && validPhone(saved.phone) ? saved : {
      recipient: profile?.name?.trim() || '', phone: validPhone(phone) ? phone : '',
    }
    this.setData({ pickup, pickupPhone: mask(pickup.phone) })
    try {
      const [products, deliveries, wallet] = await Promise.all([
        catalog.load(),
        typeof trade.deliveries === 'function'
          ? trade.deliveries().catch(async () => {
              const legacy = await trade.rule().catch(() => null)
              return legacy ? [{ shopId: legacy.shopId, shop: '', location: '', deliveryEnabled: true, pickupEnabled: true, fee: legacy.fee, eta: '30分钟达' }] : []
            })
          : trade.rule().then(legacy => legacy ? [{ shopId: legacy.shopId, shop: '', location: '', deliveryEnabled: true, pickupEnabled: true, fee: legacy.fee, eta: '30分钟达' }] : []),
        marketing.wallet().catch(() => []),
      ])
      if (version !== this.version || !this.sameAccount()) return
      const selected = this.goodsId ? [{ goodsId: this.goodsId, qty: 1 }]
        : communityStore.cartDetailed().filter(i => i.checked)
      const items = selected.map(({ goodsId, qty }) => {
        const p = products.find(row => row.id === goodsId)
        if (!p || p.stock < qty) throw new Error('unavailable')
        return {
          goodsId, qty, name: p.name, merchantId: p.merchantId, spec: p.spec,
          cover: p.cover || communityStore.coverOf(goodsId), priceNum: p.price, price: yuan(p.price),
        }
      })
      if (!items.length) throw new Error('unavailable')
      const amount = items.reduce((sum, i) => sum + i.priceNum * i.qty, 0)
      const shopIds = Array.from(new Set(items.map(i => i.merchantId)))
      const offers = await trade.offers(amount, shopIds).catch(() => [])
      if (version !== this.version || !this.sameAccount()) return

      const cfgMap: Record<string, ShopDeliveryConfig> = {}
      for (const cfg of deliveries || []) {
        cfgMap[String(cfg.shopId)] = cfg
      }
      this.deliveryConfigs = cfgMap
      const modes: Record<string, Fulfillment> = {}
      for (const shopId of shopIds) {
        const cfg = cfgMap[shopId]
        modes[shopId] = cfg?.deliveryEnabled ? 'delivery' : 'pickup'
      }
      this.shopModes = modes

      this.offers = offers
      const mall = wallet.filter(c => c.type === 'mall' && c.status === 'usable')
      this.unavailable = mall.filter(c => c.threshold > amount || c.amount >= amount)
      this.eligible = mall.filter(c => c.threshold <= amount && c.amount < amount)
        .sort((a, b) => b.amount - a.amount)
      const best = offers.reduce((max, o) => Math.max(max, o.saving), 0)
      const promo = best > (this.eligible[0]?.amount || 0)
      this.setData({
        items, voucherId: promo ? '' : this.eligible[0]?.id || '',
        promoIndex: promo ? offers.findIndex(o => o.saving === best) + 1 : 0,
        promoNames: ['不参加活动', ...offers.map(o => o.name + ' · ' + o.rule)],
      })
      this.calc()
      if (this.data.hasDelivery) void this.loadAddresses()
      this.setData({ ready: true })
    } catch (err) {
      if (version === this.version) this.setData({
        error: err instanceof Error && err.message === 'unavailable'
          ? '商品已下架或库存不足，请返回重新选择' : '订单加载失败',
      })
    }
  },
  async loadAddresses() {
    const version = ++this.addressVersion
    this.setData({ loadingAddress: true, addressError: false, addressRow: null })
    try {
      const rows = await personalApi.addresses()
      if (version !== this.addressVersion || !this.sameAccount()) return
      const row = selectAddress(rows, this.selected, String(storage.get(this.scope + ':address') || ''))
      this.setData({ addressRow: row, addressPhone: mask(row?.phone || '') })
    } catch {
      if (version === this.addressVersion) this.setData({ addressError: true })
    } finally {
      if (version === this.addressVersion) this.setData({ loadingAddress: false })
    }
  },
  chooseAddress() {
    if (this.data.paying || this.data.loadingAddress) return
    if (this.data.addressError) { void this.loadAddresses(); return }
    this.needRefreshAddress = true
    wx.navigateTo({
      url: '/subpackages/community_pkg/address/address?choose=1',
      events: { address: (row: Address) => { this.selected = String(row.id) } },
    })
  },
  chooseShopDelivery(e: WechatMiniprogram.BaseEvent) {
    if (this.data.paying) return
    const shopId = String(e.currentTarget.dataset.shop || '')
    const mode = e.currentTarget.dataset.type as Fulfillment
    const cfg = this.deliveryConfigs[shopId]
    if (!shopId || (mode !== 'delivery' && mode !== 'pickup')) return
    if (mode === 'delivery' && !cfg?.deliveryEnabled) return
    if (mode === 'pickup' && cfg && !cfg.pickupEnabled) return
    const prevHasDelivery = this.data.hasDelivery
    this.shopModes = { ...this.shopModes, [shopId]: mode }
    this.calc()
    if (!prevHasDelivery && this.data.hasDelivery && !this.data.addressRow && !this.data.loadingAddress) {
      void this.loadAddresses()
    }
  },
  // 兼容整单切换调用（将所有可切换店铺统一切到指定方式）
  chooseDelivery(e: WechatMiniprogram.BaseEvent) {
    if (this.data.paying) return
    const mode = e.currentTarget.dataset.type as Fulfillment
    const prevHasDelivery = this.data.hasDelivery
    const nextModes: Record<string, Fulfillment> = { ...this.shopModes }
    for (const shopId of Object.keys(nextModes)) {
      const cfg = this.deliveryConfigs[shopId]
      if (mode === 'delivery' && cfg?.deliveryEnabled) nextModes[shopId] = 'delivery'
      else if (mode === 'pickup' && (!cfg || cfg.pickupEnabled)) nextModes[shopId] = 'pickup'
    }
    this.shopModes = nextModes
    this.calc()
    if (!prevHasDelivery && this.data.hasDelivery && !this.data.addressRow && !this.data.loadingAddress) {
      void this.loadAddresses()
    }
  },
  editPickup() {
    if (this.data.paying) return
    this.setData({ editing: true, draftName: this.data.pickup.recipient, draftPhone: this.data.pickup.phone })
  },
  chooseContact() {
    if (this.data.authorizing) return
    wx.navigateTo({
      url: '/subpackages/community_pkg/address/address?choose=1',
      events: {
        address: (row: Address) => {
          if (this.sameAccount()) this.setData({ draftName: row.recipient, draftPhone: row.phone })
        },
      },
    })
  },
  cancelPickup() { this.setData({ editing: false }) },
  onRecipient(e: WechatMiniprogram.Input) { this.setData({ draftName: e.detail.value }) },
  onPhone(e: WechatMiniprogram.Input) { this.setData({ draftPhone: e.detail.value }) },
  onRemark(e: WechatMiniprogram.Input) { this.setData({ remark: e.detail.value }) },
  async onGetPhone(e: WechatMiniprogram.ButtonGetPhoneNumber) {
    if (!e.detail.code || this.data.authorizing) return
    const version = this.version
    this.setData({ authorizing: true })
    try {
      const user = await authApi.bindWxPhone(e.detail.code)
      if (version === this.version && this.data.editing) this.setData({ draftPhone: user.phone || '' })
    } catch { /* 请求层提示 */ }
    finally { this.setData({ authorizing: false }) }
  },
  savePickup() {
    const recipient = this.data.draftName.trim()
    const phone = this.data.draftPhone.trim()
    if (!recipient || !validPhone(phone)) {
      wx.showToast({ title: '请填写提货人和有效手机号', icon: 'none' })
      return
    }
    this.setData({ pickup: { recipient, phone }, pickupPhone: mask(phone), editing: false })
  },
  openVouchers() {
    if (this.data.paying || !this.sameAccount()) return
    const scope = this.scope
    wx.navigateTo({
      url: '/subpackages/mall_pkg/voucherSelect/voucherSelect',
      events: {
        selected: (id: string) => {
          if (scope !== account() || this.data.paying) return
          if (id && !this.eligible.some(c => c.id === id)) return
          this.setData({ voucherId: id, promoIndex: id ? 0 : this.data.promoIndex })
          this.calc()
        },
      },
      success: ({ eventChannel }) => eventChannel.emit('options', {
        eligible: this.eligible, unavailable: this.unavailable, selected: this.data.voucherId,
        total: this.data.items.reduce((sum, i) => sum + i.priceNum * i.qty, 0),
        promoSaving: this.offers[this.data.promoIndex - 1]?.saving || 0,
      }),
    })
  },
  pickPromo(e: WechatMiniprogram.PickerChange) {
    if (this.data.paying) return
    this.setData({ promoIndex: Number(e.detail.value), voucherId: '' })
    this.calc()
  },
  calc() {
    const amount = this.data.items.reduce((sum, i) => sum + i.priceNum * i.qty, 0)
    const count = this.data.items.reduce((sum, i) => sum + i.qty, 0)
    const voucher = this.eligible.find(c => c.id === this.data.voucherId)
    const discount = voucher?.amount || this.offers[this.data.promoIndex - 1]?.saving || 0
    const byShop = new Map<string, number>()
    for (const i of this.data.items) {
      byShop.set(i.merchantId, (byShop.get(i.merchantId) || 0) + i.priceNum * i.qty)
    }

    let totalFee = 0
    let deliveryCount = 0
    let hasPickup = false
    let deliveryAvailable = false
    let cumulative = 0
    let applied = 0

    const shopTotals: ShopCheckoutCard[] = Array.from(byShop)
      .sort(([a], [b]) => (a.length !== b.length ? a.length - b.length : a.localeCompare(b)))
      .map(([id, subtotal]) => {
        const cfg = this.deliveryConfigs[id]
        const deliveryEnabled = Boolean(cfg?.deliveryEnabled)
        const pickupEnabled = cfg ? cfg.pickupEnabled : true
        if (deliveryEnabled) deliveryAvailable = true
        let mode: Fulfillment = this.shopModes[id] || (deliveryEnabled ? 'delivery' : 'pickup')
        if (mode === 'delivery' && !deliveryEnabled) mode = 'pickup'
        if (mode === 'pickup' && !pickupEnabled) mode = 'delivery'
        this.shopModes[id] = mode

        const fee = mode === 'delivery' ? (cfg?.fee || 0) : 0
        if (mode === 'delivery') {
          deliveryCount++
          totalFee += fee
        } else {
          hasPickup = true
        }

        cumulative += subtotal
        const target = cumulative === amount ? discount : Math.floor(cumulative * discount / amount)
        const share = target - applied
        applied = target
        return {
          id,
          lines: this.data.items.filter(i => i.merchantId === id),
          name: cfg?.shop || catalog.rows.find(r => r.merchantId === id)?.shop || '商品已下架',
          location: cfg?.location || '',
          amount: yuan(subtotal - share + fee),
          deliveryEnabled,
          pickupEnabled,
          canSwitch: deliveryEnabled && pickupEnabled,
          mode,
          fee,
          feeText: yuan(fee),
          eta: cfg?.eta || '30分钟达',
        }
      })

    const hasDelivery = deliveryCount > 0
    const deliveryType: Fulfillment | 'mixed' = hasDelivery && hasPickup ? 'mixed' : hasDelivery ? 'delivery' : 'pickup'
    const pay = Math.max(amount + totalFee - discount, 0)

    this.setData({
      voucherCount: this.eligible.length,
      voucherText: voucher ? voucher.name + '  -¥' + yuan(voucher.amount)
        : this.eligible.length ? this.eligible.length + ' 张可用' : '暂无可用优惠券',
      voucherId: voucher?.id || '',
      checkedCount: count,
      goodsAmount: yuan(amount),
      discount: yuan(discount),
      deliveryFee: yuan(totalFee),
      payAmount: yuan(pay),
      rawPay: pay,
      shopTotals,
      hasDelivery,
      hasPickup,
      deliveryCount,
      deliveryAvailable,
      deliveryType,
    })
  },
  async pay() {
    if (!this.data.ready || this.data.editing || this.data.paying || this.completed) return
    if (!this.sameAccount()) { this.onShow(); return }
    const checked = this.data.items
    const needAddress = this.data.hasDelivery
    const row = this.data.addressRow
    if (needAddress && !row) { this.chooseAddress(); return }
    const { recipient, phone } = needAddress && row ? row : this.data.pickup
    if (!recipient.trim() || !validPhone(phone)) {
      if (needAddress) this.chooseAddress()
      else this.editPickup()
      return
    }
    const addr = needAddress && row ? row.detail : ''
    const shopDeliveries: Record<string, Fulfillment> = {}
    for (const shop of this.data.shopTotals) {
      shopDeliveries[shop.id] = shop.mode
    }
    const data = {
      voucherId: this.data.voucherId || undefined,
      promoId: this.offers[this.data.promoIndex - 1]?.id,
      items: checked.map(i => ({ id: i.goodsId, qty: i.qty })),
      delivery: this.data.deliveryType,
      shopDeliveries,
      recipient, phone,
      address: addr, amount: this.data.rawPay, remark: this.data.remark,
    }
    const fingerprint = JSON.stringify(data)
    if (fingerprint !== this.submission.fingerprint) {
      this.submission = { fingerprint, key: Date.now() + '-' + Math.random().toString(36).slice(2) }
    }
    this.setData({ paying: true })
    try {
      const id = await trade.checkout({ ...data, key: this.submission.key })
      if (!this.sameAccount()) return
      this.completed = true
      try {
        if (!needAddress) storage.set(this.scope + ':pickup', { recipient, phone })
        else storage.set(this.scope + ':address', this.data.addressRow?.id)
      } catch { /* 缓存失败不影响已创建的订单 */ }
      if (!this.goodsId) checked.forEach(i => communityStore.setCartQty(i.goodsId, 0))
      if (this.disposed) return
      const verify = await checkoutPayment(id, data.amount, this.data.shopTotals.map(shop => shop.name))
      if (this.sameAccount() && !this.disposed) redirectTo(verify ? resultUrl(id) : detailUrl(id))
    } catch { /* 失败时保留勾选和请求编号 */ }
    finally { this.setData({ paying: false }) }
  },
})
