import { ref, shallowRef, watch } from 'vue'
import { usePagination } from '@/composables/web/usePagination'
import type { PageResult } from '@/types/api'
import { http } from '@/utils/http'

export function useCarePage<T>(url: string, filters: () => object) {
  const { current: page, size: pageSize, total } = usePagination(10)
  const rows = shallowRef<T[]>([])
  const loading = ref(false)
  let applied = filters()
  let version = 0

  async function load() {
    const request = ++version
    loading.value = true
    try {
      const result = await http.get<PageResult<T>>(url, {
        ...applied, current: page.value, size: pageSize.value,
      })
      if (request !== version) return
      total.value = Number(result.total)
      const last = Math.max(1, Math.ceil(total.value / pageSize.value))
      if (page.value > last) page.value = last
      else rows.value = result.records
    } catch {
      if (request === version) {
        rows.value = []
        total.value = 0
      }
    } finally {
      if (request === version) loading.value = false
    }
  }

  function search() {
    applied = filters()
    if (page.value === 1) void load()
    else page.value = 1
  }

  watch([page, pageSize], load, { immediate: true })
  return { page, pageSize, total, rows, loading, search, load }
}
