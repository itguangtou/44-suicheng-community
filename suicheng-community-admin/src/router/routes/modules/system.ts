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
      {
        path: 'roles',
        name: 'SystemRoles',
        component: () => import('@/views/system/roles.vue'),
        meta: { title: '角色权限', group: '数据与系统', icon: 'verify', order: 3 },
      },
    ],
  },
]

export default systemRoutes
