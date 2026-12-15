import { communityStore, yuanShort } from '../../../store/communityStore'
import { redirectTo } from '../../../utils/router'
import type { ElderOrderItem, ElderServiceCategory, ElderServiceSubItem } from '../../../types/entity'

const DATES = ['今天', '明天', '后天']
const SLOTS = ['09:00-11:00', '11:00-13:00', '14:30-16:30', '16:30-18:30']

interface ServiceSubItemView extends ElderServiceSubItem {
  priceText: string
}

Page({
  data: {
    svc: null as ElderServiceCategory | null,
    itemViews: [] as ServiceSubItemView[],
    itemIndex: 0,
    curItem: {} as Partial<ElderServiceSubItem>,
    elder: communityStore.data.elderProfile.elder,
    avatarChar: '陈',
    contact: '',
    actAs: 'family' as 'self' | 'family',
    dates: DATES,
    dateIndex: 0,
    slots: SLOTS,
    slotIndex: 0,
    remark: '',
    canSubsidy: false,
    useSubsidy: true,
    subsidyLeft: '0',
    subsidyPer: '0',
    subsidyVal: 0,
    priceText: '0',
    subsidyText: '0',
    payText: '0',
    payer: '家属代付',
    submitText: '提交预约',
    paying: false,
    showSuccess: false,
    newOrder: {} as Partial<ElderOrderItem> & { payText?: string; subsidyText?: string },
  },

  serviceId: 'E01',

  onLoad(query: Record<string, string | undefined>) {
    this.serviceId = query.id || 'E01'
    this.loadService()
  },

  loadService() {
    const svc = communityStore.elderServiceById(this.serviceId)
    if (!svc) return
    const profile = communityStore.data.elderProfile
    const firstEmg = profile.emergency[0]
    const itemViews: ServiceSubItemView[] = svc.items.map((it) => ({
      ...it,
      priceText: it.price > 0 ? `¥${yuanShort(it.price)}` : '免费',
    }))
    this.setData(
      {
        svc,
        itemViews,
        itemIndex: 0,
        elder: profile.elder,
        avatarChar: profile.elder.name ? profile.elder.name.slice(0, 1) : '陈',
        contact: firstEmg ? `${firstEmg.name}（${firstEmg.relation}）${firstEmg.phone}` : '',
        actAs: communityStore.elderActAs || 'family',
      },
      () => this.recalc(),
    )
  },

  recalc() {
    const svc = this.data.svc
    if (!svc) return
    const item = svc.items[this.data.itemIndex] || svc.items[0]
    const sub = communityStore.data.elderProfile.elder.subsidy
    const left = Math.max(0, sub.monthly - sub.used)
    const canSubsidy = item.price > 0 && svc.id !== 'E05' && svc.id !== 'E07' && left > 0
    const subsidyVal = canSubsidy && this.data.useSubsidy ? Math.min(left, item.price, sub.perOrder) : 0
    const pay = Math.max(0, item.price - subsidyVal)

    this.setData({
      curItem: item,
      canSubsidy,
      subsidyLeft: yuanShort(left),
      subsidyPer: yuanShort(sub.perOrder),
      subsidyVal,
      priceText: yuanShort(item.price),
      subsidyText: yuanShort(subsidyVal),
      payText: yuanShort(pay),
      submitText: pay > 0 ? `确认支付 ¥${yuanShort(pay)}` : '免费预约',
    })
  },

  chooseItem(e: WechatMiniprogram.BaseEvent) {
    this.setData({ itemIndex: Number(e.currentTarget.dataset.index) }, () => this.recalc())
  },

  chooseDate(e: WechatMiniprogram.BaseEvent) {
    this.setData({ dateIndex: Number(e.currentTarget.dataset.index) })
  },

  chooseSlot(e: WechatMiniprogram.BaseEvent) {
    this.setData({ slotIndex: Number(e.currentTarget.dataset.index) })
  },

  onRemark(e: WechatMiniprogram.Input) {
    this.setData({ remark: e.detail.value })
  },

  toggleSubsidy(e: WechatMiniprogram.SwitchChange) {
    this.setData({ useSubsidy: e.detail.value }, () => this.recalc())
  },

  choosePayer(e: WechatMiniprogram.BaseEvent) {
    this.setData({ payer: String(e.currentTarget.dataset.payer) })
  },

  submit() {
    if (this.data.paying) return
    this.setData({ paying: true })
    setTimeout(() => {
      const slot = `${this.data.dates[this.data.dateIndex]} ${this.data.slots[this.data.slotIndex]}`
      const res = communityStore.elderCreateOrder({
        serviceId: this.serviceId,
        itemIndex: this.data.itemIndex,
        useSubsidy: this.data.useSubsidy,
        payer: this.data.payer,
        slot,
        remark: this.data.remark,
      })
      this.setData({ paying: false })
      if (!res.ok || !res.order) {
        wx.showToast({ title: res.msg || '预约失败', icon: 'none' })
        return
      }
      this.setData({
        showSuccess: true,
        newOrder: {
          ...res.order,
          payText: yuanShort(res.order.pay),
          subsidyText: yuanShort(res.order.subsidy),
        },
      })
    }, 400)
  },

  closeSuccess() {
    this.setData({ showSuccess: false })
  },

  goRecords() {
    redirectTo('/subpackages/elder_pkg/records/records')
  },

  goElder() {
    redirectTo('/subpackages/elder_pkg/elder/elder')
  },
})
