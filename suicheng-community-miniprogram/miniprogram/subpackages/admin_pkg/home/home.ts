import { request } from '../../../api/request'
import { userStore } from '../../../store/userStore'
const yuan=(amount:number)=>(amount/100).toFixed(2)
import { navigateTo } from '../../../utils/router'

const empty = {
  community:'',operator:'',role:'',todayOrders:0,todayGmv:0,feeRate:0,unpaidAmount:0,unpaidCount:0,
  pendingVerify:0,pendingRepairs:0,arbitrating:0,pendingSettleCount:0,pendingSettle:0,
  pending:0,serving:0,delivered:0,alertsTodo:0,
}
const QUICK_ENTRIES = [
  { name: '工单派单', icon: 'tools', url: '/subpackages/admin_pkg/repairs/repairs' },
  { name: '费用催缴', icon: 'bill', url: '/subpackages/admin_pkg/bills/bills' },
  { name: '房屋审核', icon: 'verify', url: '/subpackages/admin_pkg/verify/verify' },
  { name: '商户治理', icon: 'store', url: '/subpackages/admin_pkg/shop/shop' },
  { name: '公告发布', icon: 'notification', url: '/subpackages/admin_pkg/notices/notices' },
  { name: '营销管理', icon: 'coupon', url: '/subpackages/admin_pkg/marketing/marketing' },
  { name: '养老调度', icon: 'heart', url: '/subpackages/admin_pkg/elder/elder' },
  { name: '订单仲裁', icon: 'error-circle', url: '/subpackages/admin_pkg/shop/shop?tab=orders' },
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
    quick: QUICK_ENTRIES,
  },

  onShow() {
    this.refresh()
  },

  async refresh() {
    this.setData({ busy:true, failed:false })
    const result=await request<Partial<typeof empty>>({url:'/overview'}).catch(()=>null)
    if (!result) { this.setData({failed:true,busy:false}); return }
    const ov={...empty,...result,community:userStore.communityName,operator:userStore.userInfo?.name||'',role:userStore.userInfo?.roleLabel||'物业'}
    const elder={pending:ov.pending,delivered:ov.delivered,alertsTodo:ov.alertsTodo}
    const totalTodos = ov.pendingRepairs + ov.pendingVerify + ov.arbitrating + ov.pendingSettleCount
    this.setData({
      ov,
      elder,
      elderServing:ov.serving, busy:false,
      gmvText: yuan(ov.todayGmv),
      unpaidText: yuan(ov.unpaidAmount),
      settleText: yuan(ov.pendingSettle),
      todoSummary: totalTodos > 0 ? `共 ${totalTodos} 项待处理` : '全部已处理',
      todos: [
        { key: 'repair', name: '待派工单', icon: '/assets/icons/admin_repair.png', num: ov.pendingRepairs, url: '/subpackages/admin_pkg/repairs/repairs' },
        { key: 'verify', name: '房屋审核', icon: '/assets/icons/admin_verify.png', num: ov.pendingVerify, url: '/subpackages/admin_pkg/verify/verify' },
        { key: 'arb', name: '售后仲裁', icon: '/assets/icons/admin_arb.png', num: ov.arbitrating, url: '/subpackages/admin_pkg/shop/shop?tab=orders' },
        { key: 'settle', name: '待分账', icon: '/assets/icons/admin_settle.png', num: ov.pendingSettleCount, url: '/subpackages/admin_pkg/shop/shop?tab=settle' },
      ],
    })
  },

  goTodo(e: WechatMiniprogram.BaseEvent) {
    navigateTo(String(e.currentTarget.dataset.url))
  },

  goElder() {
    navigateTo('/subpackages/admin_pkg/elder/elder')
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
