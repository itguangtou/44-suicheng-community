import { setSessionRecovery } from './api/request'
import { authApi } from './api/modules/auth'
import { communityStore } from './store/communityStore'

App<IAppOption>({
  globalData: {},
  onLaunch() {
    communityStore.persist()
    setSessionRecovery(async () => Boolean(await authApi.wxLogin(true)))
    authApi.restoreSession()
  },
})
