import { communityApi } from '../../api/modules/community'
import { orderApi } from '../../api/modules/order'
import { communityStore, yuan } from '../../store/communityStore'
import { navigateTo } from '../../utils/router'

const REPAIR_TYPES = ['水电', '门窗', '公共照明', '电梯', '管道疏通', '其他']
const EXPECT_OPTIONS = ['2小时内上门', '今天下午 14:00—18:00', '明天上午 09:00—12:00', '周末任意时段']
const BOOK_SLOTS = ['今天 14:00—16:00', '今天 16:00—18:00', '明天 09:00—11:00', '明天 14:00—16:00']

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
    bills: [] as BillViewItem[],
    checked: [] as string[],
    unpaidTotal: '0.00',
    checkedTotal: '0.00',
    allChecked: false,
    showPay: false,
    payList: [] as Array<{ id: string; item: string; note: string; amount: string }>,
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
  },

  onHide() {
    this.syncTabBar(false)
  },

  refresh() {
    const s = communityStore.data
    const services: ServiceCardItem[] = s.services.map((it) => ({
      id: it.id,
      name: it.name,
      desc: it.desc,
      tag: it.tag,
      icon: it.icon,
      cover: it.cover || communityStore.coverOf(it.id),
      dur: it.dur,
      sold: it.sold,
      priceText: it.price === 0 ? '业主免费' : `¥${yuan(it.price)}`,
      price: it.price,
    }))

    const bills: BillViewItem[] = s.bills
      .filter((b) => b.mine)
      .map((b) => ({
        id: b.id,
        item: b.item,
        note: b.note,
        cycleText: b.cycleText,
        amount: yuan(b.amount),
        amountNum: b.amount,
        status: b.status,
        statusText: b.status === 'paid' ? '已缴' : '待缴',
        on: false,
      }))

    const unpaidSum = bills.reduce((sum, b) => (b.status === 'unpaid' ? sum + b.amountNum : sum), 0)
    const repairs = s.repairs.map((r) => ({
      id: r.id,
      areaText: r.areaText,
      type: r.type,
      desc: r.desc,
      statusText: r.statusText,
      createTime: r.createTime,
    }))

    this.setData({
      services,
      bills,
      repairs,
      pendingConfirm: s.orders.filter((o) => o.type === 'service' && o.status === 'delivered').length,
      elderPending: s.elderOrders.filter((o) => o.status === 'delivered').length,
      house: communityStore.mainHouse(),
      unpaidTotal: yuan(unpaidSum),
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

  confirmBook() {
    if (this.data.paying) return
    const svc = this.data.current
    this.setData({ paying: true })
    wx.showLoading({ title: '提交预约中' })
    setTimeout(() => {
      wx.hideLoading()
      const order = orderApi.createOrder({
        type: 'service',
        merchantId: 'm3',
        items: [{ goodsId: svc.id, name: svc.name, price: svc.price, qty: 1, cat: '上门服务', cover: svc.cover }],
        deliveryFee: 0,
        discount: 0,
        delivery: `上门服务 · ${this.data.slots[this.data.slotIndex]}`,
        address: this.data.house.name,
        remark: this.data.bookRemark,
      })
      this.setData({ paying: false, showBooking: false })
      this.syncTabBar(false)
      navigateTo(`/subpackages/mall_pkg/order/order?id=${order.id}&paid=1`)
    }, 500)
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

  confirmPay() {
    if (this.data.paying || !this.data.payList.length) return
    this.setData({ paying: true })
    wx.showLoading({ title: '正在支付' })
    setTimeout(() => {
      wx.hideLoading()
      const record = communityApi.payBills(this.data.checked)
      this.setData({ paying: false, showPay: false })
      this.syncTabBar(false)
      this.refresh()
      if (!record) return
      wx.showModal({
        title: '缴费成功',
        content: `已缴纳 ¥${yuan(record.amount)}\n收据号：${record.receiptNo}\n可在「缴费记录与电子收据」中查看明细。`,
        cancelText: '返回',
        confirmText: '查看收据',
        success(res) {
          if (res.confirm) {
            navigateTo('/subpackages/community_pkg/feeRecord/feeRecord')
          }
        },
      })
    }, 500)
  },

  goFeeRecord() {
    navigateTo('/subpackages/community_pkg/feeRecord/feeRecord')
  },

  goElder() {
    navigateTo('/subpackages/elder_pkg/elder/elder')
  },

  goServiceOrders() {
    navigateTo('/subpackages/mall_pkg/orders/orders?filter=serving')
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

  submitRepair() {
    if (!this.data.repairDesc.trim()) {
      wx.showToast({ title: '请填写故障描述', icon: 'none' })
      return
    }
    communityApi.submitRepair({
      area: this.data.repairArea,
      type: this.data.repairType,
      desc: this.data.repairDesc.trim(),
      expect: this.data.expects[this.data.expectIndex],
      photoUrls: this.data.photoUrls,
    })
    this.setData({ repairDesc: '', photoUrls: [] })
    this.refresh()
    wx.showToast({ title: '报修已提交', icon: 'success' })
  },

  openRepair(e: WechatMiniprogram.TouchEvent) {
    navigateTo(`/subpackages/community_pkg/repair/repair?id=${e.currentTarget.dataset.id}`)
  },
})
