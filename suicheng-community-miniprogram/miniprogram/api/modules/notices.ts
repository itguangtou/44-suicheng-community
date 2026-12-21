import type { NoticeItem } from '../../types/entity'
import { request } from '../request'
export const notices = {
  list: () => request<NoticeItem[]>({ url: '/notices' }),
  save: (data: object) => request<void>({ url: '/notices', method: 'POST', data }),
  read: (id: string) => request<void>({ url: '/notices/' + id + '/read', method: 'POST' }),
}
