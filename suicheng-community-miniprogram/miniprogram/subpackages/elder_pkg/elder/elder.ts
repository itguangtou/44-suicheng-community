import { communityStore, yuanShort } from '../../../store/communityStore'
import { navigateTo } from '../../../utils/router'
import type { ElderOrderItem, ElderServiceCategory } from '../../../types/entity'

interface ElderServiceView extends ElderServiceCategory {
  softBg: string
  tagClass: string
  fromText: string
}

interface ActiveOrderView extends ElderOrderItem {
  subsidyText: string
  payText: string
}

Page({
  data: {
    elder: communityStore.data.elderProfile.elder,
    avatarChar: '陈',
    actAs: 'family' as 'self' | 'family',
    authScopeText: '',
    subsidy: {
      name: '',
      org: '',
      validTo: '',
      rule: '',
      monthlyText: '0',
      usedText: '0',
      leftText: '0',
      perOrderText: '0',
      percent: 0,
    },
    pending: 0,
    services: [] as ElderServiceView[],
    activeOrders: [] as ActiveOrderView[],
    health: {
      measuredAt: '',
      alertTodo: 0,
      items: [] as Array<{ key: string; name: string; latest: string; unit: string; warn: boolean; statusText: string }>,
      weekPeriod: '',
      weekMeasured: 0,
      weekVisits: 0,
    },
    sos: communityStore.data.elderProfile.sos,
    showRule: false,
    showTrace: false,
    trace: {} as Partial<ElderOrderItem>,
  },

  onShow() {
    this.refresh()
  },

  refresh() {
    const profile = communityStore.data.elderProfile
    const elder = profile.elder
    const sub = elder.subsidy
    const left = Math.max(0, sub.monthly - sub.used)
    const percent = sub.monthly ? Math.min(100, Math.round((sub.used / sub.monthly) * 100)) : 0

    const services: ElderServiceView[] = communityStore.elderServices().map((svc) => {
      const prices = svc.items.map((x) => x.price).filter((p) => p > 0)
      const minP = prices.length ? Math.min(...prices) : 0
      return {
        ...svc,
        softBg: svc.id === 'E05' ? '#fef2f2' : svc.id === 'E04' || svc.id === 'E06' ? '#fef3c7' : '#e8f3ef',
        tagClass: svc.tag === '政府补贴' ? 'tag-elder' : svc.tag === '含高风险' ? 'tag-danger' : 'tag-admin',
        fromText: minP > 0 ? `¥${yuanShort(minP)}起` : '免费评估',
      }
    })

    const allOrders = communityStore.data.elderOrders
    const activeOrders: ActiveOrderView[] = allOrders
      .filter((o) => o.status !== 'completed')
      .map((o) => ({
        ...o,
        subsidyText: yuanShort(o.subsidy),
        payText: yuanShort(o.pay),
      }))
    const pending = allOrders.filter((o) => o.status === 'delivered').length
    const h = communityStore.data.elderHealth

    this.setData({
      elder,
      avatarChar: elder.name ? elder.name.slice(0, 1) : '陈',
      actAs: communityStore.elderActAs || 'family',
      authScopeText: profile.scope.join('、'),
      subsidy: {
        name: sub.name,
        org: sub.org,
        validTo: sub.validTo,
        rule: sub.rule,
        monthlyText: yuanShort(sub.monthly),
        usedText: yuanShort(sub.used),
        leftText: yuanShort(left),
        perOrderText: yuanShort(sub.perOrder),
        percent,
      },
      pending,
      services,
      activeOrders,
      health: {
        measuredAt: h.measuredAt,
        alertTodo: h.alertTodo,
        items: h.indicators.slice(0, 3),
        weekPeriod: h.weekly.period,
        weekMeasured: h.weekly.measured,
        weekVisits: h.weekly.visits,
      },
      sos: profile.sos,
    })
  },

  switchAct(e: WechatMiniprogram.BaseEvent) {
    const act = e.currentTarget.dataset.act as 'self' | 'family'
    communityStore.elderActAs = act
    this.setData({ actAs: act })
  },

  callElder() {
    wx.makePhoneCall({ phoneNumber: this.data.elder.phone }).catch(() => undefined)
  },

  showSubsidyRule() {
    this.setData({ showRule: true })
  },

  closeRule() {
    this.setData({ showRule: false })
  },

  goBooking(e: WechatMiniprogram.BaseEvent) {
    navigateTo(`/subpackages/elder_pkg/booking/booking?id=${e.currentTarget.dataset.id}`)
  },

  goHealth() {
    navigateTo('/subpackages/elder_pkg/health/health')
  },

  goRecords() {
    navigateTo('/subpackages/elder_pkg/records/records')
  },

  goConfirm(e: WechatMiniprogram.BaseEvent) {
    navigateTo(`/subpackages/elder_pkg/records/records?tab=delivered&confirm=${e.currentTarget.dataset.id}`)
  },

  urgeDispatch(e: WechatMiniprogram.BaseEvent) {
    const id = String(e.currentTarget.dataset.id)
    communityStore.elderUrgeConfirm(id)
    wx.showToast({ title: '已提醒物业客服尽快派单', icon: 'none' })
  },

  openTrace(e: WechatMiniprogram.BaseEvent) {
    const id = String(e.currentTarget.dataset.id)
    const o = communityStore.data.elderOrders.find((x) => x.id === id)
    if (!o) return
    this.setData({ showTrace: true, trace: o })
  },

  closeTrace() {
    this.setData({ showTrace: false })
  },

  sos() {
    wx.showModal({
      title: '确认一键应急呼叫',
      content: '点击呼叫将通知荷香东苑物业值班室并同步紧急联系人。',
      confirmText: '立即呼叫',
      confirmColor: '#dc2626',
      success: (res) => {
        if (!res.confirm) return
        communityStore.elderSos()
        wx.showToast({ title: '已触发值班接警', icon: 'success' })
        wx.makePhoneCall({ phoneNumber: this.data.sos.phone }).catch(() => undefined)
      },
    })
  },

  showAuth() {
    navigateTo('/subpackages/elder_pkg/health/health')
  },
})
