import { http } from '@/utils/http'
import type { RoleType } from '@/enums/roleEnum'

export interface AdminLoginPayload {
  username: string
  password: string
}

export interface SysUserVo {
  bindingId?: string
  wechatLabel?: string
  id: number | string
  communityId: number
  username: string
  realName: string
  phone: string
  roleCode: RoleType
  roleLabel: string
  enabled: boolean
  lastLoginAt?: string
}

export interface AdminAuthVo {
  token: string
  userType: 'PC' | 'MP'
  sysUser: SysUserVo
  permKeys: string[]
}

export const authApi = {
  adminLogin(data: AdminLoginPayload) {
    return http.post<AdminAuthVo>('/auth/admin-login', data)
  },
  getMe() {
    return http.get<AdminAuthVo>('/auth/me')
  },
}
