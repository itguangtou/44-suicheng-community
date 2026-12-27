import { userStore } from '../store/userStore'

export function staffCan(key: string) {
  const user = userStore.userInfo
  if (!user?.staffRole) return false
  if (key === 'marketing') return ['manager','operator','service'].includes(user.staffRole)
  return user.staffRole === 'manager' || !!user.staffPermissions?.includes(key)
}
