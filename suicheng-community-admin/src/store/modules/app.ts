import { defineStore } from 'pinia'
import { CacheEnum } from '@/enums/cacheEnum'

export const useAppStore = defineStore('app', {
  state: () => ({
    sidebarCollapsed: false,
    communityName: '荷香东苑',
  }),
  actions: {
    toggleSidebar() {
      this.sidebarCollapsed = !this.sidebarCollapsed
    },
    setCommunityName(name: string) {
      this.communityName = name
    },
  },
  persist: {
    key: CacheEnum.APP_CONFIG_KEY,
    storage: import.meta.env.VITE_DEMO === 'true' ? sessionStorage : localStorage,
  },
})
