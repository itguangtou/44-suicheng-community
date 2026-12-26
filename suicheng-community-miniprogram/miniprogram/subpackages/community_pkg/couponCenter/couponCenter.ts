import { marketing, type Offer } from '../../../api/modules/marketing'
import { yuanShort } from '../../../store/communityStore'
import { userStore } from '../../../store/userStore'
import { navigateTo } from '../../../utils/router'

const types = { mall: '市集通用券', fee: '物业费抵扣券', service: '社区服务券' }
const actions = { available: '立即领取', claimed: '已领满', empty: '已领完', unavailable: '暂不可领' }

function display(offer: Offer) {
  return {
    ...offer,
    amountText: yuanShort(offer.amount),
    condition: offer.threshold ? '满 ' + yuanShort(offer.threshold) + ' 元可用' : '无门槛',
    typeText: types[offer.type],
    action: offer.state === 'claimed' && offer.perUser === 1 ? '已领取' : actions[offer.state],
  }
}

Page({
  data: {
    rows: [] as ReturnType<typeof display>[],
    loading: true,
    failed: false,
    eligible: false,
    claiming: '',
  },
  version: 0,
  onShow() { this.load() },
  onUnload() { this.version++ },
  async onPullDownRefresh() {
    try { await this.load() } finally { wx.stopPullDownRefresh() }
  },
  async load() {
    const version = ++this.version
    const token = userStore.token
    this.setData({ loading: true, failed: false })
    try {
      const result = await marketing.center()
      if (version !== this.version) return
      if (token !== userStore.token) throw new Error('登录状态已变更')
      this.setData({ rows: result.offers.map(display), eligible: result.eligible, loading: false })
    } catch {
      if (version === this.version) this.setData({ rows: [], failed: true, loading: false })
    }
  },
  async claim(e: WechatMiniprogram.BaseEvent) {
    const offer = this.data.rows[Number(e.currentTarget.dataset.index)]
    if (!offer || offer.state !== 'available' || this.data.claiming || this.data.loading) return
    this.setData({ claiming: offer.id })
    try {
      await marketing.claim(offer.id, offer.received)
      wx.showToast({ title: '已放入我的优惠券', icon: 'success' })
    } catch {
      // 请求层显示库存、限领或资格提示，随后同步最新状态。
    } finally {
      await this.load()
      this.setData({ claiming: '' })
    }
  },
  goWallet() { navigateTo('/subpackages/community_pkg/coupons/coupons') },
  goHouse() { navigateTo('/subpackages/community_pkg/house/house') },
})
