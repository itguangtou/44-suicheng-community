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
  theme: 'owner' | 'elder' | 'repair' | 'charging'
  cover: string
  isIllust?: boolean
  action: 'mall' | 'elder' | 'service' | 'repair' | 'charging'
}

const HOME_BANNERS: HomeBanner[] = [
  {
    id: 'b-mall',
    title: '社区便民生活商城',
    sub: '生鲜蔬果 · 厨房熟食 · 配送到家',
    btnText: '进入商城',
    theme: 'owner',
    cover: '/assets/images/banner_market.jpg',
    action: 'mall',
  },
  {
    id: 'b-elder',
    title: '社区居家养老服务',
    sub: '助餐助洁 · 健康监测 · 家属可代办',
    btnText: '进入专区',
    theme: 'elder',
    cover: '/assets/images/elder_cover.jpg',
    action: 'elder',
  },
  {
    id: 'b-service',
    title: '物业实名上门服务',
    sub: '居家保洁 · 家电清洗 · 明码标价',
    btnText: '预约服务',
    theme: 'owner',
    cover: '/assets/images/svc_cleaning.jpg',
    action: 'service',
  },
  {
    id: 'b-repair',
    title: '社区故障在线报修',
    sub: '室内公区报修 · 派单进度实时跟踪',
    btnText: '立即报修',
    theme: 'repair',
    cover: '/assets/icons/banner_repair.png',
    isIllust: true,
    action: 'repair',
  },
  {
    id: 'b-charging',
    title: '县域公共充电网络',
    sub: '周边站点导航 · 实时查看空闲桩位',
    btnText: '查看站点',
    theme: 'charging',
    cover: '/assets/icons/banner_charging.png',
    isIllust: true,
    action: 'charging',
  },
]

const QUICK_ENTRIES = [
  { key: 'fee', img: '/assets/icons/quick_fee.png', name: '物业缴费' },
  { key: 'repair', img: '/assets/icons/quick_repair.png', name: '故障报修' },
  { key: 'service', img: '/assets/icons/quick_service.png', name: '上门服务' },
  { key: 'mall', img: '/assets/icons/quick_mall.png', name: '食材商城' },
  { key: 'elder', img: '/assets/icons/quick_elder.png', name: '居家养老' },
  { key: 'manager', img: '/assets/icons/quick_manager.png', name: '联系管家' },
  { key: 'charging', img: '/assets/icons/quick_charging.png', name: '充电桩' },
  { key: 'orders', img: '/assets/icons/quick_orders.png', name: '我的订单' },
]

