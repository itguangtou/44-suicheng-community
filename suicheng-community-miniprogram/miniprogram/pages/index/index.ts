import { goToBill } from '../../utils/feeNavigation'
import { callService } from '../../utils/hotline'
import { homeServices } from '../../api/modules/care'
import { notices } from '../../api/modules/notices'
import { catalog } from '../../api/modules/catalog'
import { fees } from '../../api/modules/fees'
import { authApi } from '../../api/modules/auth'
import { myResidence } from '../../utils/residence'
import { cartStore } from '../../store/cartStore'
import { communityStore, yuan } from '../../store/communityStore'
import { userStore } from '../../store/userStore'
import { navigateTo, switchTab } from '../../utils/router'

interface HomeBanner {
  id: string
  title: string
  sub: string
  btnText: string
  cover: string
  action: 'mall' | 'elder' | 'service' | 'repair' | 'charging'
}

const HOME_BANNERS: HomeBanner[] = [
  { id: 'b-mall', action: 'mall', title: '今天吃点什么？', sub: '时令蔬果、熟食，家门口选购', btnText: '逛逛商城', cover: '/assets/banners/mall.jpg' },
  { id: 'b-elder', action: 'elder', title: '给爸妈多一份照顾', sub: '助餐、助洁，家人也能代约', btnText: '养老服务', cover: '/assets/banners/elder.jpg' },
  { id: 'b-service', action: 'service', title: '把周末留给自己', sub: '日常保洁、家电清洗可上门', btnText: '预约保洁', cover: '/assets/banners/service.jpg' },
  { id: 'b-repair', action: 'repair', title: '家里哪里需要修？', sub: '在线提交报修，随时查看进度', btnText: '立即报修', cover: '/assets/banners/repair.jpg' },
  { id: 'b-charging', action: 'charging', title: '出发前，充好电', sub: '查找附近充电站，一键导航', btnText: '查看站点', cover: '/assets/banners/charging.jpg' },
]

const QUICK_ENTRIES = [
  { key: 'fee', img: '/assets/icons/quick_fee.png', name: '物业缴费' },
  { key: 'repair', img: '/assets/icons/quick_repair.png', name: '故障报修' },
  { key: 'service', img: '/assets/icons/quick_service.png', name: '上门服务' },
  { key: 'mall', img: '/assets/icons/quick_mall.png', name: '食材商城' },
  { key: 'elder', img: '/assets/icons/quick_elder.png', name: '居家养老' },
  { key: 'manager', img: '/assets/icons/quick_manager.png', name: '联系管家' },
  { key: 'charging', img: '/assets/icons/quick_charging.png', name: '充电桩' },
  { key: 'notice', img: '/assets/icons/quick_orders.png', name: '社区公告' },
]

