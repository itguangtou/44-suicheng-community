import { communityStore } from '../../../store/communityStore'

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
    this.setData({ showForm: true })
  },

  closeForm() {
    this.setData({ showForm: false })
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

  submit() {
    const name = this.data.houseName.trim()
    const area = Number(this.data.area)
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
