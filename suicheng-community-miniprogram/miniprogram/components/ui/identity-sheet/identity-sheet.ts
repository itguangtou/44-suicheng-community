import { authApi } from '../../../api/modules/auth'
import { settlement } from '../../../api/modules/operations'
import { userStore } from '../../../store/userStore'

const destinations = {
  owner: '/pages/profile/profile',
  merchant: '/subpackages/merchant_pkg/home/home',
  admin: '/subpackages/admin_pkg/home/home',
  repair: '/subpackages/worker_pkg/repair/repair',
  service: '/subpackages/worker_pkg/service/service',
}

function careTitleOf(scope?: string) {
  if (scope === 'NORMAL') return '便民服务台'
  if (scope === 'ELDER') return '养老照护台'
  return '上门服务台'
}

Component({
  properties: { activeShop: { type: String, value: '' }, current: { type: String, value: 'owner' } },
  data: {
    visible: false,
    loading: false,
    failed: false,
    property: '',
    shop: '',
    repairTitle: '',
    repairSub: '',
    serviceTitle: '',
    serviceSub: '',
    community: '',
    name: '',
  },
  methods: {
    async open() {
      if (this.data.loading) return
      this.triggerEvent('visibility', { hidden: true })
      this.setData({
        visible: true,
        loading: true,
        failed: false,
        property: '',
        shop: '',
        repairTitle: '',
        repairSub: '',
        serviceTitle: '',
        serviceSub: '',
        name: '',
      })
      const version = userStore.sessionVersion
      try {
        const [user, branches] = await Promise.all([authApi.getMe(), settlement.branches(true).catch(() => [])])
        if (version !== userStore.sessionVersion || user.id !== userStore.userInfo?.id) throw Error()
        const rw = user.repairWorker
        const cs = user.careStaff
        this.setData({
          name: user.name,
          community: user.communityName,
          property: user.staffLabel || '',
          shop: (this.properties.current === 'merchant' && this.properties.activeShop) || branches.find((b) => b.current)?.shop || branches[0]?.shop || '',
          repairTitle: rw ? '维修工作台' : '',
          repairSub: rw ? `${rw.name} · ${rw.skill}` : '',
          serviceTitle: cs ? careTitleOf(cs.serviceScope) : '',
          serviceSub: cs ? [cs.shopName,cs.name,cs.skills].filter(Boolean).join(" · ") : '',
        })
      } catch {
        this.setData({ failed: true })
      } finally {
        this.setData({ loading: false })
      }
    },
    close() {
      this.setData({ visible: false })
      this.triggerEvent('visibility', { hidden: false })
    },
    choose(e: WechatMiniprogram.TouchEvent) {
      const key = e.currentTarget.dataset.key as keyof typeof destinations
      this.close()
      if (key === this.properties.current) return
      const url = destinations[key]
      if (key === 'owner') wx.switchTab({ url })
      else if (this.properties.current === 'owner') wx.navigateTo({ url })
      else wx.redirectTo({ url })
    },
    noop() {},
  },
})
