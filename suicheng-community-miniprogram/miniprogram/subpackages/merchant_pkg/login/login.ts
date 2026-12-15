import { communityStore } from '../../../store/communityStore'
import type { MerchantSession } from '../../../store/communityStore'
import { redirectTo, switchTab } from '../../../utils/router'
import type { MerchantItem } from '../../../types/entity'

interface MerchantOptionView extends MerchantItem {
  ok: boolean
  statusText: string
  rateText: string
}

Page({
  data: {
    logged: false,
    session: null as MerchantSession | null,
    list: [] as MerchantOptionView[],
    selectedId: '',
  },

  onShow() {
    this.refresh()
  },

  refresh() {
    const s = communityStore.data
    const logged = communityStore.isMerchantLogged()
    const list: MerchantOptionView[] = s.merchants.map((m) => ({
      ...m,
      ok: m.status === 'approved',
      statusText: m.status === 'approved' ? '已认证' : m.status === 'rejected' ? '未通过' : '审核中',
      rateText: m.rate === 0 ? '自营免佣' : `${Math.round(m.rate * 100)}%`,
    }))
    const firstOk = list.find((m) => m.ok)
    const selectedId =
      logged && s.merchantSession ? s.merchantSession.mid : firstOk ? firstOk.id : ''

    this.setData({
      logged,
      session: s.merchantSession,
      list,
      selectedId,
    })
  },

  pickShop(e: WechatMiniprogram.BaseEvent) {
    const id = String(e.currentTarget.dataset.id)
    const target = this.data.list.find((m) => m.id === id)
    if (!target) return
    if (!target.ok) {
      wx.showToast({ title: '该门店暂未通过物业入驻审核', icon: 'none' })
      return
    }
    this.setData({ selectedId: id })
  },

  doLogin() {
    if (!this.data.selectedId) return
    const res = communityStore.loginMerchant(this.data.selectedId)
    if (!res.ok) {
      wx.showToast({ title: res.msg || '登录失败', icon: 'none' })
      return
    }
    wx.showToast({ title: '已进入工作台', icon: 'success' })
    setTimeout(() => {
      redirectTo('/subpackages/merchant_pkg/home/home')
    }, 400)
  },

  enter() {
    redirectTo('/subpackages/merchant_pkg/home/home')
  },

  logout() {
    wx.showModal({
      title: '退出商户登录',
      content: '确认退出当前门店工作台？',
      success: (res) => {
        if (res.confirm) {
          communityStore.logoutMerchant()
          this.refresh()
        }
      },
    })
  },

  showAgreement(e: WechatMiniprogram.BaseEvent) {
    const type = String(e.currentTarget.dataset.type)
    wx.showModal({
      title: type === 'agree' ? '社区商户服务协议' : '商户结算规则',
      content:
        type === 'agree'
          ? '入驻商户需确保在售商品及上门服务质量真实合规，出现纠纷时须配合社区物业处理。'
          : '业主确认完成且超过售后核验期后，系统按协议比例扣除服务费并结算至商户指定银行卡。',
      showCancel: false,
      confirmText: '知道了',
    })
  },

  backToOwner() {
    switchTab('/pages/profile/profile')
  },
})
