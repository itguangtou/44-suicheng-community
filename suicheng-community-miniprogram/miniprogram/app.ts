import { closeDemo } from './api/modules/demo'
import { setDemoExpiry, setSessionRecovery } from './api/request'
import { authApi } from './api/modules/auth'
import { communityStore } from './store/communityStore'

App<IAppOption>({
  globalData: {},
  onLaunch() {
    setDemoExpiry(() => closeDemo(true))
    communityStore.persist()
    setSessionRecovery(async () => Boolean(await authApi.wxLogin(true)))
    authApi.restoreSession()
  },
})
