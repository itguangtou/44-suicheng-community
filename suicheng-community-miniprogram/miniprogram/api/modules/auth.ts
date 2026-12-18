import type { UserProfile, UserRole } from '../../types/entity'
import { userStore } from '../../store/userStore'
import { request, resolveMediaUrl, uploadFile } from '../request'

export interface ServerUserVo {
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
  role: UserRole
  roleLabel?: string
  verified?: boolean
  profileCompleted?: boolean
  currentHouseId?: number | string
  points?: number
}

export interface AuthResponse {
  token: string
  userType: 'MP' | 'PC'
  mpUser?: ServerUserVo
  needCompleteProfile?: boolean
}

export interface CompleteProfilePayload {
  communityId?: number | string
  communityName?: string
  agreedTerms: boolean
  realName: string
  idCard: string
  phone: string
  address: string
  nickname?: string
}

export interface UpdateProfilePayload {
  nickname?: string
  avatarUrl?: string
  agreedTerms?: boolean
  phone?: string
  address?: string
  realName?: string
  idCard?: string
  communityId?: number | string
  communityName?: string
}

function mapServerUser(vo: ServerUserVo): UserProfile {
  const displayName = vo.nickname || vo.realName || '绥城用户'
  return {
    id: String(vo.id),
    communityId: vo.communityId || userStore.communityId || 1,
    communityName: vo.communityName || userStore.communityName || '荷香东苑',
    name: displayName,
    realName: vo.realName,
    idCardMasked: vo.idCardMasked,
    phone: vo.phone || '',
    address: vo.address || '',
    avatarText: displayName.slice(0, 1) || '绥',
    avatarUrl: resolveMediaUrl(vo.avatarUrl),
    agreedTerms: Boolean(vo.agreedTerms),
    profileCompleted: Boolean(vo.profileCompleted),
    verified: Boolean(vo.verified),
    role: vo.role || 'guest',
    roleLabel: vo.roleLabel,
    currentHouseId: vo.currentHouseId,
    points: vo.points || 0,
  }
}

export const authApi = {
  /** 微信小程序静默/主动登录，并同步本地 userStore */
  async wxLogin(silent = false): Promise<{ token: string; user: UserProfile; needCompleteProfile: boolean }> {
    const loginRes = await new Promise<WechatMiniprogram.LoginSuccessCallbackResult>((resolve, reject) => {
      wx.login({ success: resolve, fail: reject })
    })
    const res = await request<AuthResponse>({
      url: '/auth/wx-login',
      method: 'POST',
      data: {
        code: loginRes.code,
        communityId: userStore.communityId || 1,
      },
      showLoading: !silent,
      silent,
    })
    const user = mapServerUser(res.mpUser as ServerUserVo)
    userStore.setSession(res.token, user)
    return {
      token: res.token,
      user,
      needCompleteProfile: Boolean(res.needCompleteProfile),
    }
  },

  /** 获取当前登录用户最新状态（含审核通过后升级后的最新 role） */
  async getMe(silent = true): Promise<UserProfile> {
    const res = await request<AuthResponse>({ url: '/auth/me', method: 'GET', silent })
    const user = mapServerUser(res.mpUser as ServerUserVo)
    userStore.updateUserInfo(user)
    return user
  },

  /** 绑定微信授权手机号 */
  async bindWxPhone(phoneCode: string): Promise<UserProfile> {
    const vo = await request<ServerUserVo>({
      url: '/auth/wx-phone',
      method: 'POST',
      data: { phoneCode },
      showLoading: true,
    })
    const user = mapServerUser(vo)
    userStore.updateUserInfo(user)
    return user
  },

  /** 上传头像文件并返回服务端的相对路径 */
  async uploadAvatar(filePath: string): Promise<string> {
    const res = await uploadFile('/common/upload', filePath)
    return res.url
  },

  /** 轻量授权或按需更新用户资料（头像、昵称、同意条款、按需电话/地址/实名） */
  async updateProfile(payload: UpdateProfilePayload): Promise<UserProfile> {
    const vo = await request<ServerUserVo>({
      url: '/user/profile',
      method: 'PUT',
      data: payload,
      showLoading: true,
    })
    const user = mapServerUser(vo)
    userStore.updateUserInfo(user)
    return user
  },

  /** 注册后强制补全（同意条款 + 实名 + 身份证 + 电话 + 地址） */
  async completeProfile(payload: CompleteProfilePayload): Promise<UserProfile> {
    const vo = await request<ServerUserVo>({
      url: '/user/complete-profile',
      method: 'POST',
      data: {
        ...payload,
        communityId: payload.communityId || userStore.communityId || 1,
        communityName: payload.communityName || userStore.communityName || '荷香东苑',
      },
      showLoading: true,
    })
    const user = mapServerUser(vo)
    userStore.updateUserInfo(user)
    return user
  },
}
