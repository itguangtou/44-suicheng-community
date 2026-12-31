import { demoImage } from '../../utils/demoImage'
import { resolveMediaUrl } from '../../utils/media'
import { marketing } from '../../api/modules/marketing'
import type { MyCouponItem } from '../../types/entity'
import { envConfig } from '../../config/env'
import { takeBill } from '../../utils/feeNavigation'
import { authApi } from '../../api/modules/auth'
import { openElderBooking } from '../../utils/elderBooking'
import { feeGroups } from '../../utils/feeGroups'
import { fees, type Fee, type FeeHome } from '../../api/modules/fees'
import { userStore } from '../../store/userStore'
import { myResidence } from '../../utils/residence'
import { repairsApi } from '../../api/modules/repairs'
import { uploadFile } from '../../api/request'
import { callService } from '../../utils/hotline'
import { care, homeServices, type Profile } from '../../api/modules/care'
import { communityStore, yuan } from '../../store/communityStore'
import { navigateTo } from '../../utils/router'

const INDOOR_TYPES = ['水电维修', '门窗五金', '管道疏通', '墙面渗漏', '厨卫设施', '其他问题']
const PUBLIC_TYPES = ['公共照明', '电梯故障', '门禁道闸', '公共管道', '设施破损', '其他问题']
const WEEKDAYS = ['周日', '周一', '周二', '周三', '周四', '周五', '周六']
const DEFAULT_EXPECT = '越快越好'
const TIME_SLOTS = [
  { label: '上午', range: '09:00-12:00', cutoff: 11 * 60 },
  { label: '下午', range: '14:00-18:00', cutoff: 17 * 60 },
  { label: '傍晚', range: '18:30-20:30', cutoff: 19 * 60 + 30 },
  { label: '全天', range: '任意时段', cutoff: 17 * 60 },
]

function buildExpectDays(now = new Date()) {
  const minutes = now.getHours() * 60 + now.getMinutes()
  const pad = (n: number) => String(n).padStart(2, '0')
  return Array.from({ length: 7 }, (_, i) => {
    const day = new Date(now.getFullYear(), now.getMonth(), now.getDate() + i)
    const date = `${pad(day.getMonth() + 1)}-${pad(day.getDate())}`
    const key = `${day.getFullYear()}-${date}`
    const label = ['今天', '明天', '后天'][i] || WEEKDAYS[day.getDay()]
    const slots = TIME_SLOTS.map(({ label, range, cutoff }) => ({
      label, range, disabled: i === 0 && minutes >= cutoff,
      value: `${key} ${label === '全天' ? '全天任意时段' : range}`,
    }))
    return { key, label, date, slots }
  }).filter(day => day.slots.some(slot => !slot.disabled))
}

// 只存绝对日期，避免“今天 / 明天”随跨天失效。
function availableTime(value: string, days = buildExpectDays()) {
  return value === DEFAULT_EXPECT || days.some(day =>
    day.slots.some(slot => !slot.disabled && slot.value === value))
}

// 日期只用于浏览，选定具体时段后才更新上门时间。
function timePickerData(selected: string) {
  const expectDays = buildExpectDays()
  const dayIndex = expectDays.findIndex(day => day.key === selected.slice(0, 10))
  const customSelected = dayIndex >= 0 && availableTime(selected, expectDays)
  return { expectDays, customSelected, expectDayIndex: Math.max(0, dayIndex) }
}

type ServiceCardItem = Awaited<ReturnType<typeof homeServices>>[number]

