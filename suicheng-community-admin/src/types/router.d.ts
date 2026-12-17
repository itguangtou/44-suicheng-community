import 'vue-router'

declare module 'vue-router' {
  interface RouteMeta {
    title?: string
    icon?: string
    auth?: string[]
    hidden?: boolean
    group?: string
    badgeKey?: 'verify' | 'repairs' | 'merchants' | 'goods' | 'orders' | 'settlement' | 'elderHealth'
    order?: number
  }
}
