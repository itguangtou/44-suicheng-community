import { serviceDesk } from '../../../utils/hotline'
import { care, type Item, type Profile } from '../../../api/modules/care'
import { navigateTo } from '../../../utils/router'

Page({
  data: {
    profiles: [] as Profile[],
    current: null as Profile | null,
    services: [] as Array<Item & { fromText: string; color: string; icon: string; desc: string; tag: string; softBg: string; tagClass: string }>,
    hotline: '', pending: 0, loading: true, error: false,
  },
  items: [] as Item[],
  async onShow() {
    this.setData({hotline:''})
    serviceDesk().then(d=>this.setData({hotline:d?.phone||''}))
    const before = this.data.current?.id
    this.setData({ loading: true, error: false, current: null, profiles: [] })
    try {
      const [profiles,items,visits] = await Promise.all([care.profiles(),care.items(),care.visits()])
      this.items = items
      this.setData({ profiles, pending: visits.filter(v => v.profileId && v.state === 'delivered').length })
      this.select(profiles.find(p => p.id === before) || profiles[0])
    } catch { this.setData({ error: true }) }
    finally { this.setData({ loading: false }) }
  },
  select(profile?: Profile) {
    if (!profile) return
    const services = this.items.filter(i => i.category !== '上门服务' && i.levels.split(',').includes(profile.ability)).map(i => ({
      ...i, color: i.risky ? '#b45309' : '#1b6b56', icon: i.category === '助餐' ? 'rice' : 'heart',
      softBg: i.risky ? '#fff5de' : '#e8f3ef', tag: i.risky ? '双确认' : i.category, tagClass: i.risky ? 'tag-danger' : 'tag-elder',
      desc: i.category + ' · ' + i.minutes + ' 分钟', fromText: i.price ? '¥'+(i.price/100).toFixed(2) : '免费',
    }))
    this.setData({ current: profile, services })
  },
  change(e: WechatMiniprogram.PickerChange) { this.select(this.data.profiles[Number(e.detail.value)]) },
  goBooking(e: WechatMiniprogram.TouchEvent) {
    navigateTo('/subpackages/elder_pkg/booking/booking?profile='+this.data.current?.id+'&id='+e.currentTarget.dataset.id)
  },
  goHealth() { navigateTo('/subpackages/elder_pkg/health/health?id='+this.data.current?.id) },
  goRecords() { navigateTo('/subpackages/elder_pkg/records/records?profile='+this.data.current?.id) },
  dial() {
    if (this.data.hotline) wx.makePhoneCall({phoneNumber:this.data.hotline}).catch(()=>{})
  },
  async sos() {
    const profile = this.data.current
    if (!profile || !(await wx.showModal({ title: '登记物业求助', content: '将登记求助请求，需等待物业查看。紧急情况请直接拨打当地紧急服务电话。' })).confirm) return
    try {
      await care.write('sos/'+profile.id, {}, 'POST')
      wx.showToast({ title: '已登记，待物业响应', icon: 'none' })
    } catch { wx.showToast({ title: '登记失败，请直接电话联系', icon: 'none' }) }
  },
})
