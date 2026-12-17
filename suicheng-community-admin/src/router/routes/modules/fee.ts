import type { RouteRecordRaw } from 'vue-router'
import Layout from '@/layout/index.vue'

const feeRoutes: RouteRecordRaw[] = [
  {
    path: '/fee',
    component: Layout,
    redirect: '/fee/bills',
    children: [
      {
        path: 'bills',
        name: 'FeeBills',
        component: () => import('@/views/fee/bills.vue'),
        meta: { title: '账单与收缴', group: '物业收费', icon: 'receipt', order: 1 },
      },
      {
        path: 'dunning',
        name: 'FeeDunning',
        component: () => import('@/views/fee/dunning.vue'),
        meta: { title: '催缴与跟进', group: '物业收费', icon: 'bell', order: 2 },
      },
    ],
  },
]

export default feeRoutes
