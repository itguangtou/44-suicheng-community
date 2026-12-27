import { http } from '@/utils/http'
import { useUserStore } from '@/store/modules/user'
import { useAppStore } from '@/store/modules/app'
import { authApi } from './auth'

export interface Choice { key: string; label: string; type: 'MP' | 'PC' }
export interface DemoSession {
  batch: string
  label: string
  role: string
  choices: Choice[]
  expires: string
}
export interface Ticket extends DemoSession { token: string }
export const demoEnabled = import.meta.env.VITE_DEMO === 'true'

export async function enterDemo({ token, ...info }: Ticket) {
  const store = useUserStore()
  store.logout()
  store.setToken(token)
  try {
    const { sysUser, permKeys } = await authApi.getMe()
    store.demo = info
    store.setUserInfo({ id: String(sysUser.id), name: sysUser.realName, role: sysUser.roleCode,
      roleLabel: sysUser.roleLabel, phone: sysUser.phone, permKeys })
    store.setPermKeys(permKeys || [])
    useAppStore().setCommunityName(Number(sysUser.communityId) === 2 ? '演示西苑' : '荷香东苑')
    location.replace('/dashboard')
  } catch (error) {
    store.logout()
    location.replace('/login')
    throw error
  }
}
export async function changeDemo(role: string) {
  if (!demoEnabled || role === useUserStore().demo?.role) return
  await enterDemo(await http.post<Ticket>('/demo/switch', {role}))
}
export async function exitDemo(settings = false) {
  try { await http.post('/demo/logout', {}) }
  finally {
    useUserStore().logout()
    location.replace(settings ? '/login?manage=1' : '/login')
  }
}
