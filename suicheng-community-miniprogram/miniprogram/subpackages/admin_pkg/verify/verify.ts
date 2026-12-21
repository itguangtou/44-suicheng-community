import { houseApi, type HouseMemberVo } from '../../../api/modules/house'

interface HouseVerifyView extends HouseMemberVo {
  statusText: string
  applyTimeText: string
}

Page({
  data: {
    current: 1,
    total: 0,
    filter: 'pending',
    keyword: '',
    filters: [{ key: 'pending', name: '待审核' }, { key: 'approved', name: '已认证' }, { key: 'rejected', name: '已驳回' }],
    pending: [] as HouseVerifyView[],
    approved: [] as HouseVerifyView[],
    rejected: [] as HouseVerifyView[],
  },

  onShow() {
    this.refresh()
  },

  search(e: WechatMiniprogram.Input) {
    this.setData({ keyword: e.detail.value.trim(), current: 1 })
    this.refresh()
  },

  select(e: WechatMiniprogram.TouchEvent) {
    this.setData({ filter: e.currentTarget.dataset.key, current: 1 })
    this.refresh()
  },

  turn(e: WechatMiniprogram.TouchEvent) {
    this.setData({ current: this.data.current + Number(e.currentTarget.dataset.step) })
    this.refresh()
  },

  revision: 0,
  async refresh() {
    const rev = ++this.revision
    const { current, keyword, filter } = this.data
    this.setData({ pending: [], approved: [], rejected: [], total: 0 })
    try {
      const res = await houseApi.pageVerify({ current, size: 20, keyword, authStatus: filter })
      if (rev !== this.revision) return
      if (!res.records.length && current > 1) {
        this.setData({ current: current - 1 })
        this.refresh()
        return
      }
      const all: HouseVerifyView[] = (res.records || []).map((item) => ({
        ...item,
        fullRoom: item.fullRoom || `房屋 #${item.houseId}`,
        statusText: item.authStatus === 'approved' ? '已认证' : item.authStatus === 'rejected' ? '已驳回' : '待审核',
        applyTimeText: item.createdAt ? item.createdAt.replace('T', ' ').slice(0, 16) : '—',
      }))
      this.setData({
        total: res.total,
        pending: all.filter((h) => h.authStatus === 'pending'),
        approved: all.filter((h) => h.authStatus === 'approved'),
        rejected: all.filter((h) => h.authStatus === 'rejected'),
      })
    } catch {
      // request 层已提示
    }
  },

  async doApprove(e: WechatMiniprogram.BaseEvent) {
    const id = String(e.currentTarget.dataset.id)
    const target = this.data.pending.find((item) => String(item.id) === id)
    if (target?.relation === '租户') {
      wx.showModal({
        title: '设置租户有效期截止日',
        editable: true,
        placeholderText: '格式：YYYY-MM-DD',
        success: async (res) => {
          if (!res.confirm) return
          const validUntil = (res.content || '').trim()
          if (!/^\d{4}-\d{2}-\d{2}$/.test(validUntil)) {
            wx.showToast({ title: '请填写有效截止日期', icon: 'none' })
            return
          }
          await houseApi.approveVerify(id, validUntil)
          await this.refresh()
          wx.showToast({ title: '已通过租户认证', icon: 'success' })
        },
      })
      return
    }
    await houseApi.approveVerify(id)
    await this.refresh()
    wx.showToast({ title: '已通过房屋认证', icon: 'success' })
  },

  doReject(e: WechatMiniprogram.BaseEvent) {
    const id = String(e.currentTarget.dataset.id)
    wx.showModal({
      title: '驳回认证申请',
      editable: true,
      placeholderText: '请填写驳回原因',
      success: async (res) => {
        if (!res.confirm) return
        const reason = (res.content || '').trim() || '房屋信息与台账不一致，请核对后重提'
        await houseApi.rejectVerify(id, reason)
        await this.refresh()
        wx.showToast({ title: '已驳回', icon: 'none' })
      },
    })
  },
})
