import { http } from '@/utils/http'
import type { PageData } from './house'

export interface CommunityVo {
  id: number | string
  name: string
  address: string
  managerName: string
  managerPhone: string
  serviceTime: string
  status: 'enabled' | 'disabled'
  enabled: boolean
  remark: string
  createdAt?: string
  houseCount?: number
}

export const communityApi = {
  listEnabled() {
    return http.get<CommunityVo[]>('/community/list')
  },
  pageCommunities(params: Record<string, unknown>) {
    return http.get<PageData<CommunityVo>>('/community/page', params)
  },
  createCommunity(data: Record<string, unknown>) {
    return http.post<CommunityVo>('/community', data)
  },
  updateCommunity(data: Record<string, unknown>) {
    return http.put<CommunityVo>('/community', data)
  },
  deleteCommunity(id: number | string) {
    return http.delete(`/community/${id}`)
  },
}
