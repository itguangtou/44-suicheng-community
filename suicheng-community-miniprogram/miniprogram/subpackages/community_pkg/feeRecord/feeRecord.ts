import { resolveMediaUrl } from '../../../utils/media'
import { goToBill } from '../../../utils/feeNavigation'
import { fees, type Fee } from '../../../api/modules/fees'
import { yuan } from '../../../store/communityStore'

interface FeeRecordView {
  id: string
  cycleText: string
  items: string
  amount: string
  payTime: string
  method: string
  receiptNo: string
}

Page({
  data: {
    feeBackground: resolveMediaUrl('/api/uploads/banners/fee-community.jpg'),
    house:'', bill:'', receipt:false, busy:false, failed:false, paid:false,
    details:[] as Array<Fee & {amountText:string}>,
    expandedId: '',
    list: [] as FeeRecordView[],
    total: '0.00',
  },

  onLoad(query:Record<string,string|undefined>) {
    this.setData({house:query.house || '',bill:query.bill || '',receipt:query.receipt==='1'})
  },
  pay() {
    if (this.data.details.length && !this.data.paid) goToBill(this.data.bill)
  },
  async onShow() {
    const {bill}=this.data
    this.setData({ details:[], busy:true, failed:false, list: [], total: '0.00' })
    try {
      const rows = (await fees.mine()).filter(row => !this.data.house || row.houseId === this.data.house)
      if (bill) {
        const selected=rows.find(b=>b.id===bill)
        if (!selected) return
        const lines=selected.receiptNo ? rows.filter(b=>b.receiptNo===selected.receiptNo) : [selected]
        this.setData({
          details:lines.map(b=>({...b,amountText:yuan(b.amount)})),
          total:yuan(lines.reduce((n,b)=>n+b.amount,0)),paid:!!selected.receiptNo,
        })
        return
      }
      const groups = new Map<string, Fee[]>()
      let total = 0
      for (const b of rows) {
        if (!b.receiptNo) continue
        total += b.amount
        const items = groups.get(b.receiptNo) || []
        items.push(b)
        groups.set(b.receiptNo, items)
      }
      const list = Array.from(groups.entries()).map(([id, items]) => ({
        id, receiptNo: id, cycleText: [...new Set(items.map(b => b.cycleText))].join('、'),
        items: items.map(b => b.room + ' ' + b.item + ' ¥' + yuan(b.amount)).join('、'),
        amount: yuan(items.reduce((n,b) => n+b.amount,0)), method: items[0].method, payTime: items[0].payTime,
      }))
      this.setData({ list, total: yuan(total) })
    } catch { this.setData({failed:true}) }
    finally { this.setData({busy:false}) }
  },

  openReceipt(e: WechatMiniprogram.BaseEvent) {
    const id = String(e.currentTarget.dataset.id)
    this.setData({ expandedId: this.data.expandedId === id ? '' : id })
  },

  applyInvoice() {
    wx.showToast({ title: '电子发票暂未开通，请联系物业', icon: 'none' })
  },
})
