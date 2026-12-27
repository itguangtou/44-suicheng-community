import { cartStore } from './cartStore'
import { action, observable } from 'mobx-miniprogram'
import type { UserProfile } from '../types/entity'
import { storage } from '../utils/storage'

const TOKEN_KEY = 'sc_mp_token'
const AUTHORIZED_KEY = 'sc_mp_authorized'
const USER_KEY = 'sc_mp_user'
const COMMUNITY_KEY = 'sc_mp_community'
const MANUAL_LOGOUT_KEY = 'sc_mp_manual_logout'

export interface DemoInfo {
  batch: string
  label: string
  account: string
  purpose: string
  role: string
  expires: string
  version: number
  choices: Array<{key:string;label:string}>
}

const storedCommunity = storage.get<{ communityId: number | string; communityName: string }>(COMMUNITY_KEY)

const storedToken = storage.get<string>(TOKEN_KEY)
const storedUser = storage.get<UserProfile>(USER_KEY)
const authorized = Boolean(storedUser?.agreedTerms && storedUser.profileCompleted)
if (authorized) storage.set(AUTHORIZED_KEY, true)

export const userStore = observable({
  demo: null as DemoInfo | null,
  // 旧版本可能在首次资料保存之前写入 token，不恢复未完成授权的会话。
  token: authorized && storedToken ? storedToken : '',
  userInfo: authorized && storedToken ? storedUser : null,
  sessionVersion: 0,
  hasAuthorized: authorized || Boolean(storage.get<boolean>(AUTHORIZED_KEY)),
  communityId: storedCommunity?.communityId || 1,
  communityName: storedCommunity?.communityName || '荷香东苑',
  manualLoggedOut: Boolean(storage.get<boolean>(MANUAL_LOGOUT_KEY)),

  get isLoggedIn(): boolean {
    return Boolean(this.token)
  },

  useDemo: action(function (this: {
    demo: DemoInfo | null; sessionVersion: number; token: string; userInfo: UserProfile | null
    communityId: number | string; communityName: string; manualLoggedOut: boolean; hasAuthorized: boolean
  }, demo: DemoInfo | null, token = '', user: UserProfile | null = null) {
    this.sessionVersion++
    storage.isolate(!!demo)
    this.demo = demo
    this.token = demo ? token : storage.get<string>(TOKEN_KEY) || ''
    this.userInfo = demo ? user : storage.get<UserProfile>(USER_KEY)
    if (!demo && (!this.userInfo?.agreedTerms || !this.userInfo.profileCompleted)) {
      this.token = ''
      this.userInfo = null
    }
    const community = storage.get<{communityId:number|string;communityName:string}>(COMMUNITY_KEY)
    this.communityId = this.userInfo?.communityId || community?.communityId || 1
    this.communityName = this.userInfo?.communityName || community?.communityName || '荷香东苑'
    this.manualLoggedOut = !demo && Boolean(storage.get<boolean>(MANUAL_LOGOUT_KEY))
    this.hasAuthorized = !demo && Boolean(storage.get<boolean>(AUTHORIZED_KEY))
    cartStore.restore()
  }),

  get needCompleteProfile(): boolean {
    return Boolean(this.token && this.userInfo && !this.userInfo.profileCompleted)
  },

  setSession: action(function (
    this: {
      token: string
      communityId: number | string
      userInfo: UserProfile | null
      manualLoggedOut: boolean
      updateUserInfo: (user: UserProfile) => void
    },
    token: string,
    userInfo: UserProfile,
  ) {
    if (this.userInfo?.id !== userInfo.id) {
      if (this.userInfo || String(this.communityId) !== String(userInfo.communityId)) cartStore.clear()
      this.userInfo = null
    }
    this.token = token
    this.manualLoggedOut = false
    this.updateUserInfo(userInfo)
    storage.set(TOKEN_KEY, token)
    storage.remove(MANUAL_LOGOUT_KEY)
  }),

  updateUserInfo: action(function (
    this: { token: string; hasAuthorized: boolean; userInfo: UserProfile | null; communityId: number | string; communityName: string },
    userInfo: UserProfile,
  ) {
    if (!this.token || (this.userInfo && this.userInfo.id !== userInfo.id)) return
    this.userInfo = userInfo
    if (userInfo.communityId) {
      this.communityId = userInfo.communityId
    }
    if (userInfo.communityName) {
      this.communityName = userInfo.communityName
    }
    if (userInfo.agreedTerms && userInfo.profileCompleted) {
      this.hasAuthorized = true
      storage.set(AUTHORIZED_KEY, true)
    }
    storage.set(USER_KEY, userInfo)
    storage.set(COMMUNITY_KEY, { communityId: this.communityId, communityName: this.communityName })
  }),

  switchCommunity: action(function (
    this: { communityId: number | string; communityName: string; userInfo: UserProfile | null },
    communityId: number | string,
    communityName: string,
  ) {
    this.communityId = communityId
    this.communityName = communityName
    if (this.userInfo) {
      this.userInfo = { ...this.userInfo, communityId, communityName }
      storage.set(USER_KEY, this.userInfo)
    }
    storage.set(COMMUNITY_KEY, { communityId, communityName })
  }),

  logout: action(function (this: { token: string; userInfo: UserProfile | null; manualLoggedOut: boolean; sessionVersion: number }, manual = true) {
    this.sessionVersion++
    cartStore.clear()
    this.token = ''
    this.userInfo = null
    this.manualLoggedOut = manual
    storage.remove(TOKEN_KEY)
    storage.remove(USER_KEY)
    storage.set(MANUAL_LOGOUT_KEY, manual)
  }),
})
