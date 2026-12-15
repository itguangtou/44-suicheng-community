import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { setupPageLoadingGuard } from './guard/pageLoadingGuard'
import { setupPermissionGuard } from './guard/permissionGuard'
import { basicRoutes } from './routes/basic'

const moduleFiles = import.meta.glob<{ default: RouteRecordRaw[] }>('./routes/modules/*.ts', { eager: true })
const moduleRoutes: RouteRecordRaw[] = Object.values(moduleFiles).flatMap((m) => m.default || [])

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [...moduleRoutes, ...basicRoutes],
})

setupPermissionGuard(router)
setupPageLoadingGuard(router)

export default router
