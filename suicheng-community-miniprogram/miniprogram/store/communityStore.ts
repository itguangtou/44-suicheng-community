import { resolveMediaUrl } from '../utils/media'
import { catalog } from '../api/modules/catalog'
import { action, observable } from 'mobx-miniprogram'
import type {
  BillItem,
  CouponGrantRecord,
  CouponItem,
  ElderAlertItem,
  ElderHealthState,
  ElderOrderItem,
  ElderProfileState,
  ElderServiceCategory,
  ElderStaffItem,
  FeeRecordItem,
  GoodsItem,
  HouseItem,
  MarketingPerm,
  MerchantItem,
  MyCouponItem,
  NoticeItem,
  OrderGoodsLine,
  OrderItem,
  OrderStatus,
  OwnerRecord,
  PromoItem,
  RepairItem,
  ReviewItem,
  ServiceItem,
  SettlementItem,
  UserProfile,
} from '../types/entity'
import {
  BILLS,
  BUILDING_PLAN,
  CHARGING_PLATFORMS,
  CHARGING_PROGRESS,
  CHARGING_STATIONS,
  COUPONS,
  COUPON_GRANTS,
  ELDER_ALERTS,
  ELDER_HEALTH,
  ELDER_ORDERS,
  ELDER_PROFILE,
  ELDER_SERVICES,
  ELDER_STAFF,
  FEE_RECORDS,
  GOODS,
  HOUSES,
  INITIAL_USER,
  MARKETING_PERM,
  MARKETING_ROLES,
  MERCHANTS,
  MY_COUPONS,
  NOTICES,
  ORDERS,
  OWNERS,
  OWNER_TAGS,
  PROMOS,
  REPAIRS,
  REVIEWS,
  SERVICES,
  SETTLEMENTS,
} from '../utils/seed'
import { storage } from '../utils/storage'
import { cartStore } from './cartStore'
import type { CartItem } from './cartStore'

const STATE_KEY = 'sc_community_state_v1'

export interface DunningLog {
  id: string
  count: number
  amount: number
  cycle: string
  time: string
  channel: string
  operator: string
}

export interface MerchantSession {
  mid: string
  name: string
  phone: string
  loginAt: string
}

export interface CommunitySnapshot {
  user: UserProfile
  currentMerchantId: string
  merchantSession: MerchantSession | null
  houses: HouseItem[]
  bills: BillItem[]
  notices: NoticeItem[]
  merchants: MerchantItem[]
  goods: GoodsItem[]
  services: ServiceItem[]
  orders: OrderItem[]
  repairs: RepairItem[]
  reviews: ReviewItem[]
  feeRecords: FeeRecordItem[]
  settlements: SettlementItem[]
  owners: OwnerRecord[]
  marketing: MarketingPerm
  coupons: CouponItem[]
  grants: CouponGrantRecord[]
  myCoupons: MyCouponItem[]
  promos: PromoItem[]
  elderProfile: ElderProfileState
  elderOrders: ElderOrderItem[]
  elderStaff: ElderStaffItem[]
  elderHealth: ElderHealthState
  elderAlerts: ElderAlertItem[]
  elderSeq: number
  orderSeq: number
  merchantWallet: Record<string, { withdrawn: number }>
  dunnings: DunningLog[]
  minSettle: number
}

function clone<T>(data: T): T {
  return JSON.parse(JSON.stringify(data)) as T
}

function createInitialSnapshot(): CommunitySnapshot {
  return {
    user: clone(INITIAL_USER),
    currentMerchantId: 'm2',
    merchantSession: null,
    houses: clone(HOUSES),
    bills: clone(BILLS),
    notices: clone(NOTICES),
    merchants: clone(MERCHANTS),
    goods: clone(GOODS),
    services: clone(SERVICES),
    orders: clone(ORDERS),
    repairs: clone(REPAIRS),
    reviews: clone(REVIEWS),
    feeRecords: clone(FEE_RECORDS),
    settlements: clone(SETTLEMENTS),
    owners: clone(OWNERS),
    marketing: clone(MARKETING_PERM),
    coupons: clone(COUPONS),
    grants: clone(COUPON_GRANTS),
    myCoupons: clone(MY_COUPONS),
    promos: clone(PROMOS),
    elderProfile: clone(ELDER_PROFILE),
    elderOrders: clone(ELDER_ORDERS),
    elderStaff: clone(ELDER_STAFF),
    elderHealth: clone(ELDER_HEALTH),
    elderAlerts: clone(ELDER_ALERTS),
    elderSeq: 1,
    orderSeq: 18,
    merchantWallet: { m2: { withdrawn: 687038 }, m3: { withdrawn: 213560 } },
    dunnings: [],
    minSettle: 5000,
  }
}

export function yuan(fen: number): string {
  return ((Number(fen) || 0) / 100).toFixed(2)
}

export function yuanShort(fen: number): string {
  const n = Number(fen) || 0
  return Number.isInteger(n / 100) ? String(n / 100) : (n / 100).toFixed(2)
}

export function nowText(): string {
  const d = new Date()
  const p = (v: number) => String(v).padStart(2, '0')
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}`
}

function dateAfter(days: number): string {
  const d = new Date(Date.now() + Number(days || 0) * 86400000)
  const p = (v: number) => String(v).padStart(2, '0')
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}`
}

const REPAIR_WORKERS = [
  { name: '王师傅', skill: '水电 / 门窗', phone: '139****6688' },
  { name: '李师傅', skill: '公共设施 / 照明', phone: '138****3321' },
  { name: '陈师傅', skill: '土建 / 渗漏', phone: '137****9012' },
  { name: '外委水电班', skill: '电梯 / 消防', phone: '0598-3980119' },
]

function loadSnapshot(): CommunitySnapshot {
  const saved = storage.get<CommunitySnapshot>(STATE_KEY)
  if (saved && Array.isArray(saved.orders) && saved.elderProfile) {
    const goodsCoverMap: Record<string, string> = {}
    GOODS.forEach((g) => {
      if (g.cover) goodsCoverMap[g.id] = g.cover
    })
    if (Array.isArray(saved.goods)) {
      saved.goods.forEach((g) => {
        g.cover = resolveMediaUrl(g.cover || goodsCoverMap[g.id])
      })
    }
    // 仅更新本地模拟项目，保留订单里的历史快照及自定义服务。
    const custom = (saved.services || []).filter(item =>
      !/^s([1-9]|1[0-2])$/.test(item.id) && !SERVICES.some(s => s.id === item.id))
    saved.services = [...clone(SERVICES), ...custom]
    return saved
  }
  const init = createInitialSnapshot()
  storage.set(STATE_KEY, init)
  return init
}

type ServiceTab = 'homeService' | 'fee' | 'repair'
interface ServiceTarget { serviceTab: ServiceTab; serviceGroup: number; requestedProfile: string }

