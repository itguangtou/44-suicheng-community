import { ref } from 'vue'

export function usePagination(defaultSize = 10) {
  const current = ref(1)
  const size = ref(defaultSize)
  const total = ref(0)

  const resetPage = () => {
    current.value = 1
  }

  return { current, size, total, resetPage }
}
