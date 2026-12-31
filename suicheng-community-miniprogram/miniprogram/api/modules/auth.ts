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
  staffRole?: string
  staffLabel?: string
  staffPermissions?: string[]
  repairWorker?: { id: string; name: string; skill: string }
  careStaff?: { id: string; name: string; serviceScope: 'NORMAL' | 'ELDER' | 'BOTH'; skills: string }
  verified?: boolean
  profileCompleted?: boolean
  currentHouseId?: number | string
  points?: number
}

export interface AuthResponse {
  token?: string
  userType?: 'MP' | 'PC'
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

export function mapServerUser(vo: ServerUserVo): UserProfile {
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
    staffRole: vo.staffRole, staffLabel: vo.staffLabel, staffPermissions: vo.staffPermissions,
    repairWorker: vo.repairWorker, careStaff: vo.careStaff,
    currentHouseId: vo.currentHouseId,
    points: vo.points || 0,
  }
}

let loginFlight: Promise<UserProfile | null> | undefined
let checking: Promise<void> | undefined

async function exchange(silent: boolean, existingOnly: boolean): Promise<AuthResponse> {
  const version = userStore.sessionVersion
  const login = await new Promise<WechatMiniprogram.LoginSuccessCallbackResult>((resolve, reject) => {
    wx.login({ success: resolve, fail: reject })
  })
  if (version !== userStore.sessionVersion) throw new Error('登录已取消')
  const res = await request<AuthResponse>({
    url: '/auth/wx-login', method: 'POST', silent, showLoading: !silent,
    data: { code: login.code, communityId: userStore.communityId || 1, existingOnly },
  })
  if (version !== userStore.sessionVersion) throw new Error('登录已取消')
  return res
}

async function resume(silent: boolean): Promise<UserProfile | null> {
  const previousId = userStore.userInfo?.id
  const version = userStore.sessionVersion
  const res = await exchange(silent, true)
  if (version !== userStore.sessionVersion || !res.token || !res.mpUser) return null
  const user = mapServerUser(res.mpUser)
  if (!user.agreedTerms || !user.profileCompleted || (silent && previousId !== user.id)) return null
  userStore.setSession(res.token, user)
  return user
}

export const authApi = {
  async wxLogin(silent = false): Promise<UserProfile | null> {
    if (userStore.demo) return null
    if (silent && (!userStore.hasAuthorized || userStore.manualLoggedOut || !userStore.token)) return null
    if (!loginFlight) {
      loginFlight = resume(silent).finally(() => { loginFlight = undefined })
    }
    return loginFlight
  },

  // 首次登录的临时凭证只用于提交头像、昵称（及选填手机号）。保存成功后再写入登录态。
  async finishOnboarding(nickname: string, avatarPath: string, agreedTerms: boolean, phone?: string): Promise<UserProfile> {
    if (!agreedTerms || !nickname.trim() || !avatarPath) throw new Error('请完成授权')
    const version = userStore.sessionVersion
    const { token, mpUser } = await exchange(false, false)
    if (!token || !mpUser) throw new Error('未获取到登录信息')
    const avatar = await uploadFile('/common/upload', avatarPath, token)
    const vo = await request<ServerUserVo>({
      url: '/user/profile', method: 'PUT', onboardingToken: token, showLoading: true,
      data: { nickname, avatarUrl: avatar.url, agreedTerms, ...(phone ? { phone } : {}) },
    })
    if (version !== userStore.sessionVersion || String(vo.id) !== String(mpUser.id)
        || !vo.agreedTerms || !vo.profileCompleted) throw new Error('资料未保存')
    const user = mapServerUser(vo)
    userStore.setSession(token, user)
    return user
  },

  async ensureLogin(): Promise<boolean> {
    if (checking) await checking
    if (userStore.isLoggedIn) return !userStore.needCompleteProfile
    return Boolean(await authApi.wxLogin())
  },

  // 冷启动与页面显示共享同一次校验。普通网络失败不清除本地会话。
  restoreSession(): Promise<void> {
    if (checking) return checking
    if (!userStore.token || userStore.manualLoggedOut) return Promise.resolve()
    checking = authApi.getMe(true).then(() => {}, () => {}).finally(() => { checking = undefined })
    return checking
  },

  async getMe(silent = true): Promise<UserProfile> {
    const version = userStore.sessionVersion
    const res = await request<AuthResponse>({ url: '/auth/me', method: 'GET', silent })
    if (!res.mpUser || version !== userStore.sessionVersion || !userStore.token) throw new Error('登录状态已改变')
    const user = mapServerUser(res.mpUser)
    if (user.id !== userStore.userInfo?.id || !user.agreedTerms || !user.profileCompleted) {
      userStore.logout(false)
      throw new Error('请重新授权')
    }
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

  /** 登录前仅解析微信授权手机号（回填表单，不落库） */
  async resolveWxPhone(phoneCode: string): Promise<string> {
    const res = await request<{ phone: string }>({
      url: '/auth/wx-phone-resolve',
      method: 'POST',
      data: { phoneCode },
      showLoading: true,
    })
    return res.phone || ''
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
