import { cartStore } from './cartStore'
import { action, observable } from 'mobx-miniprogram'
import type { UserProfile } from '../types/entity'
import { storage } from '../utils/storage'

const TOKEN_KEY = 'sc_mp_token'
const USER_KEY = 'sc_mp_user'
const COMMUNITY_KEY = 'sc_mp_community'
const MANUAL_LOGOUT_KEY = 'sc_mp_manual_logout'

const storedCommunity = storage.get<{ communityId: number | string; communityName: string }>(COMMUNITY_KEY)

export const userStore = observable({
  token: storage.get<string>(TOKEN_KEY) || '',
  userInfo: storage.get<UserProfile>(USER_KEY),
  communityId: storedCommunity?.communityId || 1,
  communityName: storedCommunity?.communityName || '荷香东苑',
  manualLoggedOut: Boolean(storage.get<boolean>(MANUAL_LOGOUT_KEY)),

  get isLoggedIn(): boolean {
    return Boolean(this.token)
  },

  get needCompleteProfile(): boolean {
    return Boolean(this.token && this.userInfo && !this.userInfo.profileCompleted)
  },

  setSession: action(function (
    this: {
      token: string
      userInfo: UserProfile | null
      communityId: number | string
      communityName: string
      manualLoggedOut: boolean
    },
    token: string,
    userInfo: UserProfile,
  ) {
    if (this.userInfo?.id !== userInfo.id) cartStore.clear()
    this.token = token
    this.userInfo = userInfo
    this.manualLoggedOut = false
    if (userInfo.communityId) {
      this.communityId = userInfo.communityId
    }
    if (userInfo.communityName) {
      this.communityName = userInfo.communityName
    }
    storage.set(TOKEN_KEY, token)
    storage.set(USER_KEY, userInfo)
    storage.set(COMMUNITY_KEY, { communityId: this.communityId, communityName: this.communityName })
    storage.remove(MANUAL_LOGOUT_KEY)
  }),

  updateUserInfo: action(function (
    this: { userInfo: UserProfile | null; communityId: number | string; communityName: string },
    userInfo: UserProfile,
  ) {
    this.userInfo = userInfo
    if (userInfo.communityId) {
      this.communityId = userInfo.communityId
    }
    if (userInfo.communityName) {
      this.communityName = userInfo.communityName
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

  logout: action(function (this: { token: string; userInfo: UserProfile | null; manualLoggedOut: boolean }) {
    cartStore.clear()
    this.token = ''
    this.userInfo = null
    this.manualLoggedOut = true
    storage.remove(TOKEN_KEY)
    storage.remove(USER_KEY)
    storage.set(MANUAL_LOGOUT_KEY, true)
  }),
})