Page({
  data: {
    demoLabel:'',
    house: { name: '' },
    feeHouseId: '',
    feeTotal: '0.00',
    feeCount: 0,
    cartCount: 0,
    notice: { id: '', title: '' },
    goodsHint: '', servicesHint: '',
    goods: [] as Array<{ id: string; name: string; desc: string; icon: string; cover: string; cat: string; price: string; unit: string }>,
    services: [] as Array<{ id: string; name: string; serviceType: string; tag: string; icon: string; cover: string; desc: string; price: string; sold: number }>,
    quick: QUICK_ENTRIES,
    banners: HOME_BANNERS,
    bannerIndex: 0,
    communityName: '',
    houseTitle: '绥城智慧社区 · 点击微信登录',
    roleBadgeText: '未登录',
    isLoggedIn: false,
    showAuthModal: false,
  },

  async onShow() {
    this.setData({demoLabel:userStore.demo ? userStore.demo.label + ' · ' + userStore.demo.batch + ' · ' + userStore.communityName : ''})
    const tabBar = typeof this.getTabBar === 'function' ? this.getTabBar() : null
    if (tabBar) {
      tabBar.setData({ selected: 0 })
    }
    await authApi.restoreSession()
    this.refresh()
    this.syncMyHouse()
  },

  browseVersion: 0,
  loadBrowse() {
    const version = ++this.browseVersion
    const token = userStore.token
    const current = () => version === this.browseVersion && token === userStore.token
    this.setData({ goods: [], services: [], goodsHint: '正在加载商品…', servicesHint: '正在加载服务…',
      notice: { id: '', title: '正在加载公告…' } })
    notices.list().then(rows => {
      if (current()) this.setData({ notice: rows[0] || { id: '', title: '暂无公告' } })
    }).catch(() => {
      if (current()) this.setData({ notice: { id: '', title: '公告加载失败，点击重试' } })
    })
    catalog.load().then(rows => {
      if (!current()) return
      const goods = rows
      .filter((g) => g.status === 'on')
      .slice(0, 6)
      .map((g) => ({
        id: g.id,
        name: g.name,
        desc: g.desc,
        icon: g.icon,
        cover: g.cover || communityStore.coverOf(g.id),
        cat: g.cat,
        price: yuan(g.price),
        unit: g.unit,
      }))
      this.setData({ goods, goodsHint: goods.length ? '' : '暂无上架商品' })
    }).catch(() => {
      if (current()) this.setData({ goodsHint: '商品加载失败，点击重试' })
    })
    homeServices().then(list => {
      if (current()) this.setData({ services: list.slice(0,4).map(s => ({ ...s, price: s.priceText })),
        servicesHint: list.length ? '' : '暂无上门服务' })
    }).catch(() => {
      if (current()) this.setData({ servicesHint: '服务加载失败，点击重试' })
    })
  },

  refresh() {
    this.loadBrowse()
    const isLoggedIn = userStore.isLoggedIn
    const realUser = isLoggedIn ? userStore.userInfo : null
    const communityName = isLoggedIn && realUser?.verified ? (userStore.communityName || '') : ''
    const mainHouse = { name: '查看我的房屋' }
    const houseTitle = isLoggedIn
      ? (realUser?.verified ? mainHouse.name : (userStore.needCompleteProfile ? '绥城智慧社区 · 点击授权头像昵称' : '待房屋认证 · 点击选择小区'))
      : '绥城智慧社区 · 点击微信登录'
    const roleBadgeText = isLoggedIn
      ? (realUser?.verified ? '已认证业主' : '未认证用户')
      : '未登录'

    this.setData({
      house: mainHouse,
      houseTitle,
      roleBadgeText,
      isLoggedIn,
      feeHouseId: '',
      feeTotal: '—',
      feeCount: 0,
      cartCount: cartStore.totalCount,
      communityName,
    })
  },

  async syncMyHouse() {
    if (!userStore.isLoggedIn) return
    try {
      const token = userStore.token
      const result = await myResidence()
      if (!result || token !== userStore.token) return
      const main = result.localMain
      if (main) {
        fees.mine(true).then(rows => {
          if (token !== userStore.token || this.data.feeHouseId !== String(main.id)) return
          const unpaid = rows.filter(b => b.houseId === String(main.id) && b.status === 'unpaid')
          this.setData({ feeCount: unpaid.length, feeTotal: yuan(unpaid.reduce((sum,b) => sum+b.amount,0)) })
        }).catch(() => {})
        const commName = main.communityName || (main.fullRoom ? main.fullRoom.split(' ')[0] : '')
        this.setData({
          communityName: commName,
          feeHouseId: String(main.id),
          house: { name: main.fullRoom },
          houseTitle: main.fullRoom,
        })
      } else {
        this.setData({ houseTitle: '待房屋认证 · 点击选择小区' })
      }
    } catch {
      this.setData({ houseTitle: '房屋加载失败 · 点击查看' })
    }
  },

  async ensureAuth(): Promise<boolean> {
    const wasLoggedIn = userStore.isLoggedIn
    try {
      if (!await authApi.ensureLogin()) {
        this.setData({ showAuthModal: true })
        return false
      }
      if (!wasLoggedIn) this.refresh()
      return true
    } catch {
      wx.showToast({ title: '登录失败，请重试', icon: 'none' })
      return false
    }
  },

  async onHeaderTap() {
    await this.goHouse()
  },

  onAuthClose() {
    this.setData({ showAuthModal: false })
  },

  onProfileCompleted() {
    this.setData({ showAuthModal: false })
    this.refresh()
    this.syncMyHouse()
  },

  onQuick(e: WechatMiniprogram.TouchEvent) {
    const key = e.currentTarget.dataset.key as string
    if (key === 'mall') {
      switchTab('/pages/mall/mall')
      return
    }
    if (key === 'fee') { this.goFee(); return }
    if (key === 'repair' || key === 'service' || key === 'elder') {
      communityStore.setServiceTab(key === 'repair' ? 'repair' : 'homeService', key === 'elder' ? 1 : 0)
      switchTab('/pages/service/service')
      return
    }
    if (key === 'notice') {
      this.openNotice()
      return
    }
    if (key === 'manager') {
      callService()
      return
    }
    if (key === 'charging') {
      navigateTo('/subpackages/community_pkg/charging/charging')
      return
    }
  },

  async goHouse() {
    if (!(await this.ensureAuth())) return
    navigateTo('/subpackages/community_pkg/house/house')
  },

  async payHouseFees() {
    if (!(await this.ensureAuth())) return
    const { feeHouseId, feeCount, feeTotal } = this.data
    goToBill(feeHouseId ? { houseId: feeHouseId, count: feeCount, total: feeTotal } : '')
  },

  async goFee() {
    if (await this.ensureAuth()) goToBill()
  },

  goMall() {
    switchTab('/pages/mall/mall')
  },

  onBannerChange(e: WechatMiniprogram.SwiperChange) {
    this.setData({ bannerIndex: e.detail.current })
  },

  onBannerTap(e: WechatMiniprogram.TouchEvent) {
    const action = e.currentTarget.dataset.action as HomeBanner['action']
    const handlers: Record<HomeBanner['action'], () => void> = {
      mall: () => switchTab('/pages/mall/mall'),
      elder: () => {
        communityStore.setServiceTab('homeService', 1)
        switchTab('/pages/service/service')
      },
      service: () => {
        communityStore.setServiceTab('homeService')
        switchTab('/pages/service/service')
      },
      repair: () => {
        communityStore.setServiceTab('repair')
        switchTab('/pages/service/service')
      },
      charging: () => navigateTo('/subpackages/community_pkg/charging/charging'),
    }
    handlers[action]?.()
  },

  goCart() {
    navigateTo('/subpackages/mall_pkg/cart/cart')
  },

  openGoods(e: WechatMiniprogram.TouchEvent) {
    navigateTo(`/subpackages/mall_pkg/goods/goods?id=${e.currentTarget.dataset.id}`)
  },

  openNotice() {
    navigateTo('/subpackages/community_pkg/notice/notice')
  },

  openNoticeDetail() {
    if (!this.data.notice.id) return this.loadBrowse()
    navigateTo(`/subpackages/community_pkg/noticeDetail/noticeDetail?id=${this.data.notice.id}`)
  },

  goService(e: WechatMiniprogram.TouchEvent) {
    const item = this.data.services.find(row => row.id === e.currentTarget.dataset.id)
    communityStore.setServiceTab('homeService', item?.serviceType === 'ELDER' ? 1 : 0)
    switchTab('/pages/service/service')
  },
})
