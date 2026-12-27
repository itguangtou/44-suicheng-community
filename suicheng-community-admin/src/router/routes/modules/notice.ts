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
      {
        path: 'categories',
        name: 'NoticeCategories',
        component: () => import('@/views/notice/categories.vue'),
        meta: { title: '公告分类', group: '内容运营', icon: 'list', order: 2 },
      },
    ],
  },
]

export default noticeRoutes
