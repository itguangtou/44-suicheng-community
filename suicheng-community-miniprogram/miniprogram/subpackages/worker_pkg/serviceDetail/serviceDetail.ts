import { workerApi, type CareWorkerVisit } from '../../../api/modules/worker'
import { uploadFile } from '../../../api/request'
import { userStore } from '../../../store/userStore'
import { demoImage } from '../../../utils/demoImage'

const STATE_LABELS: Record<string, string> = {
  assigned: '待上门签到',
  serving: '服务进行中',
  delivered: '已签退 · 待业主确认',
  completed: '已完成',
  aborted: '已异常中止',
}

async function captureLocation(): Promise<string> {
  const choice = await wx.showModal({
    title: '附上本次大致位置？',
    content: '大致经纬度将保存在服务记录中，供物业、业主及授权家属核对。也可取消直接提交。',
    confirmText: '附上位置',
    cancelText: '跳过定位',
  })
  if (!choice.confirm) return ''
  return new Promise<string>((resolve) => {
    if (userStore.demo || typeof wx.getFuzzyLocation !== 'function') return resolve('')
    wx.getFuzzyLocation({
      type: 'gcj02',
      success: (r) => resolve(`大致位置（GCJ-02）${r.latitude.toFixed(3)}，${r.longitude.toFixed(3)}`),
      fail: () => resolve(''),
    })
  })
}

async function capturePhoto(): Promise<string> {
  if (userStore.demo) {
    const path = await demoImage()
    return path ? (await uploadFile('/common/upload', path)).url : ''
  }
  const media = await wx.chooseMedia({ count: 1, mediaType: ['image'], sourceType: ['camera', 'album'] }).catch(() => null)
  if (!media?.tempFiles?.length) return ''
  return (await uploadFile('/common/upload', media.tempFiles[0].tempFilePath)).url
}

Page({
  visitId: '',

  data: {
    detail: null as (CareWorkerVisit & { stateText: string }) | null,
    loading: true,
    submitting: false,
    note: '',
    photoUrl: '',
  },

  onLoad(query: Record<string, string | undefined>) {
    this.visitId = query.id || ''
  },

  onShow() {
    void this.load()
  },

  async load() {
    if (!this.visitId) return
    this.setData({ loading: true })
    try {
      const res = await workerApi.care.detail(this.visitId)
      this.setData({
        detail: {
          ...res,
          visit: { ...res.visit, events: [...(res.visit.events || [])].reverse() },
          stateText: STATE_LABELS[res.visit.state] || res.visit.state,
        },
      })
    } catch {
      this.setData({ detail: null })
    } finally {
      this.setData({ loading: false })
    }
  },

  onNote(e: WechatMiniprogram.Input) {
    this.setData({ note: e.detail.value })
  },

  async pickPhoto() {
    if (this.data.submitting) return
    try {
      const url = await capturePhoto()
      if (url) this.setData({ photoUrl: url })
    } catch {
      wx.showToast({ title: '上传照片失败，请重试', icon: 'none' })
    }
  },

  clearPhoto() {
    this.setData({ photoUrl: '' })
  },

  previewPhoto(e: WechatMiniprogram.TouchEvent) {
    const src = String(e.currentTarget.dataset.src || '')
    if (src) wx.previewImage({ current: src, urls: [src] })
  },

  callPhone(e: WechatMiniprogram.TouchEvent) {
    const phone = String(e.currentTarget.dataset.phone || '')
    if (!phone) return
    if (userStore.demo) {
      wx.showToast({ title: '演示模式不拨打电话', icon: 'none' })
      return
    }
    wx.makePhoneCall({ phoneNumber: phone }).catch(() => {})
  },

  async signIn() {
    if (!this.data.detail || this.data.submitting) return
    this.setData({ submitting: true })
    try {
      const loc = await captureLocation()
      const photo = this.data.photoUrl || (await capturePhoto())
      await workerApi.care.act(this.visitId, {
        action: 'start',
        note: [this.data.note.trim(), loc].filter(Boolean).join(' · ') || undefined,
        photo: photo || undefined,
      })
      this.setData({ note: '', photoUrl: '' })
      wx.showToast({ title: '签到成功，开始服务', icon: 'success' })
      await this.load()
    } catch { /* 请求层提示 */ } finally {
      this.setData({ submitting: false })
    }
  },

  async addProgress() {
    if (!this.data.detail || this.data.submitting) return
    if (!this.data.note.trim()) {
      wx.showToast({ title: '请先填写过程记录说明', icon: 'none' })
      return
    }
    this.setData({ submitting: true })
    try {
      await workerApi.care.act(this.visitId, {
        action: 'progress',
        note: this.data.note.trim(),
        photo: this.data.photoUrl || undefined,
      })
      this.setData({ note: '', photoUrl: '' })
      wx.showToast({ title: '已记录服务过程', icon: 'success' })
      await this.load()
    } catch { /* 请求层提示 */ } finally {
      this.setData({ submitting: false })
    }
  },

  async signOut() {
    if (!this.data.detail || this.data.submitting) return
    const confirm = await wx.showModal({
      title: '确认签退提交？',
      content: '签退后服务单将进入「待业主确认」，由业主或授权家属确认后正式完成。',
      confirmText: '确认签退',
    })
    if (!confirm.confirm) return
    this.setData({ submitting: true })
    try {
      const loc = await captureLocation()
      const photo = this.data.photoUrl || (await capturePhoto())
      await workerApi.care.act(this.visitId, {
        action: 'finish',
        note: [this.data.note.trim(), loc].filter(Boolean).join(' · ') || '服务已完成并签退',
        photo: photo || undefined,
      })
      this.setData({ note: '', photoUrl: '' })
      wx.showToast({ title: '已签退，等待业主确认', icon: 'success' })
      await this.load()
    } catch { /* 请求层提示 */ } finally {
      this.setData({ submitting: false })
    }
  },

  async reportAbnormal() {
    if (!this.data.detail || this.data.submitting) return
    const modal = await wx.showModal({
      title: '异常中止服务',
      editable: true,
      placeholderText: '请填写异常原因（如无人应门、身体不适、拒服等）',
      confirmText: '确认中止',
      confirmColor: '#dc2626',
    })
    if (!modal.confirm) return
    const reason = (modal.content || '').trim()
    if (!reason) {
      wx.showToast({ title: '请填写异常原因', icon: 'none' })
      return
    }
    this.setData({ submitting: true })
    try {
      await workerApi.care.act(this.visitId, {
        action: 'abort',
        note: reason,
        photo: this.data.photoUrl || undefined,
      })
      this.setData({ note: '', photoUrl: '' })
      wx.showToast({ title: '已中止并同步物业预警', icon: 'none' })
      await this.load()
    } catch { /* 请求层提示 */ } finally {
      this.setData({ submitting: false })
    }
  },
})
