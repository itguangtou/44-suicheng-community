import { computed, shallowReactive, shallowRef } from 'vue'
import { useTablePagination } from './useTablePagination'

// 适用于一次返回完整列表的接口。表单只包含简单值，查询后再更新结果和分页。
export function useFilteredTable<Q extends object, T>(defaults: Q, select: (filters: Q) => T[]) {
  const query = shallowReactive({ ...defaults })
  const applied = shallowRef({ ...defaults })
  const filtered = computed(() => select(applied.value))
  const pagination = useTablePagination(filtered, 10)

  function applyFilters() {
    applied.value = { ...query }
    pagination.resetPage()
  }

  function resetFilters() {
    Object.assign(query, defaults)
    applyFilters()
  }

  return { query, applied, filtered, applyFilters, resetFilters, ...pagination }
}
