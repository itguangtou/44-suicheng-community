import type { Router } from 'vue-router'
import { useUserStore } from '@/store/modules/user'

const WHITE_LIST = ['/login', '/403', '/404']

export function setupPermissionGuard(router: Router): void {
  router.beforeEach((to, _from, next) => {
    if (to.meta.title) {
      document.title = `${to.meta.title} - ${import.meta.env.VITE_APP_TITLE}`
    }
    const userStore = useUserStore()
    if (!userStore.isLoggedIn) {
      if (WHITE_LIST.includes(to.path)) {
        next()
      } else {
        next({ path: '/login', replace: true })
      }
      return
    }
    if (to.path === '/login') {
      next({ path: '/dashboard', replace: true })
      return
    }
    next()
  })
}
