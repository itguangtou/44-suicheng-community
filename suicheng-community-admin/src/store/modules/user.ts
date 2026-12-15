import { defineStore } from 'pinia'
import { CacheEnum } from '@/enums/cacheEnum'
import type { RoleType } from '@/enums/roleEnum'

export interface AdminUserInfo {
  id: string
  name: string
  role: RoleType
  roleLabel: string
  phone?: string
}

export const useUserStore = defineStore('user', {
  state: () => ({
    token: '',
    userInfo: null as AdminUserInfo | null,
  }),
  getters: {
    isLoggedIn: (state) => Boolean(state.token),
    role: (state) => state.userInfo?.role || '',
  },
  actions: {
    setToken(token: string) {
      this.token = token
    },
    setUserInfo(info: AdminUserInfo) {
      this.userInfo = info
    },
    logout() {
      this.token = ''
      this.userInfo = null
    },
  },
  persist: {
    key: CacheEnum.USER_INFO_KEY,
    storage: localStorage,
  },
})
