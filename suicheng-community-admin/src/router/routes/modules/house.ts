import type { RouteRecordRaw } from 'vue-router'
import Layout from '@/layout/index.vue'

const houseRoutes: RouteRecordRaw[] = [
  {
    path: '/house',
    component: Layout,
    redirect: '/house/list',
    children: [
      {
        path: 'list',
        name: 'HouseList',
        component: () => import('@/views/house/list.vue'),
        meta: { title: '房屋台账', group: '房屋与业主', icon: 'home', order: 1 },
      },
      {
        path: 'verify',
        name: 'HouseVerify',
        component: () => import('@/views/house/verify.vue'),
        meta: { title: '业主认证审核', group: '房屋与业主', icon: 'verify', badgeKey: 'verify', order: 2 },
      },
    ],
  },
]

export default houseRoutes
