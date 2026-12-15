import { userStore } from '../store/userStore'

export const authCheckBehavior = Behavior({
  methods: {
    ensureLogin(): boolean {
      if (!userStore.isLoggedIn) {
        wx.showToast({ title: '请先登录', icon: 'none' })
        return false
      }
      return true
    },
  },
})
