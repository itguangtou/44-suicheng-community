import { leaveDemo } from '../../api/modules/demo'
import { simulation } from '../../api/modules/simulation'
import { fees } from '../../api/modules/fees'
import { goToBill } from '../../utils/feeNavigation'
import { marketing } from '../../api/modules/marketing'
import { orderCenter } from '../../api/modules/orderCenter'
import { authApi } from '../../api/modules/auth'
import { personalApi, type Application } from '../../api/modules/personal'
import { myResidence } from '../../utils/residence'
import { communityStore } from '../../store/communityStore'
import { userStore } from '../../store/userStore'
import { navigateTo } from '../../utils/router'

Page({
  refreshVersion: 0,
  data: {
    demoLabel:'',
    simulation,
    user: { name: '点击微信登录', phone: '', avatarText: '客', avatarUrl: '' },
    house: { name: '未绑定房屋' },
    houseCount: 0,
    couponCount: 0,
    unpaidCount: '0',
    orderStats: [] as Array<{ key: string; name: string; img: string; num: number }>,
    application: null as Application | null,
    canAdmin: false,
    canMerchant: false,
    version: '',
    merchantLabel: '商家入驻',
    communityName: '',
    roleBadgeText: '未登录',
    isLoggedIn: false,
    needCompleteProfile: false,
    showAuthModal: false,
  },

  onLoad() {
    this.setData({ version: wx.getAccountInfoSync().miniProgram.version || '' })
  },

  async onShow() {
    this.setData({demoLabel:userStore.demo ? userStore.demo.label + ' · ' + userStore.demo.batch + ' · ' + userStore.communityName : '', simulation:simulation || !!userStore.demo})
    const tabBar = typeof this.getTabBar === 'function' ? this.getTabBar() : null
    if (tabBar) {
      tabBar.setData({ selected: 3 })
    }
    await authApi.restoreSession()
    this.refresh()
  },

  async syncPersonal(version: number) {
    const token = userStore.token
    if (!token) return
    const current = () => token === userStore.token && version === this.refreshVersion
    marketing.wallet(true).then(rows => {
      if (current()) this.setData({ couponCount: rows.filter(c => c.status === 'usable').length })
    }).catch(() => {})
    orderCenter.counts().then(counts => {
      if (!current()) return
      this.setData({ orderStats: this.data.orderStats.map(stat => ({
        ...stat, num: counts[stat.key] || 0,
      })) })
    }).catch(() => {})
    personalApi.application(true).then(application => {
      if (!current()) return
      const status = application?.status
      const canMerchant = status === 'approved'
      const merchantLabel = status === 'pending' ? '审核进度' : status === 'rejected' ? '重新申请' : '商家入驻'
      this.setData({ application: application || null, merchantLabel, canMerchant })
    }).catch(() => {})
    try {
      const result = await myResidence()
      if (!result || !current()) return
      const main = result.localMain
      fees.mine(true).then(rows => {
        if (current()) this.setData({ unpaidCount: String(rows.filter(row => row.houseId === String(main?.id) && row.status === 'unpaid').length) })
      }).catch(() => {})
      this.setData({
        communityName: main?.communityName || '',
        house: { name: main?.fullRoom || '待房屋认证' },
        houseCount: result.count,
      })
    } catch { /* 请求失败不显示演示房屋 */ }
  },

  updateIdentity() {
    const isLoggedIn = userStore.isLoggedIn
    const realUser = isLoggedIn && userStore.userInfo ? userStore.userInfo : null
    const roleBadgeText = realUser
      ? (realUser.verified ? '已认证业主' : '未认证用户')
      : '未登录'
    this.setData({
      isLoggedIn,
      user: realUser
        ? {
            name: realUser.name,
            phone: (realUser.phone || '').replace(/^(\d{3})\d{4}(\d{4})$/, '$1****$2'),
            avatarText: realUser.avatarText,
            avatarUrl: realUser.avatarUrl || '',
          }
        : { name: '点击微信登录', phone: '', avatarText: '客', avatarUrl: '' },
      canAdmin: !!realUser?.staffRole,
      canMerchant: this.data.application?.status === 'approved',
      roleBadgeText,
      needCompleteProfile: userStore.needCompleteProfile,
    })
  },

  refresh() {
    const version = ++this.refreshVersion
    this.setData({
      application: null,
      house: { name: userStore.isLoggedIn ? '待房屋认证' : '未绑定房屋' },
      houseCount: 0,
      couponCount: 0,
      unpaidCount: userStore.isLoggedIn ? '—' : '0',
      merchantLabel: '商家入驻',
      communityName: '',
      orderStats: [
        { key: 'unpaid', name: '待付款', img: '', num: 0 },
        { key: 'serving', name: '进行中', img: '/assets/icons/order_serving.png', num: 0 },
        { key: 'confirm', name: '待确认', img: '/assets/icons/order_pending.png', num: 0 },
        { key: 'review', name: '待评价', img: '/assets/icons/order_review.png', num: 0 },
        { key: 'aftersale', name: '售后', img: '/assets/icons/order_aftersale.png', num: 0 },
      ],
    })
    this.updateIdentity()
    this.syncPersonal(version)
  },

  async handleWxLogin() {
    if (userStore.isLoggedIn && !userStore.needCompleteProfile) {
      this.setData({ showAuthModal: true })
      return
    }
    await this.ensureAuth()
  },

  onAuthClose() {
    this.setData({ showAuthModal: false })
  },

  async onProfileCompleted() {
    await authApi.restoreSession()
    this.setData({ showAuthModal: false })
    this.refresh()
  },

  goDemo() { wx.navigateTo({url:'/subpackages/community_pkg/demo/demo'}) },
  handleLogout() {
    if (userStore.demo) { void leaveDemo().catch(() => {}); return }
    wx.showModal({
      title: '退出登录',
      content: '退出后需要重新登录才能查看个人记录。',
      confirmText: '退出登录',
      confirmColor: '#c83232',
      success: (res) => {
        if (res.confirm) {
          communityStore.logoutMerchant()
          userStore.logout()
          this.setData({ showAuthModal: false })
          this.refresh()
          wx.showToast({ title: '已退出登录', icon: 'none' })
        }
      },
    })
  },

  async ensureAuth(): Promise<boolean> {
    const wasLoggedIn = userStore.isLoggedIn
    try {
      if (!await authApi.ensureLogin()) {
        this.setData({ showAuthModal: true })
        return false
      }
      if (!wasLoggedIn) await this.onShow()
      return true
    } catch {
      wx.showToast({ title: '登录失败，请重试', icon: 'none' })
      return false
    }
  },

  async goOrders(e: WechatMiniprogram.TouchEvent) {
    if (!(await this.ensureAuth())) return
    const key = (e.currentTarget.dataset.key as string) || 'all'
    navigateTo(`/subpackages/mall_pkg/orders/orders?filter=${key}`)
  },

  async goHouse() {
    if (!(await this.ensureAuth())) return
    navigateTo('/subpackages/community_pkg/house/house')
  },

  async goCoupons() {
    if (!(await this.ensureAuth())) return
    navigateTo('/subpackages/community_pkg/coupons/coupons')
  },

  async goUnpaid() {
    if (await this.ensureAuth()) goToBill()
  },

  async goCouponCenter() {
    if (await this.ensureAuth()) navigateTo('/subpackages/community_pkg/couponCenter/couponCenter')
  },

  async goFeeRecord() {
    if (!(await this.ensureAuth())) return
    navigateTo('/subpackages/mall_pkg/orders/orders?module=fee&filter=completed')
  },

  async goRepairRecords() {
    if (await this.ensureAuth()) navigateTo('/subpackages/community_pkg/repairRecords/repairRecords')
  },

  async goPersonalRecords(e: WechatMiniprogram.TouchEvent) {
    if (!(await this.ensureAuth())) return
    const kind = e.currentTarget.dataset.kind
    navigateTo('/subpackages/community_pkg/personalRecords/personalRecords?kind=' + kind)
  },

  openIdentity() {
    this.selectComponent('#identities')?.open()
  },

  identityVisibility(e: WechatMiniprogram.CustomEvent<{ hidden: boolean }>) {
    this.getTabBar()?.setData({ hidden: e.detail.hidden })
  },

  async goAddress() {
    if (await this.ensureAuth()) navigateTo('/subpackages/community_pkg/address/address')
  },
  async merchantEntry() {
    if (!(await this.ensureAuth())) return
    if (this.data.application?.status === 'approved') navigateTo('/subpackages/merchant_pkg/home/home')
    else navigateTo('/subpackages/merchant_pkg/apply/apply')
  },

  settings() {
    wx.showActionSheet({
      itemList: this.data.isLoggedIn ? ['个人资料', '微信授权管理', '退出登录'] : ['个人资料', '微信授权管理'],
      success: ({ tapIndex }) => {
        if (tapIndex === 0) this.handleWxLogin()
        else if (tapIndex === 1) wx.openSetting({})
        else if (tapIndex === 2 && userStore.isLoggedIn) this.handleLogout()
      },
    })
  },
})
