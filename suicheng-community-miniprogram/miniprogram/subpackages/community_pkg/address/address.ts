import { personalApi, type Address } from '../../../api/modules/personal'
import { houseApi } from '../../../api/modules/house'
import { userStore } from '../../../store/userStore'

function blank(): Address {
  return { recipient: '', phone: userStore.userInfo?.phone || '', detail: '', tag: '', primary: false }
}

Page({
  data: { homes: [] as string[], list: [] as Address[], draft: blank(), editing: false, busy: false, error: false, choosing: false },
  onLoad(query: Record<string, string | undefined>) {
    this.setData({ choosing: query.choose === '1' })
    this.load()
  },
  async load() {
    this.setData({ busy: true, error: false })
    try {
      const list = await personalApi.addresses()
      this.setData({ list })
    } catch {
      this.setData({ error: true })
    } finally { this.setData({ busy: false }) }
  },
  choose(e: WechatMiniprogram.TouchEvent) {
    if (!this.data.choosing || this.data.busy) return
    this.getOpenerEventChannel?.().emit?.('address', this.data.list[e.currentTarget.dataset.index])
    wx.navigateBack()
  },
  edit(e: WechatMiniprogram.TouchEvent) {
    const row = this.data.list[e.currentTarget.dataset.index]
    this.setData({ draft: row ? { ...row } : { ...blank(), primary: !this.data.list.length }, editing: true })
  },
  cancel() { if (!this.data.busy) this.setData({ editing: false }) },
  input(e: WechatMiniprogram.Input) {
    this.setData({ ['draft.' + e.currentTarget.dataset.key]: e.detail.value })
  },
  toggle() { this.setData({ 'draft.primary': !this.data.draft.primary }) },
  async importHouse() {
    try {
      const homes = await houseApi.listMyHouses()
      if (!homes.length) { wx.showToast({ title: '暂无已认证的房屋', icon: 'none' }); return }
      const names = homes.map(h => h.fullRoom.startsWith(h.communityName) ? h.fullRoom : h.communityName + ' ' + h.fullRoom)
      this.setData({ homes: names })
    } catch { /* 请求层提示 */ }
  },
  useHouse(e: WechatMiniprogram.TouchEvent) {
    this.setData({ 'draft.detail': e.currentTarget.dataset.name, homes: [] })
  },
  async save() {
    if (this.data.busy) return
    const d = this.data.draft
    if (!d.recipient.trim() || !d.detail.trim() || !/^1[3-9]\d{9}$/.test(d.phone)) {
      wx.showToast({ title: '请填写收货人、有效手机号和地址', icon: 'none' })
      return
    }
    this.setData({ busy: true })
    try {
      await personalApi.save(d)
      this.setData({ editing: false, homes: [] })
      await this.load()
    } catch { this.setData({ busy: false }) }
  },
  async remove(e: WechatMiniprogram.TouchEvent) {
    const id = e.currentTarget.dataset.id
    if (this.data.busy || !(await wx.showModal({ title: '删除收货地址？', content: '历史订单的地址不会改变。' })).confirm) return
    this.setData({ busy: true })
    try {
      await personalApi.remove(id)
      await this.load()
    } catch { this.setData({ busy: false }) }
  },
})
