import { computed, ref, watch, type Ref } from 'vue'

export function useTablePagination<T>(source: Ref<T[]>, defaultPageSize = 8) {
  const page = ref(1)
  const pageSize = ref(defaultPageSize)

  const total = computed(() => source.value.length)

  const list = computed(() => {
    const start = (page.value - 1) * pageSize.value
    return source.value.slice(start, start + pageSize.value)
  })

  watch(total, (val) => {
    const maxPage = Math.max(1, Math.ceil(val / pageSize.value))
    if (page.value > maxPage) {
      page.value = maxPage
    }
  })

  function resetPage() {
    page.value = 1
  }

  return {
    page,
    pageSize,
    total,
    list,
    resetPage,
  }
}
