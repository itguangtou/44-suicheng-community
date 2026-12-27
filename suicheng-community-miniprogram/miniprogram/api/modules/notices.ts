import type { NoticeItem } from '../../types/entity'
import { browse, request } from '../request'

export interface NoticeRemindResult {
  id: string
  noticeId: string
  channel: string
  targetHouses: number
  sentCount: number
  skippedCount: number
  operatorName: string
  note: string
  time: string
  simulated: boolean
}

export interface NoticeCategoryItem {
  id: string
  name: string
  sortOrder: number
  enabled: boolean
  isPublic: boolean
  noticeCount: number
}

export const notices = {
  list: () => browse<NoticeItem[]>('/notices'),
  categories: () => browse<NoticeCategoryItem[]>('/notices/categories'),
  save: (data: object) => request<void>({ url: '/notices', method: 'POST', data, showLoading: true }),
  remove: (id: string) => request<void>({ url: '/notices/' + id, method: 'DELETE', showLoading: true }),
  read: (id: string) => request<void>({ url: '/notices/' + id + '/read', method: 'POST' }),
  remind: (id: string, note = '') =>
    request<NoticeRemindResult>({ url: '/notices/' + id + '/remind', method: 'POST', data: { note }, showLoading: true }),
}
