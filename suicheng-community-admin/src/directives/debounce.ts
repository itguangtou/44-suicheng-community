import type { Directive } from 'vue'

export const debounceDirective: Directive<HTMLElement, () => void> = {
  mounted(el, binding) {
    let timer: ReturnType<typeof setTimeout> | null = null
    el.addEventListener('click', () => {
      if (timer) clearTimeout(timer)
      timer = setTimeout(() => {
        if (typeof binding.value === 'function') {
          binding.value()
        }
      }, 300)
    })
  },
}