Page({
  data: {
    house: { name: '' },
    feeTotal: '0.00',
    feeCount: 0,
    cartCount: 0,
    notice: { id: '', title: '' },
    goods: [] as Array<{ id: string; name: string; desc: string; icon: string; cover: string; cat: string; price: string; unit: string }>,
    services: [] as Array<{ id: string; name: string; tag: string; icon: string; cover: string; desc: string; price: string; sold: number }>,
    quick: QUICK_ENTRIES,
    banners: HOME_BANNERS,
    bannerIndex: 0,
    communityName: '',
    houseTitle: '绥城智慧社区 · 点击微信登录',
    roleBadgeText: '未登录',
    isLoggedIn: false,
    showAuthModal: false,
  },

  autoLoginTried: false,

  onShow() {
    const tabBar = typeof this.getTabBar === 'function' ? this.getTabBar() : null
    if (tabBar) {
      tabBar.setData({ selected: 0 })
    }
    if (userStore.isLoggedIn) {
      authApi.getMe(true).then(() => this.syncMyHouse()).catch(() => {})
      this.syncMyHouse()
    } else if (!userStore.manualLoggedOut && !this.autoLoginTried) {
      this.autoLoginTried = true
      authApi.wxLogin(true).then(() => { this.refresh(); this.syncMyHouse() }).catch(() => {})
    }
    this.refresh()
  },

  refresh() {
    const token = userStore.token
    if (token) notices.list().then(rows => {
      if (rows.length && token === userStore.token) this.setData({ notice: rows[0] })
    }).catch(() => {})
    if (token) fees.mine(true).then(rows => {
      if (userStore.token !== token) return
      const unpaid = rows.filter(b => b.status === 'unpaid')
      this.setData({ feeCount: unpaid.length, feeTotal: yuan(unpaid.reduce((n,b) => n+b.amount,0)) })
    }).catch(() => {})
    catalog.load().catch(() => []).then(rows => {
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
      this.setData({ goods })
    })
    if (token) homeServices().then(list => {
      if (token === userStore.token) this.setData({ services: list.slice(0,4).map(s => ({ ...s, price: s.priceText })) })
    }).catch(() => {})
    const isLoggedIn = userStore.isLoggedIn
    const realUser = isLoggedIn ? userStore.userInfo : null
    const communityName = isLoggedIn && realUser?.verified ? (userStore.communityName || '') : ''
    const mainHouse = { name: '查看我的房屋' }
    const houseTitle = isLoggedIn
      ? (realUser?.verified ? mainHouse.name : (userStore.needCompleteProfile ? '绥城智慧社区 · 点击授权头像昵称' : '待房屋认证 · 点击选择小区'))
      : '绥城智慧社区 · 点击微信登录'
    const roleBadgeText = isLoggedIn
      ? (realUser?.roleLabel || (realUser?.verified ? '已认证业主' : '未认证用户'))
      : '未登录'

    this.setData({
      house: mainHouse,
      houseTitle,
      roleBadgeText,
      isLoggedIn,
      feeTotal: isLoggedIn ? '—' : '0.00',
      feeCount: 0,
      cartCount: cartStore.totalCount,
      notice: { id: '', title: '暂无公告' },
      services: [],
      communityName,
    })
  },

  async syncMyHouse() {
    if (!userStore.isLoggedIn) return
    try {
      const result = await myResidence()
      if (!result) return
      const main = result.main
      if (main) {
        const commName = main.communityName || (main.fullRoom ? main.fullRoom.split(' ')[0] : '')
        this.setData({
          communityName: commName,
          house: { name: main.fullRoom },
          houseTitle: main.fullRoom,
        })
      } else {
        this.refresh()
      }
    } catch {
      this.refresh()
    }
  },

  async ensureAuth(): Promise<boolean> {
    if (!userStore.isLoggedIn) {
      try {
        await authApi.wxLogin(false)
        this.refresh()
      } catch {
        return false
      }
    }
    if (userStore.needCompleteProfile) {
      this.setData({ showAuthModal: true })
      return false
    }
    return true
  },

  async onHeaderTap() {
    if (!(await this.ensureAuth())) return
    this.goHouse()
  },

  onAuthClose() {
    this.setData({ showAuthModal: false })
  },

  onProfileCompleted() {
    this.setData({ showAuthModal: false })
    this.refresh()
  },

  onQuick(e: WechatMiniprogram.TouchEvent) {
    const key = e.currentTarget.dataset.key as string
    if (key === 'mall') {
      switchTab('/pages/mall/mall')
      return
    }
    if (key === 'fee' || key === 'repair' || key === 'service') {
      communityStore.setServiceTab(key === 'service' ? 'homeService' : key)
      switchTab('/pages/service/service')
      return
    }
    if (key === 'orders') {
      this.ensureAuth().then((ok) => {
        if (ok) navigateTo('/subpackages/mall_pkg/orders/orders')
      })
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
    if (key === 'elder') {
      navigateTo('/subpackages/elder_pkg/elder/elder')
    }
  },

  async goHouse() {
    if (!(await this.ensureAuth())) return
    navigateTo('/subpackages/community_pkg/house/house')
  },

  goFee() {
    communityStore.setServiceTab('fee')
    switchTab('/pages/service/service')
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
      elder: () => navigateTo('/subpackages/elder_pkg/elder/elder'),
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

  async goAdmin() {
    if (!(await this.ensureAuth())) return
    const role = userStore.userInfo?.role
    if (role !== 'property' && role !== 'admin') {
      wx.showToast({ title: '当前账号暂无物业端角色权限', icon: 'none' })
      return
    }
    navigateTo('/subpackages/admin_pkg/home/home')
  },

  openGoods(e: WechatMiniprogram.TouchEvent) {
    navigateTo(`/subpackages/mall_pkg/goods/goods?id=${e.currentTarget.dataset.id}`)
  },

  openNotice() {
    navigateTo('/subpackages/community_pkg/notice/notice')
  },

  openNoticeDetail() {
    if (!this.data.notice.id) return
    navigateTo(`/subpackages/community_pkg/noticeDetail/noticeDetail?id=${this.data.notice.id}`)
  },

  goService() {
    communityStore.setServiceTab('homeService')
    switchTab('/pages/service/service')
  },
})
