import { communityStore } from '../../../store/communityStore'
import type { HouseItem } from '../../../types/entity'

interface HouseVerifyView extends HouseItem {
  statusText: string
}

Page({
  data: {
    pending: [] as HouseVerifyView[],
    approved: [] as HouseVerifyView[],
    rejected: [] as HouseVerifyView[],
  },

  onShow() {
    this.refresh()
  },

  refresh() {
    const all: HouseVerifyView[] = communityStore.data.houses.map((h) => ({
      ...h,
      statusText: h.status === 'approved' ? '已认证' : h.status === 'rejected' ? '已驳回' : '待审核',
    }))
    this.setData({
      pending: all.filter((h) => h.status === 'pending'),
      approved: all.filter((h) => h.status === 'approved'),
      rejected: all.filter((h) => h.status === 'rejected'),
    })
  },

  doApprove(e: WechatMiniprogram.BaseEvent) {
    communityStore.approveHouse(String(e.currentTarget.dataset.id))
    this.refresh()
    wx.showToast({ title: '已通过房屋认证', icon: 'success' })
  },

  doReject(e: WechatMiniprogram.BaseEvent) {
    const id = String(e.currentTarget.dataset.id)
    wx.showModal({
      title: '驳回认证申请',
      editable: true,
      placeholderText: '请填写驳回原因',
      success: (res) => {
        if (!res.confirm) return
        communityStore.rejectHouse(id, (res.content || '').trim() || '房屋信息与台账不一致，请核对后重提')
        this.refresh()
        wx.showToast({ title: '已驳回', icon: 'none' })
      },
    })
  },
})
