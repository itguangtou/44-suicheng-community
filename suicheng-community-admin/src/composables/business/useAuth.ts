import { computed } from 'vue'
import { useUserStore } from '@/store/modules/user'

export function useAuth() {
  const userStore = useUserStore()
  const isLoggedIn = computed(() => userStore.isLoggedIn)
  const hasRole = (roles: string[]) => roles.includes(userStore.role)
  return { isLoggedIn, hasRole }
}