Page({
  async ensureAuth(): Promise<boolean> {
    if (userStore.isLoggedIn && !userStore.needCompleteProfile) return true
    wx.switchTab({
      url: '/pages/profile/profile',
      complete: () => {
        wx.showToast({ title: '请先登录', icon: 'none' })
      },
    })
    return false
  },
  async openLogin() { await this.ensureAuth() },
  closeLogin() { this.setData({ showAuthModal: false }) },
  afterLogin() {
    this.closeLogin()
    if (this.data.tab === 'homeService') communityStore.setServiceTab('homeService', this.data.group)
    void this.onShow()
  },
  data: {
    showAuthModal: false, loginCommunity: userStore.communityName,
    feeBackground: resolveMediaUrl('/api/uploads/banners/fee-community.jpg'),
    groups: ['便民服务', '居家养老'], group: 0, signedIn: false, loadingServices: false, serviceError: false,
    tab: 'homeService' as 'homeService' | 'fee' | 'repair',
    services: [] as ServiceCardItem[],
    pendingConfirm: [0,0],
    profiles: [] as Profile[], profile: null as Profile | null, profileIndex: 0,
    profileBusy: false, profileError: false, response: '', sendingSOS: false,
    house: { name: '' },
    feeError: false, feeBusy: false, feeHouseId: '', feeRoom: '', paidView: false,
    feeHomes: [] as FeeHome[], feeHomeIndex: 0,
    ...feeGroups([], '', false, []),
    simulateFees: envConfig.env === 'DEV',
    feeMerchant: '建宁城投物业服务中心',
    payStage: 'cashier' as 'cashier' | 'paying' | 'success' | 'unknown',
    payAmount: 0, paymentText: '', feeVoucherIndex: 0,
    feeVouchers: [] as MyCouponItem[], feeChoices: ['不使用物业券'],
    showPay: false,
    payIds: [] as string[],
    submittingRepair: false,
    repairHouses: [] as Array<{ id: string; fullRoom: string }>,
    repairHouseLabels: [] as string[],
    repairHouseIndex: 0,
    repairTypes: INDOOR_TYPES,
    repairArea: 'indoor' as 'indoor' | 'public',
    repairType: INDOOR_TYPES[0],
    repairDesc: '',
    asapLabel: DEFAULT_EXPECT,
    expectText: DEFAULT_EXPECT,
    expectValue: DEFAULT_EXPECT,
    showExpectSheet: false,
    pickingDate: false,
    ...timePickerData(DEFAULT_EXPECT),
    photoUrls: [] as string[],
    repairs: [] as Array<{ id: string; room: string; areaText: string; type: string; desc: string; status: string; statusText: string; createTime: string }>,
    repairTotal: 0,
    reviewing: false,
  },

  syncTabBar(hidden: boolean) {
    const tabBar = typeof this.getTabBar === 'function' ? this.getTabBar() : null
    if (tabBar) {
      tabBar.setData({ selected: 2, hidden })
    }
  },

  async onShow() {
    this.setData({simulateFees:envConfig.env === 'DEV' || !!userStore.demo})
    this.syncTabBar(false)
    const show = ++this.showVersion
    const tab = communityStore.serviceTab || 'homeService'
    const group = communityStore.serviceGroup || 0
    const resetScroll = tab !== this.data.tab || group !== this.data.group || !!communityStore.requestedProfile
    if (this.data.tab !== 'fee') this.setData({ feeHouseId: '' })
    this.setData({ tab, group, profileBusy: tab === 'homeService' && group === 1 && !!userStore.token })
    this.displayGroup(group)
    if (resetScroll) wx.pageScrollTo({ scrollTop: 0, duration: 0 })
    await authApi.restoreSession()
    if (show !== this.showVersion) return
    this.refresh()
    this.setData({ house: { name: '' }, repairHouses: [], repairHouseLabels: [], repairHouseIndex: 0 })
    if (this.data.tab !== 'fee') void this.loadRepairHouses()
  },

  async loadRepairHouses() {
    if (!userStore.token) return
    try {
      const result = await myResidence()
      const houses = (result?.houses || []).map(h => ({ id: String(h.id), fullRoom: h.fullRoom }))
      const mainId = String(result?.main?.id || '')
      const idx = Math.max(0, houses.findIndex(h => h.id === mainId))
      this.setData({
        house: { name: result?.main?.fullRoom || '' },
        repairHouses: houses,
        repairHouseLabels: houses.map(h => h.fullRoom),
        repairHouseIndex: idx,
      })
    } catch { /* ignore */ }
  },

  showVersion: 0,
  onHide() {
    this.showVersion++
    this.requestVersion++
    this.clearProfile()
    this.feeVersion = (this.feeVersion || 0) + 1
    if (this.data.showExpectSheet) this.setData({ showExpectSheet: false })
    this.syncTabBar(false)
  },

  refresh() {
    if (this.data.tab === 'fee') this.loadFees()
    this.loadRepairs()
    this.loadServices()
    this.setData({
      checked: [],
      allChecked: false,
      checkedTotal: '0.00',
      showPay: false,
      showExpectSheet: false,
      payIds: [],
    })
  },

  switchTab(e: WechatMiniprogram.TouchEvent) {
    const tab = e.currentTarget.dataset.tab as 'homeService' | 'fee' | 'repair'
    if (tab === this.data.tab) return
    if (tab !== 'fee') this.feeVersion = (this.feeVersion || 0) + 1
    communityStore.setServiceTab(tab, this.data.group)
    this.setData({ tab, showExpectSheet: false })
    if (tab !== 'homeService') this.clearProfile()
    else if (this.data.group) void this.loadProfiles()
    if (tab === 'fee') this.loadFees()
    if (tab === 'repair' && !this.data.repairHouses.length) void this.loadRepairHouses()
  },

  catalogue: [] as ServiceCardItem[],
  requestVersion: 0,
  async loadServices() {
    const version = ++this.requestVersion
    const token = userStore.token
    const key = String(userStore.communityId) + ':' + userStore.userInfo?.id
    if (this.catalogueKey !== key) {
      this.selectedId = ''
      this.clearProfile()
      this.catalogue = []
      this.catalogueKey = key
      this.setData({ services: [], pendingConfirm: [0,0] })
    }
    this.setData({ signedIn: !!token, loadingServices: !this.catalogue.length, serviceError: false })
    if (this.data.tab === 'homeService' && this.data.group) void this.loadProfiles()
    const current = () => version === this.requestVersion && token === userStore.token
    if (token) care.visits().then(rows => {
      if (current()) this.setData({ pendingConfirm: ['NORMAL','ELDER'].map(type=>rows.filter(v=>v.serviceType===type && v.state==='delivered').length) })
    }).catch(() => {})
    try {
      const items = await homeServices('list')
      if (!current()) return
      this.catalogue = items
      this.displayGroup(this.data.group)
    } catch {
      if (current()) {
        this.catalogue = []
        this.setData({ services: [], serviceError: true })
      }
    } finally {
      if (current()) this.setData({ loadingServices: false })
    }
  },
  catalogueKey: '',
  displayGroup(group: number) {
    const type = group ? 'ELDER' : 'NORMAL'
    const profile = this.data.profile
    const services = this.catalogue.filter(row => row.serviceType === type &&
      (!group || !profile || row.levels.split(',').includes(profile.ability)))
    this.setData({ group, services })
  },
  chooseGroup(e: WechatMiniprogram.TouchEvent) {
    const group = Number(e.currentTarget.dataset.index)
    if (group === this.data.group) return
    communityStore.setServiceTab('homeService', group)
    this.clearProfile()
    this.displayGroup(group)
    if (group) void this.loadProfiles()
  },

  profileVersion: 0,
  selectedId: '',
  clearProfile() {
    this.profileVersion++
    this.setData({ profiles: [], profile: null, profileIndex: 0, response: '', profileBusy: false, profileError: false })
  },
  async loadProfiles() {
    this.clearProfile()
    const token = userStore.token
    if (!token) return
    const version = this.profileVersion
    const requested = communityStore.requestedProfile
    this.setData({ profileBusy: true })
    try {
      const profiles = await care.profiles()
      if (version !== this.profileVersion || token !== userStore.token) return
      const index = profiles.findIndex(p => p.id === (requested || this.selectedId))
      if (requested) {
        communityStore.setServiceTab('homeService', 1)
        if (index < 0) wx.showToast({title:'该长者档案已不可访问',icon:'none'})
      }
      this.setData({ profiles, profileBusy: false })
      this.selectProfile(Math.max(0, index))
    } catch {
      if (version === this.profileVersion) this.setData({ profileBusy: false, profileError: true })
    }
  },
  changeProfile(e: WechatMiniprogram.PickerChange) {
    this.selectProfile(Number(e.detail.value))
  },
  selectProfile(index: number) {
    const profile = this.data.profiles[index] || null
    this.selectedId = profile?.id || ''
    this.setData({ profileIndex: index, profile, response: '' })
    this.displayGroup(1)
    if (profile) void this.loadResponse(profile.id)
  },
  async loadResponse(id: string) {
    const version = this.profileVersion
    const response = await care.response(id).catch(() => '')
    if (version === this.profileVersion && this.data.profile?.id === id) this.setData({ response })
  },
  goHealth() {
    const profile = this.data.profile
    if (profile) navigateTo('/subpackages/elder_pkg/health/health?id=' + profile.id)
  },
  goRecords() {
    const profile = this.data.profile
    if (profile) navigateTo('/subpackages/elder_pkg/records/records?profile=' + profile.id)
  },
  dial() { return callService() },
  async sos() {
    const profile = this.data.profile
    if (!profile || this.data.sendingSOS) return
    this.setData({ sendingSOS: true })
    try {
      const result = await wx.showModal({ title: '登记物业求助', content: '为' + profile.name + '登记求助，需等待物业查看。紧急情况请直接拨打当地紧急服务电话。' })
      if (!result.confirm || this.data.profile?.id !== profile.id) return
      await care.write('sos/' + profile.id, {}, 'POST')
      void this.loadResponse(profile.id)
      wx.showToast({ title: '已登记，待物业响应', icon: 'none' })
    } catch { wx.showToast({ title: '登记失败，请直接电话联系', icon: 'none' }) }
    finally { this.setData({ sendingSOS: false }) }
  },
  async book(e: WechatMiniprogram.TouchEvent) {
    const svc = this.data.services.find(s => s.id === e.currentTarget.dataset.id)
    if (!svc) return
    if (!await this.ensureAuth()) return
    if (svc.serviceType === 'ELDER') {
      if (this.data.profileBusy || this.data.profileError) return
      return openElderBooking(svc.id, this.data.profile?.id)
    }
    try {
      const home = await myResidence()
      if (!home?.count) {
        const answer = await wx.showModal({ title: '请先认证房屋', content: '便民服务需选择已认证的上门地址。', confirmText: '去认证', cancelText: '暂不预约' })
        if (answer.confirm) navigateTo('/subpackages/community_pkg/house/house')
        return
      }
      navigateTo('/subpackages/elder_pkg/booking/booking?normal=1&id=' + svc.id + '&house=' + (home.main?.id || ''))
    } catch { /* 请求层已提示 */ }
  },

  feeRows: [] as Fee[],
  feeVersion: 0,
  feeSession: '',
  async loadFees() {
    const version = (this.feeVersion || 0) + 1
    this.feeVersion = version
    const token = userStore.token
    const target = takeBill()
    const previous = target === undefined && this.feeSession === token ? this.data.feeHouseId : ''
    const saved = new Set(previous && !this.data.showPay ? this.data.checked : [])
    const amounts = new Map<string, string>()
    for (const month of this.data.months) {
      for (const line of month.lines) {
        if (saved.has(line.id)) amounts.set(line.id, line.amount)
      }
    }
    this.feeSession = token
    this.feeRows = []
    this.setData({
      ...feeGroups([], '', false, []), feeError: false, reviewing: false, feeBusy: !!token, feeHomes: [],
      feeHouseId: '', feeRoom: '', paidView: false, showPay: false, payIds: [],
    })
    if (!token) return
    const active = () => token === userStore.token && version === this.feeVersion
    try {
      const [homes, rows, residence] = await Promise.all([fees.homes(), fees.mine(), myResidence()])
      if (!active()) return
      if (!Array.isArray(rows) || !Array.isArray(homes)) throw new Error('账单数据异常')
      const linked = rows.find(row => row.id === target && row.status === 'unpaid')
      const card = typeof target === 'object' ? target : undefined
      const preferred = card?.houseId || linked?.houseId || previous || String(residence?.localMain?.id || '')
      const home = homes.find(h => h.id === preferred) || (card ? undefined : homes[0])
      this.feeRows = rows
      this.setData({ feeHomes: homes, house: { name: residence?.main?.fullRoom || '' } })
      let checked = linked ? [linked.id] : []
      if (previous && home?.id === previous && saved.size) {
        checked = rows.filter(b => b.houseId === previous && b.status === 'unpaid'
          && amounts.get(b.id) === yuan(b.amount)).map(b => b.id)
      }
      if (card && home) {
        const pending = rows.filter(b => b.houseId === home.id && b.status === 'unpaid')
        const total = yuan(pending.reduce((sum, b) => sum + b.amount, 0))
        if (pending.length !== card.count || total !== card.total) {
          wx.showToast({ title: '账单有变动，请重新勾选', icon: 'none' })
        } else if (pending.length > 500) {
          wx.showToast({ title: '请分批勾选，每次最多500笔', icon: 'none' })
        } else {
          checked = pending.map(b => b.id)
        }
      }
      this.selectFeeHome(home, checked)
      if ((card && !home) || (typeof target === 'string' && target && !linked)) wx.showToast({ title: '账单已缴清或房屋绑定已变更', icon: 'none' })
      if (linked || card) wx.pageScrollTo({ scrollTop: 0, duration: 0 })
    } catch {
      if (active()) this.setData({ feeError: true })
    } finally {
      if (active()) this.setData({ feeBusy: false })
    }
  },

  selectFeeHome(home?: FeeHome, checked: string[] = []) {
    const id = home?.id || ''
    this.setData({
      feeHomeIndex: Math.max(0, this.data.feeHomes.findIndex(h => h.id === id)),
      feeHouseId: id, feeRoom: home?.room || '', paidView: false, showPay: false, payIds: [],
      ...feeGroups(this.feeRows, id, false, checked),
    })
  },

  // 热重载可能保留渲染数据，但丢失页面实例上的原始账单。
  feeCacheReady() {
    return !!userStore.token && this.feeSession === userStore.token && Array.isArray(this.feeRows)
      && (this.feeRows.length > 0 || !this.data.months.length)
  },

  async restoreFeeCache() {
    if (this.data.feeBusy) return false
    const { feeHouseId, paidView, months } = this.data
    const session = this.feeSession
    await this.loadFees()
    if (!this.feeCacheReady() || !feeHouseId || feeHouseId !== this.data.feeHouseId
      || session !== this.feeSession || this.data.feeError || this.data.feeBusy) return false
    const changed = months.length !== this.data.months.length || months.some((month, i) => {
      const fresh = this.data.months[i]
      return month.cycle !== fresh.cycle || month.lines.length !== fresh.lines.length
        || month.lines.some((line, j) => {
          const current = fresh.lines[j]
          return line.id !== current.id || line.amount !== current.amount || line.item !== current.item
        })
    })
    if (paidView || changed) {
      wx.showToast({ title: '账单已刷新，请重新选择', icon: 'none' })
      return false
    }
    return true
  },

  async switchFeeHouse(e: WechatMiniprogram.PickerChange) {
    const home = this.data.feeHomes[Number(e.detail.value)]
    if (!home || (!this.feeCacheReady() && !await this.restoreFeeCache())) return
    this.selectFeeHome(this.data.feeHomes.find(h => h.id === home.id))
  },

  async switchFeeStatus(e: WechatMiniprogram.TouchEvent) {
    const paidView = e.currentTarget.dataset.status === 'paid'
    if (paidView === this.data.paidView) return
    if (!this.feeCacheReady() && !await this.restoreFeeCache()) return
    this.setData({ paidView, ...feeGroups(this.feeRows, this.data.feeHouseId, paidView, []) })
  },

  async toggleBill(e: WechatMiniprogram.TouchEvent) {
    const { id, cycle } = e.currentTarget.dataset
    if (!this.feeCacheReady() && !await this.restoreFeeCache()) return
    const { feeHouseId, paidView, checked } = this.data
    if (paidView) {
      if (id) navigateTo('/subpackages/community_pkg/feeRecord/feeRecord?receipt=1&bill=' + id)
      return
    }
    const matches = this.feeRows.filter(row => row.houseId === feeHouseId && row.status === 'unpaid'
      && (!id || row.id === id) && (!cycle || row.cycleText === cycle))
    const next = new Set(checked)
    const remove = matches.every(row => next.has(row.id))
    for (const row of matches) {
      if (remove) next.delete(row.id)
      else next.add(row.id)
    }
    this.setData(feeGroups(this.feeRows, feeHouseId, false, Array.from(next)))
  },

  async openPay() {
    if (!this.feeCacheReady() && !await this.restoreFeeCache()) return
    const { checked, feeHouseId } = this.data
    if (this.data.reviewing || this.data.showPay) return
    if (!checked.length || checked.length > 500) {
      wx.showToast({ title: '请勾选 1 至 500 笔账单', icon: 'none' })
      return
    }
    if (!this.data.simulateFees) {
      wx.showModal({ title: '暂未开通线上缴费', content: '本次未扣款，请联系物业服务中心。', showCancel: false })
      return
    }
    const version = this.feeVersion
    const key = checked.join(',')
    const active = () => this.feeSession === userStore.token && this.feeVersion === version
      && this.data.feeHouseId === feeHouseId && this.data.checked.join(',') === key
    if (!active()) return
    this.setData({ reviewing: true })
    try {
      const rows = await fees.review(feeHouseId, checked)
      if (!active()) return
      const changed = rows.length !== checked.length || rows.some(row => {
        const old = this.feeRows?.find(b => b.id === row.id)
        return !old || !checked.includes(row.id) || row.houseId !== feeHouseId || row.status !== 'unpaid'
          || old.amount !== row.amount || old.item !== row.item || old.cycleText !== row.cycleText
      })
      if (changed) {
        wx.showToast({ title: '账单有变动，请重新勾选', icon: 'none' })
        this.setData({ checked: [] })
        await this.loadFees()
        return
      }
      const gross = rows.reduce((sum, row) => sum + row.amount, 0)
      const wallet = await marketing.wallet(true).catch(() => [])
      if (!active()) return
      const feeVouchers = wallet.filter(c => c.type === 'fee' && c.status === 'usable' && c.threshold <= gross)
      this.setData({
        feeVouchers, feeVoucherIndex: 0, paymentText: yuan(gross),
        feeChoices: ['不使用物业券', ...feeVouchers.map(c => c.name + ' −¥' + yuan(Math.min(gross,c.amount)))],
        showPay: true, payStage: 'cashier', payIds: rows.map(row => row.id),
        payAmount: gross,
      })
      this.syncTabBar(true)
    } catch {
      if (active()) await this.loadFees()
    } finally {
      if (version === this.feeVersion) this.setData({ reviewing: false })
    }
  },

  chooseFeeVoucher(e: WechatMiniprogram.PickerChange) {
    const i = Number(e.detail.value)
    const amount = Math.max(0, this.data.payAmount - (this.data.feeVouchers[i-1]?.amount || 0))
    this.setData({feeVoucherIndex: i, paymentText: yuan(amount)})
  },
  closePay() {
    const { payStage } = this.data
    if (payStage === 'paying') return
    this.setData({ showPay: false })
    this.syncTabBar(false)
    if (payStage === 'success' || payStage === 'unknown') this.loadFees()
    if (payStage === 'cashier') wx.showToast({ title: '已取消支付', icon: 'none' })
  },

  async simulatePay() {
    const { payStage, showPay, simulateFees, payIds, feeHouseId, payAmount } = this.data
    const version = this.feeVersion
    const active = () => version === this.feeVersion && this.feeSession === userStore.token
    if (!simulateFees || !showPay || payStage !== 'cashier' || !payIds.length || !active()) return
    this.setData({ payStage: 'paying' })
    try {
      const [receipt] = await Promise.all([
        fees.simulate(feeHouseId, payIds,
          Math.max(0,payAmount - (this.data.feeVouchers[this.data.feeVoucherIndex-1]?.amount || 0)),
          this.data.feeVouchers[this.data.feeVoucherIndex-1]?.id),
        new Promise(resolve => setTimeout(resolve, 650)),
      ])
      if (!receipt?.startsWith('SIM-')) throw new Error('未收到模拟收据')
      if (active()) this.setData({ payStage: 'success' })
    } catch {
      // 请求超时时服务端可能已完成入账，不自动重付。
      if (active()) this.setData({ payStage: 'unknown' })
    }
  },

  viewPayReceipt() {
    const bill = this.data.payIds[0]
    if (!bill || this.data.payStage !== 'success') return
    this.closePay()
    navigateTo('/subpackages/community_pkg/feeRecord/feeRecord?bill=' + bill + '&receipt=1')
  },

  goFeeRecord() {
    navigateTo('/subpackages/community_pkg/feeRecord/feeRecord?house=' + this.data.feeHouseId)
  },

  async goServiceOrders() {
    if (!await this.ensureAuth()) return
    navigateTo('/subpackages/mall_pkg/orders/orders?module=' + (this.data.group ? 'elder' : 'normal'))
  },

  onRepairHouseChange(e: WechatMiniprogram.PickerChange) {
    this.setData({ repairHouseIndex: Number(e.detail.value) })
  },

  async goCertifyHouse() {
    if (!await this.ensureAuth()) return
    navigateTo('/subpackages/community_pkg/house/house')
  },

  setArea(e: WechatMiniprogram.TouchEvent) {
    const repairArea = e.currentTarget.dataset.area as 'indoor' | 'public'
    if (repairArea === this.data.repairArea) return
    const repairTypes = repairArea === 'indoor' ? INDOOR_TYPES : PUBLIC_TYPES
    this.setData({ repairArea, repairTypes, repairType: repairTypes[0] })
  },

  setType(e: WechatMiniprogram.TouchEvent) {
    this.setData({ repairType: e.currentTarget.dataset.type as string })
  },

  openExpectSheet() {
    this.syncTabBar(true)
    this.setData({
      ...timePickerData(this.data.expectValue),
      pickingDate: false,
      showExpectSheet: true,
    })
  },

  closeExpectSheet() {
    this.setData({ showExpectSheet: false })
    this.syncTabBar(false)
  },

  showExpectDates() {
    this.setData({ pickingDate: true })
  },

  backToTimeOptions() {
    this.setData({ pickingDate: false })
  },

  chooseExpectDay(e: WechatMiniprogram.TouchEvent) {
    const index = Number(e.currentTarget.dataset.index)
    if (this.data.expectDays[index]) this.setData({ expectDayIndex: index })
  },

  chooseExpectSlot(e: WechatMiniprogram.TouchEvent) {
    const value = e.currentTarget.dataset.value as string
    if (!this.data.showExpectSheet || !availableTime(value, this.data.expectDays)) return
    if (!availableTime(value)) {
      this.openExpectSheet()
      wx.showToast({ title: '时段已过，请重新选择', icon: 'none' })
      return
    }
    const expectText = value === DEFAULT_EXPECT ? value : value.slice(5)
    this.setData({ expectValue: value, expectText })
    this.closeExpectSheet()
  },

  onDesc(e: WechatMiniprogram.Input) {
    this.setData({ repairDesc: e.detail.value })
  },

  previewPhoto(e: WechatMiniprogram.TouchEvent) {
    wx.previewImage({ current: e.currentTarget.dataset.src, urls: this.data.photoUrls })
  },

  async onPhoto() {
    if (userStore.demo) {
      const path = await demoImage()
      if (path) this.setData({photoUrls:[...this.data.photoUrls,path].slice(0,3)})
      return
    }
    const remain = 3 - this.data.photoUrls.length
    if (remain <= 0) return
    wx.chooseMedia({
      count: remain,
      mediaType: ['image'],
      sourceType: ['album', 'camera'],
      success: (res) => {
        const urls = res.tempFiles.map((f) => f.tempFilePath)
        this.setData({ photoUrls: [...this.data.photoUrls, ...urls].slice(0, 3) })
      },
    })
  },

  removePhoto(e: WechatMiniprogram.TouchEvent) {
    const idx = Number(e.currentTarget.dataset.index)
    const next = this.data.photoUrls.slice()
    next.splice(idx, 1)
    this.setData({ photoUrls: next })
  },

  async loadRepairs() {
    const token = userStore.token
    this.setData({ repairs: [], repairTotal: 0 })
    if (!token) return
    try {
      const res = await repairsApi.page({ status: 'all', page: 1, size: 3 })
      if (token === userStore.token) {
        this.setData({ repairs: res.rows, repairTotal: res.summary.total })
      }
    } catch { /* 请求层提示 */ }
  },

  async submitRepair() {
    if (!await this.ensureAuth()) return
    if (this.data.submittingRepair) return
    if (!this.data.repairDesc.trim()) {
      wx.showToast({ title: '请填写故障描述', icon: 'none' })
      return
    }
    if (!availableTime(this.data.expectValue)) {
      this.openExpectSheet()
      wx.showToast({ title: '时段已过，请重新选择', icon: 'none' })
      return
    }
    this.setData({ submittingRepair: true })
    try {
      let houseId = this.data.repairHouses[this.data.repairHouseIndex]?.id
      if (!houseId) {
        const residence = await myResidence()
        houseId = residence?.main?.id ? String(residence.main.id) : ''
      }
      if (!houseId) {
        wx.showToast({ title: '请先认证报修房屋', icon: 'none' })
        return
      }
      const photoUrls = []
      for (const file of this.data.photoUrls) {
        const photo = await uploadFile('/common/upload', file)
        photoUrls.push(photo.url)
      }
      await repairsApi.submit({
        houseId,
        area: this.data.repairArea,
        type: this.data.repairType,
        desc: this.data.repairDesc.trim(),
        expect: this.data.expectValue,
        photoUrls,
      })
      this.setData({ repairDesc: '', photoUrls: [], expectValue: DEFAULT_EXPECT, expectText: DEFAULT_EXPECT })
      await this.loadRepairs()
      wx.showToast({ title: '报修已提交', icon: 'success' })
    } catch { wx.showToast({ title: '未能提交，请重试', icon: 'none' }) }
    finally { this.setData({ submittingRepair: false }) }
  },

  async openAllRepairs() {
    if (!await this.ensureAuth()) return
    navigateTo('/subpackages/community_pkg/repairRecords/repairRecords')
  },

  openRepair(e: WechatMiniprogram.TouchEvent) {
    navigateTo(`/subpackages/community_pkg/repair/repair?id=${e.currentTarget.dataset.id}`)
  },
})
