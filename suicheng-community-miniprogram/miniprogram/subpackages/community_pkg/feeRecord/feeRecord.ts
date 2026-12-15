import { communityStore, yuan } from '../../../store/communityStore'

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

  onShow() {
    let total = 0
    const list: FeeRecordView[] = communityStore.data.feeRecords.map((r) => {
      total += r.amount
      return {
        id: r.id,
        cycleText: r.cycleText,
        items: r.items,
        amount: yuan(r.amount),
        payTime: r.payTime,
        method: r.method,
        receiptNo: r.receiptNo,
      }
    })
    this.setData({ list, total: yuan(total) })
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
    wx.showModal({
      title: '申请电子发票',
      content: '物业费电子发票将在 3 个工作日内开具，并发送至您预留的手机号。确认申请？',
      success: (res) => {
        if (res.confirm) {
          wx.showToast({ title: '已提交开票申请', icon: 'success' })
        }
      },
    })
  },
})
