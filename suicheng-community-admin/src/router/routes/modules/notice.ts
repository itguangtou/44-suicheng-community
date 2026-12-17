import type { RouteRecordRaw } from 'vue-router'
import Layout from '@/layout/index.vue'

const noticeRoutes: RouteRecordRaw[] = [
  {
    path: '/notice',
    component: Layout,
    redirect: '/notice/list',
    children: [
      {
        path: 'list',
        name: 'NoticeList',
        component: () => import('@/views/notice/list.vue'),
        meta: { title: '公告管理', group: '内容运营', icon: 'megaphone', order: 1 },
      },
    ],
  },
]

export default noticeRoutes
