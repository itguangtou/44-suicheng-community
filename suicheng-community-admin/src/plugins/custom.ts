import type { App } from 'vue'
import SvgIcon from '@/components/common/SvgIcon.vue'

export function setupCustomComponents(app: App): void {
  app.component('SvgIcon', SvgIcon)
}
