import 'vue-router'

declare module 'vue-router' {
  interface RouteMeta {
    title?: string
    icon?: string
    auth?: string[]
    hidden?: boolean
    group?: string
  }
}
