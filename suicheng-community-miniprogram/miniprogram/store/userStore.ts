import { action, observable } from 'mobx-miniprogram'
import type { UserProfile } from '../types/entity'
import { storage } from '../utils/storage'

const TOKEN_KEY = 'sc_mp_token'
const USER_KEY = 'sc_mp_user'

export const userStore = observable({
  token: storage.get<string>(TOKEN_KEY) || '',
  userInfo: storage.get<UserProfile>(USER_KEY),

  get isLoggedIn(): boolean {
    return Boolean(this.token)
  },

  setSession: action(function (
    this: { token: string; userInfo: UserProfile | null },
    token: string,
    userInfo: UserProfile,
  ) {
    this.token = token
    this.userInfo = userInfo
    storage.set(TOKEN_KEY, token)
    storage.set(USER_KEY, userInfo)
  }),

  logout: action(function (this: { token: string; userInfo: UserProfile | null }) {
    this.token = ''
    this.userInfo = null
    storage.remove(TOKEN_KEY)
    storage.remove(USER_KEY)
  }),
})
