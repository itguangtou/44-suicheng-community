import type { App } from 'vue'
import { debounceDirective } from './debounce'
import { lazyDirective } from './lazy'
import { permissionDirective } from './permission'

export function setupDirectives(app: App): void {
  app.directive('auth', permissionDirective)
  app.directive('debounce', debounceDirective)
  app.directive('lazy', lazyDirective)
}
