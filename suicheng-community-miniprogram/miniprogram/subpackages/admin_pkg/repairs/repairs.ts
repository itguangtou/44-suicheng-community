import { repairsApi } from '../../../api/modules/repairs'
import type { RepairItem } from '../../../types/entity'

const TABS = [
  { key: 'pending', name: '待派单' },
  { key: 'serving', name: '处理中' },
  { key: 'completed', name: '已完工' },
] as const

interface RepairRowView extends RepairItem {
  lastText: string
  lastTime: string
}

Page({
  data: {
    tabs: TABS,
    active: 'pending' as 'pending' | 'serving' | 'completed',
    count: { pending: 0, serving: 0, completed: 0 },
    list: [] as RepairRowView[],
    emptyText: '暂无待派单报修',
  },

  onShow() {
    this.refresh()
  },

  async refresh() {
    const all = await repairsApi.list('desk').catch(() => [])
    const active = this.data.active
    const count = {
      pending: all.filter((r) => r.status === 'pending').length,
      serving: all.filter((r) => r.status === 'serving').length,
      completed: all.filter((r) => r.status === 'completed').length,
    }
    const list: RepairRowView[] = all
      .filter((r) => r.status === active)
      .map((r) => {
        const last = r.timeline[r.timeline.length - 1]
        return {
          ...r,
          lastText: last ? last.text : '',
          lastTime: last ? last.time : '',
        }
      })

    this.setData({
      count,
      list,
      emptyText: active === 'pending' ? '当前无待派单工单' : active === 'serving' ? '当前无处理中工单' : '暂无已完工工单',
    })
  },

  onTab(e: WechatMiniprogram.BaseEvent) {
    this.setData({ active: e.currentTarget.dataset.key as 'pending' | 'serving' | 'completed' }, () => this.refresh())
  },

  async action(id: string, action: string, data: object = {}) {
    try {
      await repairsApi.act('desk', id, action, data)
      await this.refresh()
    } catch { /* 请求层提示 */ }
  },

  async onDispatch(e: WechatMiniprogram.BaseEvent) {
    const id = String(e.currentTarget.dataset.id)
    const workers = await repairsApi.workers().catch(() => [])
    if (!workers.length) {
      wx.showToast({ title: '请先在后台登记维修人员', icon: 'none' })
      return
    }
    this.setData({ workers, dispatchId: id })
  },
  pick(e: WechatMiniprogram.BaseEvent) {
    const { id, worker } = e.currentTarget.dataset
    this.setData({ dispatchId: '' })
    this.action(id, 'assign', { workerId: worker })
  },
  process(e: WechatMiniprogram.BaseEvent) {
    const { id, action, title } = e.currentTarget.dataset
    const editable = action !== 'urge' && action !== 'arrive'
    wx.showModal({
      title, editable, placeholderText: '填写处理记录',
      success: res => {
        if (res.confirm && (!editable || res.content?.trim())) this.action(id, action, { note: res.content })
      },
    })
  },

  showDetail(e: WechatMiniprogram.BaseEvent) {
    const id = String(e.currentTarget.dataset.id)
    const r = this.data.list.find((x) => x.id === id)
    if (!r) return
    const trace = r.timeline.map((t) => `${t.time}  ${t.text}`).join('\n')
    wx.showModal({
      title: `${r.type} · 处理记录`,
      content: trace || '暂无处理记录',
      showCancel: false,
      confirmText: '知道了',
    })
  },
})
