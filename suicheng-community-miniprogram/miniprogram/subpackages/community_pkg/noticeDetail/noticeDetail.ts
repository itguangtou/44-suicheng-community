import { communityStore } from '../../../store/communityStore'
import type { NoticeItem } from '../../../types/entity'

Page({
  data: {
    notice: null as NoticeItem | null,
  },

  noticeId: '',

  onLoad(query: Record<string, string | undefined>) {
    this.noticeId = query.id || ''
    const n = communityStore.data.notices.find((item) => item.id === this.noticeId)
    if (n) {
      n.read += 1
      communityStore.persist()
      this.setData({ notice: { ...n } })
    }
  },

  call() {
    wx.makePhoneCall({ phoneNumber: '0598-3968110' }).catch(() => undefined)
  },
})
