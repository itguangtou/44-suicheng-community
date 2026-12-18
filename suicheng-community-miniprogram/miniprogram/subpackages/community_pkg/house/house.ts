import { authApi } from '../../../api/modules/auth'
import { communityStore } from '../../../store/communityStore'
import { userStore } from '../../../store/userStore'

const TYPES = ['业主', '家属', '租户'] as const

interface HouseView {
  id: string
  name: string
  area: number
  type: string
  status: 'approved' | 'pending' | 'rejected'
  statusText: string
  main: boolean
}

Page({
  data: {
    houses: [] as HouseView[],
    showForm: false,
    needIdentity: false,
    realName: '',
    idCard: '',
    phone: '',
    types: [...TYPES],
    typeIndex: 0,
    houseName: '',
    area: '',
  },

  onShow() {
    this.refresh()
  },

  refresh() {
    const houses: HouseView[] = communityStore.data.houses.map((h) => ({
      id: h.id,
      name: h.name,
      area: h.area,
      type: h.type,
      status: h.status,
      statusText: h.status === 'approved' ? '已认证' : h.status === 'rejected' ? '已驳回' : '审核中',
      main: h.main,
    }))
    this.setData({ houses })
  },

  openForm() {
    const info = userStore.userInfo
    const needIdentity = !info?.realName || !info?.idCardMasked
    this.setData({
      showForm: true,
      needIdentity,
      realName: info?.realName || '',
      phone: info?.phone || '',
      idCard: '',
    })
  },

  closeForm() {
    this.setData({ showForm: false })
  },

  onRealName(e: WechatMiniprogram.Input) {
    this.setData({ realName: e.detail.value })
  },

  onIdCard(e: WechatMiniprogram.Input) {
    this.setData({ idCard: e.detail.value })
  },

  onPhone(e: WechatMiniprogram.Input) {
    this.setData({ phone: e.detail.value })
  },

  async onGetPhone(e: WechatMiniprogram.ButtonGetPhoneNumber) {
    if (!e.detail.code) return
    try {
      const user = await authApi.bindWxPhone(e.detail.code)
      this.setData({ phone: user.phone || '' })
      wx.showToast({ title: '手机号已授权', icon: 'success' })
    } catch {
      // request 层已提示
    }
  },

  onName(e: WechatMiniprogram.Input) {
    this.setData({ houseName: e.detail.value })
  },

  onArea(e: WechatMiniprogram.Input) {
    this.setData({ area: e.detail.value })
  },

  onType(e: WechatMiniprogram.BaseEvent) {
    this.setData({ typeIndex: Number(e.currentTarget.dataset.index) })
  },

  async submit() {
    const name = this.data.houseName.trim()
    const area = Number(this.data.area)
    if (this.data.needIdentity) {
      const realName = this.data.realName.trim()
      const idCard = this.data.idCard.trim()
      const phone = this.data.phone.trim()
      if (!realName || !idCard || !phone) {
        wx.showToast({ title: '请填写实名姓名、身份证号与联系电话', icon: 'none' })
        return
      }
      if (idCard.length !== 15 && idCard.length !== 18) {
        wx.showToast({ title: '请输入15或18位身份证号', icon: 'none' })
        return
      }
      if (!/^1[3-9]\d{9}$/.test(phone)) {
        wx.showToast({ title: '请输入有效的11位手机号', icon: 'none' })
        return
      }
      if (userStore.isLoggedIn) {
        try {
          await authApi.updateProfile({
            realName,
            idCard,
            phone,
            address: name ? (name.indexOf('荷香') > -1 ? name : `荷香东苑 ${name}`) : undefined,
          })
        } catch {
          return
        }
      }
    }
    if (!name) {
      wx.showToast({ title: '请填写房号', icon: 'none' })
      return
    }
    if (!area || area <= 0) {
      wx.showToast({ title: '请填写建筑面积', icon: 'none' })
      return
    }
    communityStore.addHouse({
      name: name.indexOf('荷香') > -1 ? name : `荷香东苑 ${name}`,
      area,
      type: this.data.types[this.data.typeIndex],
    })
    this.setData({ showForm: false, houseName: '', area: '' })
    this.refresh()
    wx.showModal({
      title: '已提交审核',
      content: '物业将在 1 个工作日内核对房屋台账，通过后即开通全部业主服务权限。',
      showCancel: false,
    })
  },

  setMain(e: WechatMiniprogram.BaseEvent) {
    communityStore.setMainHouse(String(e.currentTarget.dataset.id))
    this.refresh()
    wx.showToast({ title: '已设为默认房屋', icon: 'none' })
  },
})
