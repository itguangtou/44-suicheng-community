import { personalApi, type Application } from '../../../api/modules/personal'
import { resolveMediaUrl, uploadFile } from '../../../api/request'

Page({
  data: {
    draft: { shop: '', contact: '', phone: '', location: '', license: '', agreed: false } as Application,
    busy: false, error: false, preview: '',
  },
  onLoad() { this.load() },
  async load() {
    this.setData({ busy: true, error: false })
    try {
      const row = await personalApi.application()
      if (row) this.setData({ draft: row, preview: resolveMediaUrl(row.license) })
    } catch { this.setData({ error: true }) }
    finally { this.setData({ busy: false }) }
  },
  change(e: WechatMiniprogram.Input) {
    this.setData({ ['draft.' + e.currentTarget.dataset.key]: e.detail.value })
  },
  agree() { this.setData({ 'draft.agreed': !this.data.draft.agreed }) },
  async photo() {
    if (this.data.busy) return
    try {
      const media = await wx.chooseMedia({ count: 1, mediaType: ['image'], sizeType: ['compressed'] })
      this.setData({ busy: true })
      const { url } = await uploadFile('/common/upload', media.tempFiles[0].tempFilePath)
      this.setData({ 'draft.license': url, preview: resolveMediaUrl(url) })
    } catch { /* 取消选择不改变已有材料 */ }
    finally { this.setData({ busy: false }) }
  },
  async submit() {
    const d = this.data.draft
    if (this.data.busy) return
    if (!d.category?.trim() || ((d.bank || d.tail) && (!d.bank?.trim() || !/^[0-9]{4}$/.test(d.tail||'')))) {
      wx.showToast({ title: '请填写主营业务，银行与尾号需同时填写或留空', icon: 'none' })
      return
    }
    if (!d.shop.trim() || !d.contact.trim() || !d.location.trim() || !/^1[3-9]\d{9}$/.test(d.phone) || !d.license || !d.agreed) {
      wx.showToast({ title: '请补全资料、上传执照并确认入驻须知', icon: 'none' })
      return
    }
    this.setData({ busy: true })
    try {
      await personalApi.submit(d)
      await this.load()
    } catch { this.setData({ busy: false }) }
  },
})
