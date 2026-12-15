import { computed } from 'vue'
import { useWindowSize } from './useWindowSize'

export function useMobile(breakpoint = 768) {
  const { width } = useWindowSize()
  const isMobile = computed(() => width.value < breakpoint)
  return { isMobile }
}
