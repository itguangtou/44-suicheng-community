import { authApi } from './api/modules/auth'
import { communityStore } from './store/communityStore'
import { userStore } from './store/userStore'

App<IAppOption>({
  globalData: {},
  onLaunch() {
    communityStore.persist()
    if (userStore.isLoggedIn) {
      authApi.getMe(true).catch(() => {})
    }
  },
})
