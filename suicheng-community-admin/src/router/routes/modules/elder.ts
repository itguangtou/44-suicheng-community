import type { RouteRecordRaw } from 'vue-router'
import Layout from '@/layout/index.vue'

const elderRoutes: RouteRecordRaw[] = [
  {
    path: '/elder',
    component: Layout,
    redirect: '/elder/archive',
    children: [
      {
        path: 'archive',
        name: 'ElderArchive',
        component: () => import('@/views/elder/archive.vue'),
        meta: { title: '养老档案管理', group: '居家养老', icon: 'elder', order: 1 },
      },
      {
        path: 'services',
        name: 'ElderServices',
        component: () => import('@/views/elder/services.vue'),
        meta: { title: '服务项目与定价', group: '居家养老', icon: 'clipboard', order: 2 },
      },
      {
        path: 'health',
        name: 'ElderHealth',
        component: () => import('@/views/elder/health.vue'),
        meta: { title: '健康监测与预警', group: '居家养老', icon: 'pulse', badgeKey: 'elderHealth', order: 3 },
      },
      {
        path: 'stats',
        name: 'ElderStats',
        component: () => import('@/views/elder/stats.vue'),
        meta: { title: '养老服务统计', group: '居家养老', icon: 'chart', order: 4 },
      },
    ],
  },
]

export default elderRoutes
