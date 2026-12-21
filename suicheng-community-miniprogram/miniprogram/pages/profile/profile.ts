import { callService, serviceDesk } from '../../utils/hotline'
import { marketing } from '../../api/modules/marketing'
import { trade, groupOf } from '../../api/modules/trade'
import { authApi } from '../../api/modules/auth'
import { personalApi, type Application } from '../../api/modules/personal'
import { myResidence } from '../../utils/residence'
import { communityStore } from '../../store/communityStore'
import { userStore } from '../../store/userStore'
import { navigateTo } from '../../utils/router'

Page({
  data: {
    user: { id:'', name: '点击微信登录', phone: '', avatarText: '客', avatarUrl: '', points: 0 },
    house: { name: '未绑定房屋' },
    houseCount: 0,
    couponCount: 0,
    orderStats: [] as Array<{ key: string; name: string; img: string; num: number }>,
    application: null as Application | null,
    canAdmin: false,
    merchantLabel: '商家入驻',
    communityName: '',
    roleBadgeText: '未登录',
    isLoggedIn: false,
    needCompleteProfile: false,
    showAuthModal: false,
  },

  onShow() {
    const tabBar = typeof this.getTabBar === 'function' ? this.getTabBar() : null
    if (tabBar) {
      tabBar.setData({ selected: 3 })
    }
    this.refresh()
    if (userStore.isLoggedIn) {
      authApi.getMe(true).catch(() => {}).then(() => this.refresh())
    }
  },

  async syncPersonal() {
    const token = userStore.token
    if (!token) return
    marketing.wallet(true).then(rows => {
      if (userStore.token === token) this.setData({ couponCount: rows.filter(c => c.status === 'usable').length })
    }).catch(() => {})
    trade.list('mine',true).then(rows => {
      if (token !== userStore.token) return
      this.setData({ orderStats: this.data.orderStats.map(stat => ({
        ...stat, num: rows.filter(o => groupOf(o.state,o.reviewed) === stat.key).length,
      })) })
    }).catch(() => {})
    personalApi.application(true).then(application => {
      if (userStore.token !== token) return
      const status = application?.status
      const merchantLabel = status === 'approved' || userStore.userInfo?.role === 'merchant'
        ? '商家工作台' : status === 'pending' ? '入驻审核中' : status === 'rejected' ? '修改申请' : '商家入驻'
      this.setData({ application: application || null, merchantLabel })
    }).catch(() => {})
    try {
      const result = await myResidence()
      if (!result || token !== userStore.token) return
      const main = result.main
      this.setData({
        communityName: main?.communityName || '',
        house: { name: main?.fullRoom || '待房屋认证' },
        houseCount: result.count,
      })
    } catch { /* 请求失败不显示演示房屋 */ }
  },

  refresh() {
    const isLoggedIn = userStore.isLoggedIn
    const realUser = isLoggedIn && userStore.userInfo ? userStore.userInfo : null
    const role = realUser?.role
    const roleBadgeText = realUser
      ? (realUser.roleLabel || (realUser.verified ? '已认证业主' : '未认证用户'))
      : '未登录'
    this.setData({
      isLoggedIn,
      user: realUser
        ? {
            id:String(realUser.id), name: realUser.name,
            phone: realUser.phone,
            avatarText: realUser.avatarText,
            avatarUrl: realUser.avatarUrl || '',
            points: realUser.points,
          }
        : { id:'', name: '点击微信登录', phone: '', avatarText: '客', avatarUrl: '', points: 0 },
      application: null,
      house: { name: isLoggedIn ? '待房屋认证' : '未绑定房屋' },
      houseCount: 0,
      couponCount: 0,
      canAdmin: role === 'property' || role === 'admin',
      merchantLabel: role === 'merchant' ? '商家工作台' : '商家入驻',
      communityName: isLoggedIn && realUser?.verified ? (userStore.communityName || '') : '',
      roleBadgeText,
      needCompleteProfile: userStore.needCompleteProfile,
      orderStats: [
        { key: 'unpaid', name: '待付款', img: '', num: 0 },
        { key: 'pending', name: '待接单', img: '/assets/icons/order_pending.png', num: 0 },
        { key: 'serving', name: '进行中', img: '/assets/icons/order_serving.png', num: 0 },
        { key: 'review', name: '待评价', img: '/assets/icons/order_review.png', num: 0 },
        { key: 'aftersale', name: '售后', img: '/assets/icons/order_aftersale.png', num: 0 },
      ],
    })
    this.syncPersonal()
  },

  async handleWxLogin() {
    if (userStore.isLoggedIn) {
      this.setData({ showAuthModal: true })
      return
    }
    try {
      const res = await authApi.wxLogin(false)
      this.refresh()
      if (res.needCompleteProfile) {
        this.setData({ showAuthModal: true })
      } else {
        wx.showToast({ title: '微信登录成功', icon: 'success' })
      }
    } catch {
      // request 层已弹出具体失败提示
    }
  },

  onAuthClose() {
    this.setData({ showAuthModal: false })
  },

  onProfileCompleted() {
    this.setData({ showAuthModal: false })
    this.refresh()
  },

  handleLogout() {
    wx.showModal({
      title: '退出登录',
      content: '确认退出当前微信登录状态吗？',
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

  ensureAuth(): boolean {
    if (!userStore.isLoggedIn) {
      this.handleWxLogin()
      return false
    }
    if (userStore.needCompleteProfile) {
      this.setData({ showAuthModal: true })
      return false
    }
    return true
  },

  goOrders(e: WechatMiniprogram.TouchEvent) {
    if (!this.ensureAuth()) return
    const key = (e.currentTarget.dataset.key as string) || 'all'
    navigateTo(`/subpackages/mall_pkg/orders/orders?filter=${key}`)
  },

  goHouse() {
    if (!this.ensureAuth()) return
    navigateTo('/subpackages/community_pkg/house/house')
  },

  goCoupons() {
    if (!this.ensureAuth()) return
    navigateTo('/subpackages/community_pkg/coupons/coupons')
  },

  goFeeRecord() {
    if (!this.ensureAuth()) return
    navigateTo('/subpackages/community_pkg/feeRecord/feeRecord')
  },

  goElder() {
    if (!this.ensureAuth()) return
    navigateTo('/subpackages/elder_pkg/elder/elder')
  },

  goAdmin() {
    if (!this.ensureAuth()) return
    const role = userStore.userInfo?.role
    if (role !== 'property' && role !== 'admin') {
      wx.showToast({ title: '需物业授权物业端角色后才可进入', icon: 'none' })
      return
    }
    navigateTo('/subpackages/admin_pkg/home/home')
  },

  goMerchant() {
    if (!this.ensureAuth()) return
    const role = userStore.userInfo?.role
    if (role !== 'merchant' && role !== 'property' && role !== 'admin') {
      wx.showToast({ title: '当前账号暂无商家角色权限', icon: 'none' })
      return
    }
    navigateTo('/subpackages/merchant_pkg/login/login')
  },

  showVisitor() {
    wx.showModal({
      title: '访客通行码',
      content: '当前小区尚未接入门禁，请联系物业登记访客。',
      showCancel: false,
      confirmText: '知道了',
    })
  },

  openNotice() {
    navigateTo('/subpackages/community_pkg/notice/notice')
  },

  callService() {
    callService()
  },

  async showAbout() {
    const desk=await serviceDesk()
    wx.showModal({
      title: this.data.communityName ? `${this.data.communityName}物业服务中心` : '绥城智慧社区服务中心',
      content: [desk?.name,desk?.phone && '服务热线 '+desk.managerPhone,desk?.serviceTime].filter(Boolean).join('\n') || '暂未获取到本小区服务信息',
      showCancel: false,
      confirmText: '知道了',
    })
  },

  goAddress() {
    if (this.ensureAuth()) navigateTo('/subpackages/community_pkg/address/address')
  },
  goRepairs() {
    if (!this.ensureAuth()) return
    communityStore.setServiceTab('repair')
    wx.switchTab({ url: '/pages/service/service' })
  },
  merchantEntry() {
    if (!this.ensureAuth()) return
    if (this.data.application?.status === 'approved') navigateTo('/subpackages/merchant_pkg/home/home?source=application')
    else if (userStore.userInfo?.role === 'merchant') this.goMerchant()
    else navigateTo('/subpackages/merchant_pkg/apply/apply')
  },
  agreements() {
    wx.showActionSheet({
      itemList: ['用户服务协议', '隐私政策'],
      success: ({ tapIndex }) => {
        const modal = this.selectComponent('#auth')
        if (tapIndex === 0) modal?.showTerms()
        else modal?.showPrivacy()
      },
    })
  },
  settings() {
    wx.showActionSheet({
      itemList: ['个人资料', '微信授权管理'],
      success: ({ tapIndex }) => {
        if (tapIndex === 0) this.handleWxLogin()
        else wx.openSetting({})
      },
    })
  },
})
