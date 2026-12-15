import type { App } from 'vue'
import { setupCustomComponents } from './custom'
import { setupElement } from './element'

export function setupPlugins(app: App): void {
  setupElement(app)
  setupCustomComponents(app)
}
