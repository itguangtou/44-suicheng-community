import type { RouteRecordRaw } from 'vue-router'
import Layout from '@/layout/index.vue'

const feeRoutes: RouteRecordRaw[] = [
  {
    path: '/fee',
    component: Layout,
    redirect: '/fee/bills',
    children: [
      {
        path: 'stats',
        name: 'FeeStats',
        component: () => import('@/views/fee/stats.vue'),
        meta: { title: '账单统计', group: '物业收费', icon: 'report', order: 1 },
      },
      {
        path: 'standards',
        name: 'FeeStandards',
        component: () => import('@/views/fee/standards.vue'),
        meta: { title: '收费项目与标准', group: '物业收费', icon: 'list', order: 2 },
      },
      {
        path: 'bills',
        name: 'FeeBills',
        component: () => import('@/views/fee/bills.vue'),
        meta: { title: '账单与收缴', group: '物业收费', icon: 'receipt', order: 3 },
      },
      {
        path: 'dunning',
        name: 'FeeDunning',
        component: () => import('@/views/fee/dunning.vue'),
        meta: { title: '催缴与跟进', group: '物业收费', icon: 'bell', order: 4 },
      },
    ],
  },
]

export default feeRoutes
