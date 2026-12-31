import { workerApi, type WorkerTicket } from '../../../api/modules/worker'
import { uploadFile } from '../../../api/request'
import { userStore } from '../../../store/userStore'
import { demoImage } from '../../../utils/demoImage'

Page({
  repairId: '',

  data: {
    repair: null as WorkerTicket | null,
    loading: true,
    note: '',
    finishFiles: [] as string[],
    submitting: false,
  },

  onLoad(query: Record<string, string | undefined>) {
    this.repairId = query.id || ''
  },

  onShow() {
    void this.load()
  },

  async load() {
    if (!this.repairId) return
    this.setData({ loading: true })
    try {
      const repair = await workerApi.repair.detail(this.repairId)
      this.setData({
        repair: { ...repair, timeline: [...(repair.timeline || [])].reverse() },
      })
    } catch {
      this.setData({ repair: null })
    } finally {
      this.setData({ loading: false })
    }
  },

  onNote(e: WechatMiniprogram.Input) {
    this.setData({ note: e.detail.value })
  },

  previewOwnerPhoto(e: WechatMiniprogram.TouchEvent) {
    const urls = this.data.repair?.photoUrls || []
    const src = String(e.currentTarget.dataset.src || '')
    if (src && urls.length) wx.previewImage({ current: src, urls })
  },

  previewFinishPhoto(e: WechatMiniprogram.TouchEvent) {
    const urls = this.data.repair?.finishPhotos || []
    const src = String(e.currentTarget.dataset.src || '')
    if (src && urls.length) wx.previewImage({ current: src, urls })
  },

  previewDraftPhoto(e: WechatMiniprogram.TouchEvent) {
    const src = String(e.currentTarget.dataset.src || '')
    if (src) wx.previewImage({ current: src, urls: this.data.finishFiles })
  },

  async addFinishPhoto() {
    if (this.data.finishFiles.length >= 3 || this.data.submitting) return
    if (userStore.demo) {
      const path = await demoImage()
      if (path) this.setData({ finishFiles: [...this.data.finishFiles, path].slice(0, 3) })
      return
    }
    const remain = 3 - this.data.finishFiles.length
    wx.chooseMedia({
      count: remain,
      mediaType: ['image'],
      sourceType: ['camera', 'album'],
      success: (res) => {
        const urls = res.tempFiles.map((f) => f.tempFilePath)
        this.setData({ finishFiles: [...this.data.finishFiles, ...urls].slice(0, 3) })
      },
    })
  },

  removeFinishPhoto(e: WechatMiniprogram.TouchEvent) {
    const idx = Number(e.currentTarget.dataset.index)
    const next = this.data.finishFiles.slice()
    next.splice(idx, 1)
    this.setData({ finishFiles: next })
  },

  callOwner() {
    const phone = this.data.repair?.ownerPhone
    if (!phone) {
      wx.showToast({ title: '业主未留联系电话', icon: 'none' })
      return
    }
    if (userStore.demo) {
      wx.showToast({ title: '演示模式不拨打电话', icon: 'none' })
      return
    }
    wx.makePhoneCall({ phoneNumber: phone }).catch(() => {})
  },

  async arrive() {
    if (!this.data.repair || this.data.submitting) return
    const res = await wx.showModal({ title: '确认到场', content: '确认已抵达报修现场并开始维修？' })
    if (!res.confirm) return
    this.setData({ submitting: true })
    try {
      await workerApi.repair.act(this.repairId, { action: 'arrive' })
      wx.showToast({ title: '已签到到场', icon: 'success' })
      await this.load()
    } finally {
      this.setData({ submitting: false })
    }
  },

  async submitFinish() {
    if (!this.data.repair || this.data.submitting) return
    if (!this.data.note.trim()) {
      wx.showToast({ title: '请填写维修完工说明', icon: 'none' })
      return
    }
    this.setData({ submitting: true })
    try {
      const finishPhotos: string[] = []
      for (const path of this.data.finishFiles) {
        const uploaded = await uploadFile('/common/upload', path)
        finishPhotos.push(uploaded.url)
      }
      await workerApi.repair.act(this.repairId, {
        action: 'finish',
        note: this.data.note.trim(),
        finishPhotos,
      })
      this.setData({ note: '', finishFiles: [] })
      wx.showToast({ title: '已提交完工', icon: 'success' })
      await this.load()
    } catch { /* 请求层提示 */ } finally {
      this.setData({ submitting: false })
    }
  },
})
