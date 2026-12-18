import { userStore } from '../../store/userStore'
import { API_CONFIG } from '../config'
import { request } from '../request'

export interface HousePageQuery {
  communityId?: number | string
  building?: string
  keyword?: string
  current?: number
  size?: number
}

export interface HouseVerifyApplyPayload {
  houseId: number | string
  name: string
  phone: string
  relation: '本人' | '配偶' | '子女' | '租户' | '监护家属'
  certInfo?: string
  certUrls?: string
  isMain?: boolean
  authPerms?: string
}

export const houseApi = {
  pageHouses(query: HousePageQuery = {}) {
    return request({
      url: '/house/page',
      method: 'GET',
      data: {
        communityId: query.communityId || userStore.communityId || 1,
        ...query,
      },
    })
  },

  listMyHouses() {
    return request({ url: '/house/my', method: 'GET' })
  },

  applyHouseMember(payload: HouseVerifyApplyPayload) {
    return request({
      url: '/house-member/apply',
      method: 'POST',
      data: {
        communityId: userStore.communityId || 1,
        ...payload,
      },
      showLoading: true,
    })
  },

  listMyMembers() {
    return request({ url: '/house-member/my', method: 'GET' })
  },

  setMainHouse(memberId: number | string) {
    return request({ url: `/house-member/main/${memberId}`, method: 'PUT', showLoading: true })
  },

  updateFamilyPerms(memberId: number | string, authPerms: string) {
    return request({
      url: `/house-member/perms/${memberId}`,
      method: 'PUT',
      data: { authPerms },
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
