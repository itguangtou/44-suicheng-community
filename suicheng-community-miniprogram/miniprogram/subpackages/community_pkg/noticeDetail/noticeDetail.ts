import { userStore } from '../../../store/userStore'
import { notices } from '../../../api/modules/notices'
import type { NoticeItem } from '../../../types/entity'

Page({
  data: {
    communityName: userStore.communityName,
    notice: null as NoticeItem | null,
    servicePhone: '',
  },

  noticeId: '',

  async onLoad(query: Record<string, string | undefined>) {
    this.noticeId = query.id || ''
    if (userStore.token) await notices.read(this.noticeId).catch(() => {})
    const n = (await notices.list().catch(() => [])).find((item) => item.id === this.noticeId)
    if (n) {
      this.setData({
        communityName: userStore.communityName || '荷香东苑',
        notice: { ...n },
        servicePhone: (n.servicePhone || '').trim(),
      })
    }
  },

  call() {
    const phone = this.data.servicePhone
    if (!phone) {
      wx.showToast({ title: '物业暂未配置联系电话', icon: 'none' })
      return
    }
    if (userStore.demo) { wx.showToast({title:'演示模式不拨打电话',icon:'none'}); return }
    wx.makePhoneCall({ phoneNumber: phone }).catch(() => undefined)
  },
})
