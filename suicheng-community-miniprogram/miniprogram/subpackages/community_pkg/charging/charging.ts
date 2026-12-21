import { communityStore } from '../../../store/communityStore'
import type { ChargingPlatform, ChargingProgress, ChargingStation } from '../../../types/entity'

const TAG_CLASS: Record<string, string> = {
  自营: 'tag-owner',
  国网: 'tag-admin',
  第三方: 'tag-merchant',
  公共: 'tag-info',
  乡镇: 'tag-gray',
}

interface ChargingStationView extends ChargingStation {
  platformName: string
  platformColor: string
  tagClass: string
  total: number
}

Page({
  data: {
    list: [] as ChargingStationView[],
    nearest: {} as Partial<ChargingStationView>,
    progress: { title: '', desc: '', stats: [] } as ChargingProgress,
    platforms: [] as ChargingPlatform[],
    totalGuns: 0,
    showJump: false,
    jumpPlat: {} as Partial<ChargingPlatform>,
    jumpStation: {} as Partial<ChargingStationView>,
  },

  onLoad() {
    this.refresh()
  },

  onShow() {
    this.refresh()
  },

  refresh() {
    const raw = communityStore.chargingList()
    let guns = 0
    const list: ChargingStationView[] = raw.map((it) => {
      guns += it.fast + it.slow
      return {
        ...it,
        tagClass: TAG_CLASS[it.tag] || 'tag-merchant',
        total: it.fast + it.slow,
      }
    })
    const nearest =
      list
        .slice()
        .sort((a, b) => parseFloat(a.distance) - parseFloat(b.distance))[0] || {}

    this.setData({
      list,
      nearest,
      progress: communityStore.chargingProgress(),
      platforms: communityStore.chargingPlatforms(),
      totalGuns: guns,
    })
  },

  stationById(id: string): ChargingStationView | undefined {
    return this.data.list.find((x) => x.id === id)
  },

  platformByKey(key: string): ChargingPlatform | undefined {
    return this.data.platforms.find((p) => p.key === key)
  },

  openNearest() {
    const n = this.data.nearest
    if (!n.id) return
    this.openDetail(n.id)
  },

  openDetail(id: string) {
    const s = this.stationById(id)
    if (!s) return
    wx.showModal({
      title: s.name,
      content:
        `${s.addr}\n\n运营商：${s.operator}\n` +
        `充电枪：快充 ${s.fast} / 慢充 ${s.slow}，空闲数量未知\n` +
        `参考价：${s.price} 元/度\n开放时间：${s.open}\n\n${s.note}`,
      confirmText: '去充电',
      cancelText: '关闭',
      success: (res) => {
        if (res.confirm) {
          const plat = this.platformByKey(s.platform) || this.data.platforms[0] || {}
          this.setData({ showJump: true, jumpPlat: plat, jumpStation: s })
        }
      },
    })
  },

  openJump(e: WechatMiniprogram.BaseEvent) {
    const s = this.stationById(String(e.currentTarget.dataset.id))
    if (!s) return
    const plat = this.platformByKey(s.platform) || this.data.platforms[0] || {}
    this.setData({ showJump: true, jumpPlat: plat, jumpStation: s })
  },

  openPlatform(e: WechatMiniprogram.BaseEvent) {
    const key = String(e.currentTarget.dataset.key)
    const plat = this.platformByKey(key)
    if (!plat) return
    const station = this.data.list.find((x) => x.platform === key) || {}
    this.setData({ showJump: true, jumpPlat: plat, jumpStation: station })
  },

  closeJump() {
    this.setData({ showJump: false })
  },

  openMini() {
    const p = this.data.jumpPlat
    const s = this.data.jumpStation
    if (p.key === 'suicheng') {
      wx.showModal({
        title: '本平台扫码充电',
        content: '自营扫码暂未开通，请以现场运营商指引为准。',
        showCancel: false,
        confirmText: '知道了',
      })
      return
    }
    if (p.appId && /^wx[0-9a-f]{16}$/i.test(p.appId) && typeof wx.navigateToMiniProgram === 'function') {
      wx.navigateToMiniProgram({
        appId: p.appId,
        path: p.path || '',
        extraData: { station: s.name || '' },
        envVersion: 'release',
        fail: () => {
          wx.showToast({ title: '跳转未完成，可复制站名搜索', icon: 'none' })
        },
      })
      return
    }
    wx.showModal({
      title: `前往「${p.name || '充电平台'}」`,
      content: `${s.name ? `目标站点：${s.name}\n\n` : ''}可复制站名后打开微信「${p.name || '充电'}」小程序检索该站点启动充电。`,
      confirmText: '复制站名',
      cancelText: '关闭',
      success: (res) => {
        if (res.confirm) {
          wx.setClipboardData({ data: s.name || p.name || '' })
        }
      },
    })
  },

  copyStation() {
    const text = this.data.jumpStation.name || this.data.jumpPlat.name || ''
    if (text) wx.setClipboardData({data:text,success:()=>this.closeJump()})
  },

  navStation(e: WechatMiniprogram.BaseEvent) {
    const s = this.stationById(String(e.currentTarget.dataset.id))
    if (s) wx.setClipboardData({data:s.addr})
  },
})
