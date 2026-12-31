import { closeDemo } from './api/modules/demo'
import { setDemoExpiry, setSessionRecovery } from './api/request'
import { authApi } from './api/modules/auth'

App<IAppOption>({
  globalData: {},
  onLaunch() {
    setDemoExpiry(() => closeDemo(true))
    setSessionRecovery(async () => Boolean(await authApi.wxLogin(true)))
    authApi.restoreSession()
  },
})
