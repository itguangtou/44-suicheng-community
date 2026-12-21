import { notices } from '../../../api/modules/notices'
import type { NoticeItem } from '../../../types/entity'

const TYPES = ['停水停电', '缴费提醒', '安全检查', '社区活动']

interface NoticeAdminView extends NoticeItem {
  readText: string
}

Page({
  data: {
    showForm: false,
    types: TYPES,
    form: {
      title: '',
      typeIndex: 0,
      content: '',
      top: false,
    },
    list: [] as NoticeAdminView[],
  },

  onShow() {
    this.refresh()
  },

  async refresh() {
    const list: NoticeAdminView[] = (await notices.list().catch(() => [])).map((n) => ({
      ...n,
      readText: `${Math.min(100, Math.round(((n.read || 0) / (n.total || 1)) * 100))}%`,
    }))
    this.setData({ list })
  },

  toggleForm() {
    this.setData({ showForm: !this.data.showForm })
  },

  onTitle(e: WechatMiniprogram.Input) {
    this.setData({ 'form.title': e.detail.value })
  },

  onType(e: WechatMiniprogram.PickerChange) {
    this.setData({ 'form.typeIndex': Number(e.detail.value) })
  },

  onContent(e: WechatMiniprogram.Input) {
    this.setData({ 'form.content': e.detail.value })
  },

  onTop(e: WechatMiniprogram.SwitchChange) {
    this.setData({ 'form.top': e.detail.value })
  },

  async submit() {
    const f = this.data.form
    if (!f.title.trim()) {
      wx.showToast({ title: '请填写公告标题', icon: 'none' })
      return
    }
    if (!f.content.trim()) {
      wx.showToast({ title: '请填写公告正文', icon: 'none' })
      return
    }
    await notices.save({
      title: f.title.trim(),
      type: TYPES[f.typeIndex],
      content: f.content.trim(),
      top: f.top,
    })
    this.setData({
      showForm: false,
      form: { title: '', typeIndex: 0, content: '', top: false },
    })
    this.refresh()
    wx.showToast({ title: '已发布公告', icon: 'success' })
  },

  preview(e: WechatMiniprogram.BaseEvent) {
    const id = String(e.currentTarget.dataset.id)
    const n = this.data.list.find((x) => x.id === id)
    if (!n) return
    wx.showModal({
      title: n.title,
      content: n.content,
      showCancel: false,
      confirmText: '关闭',
    })
  },
})
