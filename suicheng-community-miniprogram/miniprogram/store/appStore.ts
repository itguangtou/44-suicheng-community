import { action, observable } from 'mobx-miniprogram'
import { storage } from '../utils/storage'

const APP_STORE_KEY = 'sc_mp_app'

export const appStore = observable({
  communityName: storage.get<string>(APP_STORE_KEY) || '荷香东苑',
  activeTab: 0,

  setCommunityName: action(function (this: { communityName: string }, name: string) {
    this.communityName = name
    storage.set(APP_STORE_KEY, name)
  }),

  setActiveTab: action(function (this: { activeTab: number }, index: number) {
    this.activeTab = index
  }),
})
