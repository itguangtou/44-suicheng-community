import { currentBranch } from '../../../api/modules/branch'
import { trade } from '../../../api/modules/trade'
import { userStore } from '../../../store/userStore'

Component({
  data: {
    visible: false, busy: false, error: '', code: '', orderId: '', shopId: '', session: -1,
    slots: [0, 1, 2, 3, 4, 5],
  },
  methods: {
    open(orderId: string, shopId: string) {
      if (this.data.busy) return
      this.setData({ visible: true, session: userStore.sessionVersion, orderId, shopId, code: '', error: '' })
    },
    close() {
      if (!this.data.busy) this.setData({ visible: false, code: '', orderId: '', shopId: '', error: '' })
    },
    onInput(e: WechatMiniprogram.Input) {
      const code = e.detail.value.replace(/[^0-9]/g, '').slice(0, 6)
      this.setData({ code, error: '' })
      return code
    },
    async submit() {
      const { busy, visible, code, orderId, session, shopId } = this.data
      if (!visible || busy || code.length !== 6) return
      if (session !== userStore.sessionVersion || (currentBranch() && currentBranch() !== shopId)) {
        this.close()
        wx.showToast({ title: '身份或门店已变化，请刷新', icon: 'none' })
        return
      }
      this.setData({ busy: true, error: '' })
      try {
        await trade.act('shop', orderId, 'verifyPickup', code, true)
        this.setData({ busy: false })
        this.close()
        if (session !== userStore.sessionVersion) return
        wx.showToast({ title: '核销成功' })
        this.triggerEvent('verified')
      } catch (err) {
        this.setData({ busy: false, code: '', error: err instanceof Error ? err.message : '核销失败，请刷新订单后重试' })
      }
    },
  },
})
