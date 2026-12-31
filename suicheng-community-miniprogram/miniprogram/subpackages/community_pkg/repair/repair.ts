import { userStore } from '../../../store/userStore'
import { repairsApi, type Ticket } from '../../../api/modules/repairs'

Page({
  data: {
    repair: null as Ticket | null,
  },

  repairId: '',

  onLoad(query: Record<string, string | undefined>) {
    this.repairId = query.id || ''
  },

  async onShow() {
    try {
      const list = await repairsApi.list('mine')
      const found = list.find(r => r.id === this.repairId) || null
      this.setData({ repair: found ? { ...found, timeline: [...(found.timeline || [])].reverse() } : null })
    } catch { this.setData({ repair: null }) }
  },

  previewPhoto(e: WechatMiniprogram.BaseEvent) {
    const src = String(e.currentTarget.dataset.src || '')
    const urls = this.data.repair?.photoUrls || []
    if (src && urls.length) {
      wx.previewImage({ current: src, urls })
    }
  },

  previewFinishPhoto(e: WechatMiniprogram.BaseEvent) {
    const src = String(e.currentTarget.dataset.src || '')
    const urls = this.data.repair?.finishPhotos || []
    if (src && urls.length) {
      wx.previewImage({ current: src, urls })
    }
  },

  callWorker() {
    const phoneNumber = this.data.repair?.phone
    if (userStore.demo) { wx.showToast({title:'演示模式不拨打电话',icon:'none'}); return }
    if (phoneNumber) wx.makePhoneCall({ phoneNumber }).catch(() => {})
  },

  async act(action: 'urge' | 'rate', data: {score?: number} = {}) {
    try {
      await repairsApi.act('mine',this.repairId,action,data)
      await this.onShow()
    } catch { /* 请求层提示 */ }
  },

  urge() { this.act('urge') },
  rate() {
    wx.showActionSheet({
      itemList: ['5 星','4 星','3 星','2 星','1 星'],
      success: res => this.act('rate', { score: 5 - res.tapIndex }),
    })
  },
})
