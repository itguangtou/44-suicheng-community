import { fees, type Fee } from '../../../api/modules/fees'
import { staffCan } from '../../../utils/staff'
import { yuan } from '../../../store/communityStore'

const TABS = [
  { key: 'unpaid', name: '待缴账单' },
  { key: 'paid', name: '已缴账单' },
  { key: 'all', name: '全部账单' },
] as const

interface BillRowView extends Fee {
  statusText: string
  amountText: string
  isChecked: boolean
}

Page({
  data: {
    tabs: TABS, canDun: false,
    active: 'unpaid' as 'unpaid' | 'paid' | 'all',
    sum: { rate: 0 },
    sumText: { unpaid: '0.00', paid: '0.00', total: '0.00' },
    checked: [] as string[],
    allChecked: false,
    totalCheckedText: '0.00',
    list: [] as BillRowView[],
    dunnings: [] as Array<{ id: string; time: string; text: string; channel: string }>,
  },

  rows: [] as Fee[],
  async onShow() {
    this.rows = []
    this.setData({ checked: [], dunnings: [], canDun: staffCan('dun') })
    this.refresh()
    try {
      this.rows = await fees.ledger()
      this.refresh()
      if (!this.data.canDun) return
      const history = await fees.history()
      this.setData({ dunnings: history.map((d,i) => ({
        id: String(i), time: d.time, text: d.room + ' · ' + d.item, channel: d.note,
      })) })
    } catch { /* 请求层提示 */ }
  },

  refresh() {
    const totalAmount = this.rows.reduce((n,b) => n+b.amount,0)
    const paidAmount = this.rows.reduce((n,b) => n+(b.status === 'paid' ? b.amount : 0),0)
    const sum = { totalAmount, paidAmount, unpaidAmount: totalAmount-paidAmount,
      rate: totalAmount ? Math.round(paidAmount*1000/totalAmount)/10 : 0 }
    const active = this.data.active
    const checked = this.data.checked.filter((id) =>
      this.rows.some((b) => b.id === id && b.status === 'unpaid'),
    )
    const filtered = this.rows.filter((b) => (active === 'all' ? true : b.status === active))
    const unpaidIds = filtered.filter((b) => b.status === 'unpaid').map((b) => b.id)

    const list: BillRowView[] = filtered.map((b) => ({
      ...b,
      statusText: b.status === 'paid' ? '已缴' : '待缴',
      amountText: yuan(b.amount),
      isChecked: checked.indexOf(b.id) > -1,
    }))

    const checkedTotal = this.rows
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

  urgeOne(e: WechatMiniprogram.BaseEvent) { this.follow([String(e.currentTarget.dataset.id)]) },
  urgeBatch() { this.follow(this.data.checked) },
  async follow(ids: string[]) {
    if (!ids.length) {
      wx.showToast({ title: '请先勾选账单', icon: 'none' })
      return
    }
    const res = await wx.showModal({ title: '登记催缴跟进', editable: true, placeholderText: '请填写跟进内容' })
    if (!res.confirm || !res.content?.trim()) return
    try {
      await fees.follow(ids, res.content.trim())
      await this.onShow()
      wx.showToast({ title: '已登记', icon: 'success' })
    } catch { /* 请求层提示 */ }
  },
  showBill(e: WechatMiniprogram.BaseEvent) {
    const b = this.rows.find(row => row.id === String(e.currentTarget.dataset.id))
    if (b) wx.showModal({ title: b.room, content: [b.cycleText,b.item,'¥'+yuan(b.amount),b.receiptNo || '待缴'].join('\n'), showCancel: false })
  },
})
