import { care } from '../../../api/modules/care'
Page({
  data: { rows: [] as Awaited<ReturnType<typeof care.visits>>, busy: false, failed: false, regular: false },
  profile: '',
  onLoad(query: Record<string,string | undefined>) {
    this.profile = query.profile || ''
    this.setData({ regular: query.regular === '1' })
  },
  async onShow() {
    this.setData({ busy: true, failed: false })
    try {
      const rows = await care.visits()
      this.setData({ rows: rows.filter(v => this.data.regular ? !v.profileId : v.profileId === this.profile) })
    } catch { this.setData({ failed: true, rows: [] }) }
    finally { this.setData({ busy: false }) }
  },
  async action(e: WechatMiniprogram.TouchEvent) {
    const { id, action } = e.currentTarget.dataset
    let stars: number | undefined
    let note = ''
    if (action === 'rate') {
      const pick = await wx.showActionSheet({ itemList: ['5 星','4 星','3 星','2 星','1 星'] }).catch(() => null)
      if (!pick) return
      stars = 5 - pick.tapIndex
    } else {
      const res = await wx.showModal({
        title: action === 'confirm' ? '确认本次服务已完成？' : '提交投诉',
        editable: action === 'complain', placeholderText: '请描述问题',
      })
      if (!res.confirm) return
      note = res.content || ''
    }
    await care.write('visits/'+id,{ action, stars, note })
    await this.onShow()
  },
  preview(e: WechatMiniprogram.TouchEvent) { wx.previewImage({ urls: [e.currentTarget.dataset.url] }) },
})
