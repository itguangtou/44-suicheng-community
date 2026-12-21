import type { RouteRecordRaw } from 'vue-router'
import Layout from '@/layout/index.vue'

const houseRoutes: RouteRecordRaw[] = [
  {
    path: '/house',
    component: Layout,
    redirect: '/house/community',
    children: [
      {
        path: 'community',
        name: 'HouseCommunity',
        component: () => import('@/views/house/community.vue'),
        meta: { title: '小区管理', group: '房屋与业主', icon: 'building', order: 1 },
      },
      {
        path: 'list',
        name: 'HouseList',
        component: () => import('@/views/house/list.vue'),
        meta: { title: '房屋台账', group: '房屋与业主', icon: 'home', order: 2 },
      },
      {
        path: 'verify',
        name: 'HouseVerify',
        component: () => import('@/views/house/verify.vue'),
        meta: { title: '业主认证审核', group: '房屋与业主', icon: 'verify', badgeKey: 'verify', order: 3 },
      },
    ],
  },
]

export default houseRoutes
