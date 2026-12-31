import { forShop } from './branch'
import { browse, request, resolveMediaUrl } from '../request'
import { userStore } from '../../store/userStore'
import type { GoodsItem } from '../../types/entity'

export interface Product extends Omit<GoodsItem, 'status'> {
  status: 'pending' | 'rejected' | 'on' | 'off'
  images?: string[]
  reason: string
  shop: string
}

export const catalog = {
  rows: [] as Product[],
  async load() {
    const token = userStore.token
    this.rows = []
    const rows = await browse<Product[]>('/catalog/products')
    if (token !== userStore.token) return []
    this.rows = rows.map(p => ({ ...p, cover: resolveMediaUrl(p.cover), images: p.images?.map(resolveMediaUrl), icon: 'shop' }))
    return this.rows
  },
  mine: () => request<Product[]>({ url: forShop('/catalog/mine') }),
  save: (data: object) => request<void>({ url: forShop('/catalog/mine'), method: 'POST', data, showLoading: true }),
  change: (id: string, target: string) => request<void>({ url: forShop('/catalog/mine/' + id + '/' + target), method: 'PUT' }),
}