export const communityStore = observable({
  data: loadSnapshot(),
  reloadSession: action(function (this: ServiceTarget & {data: CommunitySnapshot; elderActAs: string}) {
    this.data = loadSnapshot()
    this.serviceTab = 'homeService'
    this.serviceGroup = 0
    this.requestedProfile = ''
    this.elderActAs = 'self'
  }),
  serviceTab: 'homeService' as ServiceTab,
  serviceGroup: 0, requestedProfile: '',
  elderActAs: 'family' as 'self' | 'family',

  persist() {
    storage.set(STATE_KEY, this.data)
  },

  resetAll: action(function (this: { data: CommunitySnapshot; persist: () => void }) {
    this.data = createInitialSnapshot()
    cartStore.clear()
    this.persist()
  }),

  setServiceTab: action(function (this: ServiceTarget, tab: ServiceTab, group = 0, profile = '') {
    this.serviceTab = tab
    if (tab === 'homeService') this.serviceGroup = group
    this.requestedProfile = profile
  }),

  /* -------- 基础查询 -------- */
  mainHouse(): HouseItem {
    return this.data.houses.find((h) => h.main) || this.data.houses[0]
  },

  merchantById(id: string): MerchantItem {
    return (
      this.data.merchants.find((m) => m.id === id) || {
        id: '',
        name: '社区商户',
        shortName: '商户',
        category: '',
        contact: '',
        rate: 0,
        score: 5,
        scoreCount: 0,
        license: '',
        status: 'approved',
        joinAt: '',
        bank: '',
      }
    )
  },

  goodsById(id: string): GoodsItem | null {
    return this.data.goods.find((g) => g.id === id) || null
  },

  serviceById(id: string): ServiceItem | null {
    return this.data.services.find((s) => s.id === id) || null
  },

  coverOf(id: string): string {
    const g = this.goodsById(id)
    if (g && g.cover) return g.cover
    const s = this.serviceById(id)
    if (s && s.cover) return s.cover
    return resolveMediaUrl('/api/uploads/banners/banner_market.jpg')
  },

  merchantScore(merchantId: string): { score: number; count: number } {
    const list = this.data.reviews.filter((r) => r.merchantId === merchantId)
    const m = this.merchantById(merchantId)
    if (!list.length) return { score: m.score || 5, count: m.scoreCount || 0 }
    const sum = list.reduce((a, r) => a + r.score, 0)
    return {
      score: Math.round((sum / list.length) * 10) / 10,
      count: list.length + (m.scoreCount || 0),
    }
  },

  /* -------- 购物车 -------- */
  cartDetailed(): Array<CartItem & { name: string; cat: string; price: number; unit: string; spec: string; merchantId: string; cover: string; amount: number }> {
    return cartStore.items.map((item) => {
      const g = catalog.rows.find(row => row.id === item.goodsId)
      const s = g ? null : this.serviceById(item.goodsId)
      const target = g || s
      const price = target ? target.price : 0
      return {
        ...item,
        name: target ? target.name : '商品已下架',
        cat: g ? g.cat : '便民服务',
        price,
        unit: target ? target.unit : '份',
        spec: g ? g.spec : (s ? s.dur : ''),
        merchantId: g ? g.merchantId : (s ? s.providerId : ''),
        cover: (target && target.cover) || resolveMediaUrl('/api/uploads/banners/banner_market.jpg'),
        amount: price * item.qty,
      }
    })
  },

  addCart(goodsId: string, qty = 1) {
    const items = cartStore.items.slice()
    const hit = items.find((i) => i.goodsId === goodsId)
    if (hit) {
      hit.qty += qty
    } else {
      items.push({ goodsId, qty, checked: true })
    }
    cartStore.setItems(items)
  },

  setCartQty(goodsId: string, qty: number) {
    const items = cartStore.items.slice()
    const idx = items.findIndex((i) => i.goodsId === goodsId)
    if (idx < 0) return
    if (qty <= 0) items.splice(idx, 1)
    else items[idx].qty = qty
    cartStore.setItems(items)
  },

  toggleCartItem(goodsId: string) {
    const items = cartStore.items.slice()
    const hit = items.find((i) => i.goodsId === goodsId)
    if (hit) {
      hit.checked = !hit.checked
      cartStore.setItems(items)
    }
  },

  /* -------- 订单 -------- */
  orderById(id: string): OrderItem | null {
    return this.data.orders.find((o) => o.id === id) || null
  },

  createOrder(payload: {
    type: 'goods' | 'service'
    merchantId: string
    items: OrderGoodsLine[]
    deliveryFee: number
    discount: number
    delivery: string
    address: string
    recipient?: string
    phone?: string
    remark: string
  }): OrderItem {
    const seq = (this.data.orderSeq || 1) + 1
    this.data.orderSeq = seq
    const d = new Date()
    const p = (v: number) => String(v).padStart(2, '0')
    const no = `SC${d.getFullYear()}${p(d.getMonth() + 1)}${p(d.getDate())}${String(seq).padStart(4, '0')}`
    const goodsAmount = payload.items.reduce((s, i) => s + i.price * i.qty, 0)
    const payAmount = Math.max(goodsAmount + payload.deliveryFee - payload.discount, 0)
    const order: OrderItem = {
      id: `o${Date.now()}`,
      no,
      type: payload.type,
      merchantId: payload.merchantId,
      items: payload.items,
      goodsAmount,
      deliveryFee: payload.deliveryFee,
      discount: payload.discount,
      payAmount,
      status: 'pending',
      reviewed: false,
      settled: false,
      createTime: nowText(),
      delivery: payload.delivery,
      address: payload.address,
      recipient: payload.recipient,
      phone: payload.phone,
      remark: payload.remark,
      timeline: [{ text: '订单已提交并完成支付', time: nowText().slice(5) }],
    }
    this.data.orders.unshift(order)
    this.persist()
    return order
  },

  updateOrderStatus(id: string, status: OrderStatus, note: string): boolean {
    const o = this.orderById(id)
    if (!o) return false
    o.status = status
    o.timeline.push({ text: note, time: nowText().slice(5) })
    this.persist()
    return true
  },

  deliverOrder(id: string): { ok: boolean; msg?: string } {
    const o = this.orderById(id)
    if (!o) return { ok: false, msg: '订单不存在' }
    if (o.status !== 'delivering' && o.status !== 'accepted') {
      return { ok: false, msg: '当前状态不可标记送达' }
    }
    const isService = o.type === 'service'
    const pickup = o.delivery.includes('自提')
    o.status = 'delivered'
    o.timeline.push({
      text: isService ? '服务人员已完成服务，待业主确认' : pickup ? '已备货完成，待业主自提确认' : '已送达，待业主确认收货',
      time: nowText().slice(5),
    })
    this.persist()
    return { ok: true }
  },

  confirmOrder(id: string): { ok: boolean; msg?: string } {
    const o = this.orderById(id)
    if (!o) return { ok: false, msg: '订单不存在' }
    if (o.status !== 'delivered') return { ok: false, msg: '当前状态不可确认' }
    o.status = 'completed'
    o.timeline.push({
      text: o.type === 'service' ? '业主已确认服务完成' : '业主已确认收货',
      time: nowText().slice(5),
    })
    this.persist()
    return { ok: true }
  },

  addReview(payload: { orderId: string; merchantId: string; score: number; tags: string[]; content: string; anonymous: boolean }) {
    const rv: ReviewItem = {
      id: `rv${Date.now()}`,
      orderId: payload.orderId,
      merchantId: payload.merchantId,
      score: payload.score,
      tags: payload.tags,
      content: payload.content,
      anonymous: payload.anonymous,
      user: payload.anonymous ? '匿名业主' : this.data.user.name,
      time: nowText(),
    }
    this.data.reviews.unshift(rv)
    const o = this.orderById(payload.orderId)
    if (o) {
      o.reviewed = true
      o.reviewId = rv.id
      o.timeline.push({ text: '业主已完成评价', time: nowText().slice(5) })
    }
    this.persist()
    return rv
  },

  /* -------- 账单、报修、房屋 -------- */
  unpaidBills(): BillItem[] {
    return this.data.bills.filter((b) => b.status === 'unpaid' && b.mine)
  },

  payBills(ids: string[]): FeeRecordItem | null {
    const list = this.data.bills.filter((b) => ids.includes(b.id) && b.status === 'unpaid')
    if (!list.length) return null
    let amount = 0
    const names: string[] = []
    list.forEach((b) => {
      amount += b.amount
      names.push(b.item)
      b.status = 'paid'
    })
    const record: FeeRecordItem = {
      id: `f${Date.now()}`,
      cycleText: list[0].cycleText,
      items: names.join('、'),
      amount,
      payTime: nowText(),
      method: '微信支付',
      receiptNo: `SC${Date.now()}`,
    }
    this.data.feeRecords.unshift(record)
    this.persist()
    return record
  },

  addRepair(payload: { area: 'indoor' | 'public'; type: string; desc: string; expect: string; photoUrls?: string[] }): RepairItem {
    const photos = payload.photoUrls ? payload.photoUrls.length : 0
    const r: RepairItem = {
      id: `r${Date.now()}`,
      area: payload.area,
      areaText: payload.area === 'indoor' ? '家庭室内报修' : '小区公共区域',
      type: payload.type,
      desc: payload.desc,
      expect: payload.expect,
      status: 'pending',
      statusText: '待派单',
      worker: '',
      phone: '',
      photos,
      photoUrls: payload.photoUrls || [],
      createTime: nowText(),
      timeline: [{ text: '已提交报修，等待派单', time: nowText().slice(5) }],
    }
    this.data.repairs.unshift(r)
    this.persist()
    return r
  },

  addHouse(payload: { name: string; area: number; type: string }): HouseItem {
    const h: HouseItem = {
      id: `h${Date.now()}`,
      name: payload.name,
      area: payload.area,
      type: payload.type,
      status: 'pending',
      main: false,
      applyName: this.data.user.name,
      applyPhone: this.data.user.phone,
      relation: payload.type,
      cert: '产权资料已上传',
      applyTime: nowText(),
    }
    this.data.houses.push(h)
    this.persist()
    return h
  },

  setMainHouse(id: string) {
    this.data.houses.forEach((h) => {
      h.main = h.id === id
    })
    this.persist()
  },

  /* -------- 商家端 -------- */
  isMerchantLogged(): boolean {
    return Boolean(this.data.merchantSession && this.data.merchantSession.mid)
  },

  loginMerchant(mid: string): { ok: boolean; msg?: string } {
    const m = this.merchantById(mid)
    if (!m.id) return { ok: false, msg: '门店不存在' }
    if (m.status !== 'approved') return { ok: false, msg: '该门店入驻审核中，暂不能登录' }
    this.data.merchantSession = {
      mid,
      name: m.name,
      phone: m.contact,
      loginAt: nowText(),
    }
    this.data.currentMerchantId = mid
    this.persist()
    return { ok: true }
  },

  logoutMerchant() {
    this.data.merchantSession = null
    this.persist()
  },

  toggleGoods(id: string) {
    const g = this.goodsById(id)
    if (!g) return
    g.status = g.status === 'on' ? 'off' : 'on'
    this.persist()
  },

  upsertGoods(payload: {
    id?: string
    merchantId: string
    cat: string
    name: string
    desc: string
    price: number
    unit: string
    spec: string
    stock: number
    icon: string
    cover?: string
  }) {
    if (payload.id) {
      const g = this.goodsById(payload.id)
      if (g) {
        Object.assign(g, payload)
      }
    } else {
      this.data.goods.unshift({
        id: `g${Date.now()}`,
        merchantId: payload.merchantId,
        cat: payload.cat,
        name: payload.name,
        desc: payload.desc,
        price: payload.price,
        unit: payload.unit || '份',
        spec: payload.spec,
        stock: payload.stock,
        sales: 0,
        status: 'on',
        icon: payload.icon || 'shop',
        cover: payload.cover || resolveMediaUrl('/api/uploads/banners/banner_market.jpg'),
      })
    }
    this.persist()
  },

  deleteGoods(id: string) {
    const idx = this.data.goods.findIndex((g) => g.id === id)
    if (idx > -1) {
      this.data.goods.splice(idx, 1)
      this.persist()
    }
  },

  settlementSummary(merchantId: string) {
    const m = this.merchantById(merchantId)
    const rate = m.rate || 0
    const paid = this.data.settlements.filter((s) => s.merchantId === merchantId && s.status === 'paid')
    const paidTotal = paid.reduce((a, s) => a + s.net, 0)
    const withdrawn = (this.data.merchantWallet[merchantId] && this.data.merchantWallet[merchantId].withdrawn) || 0
    const balance = Math.max(paidTotal - withdrawn, 0)
    const pendingOrders = this.data.orders.filter(
      (o) => o.merchantId === merchantId && o.status === 'completed' && !o.settled,
    )
    const pendingGross = pendingOrders.reduce((a, o) => a + o.payAmount, 0)
    const pendingCommission = Math.round(pendingGross * rate)
    const pendingNet = pendingGross - pendingCommission
    return {
      rate,
      rateText: rate === 0 ? '自营' : `${(rate * 100).toFixed(2).replace(/\.?0+$/, '')}%`,
      balance,
      pendingGross,
      pendingCommission,
      pendingNet,
      pendingCount: pendingOrders.length,
      minSettle: this.data.minSettle,
      canSettle: pendingNet >= this.data.minSettle,
    }
  },

  generateSettlement(merchantId: string): SettlementItem | null {
    const m = this.merchantById(merchantId)
    const rate = m.rate || 0
    const list = this.data.orders.filter(
      (o) => o.merchantId === merchantId && o.status === 'completed' && !o.settled,
    )
    if (!list.length) return null
    const gross = list.reduce((a, o) => a + o.payAmount, 0)
    const commission = Math.round(gross * rate)
    const net = gross - commission
    if (net < this.data.minSettle) return null
    const st: SettlementItem = {
      id: `st${Date.now()}`,
      merchantId,
      period: '本期自动归集',
      orderCount: list.length,
      gross,
      commission,
      refund: 0,
      net,
      status: 'generated',
      createTime: nowText(),
      paidTime: '',
      bank: m.bank || '',
    }
    this.data.settlements.unshift(st)
    list.forEach((o) => {
      o.settled = true
    })
    this.persist()
    return st
  },

  withdraw(merchantId: string): boolean {
    const sum = this.settlementSummary(merchantId)
    if (sum.balance <= 0) return false
    const wallet = this.data.merchantWallet[merchantId] || { withdrawn: 0 }
    wallet.withdrawn += sum.balance
    this.data.merchantWallet[merchantId] = wallet
    this.persist()
    return true
  },

  replyReview(id: string, reply: string) {
    const rv = this.data.reviews.find((r) => r.id === id)
    if (rv) {
      rv.reply = reply
      this.persist()
    }
  },

  /* -------- 物业移动端 -------- */
  workers() {
    return REPAIR_WORKERS.map((w) => ({
      ...w,
      load: this.data.repairs.filter((r) => r.worker === w.name && r.status !== 'completed').length,
    }))
  },

  dispatchRepair(id: string, workerName: string): { ok: boolean; msg?: string } {
    const r = this.data.repairs.find((x) => x.id === id)
    if (!r) return { ok: false, msg: '工单不存在' }
    if (r.status !== 'pending') return { ok: false, msg: '该工单已派单' }
    const w = REPAIR_WORKERS.find((x) => x.name === workerName)
    if (!w) return { ok: false, msg: '请选择维修师傅' }
    r.status = 'serving'
    r.worker = w.name
    r.phone = w.phone
    r.statusText = `已派单 · ${w.name}上门中`
    r.timeline.push({ text: `物业派单给${w.name}`, time: nowText().slice(5) })
    this.persist()
    return { ok: true }
  },

  urgeRepair(id: string) {
    const r = this.data.repairs.find((x) => x.id === id)
    if (!r) return
    r.timeline.push({ text: '物业已电话催办，要求当日处理', time: nowText().slice(5) })
    this.persist()
  },

  finishRepair(id: string, note?: string): { ok: boolean; msg?: string } {
    const r = this.data.repairs.find((x) => x.id === id)
    if (!r) return { ok: false, msg: '工单不存在' }
    r.status = 'completed'
    r.statusText = '已完工 · 待评价'
    r.timeline.push({ text: note || '维修完成，已回访核实', time: nowText().slice(5) })
    this.persist()
    return { ok: true }
  },

  billSummary() {
    const unpaid = this.data.bills.filter((b) => b.status === 'unpaid')
    const paid = this.data.bills.filter((b) => b.status === 'paid')
    const totalAmount = this.data.bills.reduce((a, b) => a + b.amount, 0)
    const paidAmount = paid.reduce((a, b) => a + b.amount, 0)
    const unpaidAmount = unpaid.reduce((a, b) => a + b.amount, 0)
    return {
      count: this.data.bills.length,
      unpaidCount: unpaid.length,
      paidCount: paid.length,
      totalAmount,
      paidAmount,
      unpaidAmount,
      rate: totalAmount ? Math.round((paidAmount / totalAmount) * 1000) / 10 : 0,
    }
  },

  urgeBills(ids: string[]): { ok: boolean; count: number; msg?: string } {
    const list = this.data.bills.filter((b) => ids.includes(b.id) && b.status === 'unpaid')
    if (!list.length) return { ok: false, count: 0, msg: '请先勾选未缴账单' }
    let amount = 0
    list.forEach((b) => {
      b.urged = true
      amount += b.amount
    })
    this.data.dunnings.unshift({
      id: `dn${Date.now()}`,
      count: list.length,
      amount,
      cycle: list[0].cycleText,
      time: nowText(),
      channel: '微信消息 + 短信',
      operator: '王主任',
    })
    this.persist()
    return { ok: true, count: list.length }
  },

  approveHouse(id: string): { ok: boolean; msg?: string } {
    const h = this.data.houses.find((x) => x.id === id)
    if (!h) return { ok: false, msg: '房屋不存在' }
    h.status = 'approved'
    this.persist()
    return { ok: true }
  },

  rejectHouse(id: string, reason: string): { ok: boolean; msg?: string } {
    const h = this.data.houses.find((x) => x.id === id)
    if (!h) return { ok: false, msg: '房屋不存在' }
    h.status = 'rejected'
    h.rejectReason = reason || '产权资料不清晰'
    this.persist()
    return { ok: true }
  },

  approveMerchant(id: string): { ok: boolean; msg?: string } {
    const m = this.merchantById(id)
    if (!m.id) return { ok: false, msg: '商家不存在' }
    m.status = 'approved'
    m.name = m.name.replace(/（待审）/g, '').trim()
    this.persist()
    return { ok: true }
  },

  rejectMerchant(id: string, reason: string): { ok: boolean; msg?: string } {
    const m = this.merchantById(id)
    if (!m.id) return { ok: false, msg: '商家不存在' }
    m.status = 'rejected'
    m.rejectReason = reason || '资质材料不全'
    this.persist()
    return { ok: true }
  },

  arbitrateOrder(id: string, decision: 'refund' | 'reject', note: string): { ok: boolean; msg?: string } {
    const o = this.orderById(id)
    if (!o) return { ok: false, msg: '订单不存在' }
    if (decision === 'refund') {
      o.status = 'refunded'
      o.timeline.push({ text: `物业仲裁：支持退款（${note}）`, time: nowText().slice(5) })
    } else {
      o.status = 'completed'
      o.timeline.push({ text: `物业仲裁：驳回售后（${note}）`, time: nowText().slice(5) })
    }
    this.persist()
    return { ok: true }
  },

  settlementBoard() {
    const rows: Array<{
      merchantId: string
      name: string
      shortName: string
      rateText: string
      count: number
      gross: number
      commission: number
      net: number
      bank: string
      canSettle: boolean
    }> = []
    let totalGross = 0
    let totalCommission = 0
    let totalNet = 0

    this.data.merchants.forEach((m) => {
      if (m.status !== 'approved') return
      const s = this.settlementSummary(m.id)
      if (s.pendingCount === 0) return
      totalGross += s.pendingGross
      totalCommission += s.pendingCommission
      totalNet += s.pendingNet
      rows.push({
        merchantId: m.id,
        name: m.name,
        shortName: m.shortName,
        rateText: s.rateText,
        count: s.pendingCount,
        gross: s.pendingGross,
        commission: s.pendingCommission,
        net: s.pendingNet,
        bank: m.bank,
        canSettle: s.canSettle,
      })
    })

    const pendingList = this.data.settlements.filter((s) => s.status === 'generated')
    const paidList = this.data.settlements.filter((s) => s.status === 'paid')
    return {
      rows,
      totalGross,
      totalCommission,
      totalNet,
      pendingList,
      paidList,
      pendingAmount: pendingList.reduce((a, s) => a + s.net, 0),
      paidAmount: paidList.reduce((a, s) => a + s.net, 0),
    }
  },

  paySettlement(id: string): { ok: boolean; msg?: string } {
    const s = this.data.settlements.find((x) => x.id === id)
    if (!s) return { ok: false, msg: '结算单不存在' }
    if (s.status === 'paid') return { ok: false, msg: '该笔已打款' }
    s.status = 'paid'
    s.paidTime = nowText()
    this.persist()
    return { ok: true }
  },

  handleReview(id: string, note: string): { ok: boolean; msg?: string } {
    const r = this.data.reviews.find((x) => x.id === id)
    if (!r) return { ok: false, msg: '评价不存在' }
    r.handled = true
    r.handleNote = note || '已电话回访业主，商家已整改'
    this.persist()
    return { ok: true }
  },

  addNotice(payload: { title: string; type: string; content: string; top: boolean }): NoticeItem {
    const n: NoticeItem = {
      id: `n${Date.now()}`,
      title: payload.title,
      type: payload.type,
      top: payload.top,
      time: nowText(),
      read: 0,
      total: this.data.houses.filter((h) => h.status === 'approved').length + 418,
      content: payload.content,
    }
    this.data.notices.unshift(n)
    this.persist()
    return n
  },

  adminOverview() {
    const pendingRepairs = this.data.repairs.filter((r) => r.status === 'pending').length
    const pendingVerify = this.data.houses.filter((h) => h.status === 'pending').length
    const arbitrating = this.data.orders.filter((o) => o.status === 'refunding').length
    const board = this.settlementBoard()
    const bills = this.billSummary()
    const today = nowText().slice(0, 10)
    const todayOrders = this.data.orders.filter((o) => o.createTime.slice(0, 10) === today)
    return {
      community: '荷香东苑',
      operator: '王主任',
      role: '物业经理',
      todayOrders: todayOrders.length || this.data.orders.length,
      todayGmv: todayOrders.reduce((a, o) => a + o.payAmount, 0) || 28400,
      feeRate: bills.rate,
      unpaidAmount: bills.unpaidAmount,
      unpaidCount: bills.unpaidCount,
      pendingRepairs,
      pendingVerify,
      arbitrating,
      pendingSettle: board.pendingAmount || board.totalNet,
      pendingSettleCount: board.pendingList.length || board.rows.length,
    }
  },

  /* -------- 营销中心 -------- */
  hasMarketingRight(actionKey: 'create' | 'grant' | 'approve' | 'config'): boolean {
    const role = this.data.marketing.role
    if (role === 'manager') return true
    if (role === 'operator') return actionKey === 'create' || actionKey === 'grant'
    return false
  },

  marketingPermView() {
    const p = this.data.marketing
    const roleInfo = MARKETING_ROLES.find((r) => r.key === p.role) || MARKETING_ROLES[0]
    const monthLeft = Math.max(0, p.monthBudget - p.monthUsed)
    return {
      ...p,
      roleName: roleInfo.name,
      approveAmountText: yuan(p.approveAmount),
      monthBudgetText: yuan(p.monthBudget),
      monthUsedText: yuan(p.monthUsed),
      monthLeft,
      monthLeftText: yuan(monthLeft),
      budgetRate: p.monthBudget ? Math.min(100, Math.round((p.monthUsed / p.monthBudget) * 100)) : 0,
      roles: MARKETING_ROLES.map((r) => ({ ...r, on: r.key === p.role })),
      canCreate: this.hasMarketingRight('create'),
      canGrant: this.hasMarketingRight('grant'),
      canApprove: this.hasMarketingRight('approve'),
      canConfig: this.hasMarketingRight('config'),
    }
  },

  setMarketingRole(role: 'manager' | 'operator' | 'service') {
    this.data.marketing.role = role
    this.persist()
  },

  updateMarketingPerm(key: keyof MarketingPerm, value: boolean | number) {
    if (!this.hasMarketingRight('config')) return
    ;(this.data.marketing as unknown as Record<string, unknown>)[key] = value
    this.persist()
  },

  ownerTargets() {
    const buildings = BUILDING_PLAN.map((bp) => ({
      key: bp.name,
      name: bp.name,
      count: this.data.owners.filter((o) => o.building === bp.name).length,
    }))
    const tags = Object.keys(OWNER_TAGS).map((k) => ({
      key: k,
      name: OWNER_TAGS[k],
      count: this.data.owners.filter((o) => o.tags.includes(k)).length,
    }))
    return { total: this.data.owners.length, buildings, tags }
  },

  ownerList(keyword: string, building = '') {
    const kw = keyword.trim()
    return this.data.owners
      .filter((o) => {
        if (building && o.building !== building) return false
        if (kw && !o.name.includes(kw) && !o.label.includes(kw) && !o.phone.includes(kw)) return false
        return true
      })
      .map((o) => ({
        ...o,
        tagNames: o.tags.map((t) => OWNER_TAGS[t]).filter(Boolean),
      }))
  },

  createCoupon(payload: {
    name: string
    type: 'mall' | 'fee' | 'service'
    amountYuan: string
    thresholdYuan: string
    total: string
    validDays: string
    perUser: number
    desc: string
  }): { ok: boolean; msg?: string; needApprove?: boolean; reason?: string } {
    if (!this.hasMarketingRight('create')) return { ok: false, msg: '当前身份无建券权限' }
    const amount = Math.round(Number(payload.amountYuan) * 100)
    const threshold = Math.round(Number(payload.thresholdYuan) * 100)
    const total = Math.round(Number(payload.total))
    if (!payload.name.trim()) return { ok: false, msg: '请填写券名称' }
    if (!amount || amount <= 0) return { ok: false, msg: '请填写正确的面额' }
    if (!threshold || threshold < amount) return { ok: false, msg: '使用门槛不能低于面额' }
    if (!total || total <= 0) return { ok: false, msg: '请填写发行总量' }

    const p = this.data.marketing
    const cost = amount * total
    const overAmount = amount >= p.approveAmount
    const overBudget = cost > p.monthBudget - p.monthUsed
    const needApprove = p.approveCreate || overAmount || overBudget
    const roleName = MARKETING_ROLES.find((r) => r.key === p.role)?.name || '运营'

    this.data.coupons.unshift({
      id: `cp${Date.now()}`,
      name: payload.name.trim(),
      type: payload.type,
      amount,
      threshold,
      total,
      issued: 0,
      used: 0,
      validDays: Number(payload.validDays) || 15,
      perUser: payload.perUser || 1,
      status: needApprove ? 'pending' : 'on',
      targetType: 'all',
      targetText: '全体业主',
      creator: `${roleName} · 当前账号`,
      createTime: nowText(),
      desc: payload.desc,
    })
    this.persist()
    return {
      ok: true,
      needApprove,
      reason: overAmount ? '面额达到审批阈值' : overBudget ? '超出本月预算' : '按规则新建需审批',
    }
  },

  reviewCoupon(id: string, pass: boolean, note: string): { ok: boolean; msg?: string } {
    if (!this.hasMarketingRight('approve')) return { ok: false, msg: '仅物业经理可审批' }
    const c = this.data.coupons.find((x) => x.id === id)
    if (!c) return { ok: false, msg: '券不存在' }
    c.status = pass ? 'on' : 'rejected'
    c.reviewer = '物业经理 · 王建平'
    c.reviewTime = nowText()
    c.reviewNote = note || (pass ? '同意发放' : '请调整后重提')
    this.persist()
    return { ok: true }
  },

  submitCoupon(id: string) {
    const c = this.data.coupons.find((x) => x.id === id)
    if (!c) return
    c.status = 'pending'
    c.reviewNote = ''
    this.persist()
  },

  deleteCoupon(id: string) {
    const idx = this.data.coupons.findIndex((x) => x.id === id)
    if (idx > -1) {
      this.data.coupons.splice(idx, 1)
      this.persist()
    }
  },

  toggleCoupon(id: string) {
    const c = this.data.coupons.find((x) => x.id === id)
    if (!c) return
    if (c.status === 'on') c.status = 'paused'
    else if (c.status === 'paused') c.status = 'on'
    this.persist()
  },

  grantCoupon(payload: {
    couponId: string
    targetType: 'all' | 'building' | 'tag' | 'custom'
    targetValue: string
    targetText: string
    ownerIds: string[]
    perUser: number
    note: string
  }): { ok: boolean; msg?: string; count?: number; trimmed?: boolean } {
    if (!this.hasMarketingRight('grant')) return { ok: false, msg: '当前身份无发放权限' }
    const c = this.data.coupons.find((x) => x.id === payload.couponId)
    if (!c) return { ok: false, msg: '券不存在' }
    if (c.status !== 'on') return { ok: false, msg: '该券当前不可发放' }
    if (payload.targetType === 'custom' && !this.data.marketing.allowIndividual) {
      return { ok: false, msg: '当前规则已关闭定向到单个业主' }
    }

    const people =
      payload.targetType === 'all'
        ? this.data.owners.length
        : payload.targetType === 'building'
          ? this.data.owners.filter((o) => o.building === payload.targetValue).length
          : payload.targetType === 'tag'
            ? this.data.owners.filter((o) => o.tags.includes(payload.targetValue)).length
            : payload.ownerIds.length

    if (!people) return { ok: false, msg: '所选范围无匹配业主' }
    const requested = people * payload.perUser
    const left = Math.max(0, c.total - c.issued)
    if (!left) return { ok: false, msg: '该券已发完' }

    const p = this.data.marketing
    if (requested > p.grantLimit && !this.hasMarketingRight('approve')) {
      return { ok: false, msg: `本次 ${requested} 张超过 ${p.grantLimit} 张上限，需物业经理操作` }
    }
    const count = Math.min(requested, left)
    const trimmed = requested > left
    const cost = c.amount * count
    if (cost > p.monthBudget - p.monthUsed) {
      return { ok: false, msg: '超出本月剩余预算' }
    }

    c.issued += count
    p.monthUsed += cost
    const roleName = MARKETING_ROLES.find((r) => r.key === p.role)?.name || '运营'
    this.data.grants.unshift({
      id: `g${Date.now()}`,
      couponId: c.id,
      couponName: c.name,
      target: payload.targetText,
      count,
      ownerCount: people,
      perUser: payload.perUser,
      by: `${roleName} · 当前账号`,
      approvedBy: count > p.grantLimit ? `${roleName}（超限审批）` : '规则内通过',
      time: nowText(),
      note: payload.note,
    })

    const mine = this.data.owners.find((o) => o.mine)
    const hitMe =
      payload.targetType === 'all' ||
      (mine &&
        ((payload.targetType === 'custom' && payload.ownerIds.includes(mine.id)) ||
          (payload.targetType === 'building' && mine.building === payload.targetValue) ||
          (payload.targetType === 'tag' && mine.tags.includes(payload.targetValue))))

    if (hitMe) {
      const add = Math.min(payload.perUser, 3)
      for (let i = 0; i < add; i++) {
        this.data.myCoupons.unshift({
          id: `mc${Date.now()}${i}`,
          couponId: c.id,
          name: c.name,
          type: c.type,
          amount: c.amount,
          threshold: c.threshold,
          expire: dateAfter(c.validDays),
          status: 'usable',
          note: payload.targetType === 'custom' ? '物业定向发放' : '物业活动发放',
        })
      }
    }
    this.persist()
    return { ok: true, count, trimmed }
  },

  upsertPromo(id: string, payload: { name: string; type: string; rule: string; start: string; end: string; scope: string; budgetYuan: string }) {
    if (!this.hasMarketingRight('create')) return
    const budget = Math.round(Number(payload.budgetYuan || 0) * 100)
    if (id) {
      const p = this.data.promos.find((x) => x.id === id)
      if (p) Object.assign(p, { ...payload, budget })
    } else {
      this.data.promos.unshift({
        id: `pm${Date.now()}`,
        name: payload.name,
        type: payload.type,
        rule: payload.rule,
        start: payload.start,
        end: payload.end,
        scope: payload.scope || '社区商城全部商家',
        budget,
        status: 'pending',
        orders: 0,
        gmv: 0,
        couponUsed: 0,
        creator: '当前账号',
      })
    }
    this.persist()
  },

  togglePromo(id: string) {
    const p = this.data.promos.find((x) => x.id === id)
    if (!p) return
    p.status = p.status === 'on' ? 'ended' : 'on'
    this.persist()
  },

  deletePromo(id: string): boolean {
    const idx = this.data.promos.findIndex((x) => x.id === id)
    if (idx < 0 || this.data.promos[idx].status === 'on') return false
    this.data.promos.splice(idx, 1)
    this.persist()
    return true
  },

  /* -------- 充电桩 -------- */
  chargingList() {
    const map: Record<string, (typeof CHARGING_PLATFORMS)[0]> = {}
    CHARGING_PLATFORMS.forEach((p) => {
      map[p.key] = p
    })
    return CHARGING_STATIONS.map((s) => {
      const pf = map[s.platform] || CHARGING_PLATFORMS[0]
      return { ...s, platformName: pf.name, platformColor: pf.color }
    })
  },

  chargingPlatforms() {
    return CHARGING_PLATFORMS
  },

  chargingProgress() {
    return CHARGING_PROGRESS
  },

  /* -------- 居家养老 -------- */
  elderServices(): ElderServiceCategory[] {
    return ELDER_SERVICES
  },

  elderServiceById(id: string): ElderServiceCategory | null {
    return ELDER_SERVICES.find((s) => s.id === id) || null
  },

  elderCreateOrder(payload: {
    serviceId: string
    itemIndex: number
    useSubsidy: boolean
    payer: string
    slot: string
    remark: string
  }): { ok: boolean; msg?: string; order?: ElderOrderItem } {
    const svc = this.elderServiceById(payload.serviceId)
    if (!svc) return { ok: false, msg: '服务不存在' }
    const item = svc.items[payload.itemIndex]
    if (!item) return { ok: false, msg: '请选择具体项目' }
    const sub = this.data.elderProfile.elder.subsidy
    let subsidy = 0
    if (payload.useSubsidy && item.price > 0 && svc.id !== 'E05' && svc.id !== 'E07') {
      const left = Math.max(0, sub.monthly - sub.used)
      subsidy = Math.min(left, item.price, sub.perOrder)
    }
    const pay = Math.max(0, item.price - subsidy)
    if (subsidy > 0) sub.used += subsidy

    const seq = (this.data.elderSeq = (this.data.elderSeq || 0) + 1)
    const d = new Date()
    const p = (v: number) => String(v).padStart(2, '0')
    const no = `YL${d.getFullYear()}${p(d.getMonth() + 1)}${p(d.getDate())}${String(100 + seq).slice(-3)}`
    const t = nowText().slice(5)
    const order: ElderOrderItem = {
      id: `eo${Date.now()}`,
      no,
      serviceId: svc.id,
      serviceName: svc.name,
      itemName: item.name,
      icon: svc.icon,
      slot: payload.slot,
      house: this.data.elderProfile.elder.house,
      elderName: this.data.elderProfile.elder.name,
      staffId: '',
      staffName: '待派单',
      status: 'pending',
      statusText: '待派单',
      price: item.price,
      subsidy,
      pay,
      hasSubsidy: subsidy > 0,
      payer: payload.payer,
      risk: item.risk === 'high' ? 'high' : 'normal',
      riskText: item.risk === 'high' ? '高风险' : '',
      selfConfirmed: false,
      familyConfirmed: false,
      confirmBy: '',
      confirmTime: '',
      confirmText: '',
      checkin: '',
      checkout: '',
      photoCount: 0,
      photos: [],
      spotCheck: null,
      remark: payload.remark,
      reviewStars: 0,
      reviewTags: [],
      reviewText: '',
      timeline: [{ text: `预约提交（${payload.payer}）`, time: t }],
    }
    this.data.elderOrders.unshift(order)
    this.persist()
    return { ok: true, order }
  },

  elderDispatch(id: string, staffId: string): { ok: boolean; msg: string } {
    const o = this.data.elderOrders.find((x) => x.id === id)
    const st = this.data.elderStaff.find((x) => x.id === staffId)
    if (!o) return { ok: false, msg: '工单不存在' }
    if (!st) return { ok: false, msg: '请选择护理员' }
    if (st.status !== '在岗') return { ok: false, msg: `${st.name}当前调休` }
    if (!st.items.includes(o.serviceId)) return { ok: false, msg: `${st.name}未取得该项目资质` }
    o.staffId = st.id
    o.staffName = st.name
    o.status = 'accepted'
    o.statusText = '已派单'
    st.serving += 1
    st.loadText = `在办 ${st.serving} 单`
    o.timeline.push({ text: `物业派单给${st.name}`, time: nowText().slice(5) })
    this.persist()
    return { ok: true, msg: `已派单给${st.name}` }
  },

  elderStartWork(id: string): { ok: boolean; msg?: string } {
    const o = this.data.elderOrders.find((x) => x.id === id)
    if (!o || o.status !== 'accepted') return { ok: false, msg: '当前不可签到' }
    o.status = 'serving'
    o.statusText = '服务中'
    o.checkin = nowText().slice(11)
    o.timeline.push({ text: '护理员到户签到（定位已记录）', time: nowText().slice(5) })
    this.persist()
    return { ok: true }
  },

  elderFinishWork(id: string): { ok: boolean; msg: string } {
    const o = this.data.elderOrders.find((x) => x.id === id)
    if (!o || o.status !== 'serving') return { ok: false, msg: '请先签到' }
    o.status = 'delivered'
    o.statusText = '待确认'
    o.checkout = nowText().slice(11)
    o.photos = ['服务前留痕', '服务后留痕']
    o.photoCount = 2
    o.confirmText =
      o.risk === 'high' ? '高风险项目，需本人与紧急联系人双确认' : '等待老人或授权家属确认'
    o.timeline.push({ text: '服务完成并留痕，等待确认', time: nowText().slice(5) })
    this.persist()
    return { ok: true, msg: '已提交完成，待业主确认' }
  },

  elderConfirm(id: string, by: 'self' | 'family'): { ok: boolean; msg: string; done?: boolean } {
    const o = this.data.elderOrders.find((x) => x.id === id)
    if (!o || o.status !== 'delivered') return { ok: false, msg: '当前不可确认' }
    if (by === 'self') o.selfConfirmed = true
    else o.familyConfirmed = true

    if (o.risk === 'high' && !(o.selfConfirmed && o.familyConfirmed)) {
      o.confirmText = o.selfConfirmed ? '本人已确认，待紧急联系人确认' : '家属已确认，待本人确认'
      o.timeline.push({ text: `${by === 'self' ? '本人' : '紧急联系人'}已确认`, time: nowText().slice(5) })
      this.persist()
      return { ok: true, msg: o.confirmText }
    }
    o.status = 'completed'
    o.statusText = '已完成'
    o.confirmBy = o.risk === 'high' ? '本人 + 紧急联系人' : by === 'self' ? '老人本人' : '授权家属'
    o.confirmTime = nowText().slice(5)
    o.timeline.push({ text: `服务确认完成（${o.confirmBy}）`, time: nowText().slice(5) })
    const st = this.data.elderStaff.find((x) => x.id === o.staffId)
    if (st && st.serving > 0) {
      st.serving -= 1
      st.loadText = st.serving > 0 ? `在办 ${st.serving} 单` : '空闲'
    }
    this.persist()
    return { ok: true, done: true, msg: '已确认服务完成' }
  },

  elderAdminConfirm(id: string): { ok: boolean; msg: string } {
    const o = this.data.elderOrders.find((x) => x.id === id)
    if (!o || o.status !== 'delivered') return { ok: false, msg: '当前不可复核' }
    o.status = 'completed'
    o.statusText = '已完成'
    o.selfConfirmed = true
    o.familyConfirmed = true
    o.confirmBy = '物业电话核实复核'
    o.confirmTime = nowText().slice(5)
    o.timeline.push({ text: '物业电话核实无异议，复核确认', time: nowText().slice(5) })
    const st = this.data.elderStaff.find((x) => x.id === o.staffId)
    if (st && st.serving > 0) {
      st.serving -= 1
      st.loadText = st.serving > 0 ? `在办 ${st.serving} 单` : '空闲'
    }
    this.persist()
    return { ok: true, msg: '复核通过' }
  },

  elderUrgeConfirm(id: string): string {
    const o = this.data.elderOrders.find((x) => x.id === id)
    if (o) {
      o.timeline.push({ text: '物业已电话提醒确认', time: nowText().slice(5) })
      this.persist()
    }
    return '已记录电话提醒，工单保持待确认'
  },

  elderSpotCheck(id: string, result: string): string {
    const o = this.data.elderOrders.find((x) => x.id === id)
    if (o) {
      o.spotCheck = { result, by: '物业 · 王主任', time: nowText().slice(5) }
      o.timeline.push({ text: `物业服务抽查：${result}`, time: nowText().slice(5) })
      this.persist()
    }
    return '抽查结果已归档'
  },

  elderReview(id: string, stars: number, tags: string[], text: string): { ok: boolean; msg?: string } {
    const o = this.data.elderOrders.find((x) => x.id === id)
    if (!o || o.status !== 'completed') return { ok: false, msg: '服务完成后才可评价' }
    o.reviewStars = stars
    o.reviewTags = tags
    o.reviewText = text
    o.timeline.push({ text: `家属评价 ${stars} 星`, time: nowText().slice(5) })
    this.persist()
    return { ok: true }
  },

  elderSos(note?: string): ElderAlertItem {
    const a: ElderAlertItem = {
      id: `ea${Date.now()}`,
      type: '一键应急呼叫',
      elderName: this.data.elderProfile.elder.name,
      house: this.data.elderProfile.elder.house,
      time: nowText().slice(5),
      source: '业主小程序',
      urgent: true,
      statusText: '待接警',
      handler: '',
      handleText: note || '已同步短信通知紧急联系人',
    }
    this.data.elderAlerts.unshift(a)
    this.persist()
    return a
  },

  elderHandleAlert(id: string, text?: string) {
    const a = this.data.elderAlerts.find((x) => x.id === id)
    if (a) {
      a.urgent = false
      a.statusText = '已处理'
      a.handler = '值班员 张伟'
      a.handleText = text || '已上门核实，老人安全，已通知家属'
      this.persist()
    }
  },

  elderAddHealth(key: 'bp' | 'glu' | 'hr' | 'spo2' | 'temp', value: string): { ok: boolean; msg: string } {
    const h = this.data.elderHealth
    const ind = h.indicators.find((i) => i.key === key)
    if (!ind) return { ok: false, msg: '指标不存在' }
    const num = parseFloat(value)
    if (Number.isNaN(num)) return { ok: false, msg: '请输入有效数值' }
    const t = nowText().slice(5)
    let warn = false
    if (key === 'bp') {
      const parts = value.split('/')
      const sys = parseFloat(parts[0])
      const dia = parseFloat(parts[1] || parts[0])
      if (Number.isNaN(sys) || Number.isNaN(dia)) return { ok: false, msg: '请按 135/85 格式填写' }
      warn = sys >= 140 || dia >= 90
      ind.latest = `${Math.round(sys)}/${Math.round(dia)}`
      h.bp.push({
        d: nowText().slice(5, 10),
        sys: Math.round(sys),
        dia: Math.round(dia),
        sysH: Math.max(16, Math.min(100, Math.round(((sys - 100) / 80) * 100))),
        diaH: Math.max(10, Math.min(100, Math.round(((dia - 60) / 80) * 100))),
        warn,
      })
      if (h.bp.length > 7) h.bp.shift()
    } else {
      ind.latest = value
      warn =
        (key === 'glu' && num > 7.0) ||
        (key === 'spo2' && num < 95) ||
        (key === 'temp' && (num > 37.2 || num < 36)) ||
        (key === 'hr' && (num > 100 || num < 60))
    }
    ind.warn = warn
    ind.statusText = warn ? '偏高' : '正常'
    if (warn) {
      h.alerts.unshift({
        id: `ha${Date.now()}`,
        title: `${ind.name}偏离目标`,
        desc: `${t} 测得 ${ind.latest} ${ind.unit}，目标值 ${ind.target}`,
        time: t,
        urgent: key === 'bp' && num >= 160,
        handled: false,
      })
    }
    h.measuredAt = t
    h.alertTodo = h.alerts.filter((a) => !a.handled).length
    this.persist()
    return { ok: true, msg: warn ? '已记录并生成异常提醒' : '体征已记录' }
  },

  elderHandleHealthAlert(id: string, text: string) {
    const a = this.data.elderHealth.alerts.find((x) => x.id === id)
    if (a) {
      a.handled = true
      a.handleText = text
      this.data.elderHealth.alertTodo = this.data.elderHealth.alerts.filter((x) => !x.handled).length
      this.persist()
    }
  },

  elderToggleMed(index: number) {
    const m = this.data.elderHealth.meds[index]
    if (m) {
      m.done = !m.done
      this.persist()
    }
  },

  elderToggleAuth(key: 'family' | 'property' | 'doctor', val: boolean) {
    this.data.elderHealth.authorize[key] = val
    this.persist()
  },

  elderStats() {
    const os = this.data.elderOrders
    const sub = this.data.elderProfile.elder.subsidy
    return {
      pending: os.filter((o) => o.status === 'pending').length,
      accepted: os.filter((o) => o.status === 'accepted').length,
      serving: os.filter((o) => o.status === 'serving').length,
      delivered: os.filter((o) => o.status === 'delivered').length,
      alertsTodo: this.data.elderAlerts.filter((a) => a.urgent).length,
      staffOn: this.data.elderStaff.filter((s) => s.status === '在岗').length,
      staffTotal: this.data.elderStaff.length,
      subsidyUsed: yuanShort(sub.used),
      subsidyLeft: yuanShort(Math.max(0, sub.monthly - sub.used)),
    }
  },
})
