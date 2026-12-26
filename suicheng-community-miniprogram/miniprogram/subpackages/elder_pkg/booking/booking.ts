import { userStore } from '../../../store/userStore'
import { resolveMediaUrl } from '../../../utils/media'
import { marketing } from '../../../api/modules/marketing'
import type { MyCouponItem } from '../../../types/entity'
import dayjs from 'dayjs'
import { care, type Item, type Recipient, type BookingOptions } from '../../../api/modules/care'
import { redirectTo } from '../../../utils/router'
import { explainBooking } from '../../../utils/elderBooking'
import { serviceCover, elderCards } from '../../../utils/serviceCover'

const money = (fen: number) => (fen / 100).toFixed(2)
function totals(price: number, profile: Recipient, benefit: boolean) {
  const discount = benefit ? profile.subsidy : 0
  return { discount: money(discount), payable: money(price - discount), expectedPayable: price - discount }
}

Page({
  data: {
    normal: false, contact: '', phone: '', coupons: [] as MyCouponItem[], couponLabels: ['不使用优惠券'], couponIndex: 0,
    loading: true, failed: false, busy: false, reason: '' as BookingOptions['reason'],
    item: null as Item | null, profile: null as Recipient | null, profiles: [] as Recipient[],
    profileIndex: 0, labels: [] as string[], hours: [] as string[], hour: '',
    cover: '', description: '', today: '', date: '', note: '', benefit: true,
    price: '', discount: '', payable: '', expectedPayable: 0,
  },
  itemId: '', requested: '', preferredHouse: '', version: 0,
  onLoad(query: Record<string,string | undefined>) {
    this.itemId = query.id || ''
    this.requested = query.profile || ''
    this.preferredHouse = query.house || ''
    const user = userStore.userInfo
    this.setData({ normal: query.normal === '1', contact: user?.realName || user?.name || '', phone: user?.phone || '',
      today: dayjs().format('YYYY-MM-DD'), date: dayjs().add(1,'day').format('YYYY-MM-DD') })
    return this.loadBooking()
  },
  onUnload() { this.version++ },
  async loadBooking() {
    const version = ++this.version
    const { date, profile, benefit } = this.data
    this.setData({ loading: true, failed: false, hour: '' })
    try {
      const { item, recipients, reason, hours } = await care.bookingOptions(this.itemId, date, this.requested)
      const normal = item.serviceType === 'NORMAL'
      const wallet = normal && item.price ? await marketing.wallet(true).catch(() => []) : []
      if (version !== this.version) return
      const coupons = wallet.filter(c => c.type === 'service' && c.status === 'usable' && c.threshold <= item.price)
      const couponLabels = ['不使用优惠券', ...coupons.map(c => c.name + ' −¥' + money(c.amount))]
      const preferred = normal ? recipients.findIndex(p => p.id === this.preferredHouse) : 0
      const index = profile ? recipients.findIndex(p => p.id === profile.id) : Math.max(0, preferred)
      const selected = recipients[index]
      if (!selected) {
        this.setData({ normal, profile: null, profiles: [], note: '', reason: reason || 'permission' })
        return
      }
      const card = elderCards.find(c => c.category === item.category && c.name === item.name)
      this.setData({
        normal, coupons, couponLabels, couponIndex: 0, item, hours, reason, profiles: recipients, profileIndex: index, profile: selected,
        labels: recipients.map(p => normal ? p.room : p.name + (p.self ? '（本人）' : '（代约）')),
        cover: resolveMediaUrl(item.coverUrl) || serviceCover(item.category), description: item.detail || item.description || card?.desc || item.category,
        price: money(item.price), ...totals(item.price, selected, benefit),
      })
    } catch {
      if (version === this.version) this.setData({ failed: true })
    } finally {
      if (version === this.version) this.setData({ loading: false })
    }
  },
  explain() {
    if (this.data.normal) return redirectTo('/subpackages/community_pkg/house/house')
    return explainBooking(this.data.reason)
  },
  contactInput(e: WechatMiniprogram.Input) { this.setData({contact:e.detail.value}) },
  phoneInput(e: WechatMiniprogram.Input) { this.setData({phone:e.detail.value}) },
  couponChange(e: WechatMiniprogram.PickerChange) {
    const { item, coupons } = this.data
    if (!item) return
    const couponIndex = Number(e.detail.value)
    const discount = Math.min(item.price, coupons[couponIndex-1]?.amount || 0)
    this.setData({couponIndex, discount:money(discount), payable: money(item.price-discount), expectedPayable:item.price-discount})
  },
  profileChange(e: WechatMiniprogram.PickerChange) {
    const index = Number(e.detail.value)
    const { item, profiles, profileIndex, busy } = this.data
    const profile = profiles[index]
    if (!item || busy || !profile || index === profileIndex) return
    if (this.data.normal) this.setData({profileIndex:index, profile})
    else this.setData({ profileIndex: index, profile, note: '', benefit: true, ...totals(item.price, profile, true) })
  },
  dateChange(e: WechatMiniprogram.PickerChange) {
    if (this.data.busy || this.data.date === e.detail.value) return
    this.setData({ date: String(e.detail.value) })
    return this.loadBooking()
  },
  chooseHour(e: WechatMiniprogram.TouchEvent) {
    if (!this.data.busy) this.setData({ hour: e.currentTarget.dataset.hour })
  },
  note(e: WechatMiniprogram.Input) { this.setData({ note: e.detail.value }) },
  benefit(e: WechatMiniprogram.SwitchChange) {
    const { item, profile, busy } = this.data
    if (!item || !profile || busy) return
    const benefit = e.detail.value
    this.setData({ benefit, ...totals(item.price, profile, benefit) })
  },
  async submit() {
    const { item, profile, hours, hour, date, benefit, note, busy, loading, failed, expectedPayable, payable } = this.data
    if (!item || !profile || busy || loading || failed || !hours.includes(hour)) return
    const { normal, coupons, couponIndex } = this.data
    const contact = this.data.contact.trim()
    const phone = this.data.phone.trim()
    if (normal && (!contact || !/^1[3-9]\d{9}$/.test(phone))) {
      wx.showToast({title:'请填写联系人和有效手机号',icon:'none'})
      return
    }
    this.setData({ busy: true })
    try {
      const payment = expectedPayable ? '应付 ¥' + payable + '，未支付订单 30 分钟后关闭。' : '无需支付'
      const content = [item.name + ' · ' + (normal ? contact : profile.name), profile.room, date + ' ' + hour, payment].join('\n')
      if (!(await wx.showModal({ title: '确认预约', content, confirmText: '提交预约' })).confirm) return
      await care.write('visits', {
        itemId: item.id, ...(normal ? {houseId:profile.id,contact,phone,voucherId:coupons[couponIndex-1]?.id} : {profileId:profile.id}), slot: date + 'T' + hour + ':00',
        benefit: !normal && !!item.price && benefit, remark: note.trim(), expectedPayable,
      }, 'POST')
      redirectTo('/subpackages/mall_pkg/orders/orders?module=' + (normal ? 'normal' : 'elder'))
    } catch {
      await this.loadBooking()
    } finally { this.setData({ busy: false }) }
  },
})
