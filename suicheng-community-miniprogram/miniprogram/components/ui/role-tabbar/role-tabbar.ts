import { serviceBranch } from '../../../api/modules/branch'
import { staffCan } from '../../../utils/staff'
interface RoleTabItem {
  key: string
  text: string
  icon: string
  activeIcon: string
  url: string
}

const MERCHANT_TABS: RoleTabItem[] = [
  { key: 'home', text: '接单', icon: 'orders.svg', activeIcon: 'orders-active.svg', url: '/subpackages/merchant_pkg/home/home' },
  { key: 'goods', text: '商品', icon: 'parcel.svg', activeIcon: 'parcel-active.svg', url: '/subpackages/merchant_pkg/goods/goods' },
  { key: 'settlement', text: '对账', icon: 'statement.svg', activeIcon: 'statement-active.svg', url: '/subpackages/merchant_pkg/settlement/settlement' },
  { key: 'reviews', text: '评价', icon: 'feedback.svg', activeIcon: 'feedback-active.svg', url: '/subpackages/merchant_pkg/reviews/reviews' },
]

function merchantTabs(service:boolean) {
  if(!service) return MERCHANT_TABS
  return MERCHANT_TABS.map(tab => {
    if(tab.key==='goods') return {...tab,text:'服务项目',url:'/subpackages/merchant_pkg/projects/projects'}
    if(tab.key==='home') return {...tab,text:'预约'}
    if(tab.key==='reviews') return {...tab,url:'/subpackages/merchant_pkg/projects/projects?ratings=1'}
    return tab
  })
}

const ADMIN_TABS: RoleTabItem[] = [
  { key: 'home', text: '工作台', icon: 'chart-bar', activeIcon: 'chart-bar-filled', url: '/subpackages/admin_pkg/home/home' },
  { key: 'repairs', text: '工单', icon: 'tools', activeIcon: 'tools-filled', url: '/subpackages/admin_pkg/repairs/repairs' },
  { key: 'bills', text: '收费', icon: 'bill', activeIcon: 'bill-filled', url: '/subpackages/admin_pkg/bills/bills' },
  { key: 'shop', text: '商城', icon: 'storefront.svg', activeIcon: 'storefront-active.svg', url: '/subpackages/admin_pkg/shop/shop' },
]

function adminTabs() {
  const keys: Record<string,string> = { repairs: 'repair', bills: 'bill', shop: 'mall' }
  return ADMIN_TABS.filter(item => !keys[item.key] || staffCan(keys[item.key]) || (item.key === 'shop' && staffCan('settle')))
}

Component({
  pageLifetimes: {
    show() { if (this.properties.role === 'admin') this.setData({ tabs: adminTabs() }) },
  },
  properties: {
    serviceStore:Boolean,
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
    activeColor: '#d34f15',
  },
  observers: {
    'role, serviceStore'(val: string) {
      this.setData({
        tabs: val === 'admin' ? adminTabs() : merchantTabs(this.properties.serviceStore || serviceBranch()),
        activeColor: val === 'admin' ? '#2468d8' : '#d34f15',
      })
    },
  },
  lifetimes: {
    attached() {
      const val = this.properties.role
      this.setData({
        tabs: val === 'admin' ? adminTabs() : merchantTabs(this.properties.serviceStore || serviceBranch()),
        activeColor: val === 'admin' ? '#2468d8' : '#d34f15',
      })
    },
  },
  methods: {
    onTap(e: WechatMiniprogram.TouchEvent) {
      const { key, url } = e.currentTarget.dataset
      if (key === this.properties.active) return
      wx.redirectTo({ url })
    },
  },
})
