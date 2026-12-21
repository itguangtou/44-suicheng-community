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
    list: [] as FeeRecordView[],
    total: '0.00',
  },

  async onShow() {
    this.setData({ list: [], total: '0.00' })
    try {
      const rows = await fees.mine()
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
    } catch { /* 请求层提示 */ }
  },

  openReceipt(e: WechatMiniprogram.BaseEvent) {
    const id = String(e.currentTarget.dataset.id)
    const r = this.data.list.find((x) => x.id === id)
    if (!r) return
    wx.showModal({
      title: '电子收据',
      content:
        `收据号：${r.receiptNo}\n` +
        `账期：${r.cycleText}\n` +
        `项目：${r.items}\n` +
        `实缴金额：¥${r.amount}\n` +
        `支付方式：${r.method}\n` +
        `缴费时间：${r.payTime}\n` +
        `开具单位：建宁城投物业服务有限公司`,
      showCancel: false,
      confirmText: '知道了',
    })
  },

  applyInvoice() {
    wx.showToast({ title: '电子发票暂未开通，请联系物业', icon: 'none' })
  },
})
