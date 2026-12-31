import { action, observable } from 'mobx-miniprogram'
import { catalog } from '../api/modules/catalog'
import type {
  ChargingPlatform,
  ChargingProgress,
  ChargingStation,
  MarketingPerm,
  MarketingRole,
} from '../types/entity'
import { resolveMediaUrl } from '../utils/media'
import { cartStore } from './cartStore'
import type { CartItem } from './cartStore'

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

const DEFAULT_COVER = '/api/uploads/banners/banner_market.jpg'

const MARKETING_ROLES: MarketingRole[] = [
  { key: 'manager', name: '物业经理', desc: '审批优惠券与超限发放、修改发放规则' },
  { key: 'operator', name: '运营专员', desc: '创建优惠券并提交审核，在额度内发放' },
  { key: 'service', name: '客服专员', desc: '仅查看券与活动数据，不可创建与发放' },
]

const DEFAULT_MARKETING_PERM: MarketingPerm = {
  role: 'manager',
  approveCreate: true,
  allowIndividual: true,
  approveAmount: 3000,
  grantLimit: 200,
  monthBudget: 500000,
  monthUsed: 0,
}

const CHARGING_PLATFORMS: ChargingPlatform[] = [
  { key: 'sgcc', name: 'e充电', short: 'e充', org: '国家电网', color: '#1e6fd9', appId: '', path: '', tip: '国网自营桩，支持即插即充与开票' },
  { key: 'star', name: '星星充电', short: '星', org: '星星充电', color: '#d97706', appId: '', path: '', tip: '支持充电卡与扫码降地锁' },
  { key: 'teld', name: '特来电', short: '特', org: '特锐德', color: '#0284c7', appId: '', path: '', tip: '夜间谷电价格较低，适合慢充过夜' },
  { key: 'ykc', name: '云快充', short: '云', org: '云快充', color: '#2563eb', appId: '', path: '', tip: '接入多品牌直流快充桩' },
  { key: 'kuaidian', name: '快电', short: '快', org: '能链', color: '#c2410c', appId: '', path: '', tip: '聚合周边站点，支持比价查询' },
  { key: 'suicheng', name: '自营扫码', short: '自', org: '城投自营', color: '#1677ff', appId: '', path: '', tip: '城投物业自营充电桩，站内扫码启停' },
]

const CHARGING_STATIONS: ChargingStation[] = [
  { id: 'ch1', name: '建宁城投物流园超充站', operator: '建宁城投', platform: 'suicheng', tag: '自营', distance: '0.9km', fast: 12, slow: 4, idle: 9, price: '1.28', open: '24 小时', phone: '0598-3980000', addr: '濉溪镇闽江源北路 原孙龙物流停车场', note: '液冷超充，快充效率高' },
  { id: 'ch2', name: '国家电网充电站（美宁燃气站）', operator: '国家电网', platform: 'sgcc', tag: '国网', distance: '1.0km', fast: 8, slow: 4, idle: 5, price: '1.20', open: '24 小时', phone: '19959130098', addr: '濉溪镇容驷南路 1 号', note: 'e充电扫码启停，支持电子发票' },
  { id: 'ch3', name: '星星充电（尚和国际站）', operator: '星星充电', platform: 'star', tag: '第三方', distance: '1.1km', fast: 6, slow: 2, idle: 3, price: '1.35', open: '24 小时', phone: '19065888883', addr: '濉溪镇尚荷国际二期地库', note: '地下车库，扫码降地锁' },
  { id: 'ch4', name: '快电 · 闽投永和充电站', operator: '闽投 / 快电', platform: 'kuaidian', tag: '第三方', distance: '1.3km', fast: 10, slow: 0, idle: 6, price: '1.15', open: '24 小时', phone: '4006266999', addr: '濉溪镇闽江源路物流园区停车场', note: '车位较宽，快充桩充足' },
  { id: 'ch5', name: '特来电（体育中心慢充站）', operator: '特来电', platform: 'teld', tag: '第三方', distance: '2.1km', fast: 0, slow: 12, idle: 7, price: '0.86', open: '24 小时', phone: '15159473629', addr: '濉溪镇健翔路 1 号体育中心停车场', note: '夜间谷电实惠，适合过夜停充' },
  { id: 'ch6', name: '云快充（尚和国际西南站）', operator: '云快充', platform: 'ykc', tag: '第三方', distance: '1.1km', fast: 4, slow: 2, idle: 2, price: '1.30', open: '24 小时', phone: '4001009000', addr: '濉溪镇尚荷国际 2 期西南门口', note: '地面车位，临近小区南门' },
  { id: 'ch7', name: '建宁南站充电站', operator: '铁路配套 / 国网', platform: 'sgcc', tag: '公共', distance: '2.4km', fast: 8, slow: 2, idle: 4, price: '1.18', open: '06:00—23:00', phone: '0598-3980000', addr: '濉溪镇建宁南站站前广场', note: '接送站临时补电' },
  { id: 'ch8', name: '溪源乡公共充电站', operator: '云快充', platform: 'ykc', tag: '乡镇', distance: '18km', fast: 4, slow: 2, idle: 6, price: '1.10', open: '24 小时', phone: '0598-3980000', addr: '溪源乡集镇片区', note: '乡镇全覆盖首批站点' },
]

