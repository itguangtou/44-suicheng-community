import { currentShopName } from '../../../api/modules/branch'
import { catalog } from '../../../api/modules/catalog'
import { resolveMediaUrl } from '../../../api/request'
import { yuan } from '../../../store/communityStore'
import { navigateTo } from '../../../utils/router'

interface MerchantGoodsView {
  id: string
  name: string
  icon: string
  cover: string
  stock: number
  unit: string
  sales: number
  price: string
  status: string
  statusText: string
}

Page({
  data: {
    shopName:'', busy:true, failed:false,
    list: [] as MerchantGoodsView[],
    onCount: 0,
    offCount: 0,
  },

  onShow() { this.refresh() },

  async refresh() {
    this.setData({shopName:currentShopName(),busy:true,failed:false,list:[],onCount:0,offCount:0})
    const raw = await catalog.mine().catch(() => null)
    if (!raw) { this.setData({busy:false,failed:true}); return }
    const list: MerchantGoodsView[] = raw.map((g) => ({
      id: g.id,
      name: g.name,
      icon: g.icon,
      cover: resolveMediaUrl(g.cover),
      stock: g.stock,
      unit: g.unit,
      sales: g.sales,
      price: yuan(g.price),
      status: g.status,
      statusText: { on: '上架中', off: '已下架', pending: '待审核', rejected: '驳回 · ' + g.reason }[g.status],
    }))
    this.setData({
      list,busy:false,
      onCount: list.filter((x) => x.status === 'on').length,
      offCount: list.filter((x) => x.status === 'off').length,
    })
  },

  add() {
    navigateTo('/subpackages/merchant_pkg/goodsEdit/goodsEdit')
  },

  edit(e: WechatMiniprogram.BaseEvent) {
    navigateTo(`/subpackages/merchant_pkg/goodsEdit/goodsEdit?id=${e.currentTarget.dataset.id}`)
  },

  async toggle(e: WechatMiniprogram.BaseEvent) {
    const id = String(e.currentTarget.dataset.id)
    const current = this.data.list.find(p => p.id === id)
    if (!current) return
    try { await catalog.change(id, current.status === 'on' ? 'off' : 'on') } catch { return }
    this.refresh()
    wx.showToast({ title: '已更新上下架状态', icon: 'none' })
  },
})
