import { authApi } from '../../api/modules/auth'
import { communityStore } from '../../store/communityStore'
import { userStore } from '../../store/userStore'
import { navigateTo } from '../../utils/router'

Page({
  data: {
    user: { name: '点击微信登录', phone: '', avatarText: '客', avatarUrl: '', points: 0 },
    house: { name: '未绑定房屋' },
    houseCount: 0,
    couponCount: 0,
    orderStats: [] as Array<{ key: string; name: string; img: string; num: number }>,
    merchantLogged: false,
    merchantName: '',
    communityName: '荷香东苑',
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
    if (userStore.isLoggedIn) {
      authApi.getMe(true).then(() => this.refresh()).catch(() => {})
    }
    this.refresh()
  },

  refresh() {
    const s = communityStore.data
    const orders = s.orders
    const isLoggedIn = userStore.isLoggedIn
    const realUser = isLoggedIn && userStore.userInfo ? userStore.userInfo : null
    const logged = isLoggedIn && communityStore.isMerchantLogged()
    const roleBadgeText = realUser
      ? (realUser.roleLabel || (realUser.verified ? '已认证业主' : '未认证用户'))
      : '未登录'
    this.setData({
      isLoggedIn,
      user: realUser
        ? {
            name: realUser.name,
            phone: realUser.phone,
            avatarText: realUser.avatarText,
            avatarUrl: realUser.avatarUrl || '',
            points: realUser.points,
          }
        : { name: '点击微信登录', phone: '', avatarText: '客', avatarUrl: '', points: 0 },
      house: isLoggedIn && realUser?.verified ? communityStore.mainHouse() : { name: isLoggedIn ? '待房屋认证' : '未绑定房屋' },
      houseCount: isLoggedIn && realUser?.verified ? s.houses.filter((h) => h.status === 'approved').length : 0,
      couponCount: isLoggedIn ? s.myCoupons.filter((c) => c.status === 'usable').length : 0,
      merchantLogged: logged,
      merchantName: logged && s.merchantSession ? s.merchantSession.name : '',
      communityName: userStore.communityName || '荷香东苑',
      roleBadgeText,
      needCompleteProfile: userStore.needCompleteProfile,
      orderStats: [
        { key: 'pending', name: '待接单', img: '/assets/icons/order_pending.png', num: isLoggedIn ? orders.filter((o) => o.status === 'pending').length : 0 },
        { key: 'serving', name: '进行中', img: '/assets/icons/order_serving.png', num: isLoggedIn ? orders.filter((o) => o.status === 'accepted' || o.status === 'delivering' || o.status === 'delivered').length : 0 },
        { key: 'review', name: '待评价', img: '/assets/icons/order_review.png', num: isLoggedIn ? orders.filter((o) => o.status === 'completed' && !o.reviewed).length : 0 },
        { key: 'aftersale', name: '售后', img: '/assets/icons/order_aftersale.png', num: isLoggedIn ? orders.filter((o) => o.status === 'refunding' || o.status === 'refunded').length : 0 },
      ],
    })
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
    if (communityStore.isMerchantLogged()) {
      navigateTo('/subpackages/merchant_pkg/home/home')
    } else {
      navigateTo('/subpackages/merchant_pkg/login/login')
    }
  },

  showVisitor() {
    wx.showModal({
      title: '访客通行码',
      content: '临时通行码：826419\n有效期 2 小时，请转交访客于门禁扫码或报号通行。',
      showCancel: false,
      confirmText: '知道了',
    })
  },

  openNotice() {
    navigateTo('/subpackages/community_pkg/notice/notice')
  },

  callService() {
    wx.makePhoneCall({ phoneNumber: '0598-3980000' }).catch(() => {})
  },

  showAbout() {
    wx.showModal({
      title: '荷香东苑物业服务中心',
      content: '服务主体：建宁城投物业服务有限公司\n客服热线：0598-3980000\n办公时间：每日 08:00—20:00（24小时值班电话畅通）',
      showCancel: false,
      confirmText: '知道了',
    })
  },

  resetData() {
    wx.showModal({
      title: '初始化本地缓存',
      content: '将清空当前设备上的本地操作缓存并恢复默认状态。',
      success: (res) => {
        if (res.confirm) {
          communityStore.resetAll()
          wx.reLaunch({ url: '/pages/index/index' })
        }
      },
    })
  },
})
