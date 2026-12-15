import type { Router } from 'vue-router'

export function setupPageLoadingGuard(router: Router): void {
  router.afterEach(() => {
    window.scrollTo({ top: 0 })
  })
}
