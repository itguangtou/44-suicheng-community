import { authApi } from '../../../api/modules/auth'
import { demoImage } from '../../../utils/demoImage'
import { userStore } from '../../../store/userStore'
import { personalApi, type Application, type Onboarding } from '../../../api/modules/personal'
import { resolveMediaUrl, uploadFile } from '../../../api/request'

function scrollToStart() {
  wx.pageScrollTo({ scrollTop: 0, duration: 0 })
}

function blank(): Application {
  const user = userStore.userInfo
  return { shop: '', contact: user?.name || '', phone: /^1[3-9]\d{9}$/.test(user?.phone || '') ? user?.phone || '' : '', location: '', license: '', agreed: false }
}

Page({
  data: {
    draft: blank(), editing: false, target: '', communityName: '',
    records: [] as Onboarding[], available: [] as Onboarding[], index: 0,
    categories: ['生鲜蔬果','时令水果','熟食热菜','粮油调味','日用百货','家政服务','维修服务','养老服务','其他'],
    canBind: false, binding: false, busy: false, uploading: false, error: false, preview: '',
  },
  onLoad() { void this.load() },
  async load() {
    if (this.data.busy && !this.data.editing) return
    const fromForm = this.data.editing
    this.setData({ busy: true, error: false })
    try {
      const rows = await personalApi.onboarding()
      const records = rows.filter(row => row.application).map(row => ({ ...row, id: row.application?.id }))
      const available = Array.from(new Map(rows.map(({communityId, communityName}) =>
        [communityId, { communityId, communityName, application: null }])).values())
      const index = Math.max(0, available.findIndex(row => row.communityId === String(userStore.communityId)))
      this.setData({ records, available, index, editing: false, target: '', draft: blank(), preview: '' })
      if (!records.length && available.length) this.add()
      else if (fromForm) scrollToStart()
    } catch { this.setData({ error: true }) }
    finally { this.setData({ busy: false }) }
  },
  add() {
    const row = this.data.available[this.data.index]
    if (!row || (this.data.busy && this.data.records.length)) return
    this.setData({ editing: true, canBind: !userStore.demo && !userStore.userInfo?.phone, target: row.communityId, communityName: row.communityName, draft: blank(), preview: '' }, scrollToStart)
  },
  chooseCommunity(e: WechatMiniprogram.PickerChange) {
    const index = Number(e.detail.value)
    const row = this.data.available[index]
    if (row && !this.data.draft.status) this.setData({ index, target: row.communityId, communityName: row.communityName })
  },
  revise(e: WechatMiniprogram.TouchEvent) {
    const row = this.data.records[Number(e.currentTarget.dataset.index)]
    if (this.data.busy || row?.application?.status !== 'rejected') return
    this.setData({ editing: true, target: row.communityId, communityName: row.communityName,
      canBind: !userStore.demo && !userStore.userInfo?.phone,
      draft: { ...row.application, agreed: false }, preview: resolveMediaUrl(row.application.license) }, scrollToStart)
  },
  cancel() {
    if (this.data.binding || this.data.busy || this.data.uploading) return
    this.setData({ editing: false, target: '', draft: blank(), preview: '' }, scrollToStart)
  },
  chooseCategory(e: WechatMiniprogram.PickerChange) {
    this.setData({ 'draft.category': this.data.categories[Number(e.detail.value)] })
  },
  async getPhone(e: WechatMiniprogram.ButtonGetPhoneNumber) {
    if (!e.detail.code || this.data.binding || this.data.busy) return
    this.setData({ binding: true })
    try {
      const user = await authApi.bindWxPhone(e.detail.code)
      if (user.phone) this.setData({ 'draft.phone': user.phone, canBind: false })
    } catch { /* 允许手填 */ }
    finally { this.setData({ binding: false }) }
  },
  previewLicense() {
    if (this.data.preview) wx.previewImage({ urls: [this.data.preview] })
  },
  change(e: WechatMiniprogram.Input) {
    this.setData({ ['draft.' + e.currentTarget.dataset.key]: e.detail.value })
  },
  agree() { this.setData({ 'draft.agreed': !this.data.draft.agreed }) },
  async photo() {
    if (this.data.binding || this.data.busy || this.data.uploading) return
    this.setData({ uploading: true })
    try {
      const media = userStore.demo ? {tempFiles:[{tempFilePath:await demoImage()}]} : await wx.chooseMedia({ count: 1, mediaType: ['image'], sizeType: ['compressed'] })
      if (!media.tempFiles[0]?.tempFilePath) return
      const { url } = await uploadFile('/common/upload', media.tempFiles[0].tempFilePath)
      this.setData({ 'draft.license': url, preview: resolveMediaUrl(url) })
    } catch { /* 取消选择不改变已有材料 */ }
    finally { this.setData({ uploading: false }) }
  },
  async submit() {
    const d = this.data.draft
    if (this.data.binding || this.data.busy || this.data.uploading || !this.data.editing || !this.data.target) return
    const hint = (title: string) => { wx.showToast({ title, icon: 'none' }) }
    if (!d.shop.trim()) return hint('请填写门店名称')
    if (!d.category?.trim()) return hint('请选择经营类目')
    if (!d.location.trim()) return hint('请填写经营地址')
    if (!d.contact.trim()) return hint('请填写联系人姓名')
    if (!/^1[3-9]\d{9}$/.test(d.phone)) return hint('请填写正确的手机号')
    if (!d.license) return hint('请上传营业执照')
    if (!d.agreed) return hint('请阅读并同意商家入驻协议')
    this.setData({ busy: true })
    try {
      const { id, shop, contact, phone, location, category, license, agreed } = d
      await personalApi.submit(this.data.target, { id, shop, contact, phone, location, category, license, agreed })
      wx.showToast({ title: '已提交物业审核', icon: 'success' })
      await this.load()
    } catch { this.setData({ busy: false }) }
  },
})
