import { fees } from '../../api/modules/fees'
import { userStore } from '../../store/userStore'
import { myResidence } from '../../utils/residence'
import { repairsApi } from '../../api/modules/repairs'
import { uploadFile } from '../../api/request'
import { care, homeServices } from '../../api/modules/care'
import dayjs from 'dayjs'
import { communityStore, yuan } from '../../store/communityStore'
import { navigateTo } from '../../utils/router'

const REPAIR_TYPES = ['水电', '门窗', '公共照明', '电梯', '管道疏通', '其他']
const EXPECT_OPTIONS = ['2小时内上门', '今天下午 14:00—18:00', '明天上午 09:00—12:00', '周末任意时段']
const BOOK_SLOTS = ['明天 09:00', '明天 14:00', '后天 09:00', '后天 14:00']

interface ServiceCardItem {
  id: string
  name: string
  desc: string
  tag: string
  icon: string
  cover: string
  dur: string
  sold: number
  priceText: string
  price: number
}

interface BillViewItem {
  id: string
  item: string
  note: string
  cycleText: string
  amount: string
  amountNum: number
  status: 'unpaid' | 'paid'
  statusText: string
  on: boolean
}

Page({
  data: {
    tab: 'homeService' as 'homeService' | 'fee' | 'repair',
    services: [] as ServiceCardItem[],
    pendingConfirm: 0,
    elderPending: 0,
    showBooking: false,
    current: { id: '', name: '', dur: '', price: 0, priceText: '', icon: 'service' } as ServiceCardItem,
    slots: BOOK_SLOTS,
    slotIndex: 0,
    bookRemark: '',
    house: { name: '' },
    feeError: false,
    bills: [] as BillViewItem[],
    checked: [] as string[],
    unpaidTotal: '0.00',
    checkedTotal: '0.00',
    allChecked: false,
    showPay: false,
    payList: [] as Array<{ id: string; item: string; note: string; amount: string }>,
    submittingRepair: false,
    repairTypes: REPAIR_TYPES,
    repairArea: 'indoor' as 'indoor' | 'public',
    repairType: '水电',
    repairDesc: '',
    expects: EXPECT_OPTIONS,
    expectIndex: 0,
    photoUrls: [] as string[],
    repairs: [] as Array<{ id: string; areaText: string; type: string; desc: string; statusText: string; createTime: string }>,
    paying: false,
  },

  syncTabBar(hidden: boolean) {
    const tabBar = typeof this.getTabBar === 'function' ? this.getTabBar() : null
    if (tabBar) {
      tabBar.setData({ selected: 2, hidden })
    }
  },

  onShow() {
    this.syncTabBar(this.data.showBooking || this.data.showPay)
    this.setData({ tab: communityStore.serviceTab || 'homeService' })
    this.refresh()
    this.setData({ house: { name: '' } })
    myResidence().then(result => {
      this.setData({ house: { name: result?.main?.fullRoom || '' } })
    }).catch(() => {})
  },

  onHide() {
    this.syncTabBar(false)
  },

  refresh() {
    this.loadFees()
    this.loadRepairs()
    if (userStore.isLoggedIn) {
      homeServices().then(services => this.setData({ services })).catch(() => {})
      care.visits().then(list => {
        const waiting = list.filter(v => v.state === 'delivered')
        this.setData({
          pendingConfirm: waiting.filter(v => !v.profileId).length,
          elderPending: waiting.filter(v => v.profileId).length,
        })
      }).catch(() => {})
    }
    this.setData({
      services: [], pendingConfirm: 0, elderPending: 0,
      checked: [],
      allChecked: false,
      checkedTotal: '0.00',
      showPay: false,
      payList: [],
    })
  },

  switchTab(e: WechatMiniprogram.TouchEvent) {
    const tab = e.currentTarget.dataset.tab as 'homeService' | 'fee' | 'repair'
    communityStore.setServiceTab(tab)
    this.setData({ tab })
  },

  book(e: WechatMiniprogram.TouchEvent) {
    const id = e.currentTarget.dataset.id as string
    const svc = this.data.services.find((s) => s.id === id)
    if (!svc) return
    this.setData({ showBooking: true, current: svc, slotIndex: 0, bookRemark: '' })
    this.syncTabBar(true)
  },

  closeBooking() {
    this.setData({ showBooking: false })
    this.syncTabBar(false)
  },

  chooseSlot(e: WechatMiniprogram.TouchEvent) {
    this.setData({ slotIndex: Number(e.currentTarget.dataset.index) })
  },

  onBookRemark(e: WechatMiniprogram.Input) {
    this.setData({ bookRemark: e.detail.value })
  },

  async confirmBook() {
    if (this.data.paying) return
    this.setData({ paying: true })
    try {
      const home = await myResidence()
      if (!home?.main || home.main.fullRoom !== this.data.house.name) {
        wx.showToast({ title: '请核对已认证主房屋', icon: 'none' })
        return
      }
      const index = this.data.slotIndex
      const slot = dayjs().add(index < 2 ? 1 : 2,'day').format('YYYY-MM-DD') + (index%2 ? 'T14:00:00' : 'T09:00:00')
      await care.write('visits', {
        itemId: this.data.current.id, houseId: home.main.id, slot, remark: this.data.bookRemark,
      },'POST')
      this.closeBooking()
      this.goServiceOrders()
    } catch { /* 请求层提示 */ }
    finally { this.setData({ paying: false }) }
  },

  toggleBill(e: WechatMiniprogram.TouchEvent) {
    const id = e.currentTarget.dataset.id as string
    const bill = this.data.bills.find((b) => b.id === id)
    if (!bill || bill.status === 'paid') return
    const checked = this.data.checked.slice()
    const idx = checked.indexOf(id)
    if (idx > -1) checked.splice(idx, 1)
    else checked.push(id)
    this.applyChecked(checked)
  },

  applyChecked(checked: string[]) {
    let total = 0
    const bills = this.data.bills.map((b) => {
      const on = checked.includes(b.id)
      if (on) total += b.amountNum
      return { ...b, on }
    })
    const payable = bills.filter((b) => b.status === 'unpaid')
    this.setData({
      bills,
      checked,
      checkedTotal: yuan(total),
      allChecked: payable.length > 0 && checked.length === payable.length,
    })
  },

  toggleAll() {
    if (this.data.allChecked) {
      this.applyChecked([])
      return
    }
    const ids = this.data.bills.filter((b) => b.status === 'unpaid').map((b) => b.id)
    this.applyChecked(ids)
  },

  openPay() {
    if (this.data.checked.length === 0) {
      wx.showToast({ title: '请先勾选待缴账单', icon: 'none' })
      return
    }
    const ids = this.data.checked
    const payList = this.data.bills
      .filter((b) => ids.includes(b.id))
      .map((b) => ({ id: b.id, item: b.item, note: b.note, amount: b.amount }))
    this.setData({ showPay: true, payList })
    this.syncTabBar(true)
  },

  closePay() {
    if (!this.data.paying) {
      this.setData({ showPay: false })
      this.syncTabBar(false)
    }
  },

  async loadFees() {
    const token = userStore.token
    this.setData({ bills: [], unpaidTotal: '0.00', feeError: false })
    if (!token) return
    try {
      const rows = await fees.mine()
      if (userStore.token !== token) return
      const bills: BillViewItem[] = rows.map(b => ({
        id: b.id, item: b.item, note: b.room + ' · ' + b.cycleText + (b.urged && b.status === 'unpaid' ? ' · 请及时缴费' : ''),
        cycleText: b.cycleText, amount: yuan(b.amount), amountNum: b.amount, status: b.status,
        statusText: b.status === 'paid' ? '已缴' : '待缴', on: false,
      }))
      this.setData({ bills, unpaidTotal: yuan(rows.reduce((n,b) => n + (b.status === 'unpaid' ? b.amount : 0), 0)) })
    } catch { this.setData({ feeError: true }) }
  },

  confirmPay() {
    wx.showModal({ title: '暂未开通线上缴费', content: '本次未扣款，请联系物业服务中心。', showCancel: false })
  },

  goFeeRecord() {
    navigateTo('/subpackages/community_pkg/feeRecord/feeRecord')
  },

  goElder() {
    navigateTo('/subpackages/elder_pkg/elder/elder')
  },

  goServiceOrders() {
    navigateTo('/subpackages/elder_pkg/records/records?regular=1')
  },

  setArea(e: WechatMiniprogram.TouchEvent) {
    this.setData({ repairArea: e.currentTarget.dataset.area as 'indoor' | 'public' })
  },

  setType(e: WechatMiniprogram.TouchEvent) {
    this.setData({ repairType: e.currentTarget.dataset.type as string })
  },

  setExpect(e: WechatMiniprogram.TouchEvent) {
    this.setData({ expectIndex: Number(e.currentTarget.dataset.index) })
  },

  onDesc(e: WechatMiniprogram.Input) {
    this.setData({ repairDesc: e.detail.value })
  },

  onPhoto() {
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
    this.setData({ repairs: [] })
    if (!token) return
    try {
      const repairs = await repairsApi.list('mine')
      if (token === userStore.token) this.setData({ repairs })
    } catch { /* 请求层提示 */ }
  },

  async submitRepair() {
    if (this.data.submittingRepair) return
    if (!this.data.repairDesc.trim()) {
      wx.showToast({ title: '请填写故障描述', icon: 'none' })
      return
    }
    this.setData({ submittingRepair: true })
    try {
      const residence = await myResidence()
      if (!residence?.main) {
        wx.showToast({ title: '请先认证报修房屋', icon: 'none' })
        return
      }
      const photoUrls = []
      for (const file of this.data.photoUrls) {
        const photo = await uploadFile('/common/upload', file)
        photoUrls.push(photo.url)
      }
      await repairsApi.submit({
        houseId: residence.main.id, area: this.data.repairArea, type: this.data.repairType,
        desc: this.data.repairDesc.trim(), expect: this.data.expects[this.data.expectIndex], photoUrls,
      })
      this.setData({ repairDesc: '', photoUrls: [] })
      await this.loadRepairs()
      wx.showToast({ title: '报修已提交', icon: 'success' })
    } catch { wx.showToast({ title: '未能提交，请重试', icon: 'none' }) }
    finally { this.setData({ submittingRepair: false }) }
  },

  openRepair(e: WechatMiniprogram.TouchEvent) {
    navigateTo(`/subpackages/community_pkg/repair/repair?id=${e.currentTarget.dataset.id}`)
  },
})
