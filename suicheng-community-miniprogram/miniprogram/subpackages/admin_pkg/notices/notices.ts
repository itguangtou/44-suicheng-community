import { notices } from '../../../api/modules/notices'
import type { NoticeItem } from '../../../types/entity'

const DEFAULT_TYPES = ['停水停电', '缴费提醒', '安全检查', '社区活动', '公开公告']

interface NoticeAdminView extends NoticeItem {
  readText: string
}

function emptyForm() {
  return {
    id: '',
    title: '',
    typeIndex: 0,
    content: '',
    top: false,
  }
}

Page({
  data: {
    showForm: false,
    types: [...DEFAULT_TYPES],
    form: emptyForm(),
    list: [] as NoticeAdminView[],
  },

  onShow() {
    this.loadCategories()
    this.refresh()
  },

  async loadCategories() {
    const cats = await notices.categories().catch(() => [])
    const names = cats.map((c) => c.name).filter(Boolean)
    if (names.length > 0) {
      this.setData({ types: names })
    }
  },

  async refresh() {
    const list: NoticeAdminView[] = (await notices.list().catch(() => [])).map((n) => {
      const total = n.total || 0
      const rate = total > 0 ? Math.min(100, Math.round(((n.read || 0) / total) * 100)) : 0
      return {
        ...n,
        readText: `${rate}%`,
      }
    })
    this.setData({ list })
  },

  toggleForm() {
    if (this.data.showForm) {
      this.setData({ showForm: false, form: emptyForm() })
    } else {
      this.setData({ showForm: true, form: emptyForm() })
    }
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

  editNotice(e: WechatMiniprogram.BaseEvent) {
    const id = String(e.currentTarget.dataset.id)
    const target = this.data.list.find((x) => x.id === id)
    if (!target) return
    const types = [...this.data.types]
    let typeIdx = types.indexOf(target.type)
    if (typeIdx < 0 && target.type) {
      types.push(target.type)
      typeIdx = types.length - 1
    }
    this.setData({
      types,
      showForm: true,
      form: {
        id: target.id,
        title: target.title,
        typeIndex: Math.max(0, typeIdx),
        content: target.content,
        top: Boolean(target.top),
      },
    })
    wx.pageScrollTo({ scrollTop: 0, duration: 200 })
  },

  cancelEdit() {
    this.setData({ showForm: false, form: emptyForm() })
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
    const isEdit = Boolean(f.id)
    await notices.save({
      id: f.id || undefined,
      title: f.title.trim(),
      type: this.data.types[f.typeIndex] || DEFAULT_TYPES[0],
      content: f.content.trim(),
      top: f.top,
    })
    this.setData({
      showForm: false,
      form: emptyForm(),
    })
    await this.refresh()
    wx.showToast({ title: isEdit ? '公告已更新' : '已发布公告', icon: 'success' })
  },

  remindNotice(e: WechatMiniprogram.BaseEvent) {
    const id = String(e.currentTarget.dataset.id)
    const target = this.data.list.find((x) => x.id === id)
    if (!target) return
    const total = target.total || 0
    const read = target.read || 0
    if (total > 0 && read >= total) {
      wx.showToast({ title: '所有在册房屋均已阅读', icon: 'none' })
      return
    }
    wx.showModal({
      title: '发送二次提醒',
      content: `当前已读 ${read}/${total} 户。短信通道审核中，确认后将向未读户执行模拟短信推送并记录。`,
      confirmText: '模拟推送',
      success: async (res) => {
        if (!res.confirm) return
        try {
          const result = await notices.remind(id)
          const skipTip = result.skippedCount > 0 ? `，跳过 ${result.skippedCount} 户无手机号` : ''
          wx.showModal({
            title: '模拟短信已推送',
            content: `未读户共 ${result.targetHouses} 户，已模拟发送 ${result.sentCount} 个手机号${skipTip}。`,
            showCancel: false,
          })
          this.refresh()
        } catch {
          // request 层已提示
        }
      },
    })
  },

  removeNotice(e: WechatMiniprogram.BaseEvent) {
    const id = String(e.currentTarget.dataset.id)
    const target = this.data.list.find((x) => x.id === id)
    if (!target) return
    wx.showModal({
      title: '下架公告',
      content: `确认下架「${target.title}」吗？下架后业主端将不再展示。`,
      confirmColor: '#dc2626',
      confirmText: '确认下架',
      success: async (res) => {
        if (!res.confirm) return
        try {
          await notices.remove(id)
          if (this.data.form.id === id) {
            this.setData({ showForm: false, form: emptyForm() })
          }
          await this.refresh()
          wx.showToast({ title: '公告已下架', icon: 'success' })
        } catch {
          // request 层已提示
        }
      },
    })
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
