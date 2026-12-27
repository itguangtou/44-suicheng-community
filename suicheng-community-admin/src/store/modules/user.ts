import { defineStore } from 'pinia'
import { CacheEnum } from '@/enums/cacheEnum'
import type { RoleType } from '@/enums/roleEnum'

import type { DemoSession } from '@/api/modules/demo'

export interface AdminUserInfo {
  id: string
  name: string
  role: RoleType
  roleLabel: string
  phone?: string
  permKeys?: string[]
}

export const useUserStore = defineStore('user', {
  state: () => ({
    token: '',
    demo: null as DemoSession | null,
    userInfo: null as AdminUserInfo | null,
    permKeys: [] as string[],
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
    setPermKeys(permKeys: string[]) {
      this.permKeys = permKeys
    },
    logout() {
      this.token = ''
      this.demo = null
      this.userInfo = null
      this.permKeys = []
    },
  },
  persist: {
    key: CacheEnum.USER_INFO_KEY,
    storage: import.meta.env.VITE_DEMO === 'true' ? sessionStorage : localStorage,
  },
})
