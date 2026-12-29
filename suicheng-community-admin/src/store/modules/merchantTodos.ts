import { defineStore } from 'pinia'
import { http } from '@/utils/http'

export const useMerchantTodos = defineStore('merchantTodos', {
  state: () => ({ count: 0, revision: 0 }),
  actions: {
    setCount(count = 0) {
      this.revision++
      this.count = count
    },
    async refresh() {
      const revision = this.revision
      try {
        const result = await http.get<{ merchants?: number }>('/overview')
        if (revision === this.revision) this.setCount(result.merchants)
      } catch {
        // 角标请求失败时不影响菜单和页面加载。
      }
    },
  },
})
