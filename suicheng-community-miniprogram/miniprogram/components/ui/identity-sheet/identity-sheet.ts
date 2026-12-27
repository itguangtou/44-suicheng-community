import { authApi } from '../../../api/modules/auth'
import { personalApi } from '../../../api/modules/personal'
import { userStore } from '../../../store/userStore'

const destinations = {
  owner: '/pages/profile/profile',
  merchant: '/subpackages/merchant_pkg/home/home',
  admin: '/subpackages/admin_pkg/home/home',
}

Component({
  properties: { activeShop: { type: String, value: '' }, current: { type: String, value: 'owner' } },
  data: {
    visible: false, loading: false, failed: false,
    property: '', shop: '', community: '', name: '',
  },
  methods: {
    async open() {
      if (this.data.loading) return
      this.triggerEvent('visibility', { hidden: true })
      this.setData({ visible: true, loading: true, failed: false, property: '', shop: '', name: '' })
      const version = userStore.sessionVersion
      try {
        const [user, application] = await Promise.all([authApi.getMe(), personalApi.application(true)])
        if (version !== userStore.sessionVersion || user.id !== userStore.userInfo?.id) throw Error()
        this.setData({
          name: user.name, community: user.communityName,
          property: user.staffLabel || '',
          shop: (this.properties.current==='merchant' && this.properties.activeShop) || (application?.status === 'approved' ? application.shop : ''),
        })
      } catch {
        this.setData({ failed: true })
      } finally {
        this.setData({ loading: false })
      }
    },
    close() {
      this.setData({ visible: false })
      this.triggerEvent('visibility', { hidden: false })
    },
    choose(e: WechatMiniprogram.TouchEvent) {
      const key = e.currentTarget.dataset.key as keyof typeof destinations
      this.close()
      if (key === this.properties.current) return
      const url = destinations[key]
      if (key === 'owner') wx.switchTab({ url })
      else if (this.properties.current === 'owner') wx.navigateTo({ url })
      else wx.redirectTo({ url })
    },
    noop() {},
  },
})
