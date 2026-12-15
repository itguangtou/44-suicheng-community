import { communityStore } from '../../../store/communityStore'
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

  refresh() {
    const all = communityStore.data.repairs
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

  onDispatch(e: WechatMiniprogram.BaseEvent) {
    const id = String(e.currentTarget.dataset.id)
    const workers = communityStore.workers()
    wx.showActionSheet({
      itemList: workers.map((w) => `${w.name}（${w.skill} · 在手 ${w.load} 单）`),
      success: (res) => {
        const chosen = workers[res.tapIndex]
        if (!chosen) return
        const r = communityStore.dispatchRepair(id, chosen.name)
        if (!r.ok) {
          wx.showToast({ title: r.msg || '派单失败', icon: 'none' })
          return
        }
        this.refresh()
        wx.showToast({ title: `已指派给${chosen.name}`, icon: 'success' })
      },
    })
  },

  onUrge(e: WechatMiniprogram.BaseEvent) {
    communityStore.urgeRepair(String(e.currentTarget.dataset.id))
    this.refresh()
    wx.showToast({ title: '已向师傅发送催办', icon: 'none' })
  },

  onFinish(e: WechatMiniprogram.BaseEvent) {
    const id = String(e.currentTarget.dataset.id)
    wx.showModal({
      title: '确认完工',
      content: '确认该报修已维修完毕并回访正常？',
      success: (res) => {
        if (!res.confirm) return
        communityStore.finishRepair(id, '现场维修验收合格，已完工')
        this.refresh()
        wx.showToast({ title: '工单已完工', icon: 'success' })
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
