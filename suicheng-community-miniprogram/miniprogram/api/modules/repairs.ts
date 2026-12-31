import type { RepairItem } from '../../types/entity'
import { request, resolveMediaUrl } from '../request'

export interface Ticket extends RepairItem {
  room: string
  score?: number
  finishPhotos?: string[]
}

export type RepairFilter = 'all' | 'processing' | 'completed'

export interface RepairSummary {
  total: number
  processing: number
  completed: number
}

export interface RepairPage {
  summary: RepairSummary
  rows: Ticket[]
  hasMore: boolean
}

interface Worker { id: string; name: string; skill: string; load: number }

const normalizeTicket = (r: Ticket): Ticket => ({
  ...r,
  photoUrls: (r.photoUrls || []).map(resolveMediaUrl),
  finishPhotos: (r.finishPhotos || []).map(resolveMediaUrl),
})

export const repairsApi = {
  async list(scope: 'desk' | 'mine') {
    const rows = await request<Ticket[]>({ url: '/repairs/' + scope })
    return rows.map(normalizeTicket)
  },
  async page(params: { status?: RepairFilter; page?: number; size?: number } = {}) {
    const res = await request<RepairPage>({
      url: '/repairs/mine/page',
      data: {
        status: params.status || 'all',
        page: params.page || 1,
        size: params.size || 5,
      },
    })
    return { ...res, rows: (res.rows || []).map(normalizeTicket) }
  },
  submit: (data: object) => request<void>({ url: '/repairs/mine', method: 'POST', data, showLoading: true }),
  workers: () => request<Worker[]>({ url: '/repairs/workers' }),
  act: (scope: 'desk' | 'mine', id: string, action: 'urge' | 'assign' | 'finish' | 'rate', data: {workerId?: string; score?: number} = {}) =>
    request<void>({ url: '/repairs/' + scope + '/' + id, method: 'POST', data: { action, ...data }, showLoading: true }),
}
