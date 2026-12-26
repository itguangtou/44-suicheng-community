import { personalApi, type Address } from '../../../api/modules/personal'
import { houseApi } from '../../../api/modules/house'
import { userStore } from '../../../store/userStore'

function blank(): Address {
  return { recipient: '', phone: userStore.userInfo?.phone || '', detail: '', tag: '', primary: false }
}

Page({
  data: {
    homes: [] as string[],
    list: [] as Address[],
    draft: blank(),
    editing: false,
    busy: false,
    error: false,
    choosing: false,
    managing: false,
    selected: {} as Record<string, boolean>,
    selectedCount: 0,
  },
  onLoad(query: Record<string, string | undefined>) {
    this.setData({ choosing: query.choose === '1' })
    this.load()
  },
  async load() {
    this.setData({ busy: true, error: false, managing: false, selected: {}, selectedCount: 0 })
    try {
      const list = await personalApi.addresses()
      this.setData({ list })
    } catch {
      this.setData({ error: true })
    } finally { this.setData({ busy: false }) }
  },
  toggleManage() {
    if (this.data.busy || this.data.error || !this.data.list.length) return
    this.setData({ managing: !this.data.managing, selected: {}, selectedCount: 0 })
  },
  toggleAll() {
    const { list, managing, busy, selectedCount } = this.data
    if (!managing || busy) return
    const selected: Record<string, boolean> = {}
    if (selectedCount !== list.length) {
      for (const row of list) if (row.id != null) selected[row.id] = true
    }
    this.setData({ selected, selectedCount: Object.keys(selected).length })
  },
  tapAddress(e: WechatMiniprogram.TouchEvent) {
    if (this.data.busy) return
    const row = this.data.list[e.currentTarget.dataset.index]
    if (!row || row.id == null) return
    if (this.data.managing) {
      const selected = { ...this.data.selected }
      if (selected[row.id]) delete selected[row.id]
      else selected[row.id] = true
      this.setData({ selected, selectedCount: Object.keys(selected).length })
      return
    }
    if (!this.data.choosing) return this.edit(e)
    this.getOpenerEventChannel?.().emit?.('address', row)
    wx.navigateBack()
  },
  edit(e: WechatMiniprogram.TouchEvent) {
    if (this.data.busy || this.data.managing) return
    const row = this.data.list[e.currentTarget.dataset.index]
    this.setData({ draft: row ? { ...row } : { ...blank(), primary: !this.data.list.length }, editing: true, homes: [] })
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
  async removeSelected() {
    const { managing, busy, selected, list } = this.data
    if (!managing || busy) return
    const ids = list.map(row => row.id).filter((id): id is string | number => id != null && selected[id])
    if (!ids.length) return
    this.setData({ busy: true })
    let removed = 0
    try {
      const result = await wx.showModal({
        title: '删除选中的 ' + ids.length + ' 个地址？',
        content: '删除后无法恢复，历史订单的地址不会改变。',
        confirmText: '删除',
        confirmColor: '#d93036',
      })
      if (!result.confirm) return
      for (const id of ids) {
        await personalApi.remove(id)
        removed++
      }
      wx.showToast({ title: '已删除 ' + removed + ' 个地址', icon: 'success' })
      await this.load()
    } catch {
      await this.load()
      wx.showToast({ title: removed ? '已删除 ' + removed + ' 个，其余请重试' : '删除失败，请重试', icon: 'none' })
    } finally {
      this.setData({ busy: false })
    }
  },
})
