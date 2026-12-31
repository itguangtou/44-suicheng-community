import type { RouteRecordRaw } from 'vue-router'
import Layout from '@/layout/index.vue'

const repairRoutes: RouteRecordRaw[] = [
  {
    path: '/repair',
    component: Layout,
    redirect: '/repair/list',
    children: [
      {
        path: 'stats',
        name: 'RepairStats',
        component: () => import('@/views/repair/stats.vue'),
        meta: { title: '工单统计', group: '工程服务', icon: 'chart', order: 1 },
      },
      {
        path: 'list',
        name: 'RepairList',
        component: () => import('@/views/repair/list.vue'),
        meta: { title: '工单调度', group: '工程服务', icon: 'wrench', badgeKey: 'repairs', order: 2 },
      },
      {
        path: 'workers',
        name: 'RepairWorkers',
        component: () => import('@/views/repair/workers.vue'),
        meta: { title: '维修人员管理', group: '工程服务', icon: 'users', order: 3 },
      },
    ],
  },
]

export default repairRoutes
