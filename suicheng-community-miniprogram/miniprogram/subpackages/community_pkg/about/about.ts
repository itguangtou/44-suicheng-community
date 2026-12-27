import { serviceDesk } from '../../../utils/hotline'
import { userStore } from '../../../store/userStore'

Page({
  data: {
    version: '',
    state: 'loading',
    desk: null as Awaited<ReturnType<typeof serviceDesk>> | null,
  },
  onLoad() {
    const { version, envVersion } = wx.getAccountInfoSync().miniProgram
    this.setData({ version: version ? 'V' + version : envVersion === 'develop' ? '开发版' : envVersion === 'trial' ? '体验版' : '' })
  },
  onShow() { this.load() },
  async load() {
    const token = userStore.token
    this.setData({ desk: null, state: token ? 'loading' : 'guest' })
    if (!token) return
    const desk = await serviceDesk()
    if (token !== userStore.token) {
      this.setData({ state: 'guest' })
      return
    }
    this.setData({ desk: desk || null, state: desk ? 'ready' : 'unavailable' })
  },
  dial() {
    const phoneNumber = this.data.desk?.phone
    if (userStore.demo) { wx.showToast({title:'演示模式不拨打电话',icon:'none'}); return }
    if (phoneNumber) wx.makePhoneCall({ phoneNumber }).catch(() => {})
  },
})
