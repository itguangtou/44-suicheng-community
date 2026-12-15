import { communityStore, nowText } from '../../../store/communityStore'
import type { ElderHealthIndicator, ElderHealthState } from '../../../types/entity'

type HealthKey = ElderHealthIndicator['key']

const KEY_HINT: Record<HealthKey, { ph: string; hint: string }> = {
  bp: { ph: '如：132/82', hint: '格式：收缩压/舒张压，正常参考 < 140/90 mmHg' },
  glu: { ph: '如：6.1', hint: '空腹参考值 3.9—6.1 mmol/L，高于 7.0 将触发提醒' },
  hr: { ph: '如：72', hint: '静息心率参考 60—100 次/分' },
  spo2: { ph: '如：97', hint: '正常参考 95%—100%，低于 95% 将触发提醒' },
  temp: { ph: '如：36.5', hint: '正常参考 36.0—37.2 ℃' },
}

const ALERT_OPTS = ['已电话联系老人并确认状态平稳', '已预约护理员明天上门复测', '已预约社区医生随访']

type HealthAlertItem = ElderHealthState['alerts'][number]

Page({
  data: {
    elder: communityStore.data.elderProfile.elder,
    measuredAt: '',
    indicators: [] as ElderHealthIndicator[],
    bp: [] as ElderHealthState['bp'],
    plans: [] as ElderHealthState['plans'],
    meds: [] as ElderHealthState['meds'],
    medDone: 0,
    openAlerts: [] as HealthAlertItem[],
    weekly: communityStore.data.elderHealth.weekly,
    authorize: communityStore.data.elderHealth.authorize,

    showAdd: false,
    addKey: 'bp' as HealthKey,
    addKeyName: '血压',
    addUnit: 'mmHg',
    addPlaceholder: KEY_HINT.bp.ph,
    addHint: KEY_HINT.bp.hint,
    addValue: '',
    nowText: '',

    showAlert: false,
    curAlert: {} as Partial<HealthAlertItem>,
    alertOpts: ALERT_OPTS,
    alertOpt: 0,
  },

  onShow() {
    this.refresh()
  },

  refresh() {
    const h = communityStore.data.elderHealth
    const openAlerts = h.alerts.filter((a) => !a.handled)
    const medDone = h.meds.filter((m) => m.done).length
    this.setData({
      elder: communityStore.data.elderProfile.elder,
      measuredAt: h.measuredAt,
      indicators: h.indicators,
      bp: h.bp,
      plans: h.plans,
      meds: h.meds,
      medDone,
      openAlerts,
      weekly: h.weekly,
      authorize: h.authorize,
      nowText: nowText().slice(5, 16),
    })
  },

  openAdd() {
    this.setData({ showAdd: true, addValue: '', nowText: nowText().slice(5, 16) })
  },

  closeAdd() {
    this.setData({ showAdd: false })
  },

  chooseKey(e: WechatMiniprogram.BaseEvent) {
    const key = e.currentTarget.dataset.key as HealthKey
    const ind = this.data.indicators.find((i) => i.key === key)
    if (!ind) return
    const cfg = KEY_HINT[key]
    this.setData({
      addKey: key,
      addKeyName: ind.name,
      addUnit: ind.unit,
      addPlaceholder: cfg.ph,
      addHint: cfg.hint,
      addValue: '',
    })
  },

  onValue(e: WechatMiniprogram.Input) {
    this.setData({ addValue: e.detail.value })
  },

  saveHealth() {
    const res = communityStore.elderAddHealth(this.data.addKey, this.data.addValue.trim())
    if (!res.ok) {
      wx.showToast({ title: res.msg, icon: 'none' })
      return
    }
    this.setData({ showAdd: false })
    this.refresh()
    wx.showToast({ title: res.msg, icon: 'none' })
  },

  openAlert(e: WechatMiniprogram.BaseEvent) {
    const id = String(e.currentTarget.dataset.id)
    const a = this.data.openAlerts.find((x) => x.id === id)
    if (!a) return
    this.setData({ showAlert: true, curAlert: a, alertOpt: 0 })
  },

  closeAlert() {
    this.setData({ showAlert: false })
  },

  chooseOpt(e: WechatMiniprogram.BaseEvent) {
    this.setData({ alertOpt: Number(e.currentTarget.dataset.index) })
  },

  handleAlert() {
    if (!this.data.curAlert.id) return
    communityStore.elderHandleHealthAlert(this.data.curAlert.id, ALERT_OPTS[this.data.alertOpt])
    this.setData({ showAlert: false })
    this.refresh()
    wx.showToast({ title: '已处理', icon: 'success' })
  },

  toggleMed(e: WechatMiniprogram.BaseEvent) {
    communityStore.elderToggleMed(Number(e.currentTarget.dataset.index))
    this.refresh()
  },

  exportWeekly() {
    const w = this.data.weekly
    wx.showModal({
      title: `健康周报（${w.period}）`,
      content: `${w.text}\n\n本周测量 ${w.measured} 次，异常 ${w.abnormal} 次，上门照护 ${w.visits} 次。`,
      confirmText: '复制摘要',
      cancelText: '关闭',
      success: (res) => {
        if (res.confirm) {
          wx.setClipboardData({ data: `${this.data.elder.name}健康周报(${w.period})：${w.text}` })
        }
      },
    })
  },

  toggleAuth(e: WechatMiniprogram.SwitchChange) {
    const key = e.currentTarget.dataset.key as 'family' | 'property' | 'doctor'
    communityStore.elderToggleAuth(key, e.detail.value)
    this.refresh()
    wx.showToast({ title: e.detail.value ? '已开启授权' : '已撤回该项授权', icon: 'none' })
  },

  revokeAll() {
    wx.showModal({
      title: '撤回全部授权',
      content: '撤回后，家属、物业及家庭医生将不再能查看您的健康档案数据。',
      confirmColor: '#dc2626',
      success: (res) => {
        if (!res.confirm) return
        communityStore.elderToggleAuth('family', false)
        communityStore.elderToggleAuth('property', false)
        communityStore.elderToggleAuth('doctor', false)
        this.refresh()
        wx.showToast({ title: '已全部撤回', icon: 'none' })
      },
    })
  },
})
