import { request, resolveMediaUrl } from '../request'
import { userStore } from '../../store/userStore'
import type { GoodsItem } from '../../types/entity'

export interface Product extends Omit<GoodsItem, 'status'> {
  status: 'pending' | 'rejected' | 'on' | 'off'
  reason: string
  shop: string
}

export const catalog = {
  rows: [] as Product[],
  async load() {
    const token = userStore.token
    this.rows = []
    if (!token) return []
    const rows = await request<Product[]>({ url: '/catalog/products' })
    if (token !== userStore.token) return []
    this.rows = rows.map(p => ({ ...p, cover: resolveMediaUrl(p.cover), icon: 'shop' }))
    return this.rows
  },
  mine: () => request<Product[]>({ url: '/catalog/mine' }),
  save: (data: object) => request<void>({ url: '/catalog/mine', method: 'POST', data, showLoading: true }),
  change: (id: string, target: string) => request<void>({ url: '/catalog/mine/' + id + '/' + target, method: 'PUT' }),
}
