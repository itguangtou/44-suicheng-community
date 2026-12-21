import { http } from '@/utils/http'
import type { RoleType } from '@/enums/roleEnum'
import type { PageData } from './house'
import type { SysUserVo } from './auth'

export interface SysRoleVo {
  id: number | string
  communityId: number
  roleCode: RoleType
  roleLabel: string
  permKeys: string
  marketingRule: string
  permList: string[]
  perms: Record<string, boolean>
}

export type MpRoleType = 'guest' | 'owner' | 'merchant' | 'property'

export interface MpUserVo {
  id: number | string
  communityId: number
  communityName: string
  nickname: string
  avatarUrl?: string
  realName?: string
  idCardMasked?: string
  phone?: string
  address?: string
  agreedTerms?: boolean
  role: MpRoleType
  roleLabel: string
  verified?: boolean
  profileCompleted?: boolean
  currentHouseId?: number | string
  points?: number
  status: 'enabled' | 'disabled'
  createdAt?: string
}

export const sysApi = {
  pageSysUsers(params: Record<string, unknown>) {
    return http.get<PageData<SysUserVo>>('/sys/user/page', params)
  },
  createSysUser(data: {
    username: string
    realName: string
    phone?: string
    roleCode: RoleType
    password?: string
  }) {
    return http.post<SysUserVo>('/sys/user', data)
  },
  updateSysUserStatus(id: number | string, status: 'enabled' | 'disabled') {
    return http.put(`/sys/user/${id}/status`, { status })
  },
  updateOwnPassword(oldPassword: string, password: string) {
    return http.put('/sys/user/password', { oldPassword, password })
  },
  listRoles(communityId = 1) {
    return http.get<SysRoleVo[]>('/sys/role/list', { communityId })
  },
  updateRolePerm(data: {
    communityId?: number
    roleCode: RoleType
    permKeys: string
    marketingRule?: string
  }) {
    return http.put<SysRoleVo>('/sys/role/perm', data)
  },
  pageMpUsers(params: Record<string, unknown>) {
    return http.get<PageData<MpUserVo>>('/user/page', params)
  },
  updateMpUserRole(id: number | string, role: MpRoleType) {
    return http.put(`/user/${id}/role`, { role })
  },
  updateMpUserStatus(id: number | string, status: 'enabled' | 'disabled') {
    return http.put(`/user/${id}/status`, { status })
  },
}
