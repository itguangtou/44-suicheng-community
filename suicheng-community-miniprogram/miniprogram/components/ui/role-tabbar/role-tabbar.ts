interface RoleTabItem {
  key: string
  text: string
  icon: string
  activeIcon: string
  url: string
  isTab?: boolean
}

const MERCHANT_TABS: RoleTabItem[] = [
  { key: 'home', text: '接单', icon: 'notification', activeIcon: 'notification-filled', url: '/subpackages/merchant_pkg/home/home' },
  { key: 'goods', text: '商品', icon: 'shop', activeIcon: 'shop-filled', url: '/subpackages/merchant_pkg/goods/goods' },
  { key: 'settlement', text: '对账', icon: 'wallet', activeIcon: 'wallet-filled', url: '/subpackages/merchant_pkg/settlement/settlement' },
  { key: 'reviews', text: '评价', icon: 'star', activeIcon: 'star-filled', url: '/subpackages/merchant_pkg/reviews/reviews' },
]

const ADMIN_TABS: RoleTabItem[] = [
  { key: 'home', text: '工作台', icon: 'chart-bar', activeIcon: 'chart-bar-filled', url: '/subpackages/admin_pkg/home/home' },
  { key: 'repairs', text: '工单', icon: 'tools', activeIcon: 'tools-filled', url: '/subpackages/admin_pkg/repairs/repairs' },
  { key: 'bills', text: '收费', icon: 'bill', activeIcon: 'bill-filled', url: '/subpackages/admin_pkg/bills/bills' },
  { key: 'shop', text: '商城', icon: 'store', activeIcon: 'store-filled', url: '/subpackages/admin_pkg/shop/shop' },
  { key: 'owner', text: '业主端', icon: 'swap', activeIcon: 'swap', url: '/pages/profile/profile', isTab: true },
]

Component({
  properties: {
    role: {
      type: String,
      value: 'merchant',
    },
    active: {
      type: String,
      value: 'home',
    },
  },
  data: {
    tabs: [] as RoleTabItem[],
    activeColor: '#b45309',
  },
  observers: {
    role(val: string) {
      this.setData({
        tabs: val === 'admin' ? ADMIN_TABS : MERCHANT_TABS,
        activeColor: val === 'admin' ? '#1e4e79' : '#b45309',
      })
    },
  },
  lifetimes: {
    attached() {
      const val = this.properties.role
      this.setData({
        tabs: val === 'admin' ? ADMIN_TABS : MERCHANT_TABS,
        activeColor: val === 'admin' ? '#1e4e79' : '#b45309',
      })
    },
  },
  methods: {
    onTap(e: WechatMiniprogram.TouchEvent) {
      const { key, url, tab } = e.currentTarget.dataset as { key: string; url: string; tab?: boolean }
      if (key === this.properties.active) return
      if (tab) {
        wx.switchTab({ url })
        return
      }
      wx.redirectTo({ url })
    },
  },
})
