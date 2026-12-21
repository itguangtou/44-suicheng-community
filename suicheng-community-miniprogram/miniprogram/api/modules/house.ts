import { userStore } from '../../store/userStore'
import { API_CONFIG } from '../config'
import { request } from '../request'

export interface PageResult<T> {
  total: number
  current: number
  size: number
  records: T[]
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
  houseType: string
  ownerName: string
  ownerPhone: string
  authStatus: 'unverified' | 'pending' | 'approved' | 'rejected'
  arrearsFen: number
  isMain?: boolean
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
  auditorName?: string
  auditTime?: string
  createdAt?: string
  fullRoom?: string
  area?: number
}

export interface HousePageQuery {
  communityId?: number | string
  building?: string
  keyword?: string
  current?: number
  size?: number
}

export interface HouseTreeRoom {
  id: number | string
  roomNo: string
  fullRoom: string
  area: number
}

export interface HouseTreeUnit {
  unit: string
  rooms: HouseTreeRoom[]
}

export interface HouseTreeBuilding {
  building: string
  units: HouseTreeUnit[]
}

export interface HouseVerifyApplyPayload {
  communityId?: number | string
  houseId?: number | string
  name: string
  phone: string
  relation: '本人' | '配偶' | '子女' | '租户' | '监护家属'
  certInfo?: string
  certUrls?: string
  isMain?: boolean
  authPerms?: string
  building?: string
  unit?: string
  roomNo?: string
  area?: number
}

export const houseApi = {
  listCommunities() {
    return request<Array<{ id: number | string; name: string }>>({
      url: '/community/list',
      method: 'GET',
      silent: true,
    })
  },

  getHouseTree(communityId?: number | string) {
    return request<HouseTreeBuilding[]>({
      url: '/house/tree',
      method: 'GET',
      data: { communityId: communityId || userStore.communityId || 1 },
    })
  },

  pageHouses(query: HousePageQuery = {}) {
    return request<PageResult<HouseVo>>({
      url: '/house/page',
      method: 'GET',
      data: {
        communityId: query.communityId || userStore.communityId || 1,
        ...query,
      },
    })
  },

  listMyHouses() {
    return request<HouseVo[]>({ url: '/house/my', method: 'GET', silent: true })
  },

  applyHouseMember(payload: HouseVerifyApplyPayload) {
    return request<HouseMemberVo>({
      url: '/house-member/apply',
      method: 'POST',
      data: {
        communityId: userStore.communityId || 1,
        ...payload,
      },
      showLoading: true,
    })
  },

  resubmitHouseMember(memberId: number | string, payload: HouseVerifyApplyPayload) {
    return request<HouseMemberVo>({
      url: `/house-member/resubmit/${memberId}`,
      method: 'PUT',
      data: {
        communityId: userStore.communityId || 1,
        ...payload,
      },
      showLoading: true,
    })
  },

  removeHouseMember(memberId: number | string) {
    return request<void>({
      url: `/house-member/${memberId}`,
      method: 'DELETE',
      showLoading: true,
    })
  },

  listMyMembers() {
    return request<HouseMemberVo[]>({ url: '/house-member/my', method: 'GET' })
  },

  setMainHouse(memberId: number | string) {
    return request<void>({ url: `/house-member/main/${memberId}`, method: 'PUT', showLoading: true })
  },

  updateFamilyPerms(memberId: number | string, authPerms: string) {
    return request<void>({
      url: `/house-member/perms/${memberId}`,
      method: 'PUT',
      data: { authPerms },
      showLoading: true,
    })
  },

  pageVerify(params: Record<string, unknown>) {
    return request<PageResult<HouseMemberVo>>({
      url: '/property/verification/page',
      method: 'GET',
      data: {
        communityId: userStore.communityId || 1,
        ...params,
      },
    })
  },

  approveVerify(memberId: number | string, validUntil?: string) {
    return request<void>({
      url: `/property/verification/approve/${memberId}`,
      method: 'PUT',
      data: validUntil ? { validUntil } : {},
      showLoading: true,
    })
  },

  rejectVerify(memberId: number | string, rejectReason: string) {
    return request<void>({
      url: `/property/verification/reject/${memberId}`,
      method: 'PUT',
      data: { rejectReason },
      showLoading: true,
    })
  },

  uploadImage(filePath: string): Promise<{ url: string; filename: string }> {
    return new Promise((resolve, reject) => {
      wx.uploadFile({
        url: `${API_CONFIG.baseUrl}/common/upload`,
        filePath,
        name: 'file',
        header: userStore.token
          ? { [API_CONFIG.tokenHeader]: `${API_CONFIG.tokenPrefix}${userStore.token}` }
          : {},
        success(res) {
          try {
            const parsed = JSON.parse(res.data)
            if (parsed.code === 200) {
              resolve(parsed.data)
              return
            }
            reject(new Error(parsed.msg || '上传失败'))
          } catch (err) {
            reject(err)
          }
        },
        fail: reject,
      })
    })
  },
}
