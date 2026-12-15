import { ref } from 'vue'
import { usePagination } from './usePagination'

export function useTable<T = unknown>() {
  const loading = ref(false)
  const list = ref<T[]>([])
  const pagination = usePagination()

  return { loading, list, pagination }
}
