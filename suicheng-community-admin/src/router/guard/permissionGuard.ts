import type { Router } from 'vue-router'

export function setupPermissionGuard(router: Router): void {
  router.beforeEach((to, _from, next) => {
    if (to.meta.title) {
      document.title = `${to.meta.title} - ${import.meta.env.VITE_APP_TITLE}`
    }
    next()
  })
}
