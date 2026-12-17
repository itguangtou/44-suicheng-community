import type { RouteRecordRaw } from 'vue-router'
import Layout from '@/layout/index.vue'

const systemRoutes: RouteRecordRaw[] = [
  {
    path: '/system',
    component: Layout,
    redirect: '/system/reports',
    children: [
      {
        path: 'reports',
        name: 'SystemReports',
        component: () => import('@/views/system/reports.vue'),
        meta: { title: '经营报表', group: '数据与系统', icon: 'report', order: 1 },
      },
      {
        path: 'settings',
        name: 'SystemSettings',
        component: () => import('@/views/system/settings.vue'),
        meta: { title: '账号与权限', group: '数据与系统', icon: 'settings', order: 2 },
      },
    ],
  },
]

export default systemRoutes
