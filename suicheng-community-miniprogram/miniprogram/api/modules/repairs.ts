import type { RepairItem } from '../../types/entity'
import { request, resolveMediaUrl } from '../request'

export interface Ticket extends RepairItem {
  room: string
  score?: number
  disputed: boolean
  visited: boolean
}
interface Worker { id: string; name: string; skill: string; load: number }
export const repairsApi = {
  async list(scope: 'desk' | 'mine') {
    const rows = await request<Ticket[]>({ url: '/repairs/' + scope })
    return rows.map(r => ({ ...r, photoUrls: (r.photoUrls || []).map(resolveMediaUrl) }))
  },
  submit: (data: object) => request<void>({ url: '/repairs/mine', method: 'POST', data, showLoading: true }),
  workers: () => request<Worker[]>({ url: '/repairs/workers' }),
  act: (scope: 'desk' | 'mine', id: string, action: string, data: object = {}) =>
    request<void>({ url: '/repairs/' + scope + '/' + id, method: 'POST', data: { action, ...data }, showLoading: true }),
}
