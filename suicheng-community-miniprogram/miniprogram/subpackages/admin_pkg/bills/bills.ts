import { communityStore, yuan } from '../../../store/communityStore'
import type { DunningLog } from '../../../store/communityStore'
import type { BillItem } from '../../../types/entity'

const TABS = [
  { key: 'unpaid', name: '待缴账单' },
  { key: 'paid', name: '已缴账单' },
  { key: 'all', name: '全部账单' },
] as const

interface BillRowView extends BillItem {
  statusText: string
  amountText: string
  isChecked: boolean
}

Page({
  data: {
    tabs: TABS,
    active: 'unpaid' as 'unpaid' | 'paid' | 'all',
    sum: communityStore.billSummary(),
    sumText: { unpaid: '0.00', paid: '0.00', total: '0.00' },
    checked: [] as string[],
    allChecked: false,
    totalCheckedText: '0.00',
    list: [] as BillRowView[],
    dunnings: [] as Array<DunningLog & { text: string }>,
  },

  onShow() {
    this.refresh()
  },

  refresh() {
    const sum = communityStore.billSummary()
    const active = this.data.active
    const checked = this.data.checked.filter((id) =>
      communityStore.data.bills.some((b) => b.id === id && b.status === 'unpaid'),
    )
    const filtered = communityStore.data.bills.filter((b) => (active === 'all' ? true : b.status === active))
    const unpaidIds = filtered.filter((b) => b.status === 'unpaid').map((b) => b.id)

    const list: BillRowView[] = filtered.map((b) => ({
      ...b,
      statusText: b.status === 'paid' ? '已缴' : '待缴',
      amountText: yuan(b.amount),
      isChecked: checked.indexOf(b.id) > -1,
    }))

    const checkedTotal = communityStore.data.bills
      .filter((b) => checked.indexOf(b.id) > -1)
      .reduce((a, b) => a + b.amount, 0)

    this.setData({
      sum,
      sumText: {
        unpaid: yuan(sum.unpaidAmount),
        paid: yuan(sum.paidAmount),
        total: yuan(sum.totalAmount),
      },
      checked,
      allChecked: unpaidIds.length > 0 && unpaidIds.every((id) => checked.indexOf(id) > -1),
      totalCheckedText: yuan(checkedTotal),
      list,
      dunnings: communityStore.data.dunnings.map((d) => ({
        ...d,
        text: `向 ${d.count} 户催缴 ${d.cycle}（¥${yuan(d.amount)}）`,
      })),
    })
  },

  onTab(e: WechatMiniprogram.BaseEvent) {
    this.setData({ active: e.currentTarget.dataset.key as 'unpaid' | 'paid' | 'all' }, () => this.refresh())
  },

  toggle(e: WechatMiniprogram.BaseEvent) {
    const id = String(e.currentTarget.dataset.id)
    const next = this.data.checked.slice()
    const idx = next.indexOf(id)
    if (idx > -1) next.splice(idx, 1)
    else next.push(id)
    this.setData({ checked: next }, () => this.refresh())
  },

  toggleAll() {
    const unpaidIds = this.data.list.filter((b) => b.status === 'unpaid').map((b) => b.id)
    const next = this.data.allChecked ? [] : unpaidIds
    this.setData({ checked: next }, () => this.refresh())
  },

  urgeOne(e: WechatMiniprogram.BaseEvent) {
    const id = String(e.currentTarget.dataset.id)
    communityStore.urgeBills([id])
    this.refresh()
    wx.showToast({ title: '已发送缴费提醒', icon: 'success' })
  },

  urgeBatch() {
    if (!this.data.checked.length) {
      wx.showToast({ title: '请先勾选待催缴账单', icon: 'none' })
      return
    }
    const n = communityStore.urgeBills(this.data.checked)
    this.setData({ checked: [] }, () => this.refresh())
    wx.showToast({ title: `已向 ${n} 户发送催缴提醒`, icon: 'success' })
  },

  showBill(e: WechatMiniprogram.BaseEvent) {
    const id = String(e.currentTarget.dataset.id)
    const b = this.data.list.find((x) => x.id === id)
    if (!b) return
    wx.showModal({
      title: `${b.room} 账单`,
      content: `业主：${b.owner}\n账期：${b.cycleText}\n项目：${b.item}\n金额：¥${b.amountText}\n说明：${b.note}`,
      showCancel: false,
      confirmText: '知道了',
    })
  },
})
