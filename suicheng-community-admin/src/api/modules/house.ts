import { http } from '@/utils/http'

export interface PageData<T> {
  total: number
  current: number
  size: number
  records: T[]
}

export interface HouseMemberVo {
  id: number | string
  communityId: number
  houseId: number | string
  userId?: number | string
  name: string
  phone: string
  relation: '本人' | '配偶' | '子女' | '租户' | '监护家属'
  certInfo: string
  certUrls?: string
  isMain: boolean
  authStatus: 'unverified' | 'pending' | 'approved' | 'rejected'
  validUntil?: string
  rejectReason?: string
  auditRemark?: string
  authPerms?: string
  auditorId?: number | string
  auditorName?: string
  auditTime?: string
  createdAt?: string
  fullRoom?: string
  area?: number
}

export interface HouseVo {
  id: number | string
  communityId: number
  communityName: string
  building: string
  unit: string
  roomNo: string
  fullRoom: string
  area: number
  houseType: '业主' | '家属' | '租户' | '商铺'
  ownerName: string
  ownerPhone: string
  authStatus: 'unverified' | 'pending' | 'approved' | 'rejected'
  arrearsFen: number
  members?: HouseMemberVo[]
}

export interface HouseKpiVo {
  totalCount: number
  approvedCount: number
  unverifiedCount: number
  totalArrearsFen: number
}

export interface HouseImportReport {
  total: number
  successCount: number
  skipCount: number
  failCount: number
  errors: string[]
}

export interface HouseAuditLogVo {
  id: number | string
  memberId: number | string
  houseId: number | string
  userId?: number | string
  action: 'SUBMIT' | 'RESUBMIT' | 'WITHDRAW' | 'DELETE' | 'APPROVE' | 'REJECT'
  fromStatus?: string
  toStatus?: string
  operatorType: 'MP' | 'PC'
  operatorId?: number | string
  operatorName: string
  remark?: string
  createdAt: string
}

export const houseApi = {
  pageHouses(params: Record<string, unknown>) {
    return http.get<PageData<HouseVo>>('/house/page', params)
  },
  getTree(communityId = 1) {
    return http.get<Array<Record<string, unknown>>>('/house/tree', { communityId })
  },
  getKpi(communityId = 1) {
    return http.get<HouseKpiVo>('/house/kpi', { communityId })
  },
  getDetail(id: number | string) {
    return http.get<HouseVo>(`/house/${id}`)
  },
  createHouse(data: Record<string, unknown>) {
    return http.post<HouseVo>('/house', data)
  },
  updateHouse(data: Record<string, unknown>) {
    return http.put<HouseVo>('/house', data)
  },
  downloadImportTemplate() {
    return http.get<Blob>('/house/import-template', undefined, { responseType: 'blob' })
  },
  importExcel(file: File, communityId = 1) {
    const formData = new FormData()
    formData.append('file', file)
    return http.post<HouseImportReport>(`/house/import?communityId=${communityId}`, formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
    })
  },
  pageVerify(params: Record<string, unknown>) {
    return http.get<PageData<HouseMemberVo>>('/house-member/page', params)
  },
  approveVerify(id: number | string, payload?: { validUntil?: string; auditRemark?: string } | string) {
    if (typeof payload === 'string') {
      return http.put(`/house-member/approve/${id}`, { validUntil: payload })
    }
    return http.put(`/house-member/approve/${id}`, payload || {})
  },
  rejectVerify(id: number | string, rejectReason: string) {
    return http.put(`/house-member/reject/${id}`, { rejectReason, auditRemark: rejectReason })
  },
  updateMemberPerms(id: number | string, authPerms: string) {
    return http.put(`/house-member/perms/${id}`, { authPerms })
  },
  getAuditLogs(id: number | string) {
    return http.get<HouseAuditLogVo[]>(`/house-member/${id}/logs`)
  },
}
