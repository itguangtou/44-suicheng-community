import { marketing } from '../../../api/modules/marketing'
import { yuanShort } from '../../../store/communityStore'
import type { MyCouponItem } from '../../../types/entity'

const TYPE_MAP: Record<MyCouponItem['type'], string> = {
  mall: '市集通用券',
  fee: '物业费抵扣券',
  service: '社区服务券',
}

const STATUS_MAP: Record<MyCouponItem['status'], string> = {
  usable: '可使用',
  used: '已使用',
  expired: '已过期',
}

interface MyCouponView extends MyCouponItem {
  amountText: string
  thresholdText: string
  typeText: string
  statusText: string
}

Page({
  data: {
    tab: 'usable' as 'usable' | 'done',
    list: [] as MyCouponView[],
    usableCount: 0,
  },

  onShow() {
    this.refresh()
  },

  async refresh() {
    const all: MyCouponView[] = (await marketing.wallet().catch(() => [])).map((c) => ({
      ...c,
      amountText: yuanShort(c.amount),
      thresholdText: yuanShort(c.threshold),
      typeText: TYPE_MAP[c.type] || '通用券',
      statusText: STATUS_MAP[c.status] || c.status,
    }))
    const usable = all.filter((c) => c.status === 'usable')
    const list = this.data.tab === 'usable' ? usable : all.filter((c) => c.status !== 'usable')
    this.setData({ list, usableCount: usable.length })
  },

  switchTab(e: WechatMiniprogram.BaseEvent) {
    this.setData({ tab: e.currentTarget.dataset.tab as 'usable' | 'done' }, () => this.refresh())
  },
})
