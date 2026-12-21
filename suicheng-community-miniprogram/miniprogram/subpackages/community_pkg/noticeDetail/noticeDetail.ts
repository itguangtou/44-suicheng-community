import { userStore } from '../../../store/userStore'
import { notices } from '../../../api/modules/notices'
import type { NoticeItem } from '../../../types/entity'

Page({
  data: {
    communityName: userStore.communityName,
    notice: null as NoticeItem | null,
  },

  noticeId: '',

  async onLoad(query: Record<string, string | undefined>) {
    this.noticeId = query.id || ''
    await notices.read(this.noticeId).catch(() => {})
    const n = (await notices.list().catch(() => [])).find((item) => item.id === this.noticeId)
    if (n) {
      this.setData({ notice: { ...n } })
    }
  },

  call() {
    wx.makePhoneCall({ phoneNumber: '0598-3968110' }).catch(() => undefined)
  },
})
