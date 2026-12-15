import { communityStore } from './store/communityStore'

App<IAppOption>({
  globalData: {},
  onLaunch() {
    communityStore.persist()
  },
})
