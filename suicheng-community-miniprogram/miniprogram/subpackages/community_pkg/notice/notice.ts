import { notices } from '../../../api/modules/notices'
import { navigateTo } from '../../../utils/router'

const TYPES = ['全部', '停水停电', '缴费提醒', '安全检查', '社区活动']

interface NoticeView {
  id: string
  title: string
  type: string
  top: boolean
  time: string
  read: number
  total: number
  summary: string
}

Page({
  data: {
    list: [] as NoticeView[],
    types: TYPES,
    active: '全部',
  },

  onShow() {
    this.refresh()
  },

  async refresh() {
    const active = this.data.active
    const list: NoticeView[] = (await notices.list().catch(() => []))
      .filter((n) => active === '全部' || n.type === active)
      .map((n) => ({
        id: n.id,
        title: n.title,
        type: n.type,
        top: n.top,
        time: n.time.slice(0, 10),
        read: n.read,
        total: n.total,
        summary: n.content.replace(/\n/g, ' ').slice(0, 46) + '…',
      }))
    this.setData({ list })
  },

  onType(e: WechatMiniprogram.BaseEvent) {
    this.setData({ active: String(e.currentTarget.dataset.type) }, () => this.refresh())
  },

  open(e: WechatMiniprogram.BaseEvent) {
    navigateTo(`/subpackages/community_pkg/noticeDetail/noticeDetail?id=${e.currentTarget.dataset.id}`)
  },
})
