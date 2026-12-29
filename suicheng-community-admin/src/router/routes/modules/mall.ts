import type { RouteRecordRaw } from 'vue-router'
import Layout from '@/layout/index.vue'

const mallRoutes: RouteRecordRaw[] = [
  {
    path: '/mall',
    component: Layout,
    redirect: '/mall/merchants',
    children: [
      {
        path: 'stats',
        name: 'MallStats',
        component: () => import('@/views/mall/stats.vue'),
        meta: { title: '商家统计', group: '社区商城', icon: 'chart', order: 1 },
      },
      {
        path: 'applications',
        name: 'MallApplications',
        component: () => import('@/views/mall/ShopApplications.vue'),
        meta: { title: '商家入驻审批', group: '社区商城', icon: 'verify', badgeKey: 'merchants', order: 2 },
      },
      {
        path: 'merchants',
        name: 'MallMerchants',
        component: () => import('@/views/mall/merchants.vue'),
        meta: { title: '商家管理', group: '社区商城', icon: 'store', order: 3 },
      },
      {
        path: 'goods',
        name: 'MallGoods',
        component: () => import('@/views/mall/goods.vue'),
        meta: { title: '商品合规审核', group: '社区商城', icon: 'package', badgeKey: 'goods', order: 4 },
      },
      {
        path: 'orders',
        name: 'MallOrders',
        component: () => import('@/views/mall/orders.vue'),
        meta: { title: '订单与售后仲裁', group: '社区商城', icon: 'bag', badgeKey: 'orders', order: 5 },
      },
      {
        path: 'settlement',
        name: 'MallSettlement',
        component: () => import('@/views/mall/settlement.vue'),
        meta: { title: '结算中心', group: '社区商城', icon: 'wallet', badgeKey: 'settlement', order: 6 },
      },
      {
        path: 'reviews',
        name: 'MallReviews',
        component: () => import('@/views/mall/reviews.vue'),
        meta: { title: '评价管理', group: '社区商城', icon: 'review', order: 7 },
      },
    ],
  },
]

export default mallRoutes
