import { communityStore } from '../../store/communityStore'
import { navigateTo } from '../../utils/router'

Page({
  data: {
    user: { name: '', phone: '', avatarText: '张', points: 0 },
    house: { name: '' },
    houseCount: 0,
    couponCount: 0,
    orderStats: [] as Array<{ key: string; name: string; img: string; num: number }>,
    merchantLogged: false,
    merchantName: '',
  },

  onShow() {
    const tabBar = typeof this.getTabBar === 'function' ? this.getTabBar() : null
    if (tabBar) {
      tabBar.setData({ selected: 3 })
    }
    this.refresh()
  },

  refresh() {
    const s = communityStore.data
    const orders = s.orders
    const logged = communityStore.isMerchantLogged()
    this.setData({
      user: s.user,
      house: communityStore.mainHouse(),
      houseCount: s.houses.filter((h) => h.status === 'approved').length,
      couponCount: s.myCoupons.filter((c) => c.status === 'usable').length,
      merchantLogged: logged,
      merchantName: logged && s.merchantSession ? s.merchantSession.name : '',
      orderStats: [
        { key: 'pending', name: '待接单', img: '/assets/icons/order_pending.png', num: orders.filter((o) => o.status === 'pending').length },
        { key: 'serving', name: '进行中', img: '/assets/icons/order_serving.png', num: orders.filter((o) => o.status === 'accepted' || o.status === 'delivering' || o.status === 'delivered').length },
        { key: 'review', name: '待评价', img: '/assets/icons/order_review.png', num: orders.filter((o) => o.status === 'completed' && !o.reviewed).length },
        { key: 'aftersale', name: '售后', img: '/assets/icons/order_aftersale.png', num: orders.filter((o) => o.status === 'refunding' || o.status === 'refunded').length },
      ],
    })
  },

  goOrders(e: WechatMiniprogram.TouchEvent) {
    const key = (e.currentTarget.dataset.key as string) || 'all'
    navigateTo(`/subpackages/mall_pkg/orders/orders?filter=${key}`)
  },

  goHouse() {
    navigateTo('/subpackages/community_pkg/house/house')
  },

  goCoupons() {
    navigateTo('/subpackages/community_pkg/coupons/coupons')
  },

  goFeeRecord() {
    navigateTo('/subpackages/community_pkg/feeRecord/feeRecord')
  },

  goElder() {
    navigateTo('/subpackages/elder_pkg/elder/elder')
  },

  goAdmin() {
    navigateTo('/subpackages/admin_pkg/home/home')
  },

  goMerchant() {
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
