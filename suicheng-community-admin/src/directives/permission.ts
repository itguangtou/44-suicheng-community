import type { Directive } from 'vue'
import { useUserStore } from '@/store/modules/user'

export const permissionDirective: Directive<HTMLElement, string[]> = {
  mounted(el, binding) {
    const allowedRoles = binding.value
    if (!Array.isArray(allowedRoles) || allowedRoles.length === 0) return
    const userStore = useUserStore()
    if (userStore.role && !allowedRoles.includes(userStore.role)) {
      el.parentNode?.removeChild(el)
    }
  },
}
