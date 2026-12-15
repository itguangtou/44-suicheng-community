import { cartStore } from '../../store/cartStore'
import { communityStore, yuan } from '../../store/communityStore'
import { navigateTo, switchTab } from '../../utils/router'

const QUICK_ENTRIES = [
  { key: 'fee', icon: 'bill', name: '物业缴费' },
  { key: 'repair', icon: 'tools', name: '故障报修' },
  { key: 'service', icon: 'service', name: '上门服务' },
  { key: 'mall', icon: 'shop', name: '食材商城' },
  { key: 'elder', icon: 'heart', name: '居家养老' },
  { key: 'manager', icon: 'call', name: '联系管家' },
  { key: 'charging', icon: 'battery-charging', name: '充电桩' },
  { key: 'orders', icon: 'root-list', name: '我的订单' },
]

Page({
  data: {
    house: { name: '' },
    feeTotal: '0.00',
    feeCount: 0,
    cartCount: 0,
    notice: { id: '', title: '' },
    goods: [] as Array<{ id: string; name: string; desc: string; icon: string; cat: string; price: string; unit: string }>,
    services: [] as Array<{ id: string; name: string; tag: string; icon: string; desc: string; price: string; sold: number }>,
    quick: QUICK_ENTRIES,
  },

  onShow() {
    const tabBar = typeof this.getTabBar === 'function' ? this.getTabBar() : null
    if (tabBar) {
      tabBar.setData({ selected: 0 })
    }
    this.refresh()
  },

  refresh() {
    const unpaid = communityStore.unpaidBills()
    const total = unpaid.reduce((sum, b) => sum + b.amount, 0)
    const goods = communityStore.data.goods
      .filter((g) => g.status === 'on')
      .slice(0, 6)
      .map((g) => ({
        id: g.id,
        name: g.name,
        desc: g.desc,
        icon: g.icon,
        cat: g.cat,
        price: yuan(g.price),
        unit: g.unit,
      }))
    const services = communityStore.data.services.slice(0, 4).map((s) => ({
      id: s.id,
      name: s.name,
      tag: s.tag,
      icon: s.icon,
      desc: s.desc,
      price: s.price === 0 ? '免费' : `¥${yuan(s.price)}`,
      sold: s.sold,
    }))
    this.setData({
      house: communityStore.mainHouse(),
      feeTotal: yuan(total),
      feeCount: unpaid.length,
      cartCount: cartStore.totalCount,
      notice: communityStore.data.notices[0] || { id: '', title: '暂无公告' },
      goods,
      services,
    })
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
      navigateTo('/subpackages/mall_pkg/orders/orders')
      return
    }
    if (key === 'manager') {
      wx.makePhoneCall({ phoneNumber: '0598-3980000' }).catch(() => {})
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

  goHouse() {
    navigateTo('/subpackages/community_pkg/house/house')
  },

  goFee() {
    communityStore.setServiceTab('fee')
    switchTab('/pages/service/service')
  },

  goMall() {
    switchTab('/pages/mall/mall')
  },

  goCart() {
    navigateTo('/subpackages/mall_pkg/cart/cart')
  },

  goAdmin() {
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
