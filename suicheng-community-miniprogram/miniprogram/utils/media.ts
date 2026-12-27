import { API_CONFIG } from '../api/config'

import { userStore } from '../store/userStore'

// 数据库和预设图均使用相对路径，切换环境时不沿用缓存中的旧域名。
export function resolveMediaUrl(path?: string): string {
  if (!path) return ''
  const origin = (userStore.demo ? API_CONFIG.demoBaseUrl : API_CONFIG.baseUrl).replace(/\/api\/?$/, '')
  const value = path
    .replace(/^https?:\/\/[^/]+(?=\/api\/uploads\/(goods|banners|care|services)\/)/, '')
    .replace(/^\/assets\/images\/(goods_|svc_|care_|recommend_|banner_|elder_)/, (_, prefix: string) => {
      const folder = prefix === 'goods_' ? 'goods' : prefix === 'svc_' ? 'services'
        : prefix === 'care_' || prefix === 'recommend_' ? 'care' : 'banners'
      return '/api/uploads/' + folder + '/' + prefix
    })
  if (/^(https?:|wxfile:|data:|\/assets\/)/.test(value)) return value
  return value.startsWith('/') ? origin + value : origin + '/' + value
}
