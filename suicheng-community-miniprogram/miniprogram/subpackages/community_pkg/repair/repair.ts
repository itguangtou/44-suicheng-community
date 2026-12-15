import { communityStore } from '../../../store/communityStore'
import type { RepairItem } from '../../../types/entity'

Page({
  data: {
    repair: null as RepairItem | null,
  },

  repairId: '',

  onLoad(query: Record<string, string | undefined>) {
    this.repairId = query.id || ''
  },

  onShow() {
    const r = communityStore.data.repairs.find((x) => x.id === this.repairId) || null
    this.setData({ repair: r })
  },

  previewPhoto(e: WechatMiniprogram.BaseEvent) {
    const src = String(e.currentTarget.dataset.src || '')
    const urls = this.data.repair?.photoUrls || []
    if (src && urls.length) {
      wx.previewImage({ current: src, urls })
    }
  },

  callWorker() {
    if (!this.data.repair || !this.data.repair.worker) {
      wx.showToast({ title: '暂未指派师傅', icon: 'none' })
      return
    }
    wx.makePhoneCall({ phoneNumber: this.data.repair.phone || '13900006688' }).catch(() => undefined)
  },

  urge() {
    if (!this.data.repair) return
    if (this.data.repair.status === 'completed') {
      wx.showToast({ title: '该工单已完工', icon: 'none' })
      return
    }
    communityStore.urgeRepair(this.repairId)
    this.onShow()
    wx.showModal({
      title: '已发送催办',
      content: '已向物业客服与工程负责人发送加急提醒，将尽快安排师傅联系您。',
      showCancel: false,
      confirmText: '知道了',
    })
  },

  rate() {
    if (!this.data.repair) return
    if (this.data.repair.status !== 'completed') {
      wx.showToast({ title: '工单完成后可提交服务评价', icon: 'none' })
      return
    }
    wx.showToast({ title: '感谢您的服务评价', icon: 'success' })
  },
})
