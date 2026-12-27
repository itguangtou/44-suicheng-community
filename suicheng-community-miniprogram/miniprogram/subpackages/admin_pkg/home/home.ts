import { staffCan } from '../../../utils/staff'
import { authApi } from '../../../api/modules/auth'
import { request } from '../../../api/request'
import { userStore } from '../../../store/userStore'
const yuan=(amount:number)=>(amount/100).toFixed(2)
import { navigateTo } from '../../../utils/router'

const empty = {
  community:'',operator:'',role:'',todayOrders:0,todayGmv:0,feeRate:0,unpaidAmount:0,unpaidCount:0,
  pendingVerify:0,pendingRepairs:0,arbitrating:0,pendingSettleCount:0,pendingSettle:0,settleShops:0,settleNet:0,missingContract:0,
  pending:0,serving:0,delivered:0,alertsTodo:0,
}
const QUICK_ENTRIES = [
  { permission: 'repair', name: '工单派单', icon: '/subpackages/admin_pkg/art/tools.svg', url: '/subpackages/admin_pkg/repairs/repairs' },
  { permission: 'bill', name: '费用催缴', icon: '/subpackages/admin_pkg/art/bill.svg', url: '/subpackages/admin_pkg/bills/bills' },
  { permission: 'verify', name: '房屋审核', icon: '/subpackages/admin_pkg/art/verify.svg', url: '/subpackages/admin_pkg/verify/verify' },
  { permission: 'mall', name: '商家审核', icon: '/subpackages/admin_pkg/art/store.svg', url: '/subpackages/admin_pkg/shop/shop' },
  { permission: 'notice', name: '公告发布', icon: '/subpackages/admin_pkg/art/notification.svg', url: '/subpackages/admin_pkg/notices/notices' },
  { permission: 'marketing', name: '营销管理', icon: '/subpackages/admin_pkg/art/coupon.svg', url: '/subpackages/admin_pkg/marketing/marketing' },
  { permission: 'elder', name: '养老调度', icon: '/subpackages/admin_pkg/art/heart.svg', url: '/subpackages/admin_pkg/elder/elder' },
  { permission: 'mall', name: '订单仲裁', icon: '/subpackages/admin_pkg/art/error-circle.svg', url: '/subpackages/admin_pkg/shop/shop?tab=orders' },
  { permission: 'settle', name: '结算中心', icon: '/subpackages/admin_pkg/art/settle.svg', url: '/subpackages/admin_pkg/shop/shop?tab=settle' },
  { permission: 'mall', name: '评价治理', icon: '/subpackages/admin_pkg/art/reviews.svg', url: '/subpackages/admin_pkg/shop/shop?tab=review' },
]

Page({
  data: {
    ov: empty, busy:true, failed:false,
    elder: {pending:0, delivered:0, alertsTodo:0},
    elderServing: 0,
    gmvText: '0.00',
    unpaidText: '0.00',
    settleText: '0.00',
    todoSummary: '',
    todos: [] as Array<{ key: string; name: string; icon: string; num: number; url: string }>,
    quick: QUICK_ENTRIES, canBill:false, canMall:false, canElder:false, canSettle:false,
  },

  onShow() {
    this.refresh()
  },

  async refresh() {
    this.setData({ busy:true, failed:false })
    const user = await authApi.getMe().catch(() => null)
    if (!user?.staffRole) { this.setData({failed:true,busy:false}); return }
    this.setData({
      quick: QUICK_ENTRIES.filter(item => staffCan(item.permission)),
      canBill: staffCan('bill'), canMall: staffCan('mall'), canElder: staffCan('elder'), canSettle: staffCan('settle'),
    })
    const result=await request<Partial<typeof empty>>({url:'/overview'}).catch(()=>null)
    if (!result) { this.setData({failed:true,busy:false}); return }
    const ov={...empty,...result,community:userStore.communityName,operator:userStore.userInfo?.name||'',role:user.staffLabel||'物业'}
    const elder={pending:ov.pending,delivered:ov.delivered,alertsTodo:ov.alertsTodo}
    const totalTodos = ov.pendingRepairs + ov.pendingVerify + ov.arbitrating + ov.settleShops
    this.setData({
      ov,
      elder,
      elderServing:ov.serving, busy:false,
      gmvText: yuan(ov.todayGmv),
      unpaidText: yuan(ov.unpaidAmount),
      settleText: ov.missingContract ? "—" : yuan(ov.settleNet),
      todoSummary: totalTodos > 0 ? `共 ${totalTodos} 项待处理` : '全部已处理',
      todos: [
        { key: 'repair', name: '待派单工单', icon: '/subpackages/admin_pkg/art/repair.svg', num: ov.pendingRepairs, url: '/subpackages/admin_pkg/repairs/repairs' },
        { key: 'verify', name: '待审认证', icon: '/subpackages/admin_pkg/art/verify.svg', num: ov.pendingVerify, url: '/subpackages/admin_pkg/verify/verify' },
        { key: 'arb', name: '售后待仲裁', icon: '/subpackages/admin_pkg/art/arb.svg', num: ov.arbitrating, url: '/subpackages/admin_pkg/shop/shop?tab=orders&pending=1' },
        { key: 'settle', name: '待确认分账', icon: '/subpackages/admin_pkg/art/settle.svg', num: ov.settleShops, url: '/subpackages/admin_pkg/shop/shop?tab=settle' },
      ].filter(item => staffCan(item.key === 'arb' ? 'mall' : item.key)),
    })
  },

  goTodo(e: WechatMiniprogram.BaseEvent) {
    navigateTo(String(e.currentTarget.dataset.url))
  },

  goElder() {
    navigateTo('/subpackages/admin_pkg/elder/elder')
  },

  switchIdentity() {
    this.selectComponent('#identities')?.open()
  },

  showRule() {
    wx.showModal({
      title: '物业移动端工作台说明',
      content: '支持现场快速处理报修派单、账单催缴、房屋认证核验、社区商城审核仲裁、发券活动与居家养老服务调度。',
      showCancel: false,
      confirmText: '知道了',
    })
  },
})
