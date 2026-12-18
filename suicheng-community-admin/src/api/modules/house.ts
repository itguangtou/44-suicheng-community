import { http } from '@/utils/http'

export interface PageData<T> {
  total: number
  current: number
  size: number
  records: T[]
}

export const houseApi = {
  pageHouses(params: Record<string, unknown>) {
    return http.get<PageData<Record<string, unknown>>>('/house/page', params)
  },
  getKpi(communityId = 1) {
    return http.get<Record<string, number>>('/house/kpi', { communityId })
  },
  getDetail(id: number | string) {
    return http.get<Record<string, unknown>>(`/house/${id}`)
  },
  createHouse(data: Record<string, unknown>) {
    return http.post('/house', data)
  },
  updateHouse(data: Record<string, unknown>) {
    return http.put('/house', data)
  },
  pageVerify(params: Record<string, unknown>) {
    return http.get<PageData<Record<string, unknown>>>('/house-member/page', params)
  },
  approveVerify(id: number | string, validUntil?: string) {
    return http.put(`/house-member/approve/${id}`, validUntil ? { validUntil } : {})
  },
  rejectVerify(id: number | string, rejectReason: string) {
    return http.put(`/house-member/reject/${id}`, { rejectReason })
  },
}
