import { defineStore } from 'pinia'
import type { RouteRecordRaw } from 'vue-router'

export const usePermissionStore = defineStore('permission', {
  state: () => ({
    routes: [] as RouteRecordRaw[],
    badges: {
      verify: 0,
      repairs: 0,
      merchants: 0,
      orders: 0,
      elderHealth: 0,
    },
  }),
  actions: {
    setRoutes(routes: RouteRecordRaw[]) {
      this.routes = routes
    },
    setBadges(partial: Partial<typeof this.badges>) {
      this.badges = { ...this.badges, ...partial }
    },
  },
})
