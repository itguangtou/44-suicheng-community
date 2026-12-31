import { request, resolveMediaUrl } from '../request'
import type { Ticket } from './repairs'
import type { Visit } from './care'

export interface WorkerTicket extends Ticket {
  finishPhotos: string[]
  ownerName?: string
  ownerPhone?: string
}

export interface RepairWorkerSummary {
  workerId: string
  name: string
  skill: string
  assigned: number
  serving: number
  monthCompleted: number
  avgScore: string
}

export interface RepairWorkerPage {
  summary: RepairWorkerSummary
  rows: WorkerTicket[]
  hasMore: boolean
}

export interface CareWorkerSummary {
  staffId: string
  name: string
  serviceScope: 'NORMAL' | 'ELDER' | 'BOTH'
  skills: string
  assigned: number
  serving: number
  delivered: number
  monthCompleted: number
}

export interface CareWorkerVisit {
  visit: Visit
  ability?: string
  emergencyName?: string
  emergencyPhone?: string
  partner: boolean
}

export interface CareWorkerPage {
  summary: CareWorkerSummary
  rows: CareWorkerVisit[]
  hasMore: boolean
}

function normalizeRepair(r: WorkerTicket): WorkerTicket {
  return {
    ...r,
    photoUrls: (r.photoUrls || []).map(resolveMediaUrl),
    finishPhotos: (r.finishPhotos || []).map(resolveMediaUrl),
  }
}

function normalizeCareVisit(item: CareWorkerVisit): CareWorkerVisit {
  return {
    ...item,
    visit: {
      ...item.visit,
      coverUrl: item.visit.coverUrl ? resolveMediaUrl(item.visit.coverUrl) : '',
      events: (item.visit.events || []).map((e) => ({
        ...e,
        photo: e.photo ? resolveMediaUrl(e.photo) : '',
      })),
    },
  }
}

export const workerApi = {
  repair: {
    summary: () => request<RepairWorkerSummary>({ url: '/repairs/worker/summary' }),
    async page(params: { status?: 'assigned' | 'serving' | 'completed'; page?: number; size?: number } = {}) {
      const res = await request<RepairWorkerPage>({
        url: '/repairs/worker/page',
        data: { status: params.status || 'assigned', page: params.page || 1, size: params.size || 5 },
      })
      return { ...res, rows: (res.rows || []).map(normalizeRepair) }
    },
    async detail(id: string) {
      return normalizeRepair(await request<WorkerTicket>({ url: '/repairs/worker/' + id }))
    },
    act: (id: string, data: { action: 'arrive' | 'finish'; note?: string; finishPhotos?: string[] }) =>
      request<void>({ url: '/repairs/worker/' + id, method: 'POST', data, showLoading: true }),
  },
  care: {
    summary: () => request<CareWorkerSummary>({ url: '/care/worker/summary' }),
    async page(params: {
      scope?: 'all' | 'NORMAL' | 'ELDER'
      status?: 'assigned' | 'serving' | 'delivered' | 'completed'
      page?: number
      size?: number
    } = {}) {
      const res = await request<CareWorkerPage>({
        url: '/care/worker/page',
        data: {
          scope: params.scope || 'all',
          status: params.status || 'assigned',
          page: params.page || 1,
          size: params.size || 5,
        },
      })
      return { ...res, rows: (res.rows || []).map(normalizeCareVisit) }
    },
    async detail(id: string) {
      return normalizeCareVisit(await request<CareWorkerVisit>({ url: '/care/worker/' + id }))
    },
    act: (id: string, data: { action: 'start' | 'progress' | 'finish' | 'abort'; note?: string; photo?: string }) =>
      request<void>({ url: '/care/worker/' + id, method: 'POST', data, showLoading: true }),
  },
}