const CHARGING_PROGRESS: ChargingProgress = {
  title: '县域充换电设施建设进展',
  desc: '规划新建充电站 17 座、177 个标准快充桩，覆盖全县 9 个乡镇。',
  stats: [
    { k: '规划充电站', v: '17', u: '座' },
    { k: '标准快充桩', v: '177', u: '个' },
    { k: '覆盖乡镇', v: '9', u: '个' },
    { k: '已投用', v: '11', u: '座' },
  ],
}

type ServiceTab = 'homeService' | 'fee' | 'repair'
interface ServiceTarget {
  serviceTab: ServiceTab
  serviceGroup: number
  requestedProfile: string
}

export const communityStore = observable({
  serviceTab: 'homeService' as ServiceTab,
  serviceGroup: 0,
  requestedProfile: '',

  reloadSession: action(function (this: ServiceTarget) {
    this.serviceTab = 'homeService'
    this.serviceGroup = 0
    this.requestedProfile = ''
    cartStore.restore()
  }),

  setServiceTab: action(function (this: ServiceTarget, tab: ServiceTab, group = 0, profile = '') {
    this.serviceTab = tab
    if (tab === 'homeService') this.serviceGroup = group
    this.requestedProfile = profile
  }),

  coverOf(id: string): string {
    const g = catalog.rows.find((row) => row.id === id)
    if (g && g.cover) return g.cover
    return resolveMediaUrl(DEFAULT_COVER)
  },

  /* -------- 购物车 -------- */
  cartDetailed(): Array<
    CartItem & {
      name: string
      cat: string
      price: number
      unit: string
      spec: string
      merchantId: string
      cover: string
      amount: number
    }
  > {
    return cartStore.items.map((item) => {
      const g = catalog.rows.find((row) => row.id === item.goodsId)
      const price = g ? g.price : 0
      return {
        ...item,
        name: g ? g.name : '商品已下架',
        cat: g ? g.cat : '社区商城',
        price,
        unit: g ? g.unit : '份',
        spec: g ? g.spec : '',
        merchantId: g ? g.merchantId : '',
        cover: (g && g.cover) || resolveMediaUrl(DEFAULT_COVER),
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

  /* -------- 营销中心初始视图（加载接口前占位） -------- */
  marketingPermView() {
    const p = DEFAULT_MARKETING_PERM
    const roleInfo = MARKETING_ROLES[0]
    const monthLeft = Math.max(0, p.monthBudget - p.monthUsed)
    return {
      ...p,
      roleName: roleInfo.name,
      approveAmountText: yuan(p.approveAmount),
      monthBudgetText: yuan(p.monthBudget),
      monthUsedText: yuan(p.monthUsed),
      monthLeft,
      monthLeftText: yuan(monthLeft),
      budgetRate: 0,
      roles: MARKETING_ROLES.map((r) => ({ ...r, on: r.key === p.role })),
      canCreate: true,
      canGrant: true,
      canApprove: true,
      canConfig: true,
    }
  },

  ownerTargets() {
    return {
      total: 0,
      buildings: [] as Array<{ key: string; name: string; count: number }>,
      tags: [] as Array<{ key: string; name: string; count: number }>,
    }
  },

  /* -------- 充电桩 -------- */
  chargingList() {
    const map: Record<string, ChargingPlatform> = {}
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
})
