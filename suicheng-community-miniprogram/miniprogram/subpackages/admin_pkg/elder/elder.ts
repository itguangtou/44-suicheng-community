import { communityStore, yuanShort } from '../../../store/communityStore'
import type { ElderAlertItem, ElderOrderItem, ElderStaffItem } from '../../../types/entity'

const CHECK_OPTS = ['合格', '需整改（已通知护理员）', '优秀（纳入示范案例）']

interface ElderOrderAdminView extends ElderOrderItem {
  subsidyText: string
  payText: string
}

interface StaffOptionView extends ElderStaffItem {
  disabled: boolean
  matched: boolean
  reason: string
}

Page({
  data: {
    tab: 'pending' as 'pending' | 'serving' | 'delivered' | 'alerts' | 'staff',
    tabs: [] as Array<{ key: string; name: string; num: number }>,
    stats: communityStore.elderStats(),
    pending: [] as ElderOrderAdminView[],
    serving: [] as ElderOrderAdminView[],
    delivered: [] as ElderOrderAdminView[],
    alerts: [] as ElderAlertItem[],
    staff: [] as Array<ElderStaffItem & { avatar: string }>,

    showDispatch: false,
    dispatchOrder: {} as Partial<ElderOrderAdminView>,
    staffOptions: [] as StaffOptionView[],
    selectedStaff: -1,

    showCheck: false,
    checkOrder: {} as Partial<ElderOrderAdminView>,
    checkOpts: CHECK_OPTS,
    checkIndex: 0,

    showTrace: false,
    trace: {} as Partial<ElderOrderAdminView>,
  },

  onShow() {
    this.refresh()
  },

  refresh() {
    const stats = communityStore.elderStats()
    const all: ElderOrderAdminView[] = communityStore.data.elderOrders.map((o) => ({
      ...o,
      subsidyText: yuanShort(o.subsidy),
      payText: yuanShort(o.pay),
    }))
    const pending = all.filter((o) => o.status === 'pending')
    const serving = all.filter((o) => o.status === 'accepted' || o.status === 'serving')
    const delivered = all.filter((o) => o.status === 'delivered')
    const alerts = communityStore.data.elderAlerts
    const staff = communityStore.data.elderStaff.map((s) => ({
      ...s,
      avatar: s.name.slice(0, 1),
    }))

    this.setData({
      stats,
      pending,
      serving,
      delivered,
      alerts,
      staff,
      tabs: [
        { key: 'pending', name: '待派单', num: stats.pending },
        { key: 'serving', name: '服务中', num: serving.length },
        { key: 'delivered', name: '待确认', num: stats.delivered },
        { key: 'alerts', name: '应急接警', num: stats.alertsTodo },
        { key: 'staff', name: '服务人员', num: 0 },
      ],
    })
  },

  onTab(e: WechatMiniprogram.BaseEvent) {
    this.setData({ tab: e.currentTarget.dataset.key as 'pending' | 'serving' | 'delivered' | 'alerts' | 'staff' })
  },

  onDispatch(e: WechatMiniprogram.BaseEvent) {
    const id = String(e.currentTarget.dataset.id)
    const o = this.data.pending.find((x) => x.id === id)
    if (!o) return
    const options: StaffOptionView[] = communityStore.data.elderStaff.map((s) => {
      const matched = s.items.indexOf(o.serviceId) > -1
      const onDuty = s.status === '在岗'
      const reason = !onDuty
        ? '当前休息，暂不可派单'
        : matched
          ? `具备${s.itemNames.join(' / ')}资质`
          : '未取得该项目资质'
      return {
        ...s,
        disabled: !matched || !onDuty,
        matched: matched && onDuty,
        reason,
      }
    })
    const first = options.findIndex((x) => x.matched)
    this.setData({
      showDispatch: true,
      dispatchOrder: o,
      staffOptions: options,
      selectedStaff: first,
    })
  },

  closeDispatch() {
    this.setData({ showDispatch: false })
  },

  selectStaff(e: WechatMiniprogram.BaseEvent) {
    const idx = Number(e.currentTarget.dataset.index)
    const item = this.data.staffOptions[idx]
    if (!item || item.disabled) {
      wx.showToast({ title: item ? item.reason : '不可选择', icon: 'none' })
      return
    }
    this.setData({ selectedStaff: idx })
  },

  doDispatch() {
    if (!this.data.dispatchOrder.id || this.data.selectedStaff < 0) return
    const st = this.data.staffOptions[this.data.selectedStaff]
    if (!st) return
    const res = communityStore.elderDispatch(this.data.dispatchOrder.id, st.id)
    wx.showToast({ title: res.msg, icon: res.ok ? 'success' : 'none' })
    this.setData({ showDispatch: false })
    this.refresh()
  },

  onStart(e: WechatMiniprogram.BaseEvent) {
    const res = communityStore.elderStartWork(String(e.currentTarget.dataset.id))
    wx.showToast({ title: res.msg || '操作完成', icon: res.ok ? 'success' : 'none' })
    this.refresh()
  },

  onFinish(e: WechatMiniprogram.BaseEvent) {
    const res = communityStore.elderFinishWork(String(e.currentTarget.dataset.id))
    wx.showToast({ title: res.msg, icon: res.ok ? 'success' : 'none' })
    this.refresh()
  },

  onSpotCheck(e: WechatMiniprogram.BaseEvent) {
    const id = String(e.currentTarget.dataset.id)
    const o = this.data.serving.find((x) => x.id === id)
    if (!o) return
    this.setData({ showCheck: true, checkOrder: o, checkIndex: 0 })
  },

  closeCheck() {
    this.setData({ showCheck: false })
  },

  chooseCheck(e: WechatMiniprogram.BaseEvent) {
    this.setData({ checkIndex: Number(e.currentTarget.dataset.index) })
  },

  doCheck() {
    if (!this.data.checkOrder.id) return
    const msg = communityStore.elderSpotCheck(this.data.checkOrder.id, CHECK_OPTS[this.data.checkIndex])
    this.setData({ showCheck: false })
    this.refresh()
    wx.showToast({ title: msg, icon: 'success' })
  },

  onUrge(e: WechatMiniprogram.BaseEvent) {
    const msg = communityStore.elderUrgeConfirm(String(e.currentTarget.dataset.id))
    this.refresh()
    wx.showToast({ title: msg, icon: 'none' })
  },

  onAdminConfirm(e: WechatMiniprogram.BaseEvent) {
    const id = String(e.currentTarget.dataset.id)
    wx.showModal({
      title: '核实后复核结单',
      content: '请确认已电话联系老人与紧急联系人核实服务质量无异议。确认复核？',
      success: (res) => {
        if (!res.confirm) return
        const r = communityStore.elderAdminConfirm(id)
        wx.showToast({ title: r.msg, icon: r.ok ? 'success' : 'none' })
        this.refresh()
      },
    })
  },

  onHandleAlert(e: WechatMiniprogram.BaseEvent) {
    const id = String(e.currentTarget.dataset.id)
    wx.showModal({
      title: '应急接警处置',
      editable: true,
      placeholderText: '记录现场核实与处置情况…',
      success: (res) => {
        if (!res.confirm) return
        communityStore.elderHandleAlert(id, (res.content || '').trim())
        this.refresh()
        wx.showToast({ title: '已完成接警处置', icon: 'success' })
      },
    })
  },

  showAlertDetail(e: WechatMiniprogram.BaseEvent) {
    const id = String(e.currentTarget.dataset.id)
    const a = this.data.alerts.find((x) => x.id === id)
    if (!a) return
    wx.showModal({
      title: `${a.type} · 处置记录`,
      content: `老人：${a.elderName}\n地址：${a.house}\n触发时间：${a.time}\n处置人：${a.handler}\n记录：${a.handleText}`,
      showCancel: false,
      confirmText: '关闭',
    })
  },

  showDetail(e: WechatMiniprogram.BaseEvent) {
    const id = String(e.currentTarget.dataset.id)
    const o = communityStore.data.elderOrders.find((x) => x.id === id)
    if (!o) return
    this.setData({
      showTrace: true,
      trace: { ...o, subsidyText: yuanShort(o.subsidy), payText: yuanShort(o.pay) },
    })
  },

  closeTrace() {
    this.setData({ showTrace: false })
  },
})
