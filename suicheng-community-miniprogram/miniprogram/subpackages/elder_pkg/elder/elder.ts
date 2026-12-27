import { userStore } from '../../../store/userStore'
import { openElderBooking } from '../../../utils/elderBooking'
import { serviceDesk } from '../../../utils/hotline'
import { care, type Item, type Profile } from '../../../api/modules/care'
import { navigateTo } from '../../../utils/router'

Page({
  closeLogin() { this.setData({ showAuthModal: false }) },
  afterLogin() {
    this.closeLogin()
    void this.onShow()
  },
  data: {
    showAuthModal: false, loginCommunity: userStore.communityName,
    profiles: [] as Profile[],
    current: null as Profile | null,
    services: [] as Array<Item & { fromText: string; color: string; icon: string; desc: string; tag: string; softBg: string; tagClass: string }>,
    response:'', hotline: '', pending: 0, loading: true, error: false,
  },
  items: [] as Item[], requested:'',
  onLoad(q:Record<string,string|undefined>) {this.requested=q.profile||''},
  async onShow() {
    this.setData({hotline:'', services: [], pending: 0})
    serviceDesk().then(d=>this.setData({hotline:d?.phone||''}))
    const before = this.requested || this.data.current?.id
    this.requested=''
    this.setData({ loading: true, error: false, current: null, profiles: [] })
    try {
      if (!userStore.token) {
        this.items = await care.items()
        this.select()
        return
      }
      const [profiles,items,visits] = await Promise.all([care.profiles(),care.items(),care.visits()])
      this.items = items
      this.setData({ profiles, pending: visits.filter(v => v.profileId && v.state === 'delivered').length })
      this.select(profiles.find(p => p.id === before) || profiles[0])
    } catch { this.setData({ error: true }) }
    finally { this.setData({ loading: false }) }
  },
  select(profile?: Profile) {
    const services = this.items.filter(i => i.serviceType === 'ELDER' && (!profile || i.levels.split(',').includes(profile.ability))).map(i => ({
      ...i, color: i.risky ? '#b45309' : '#1b6b56', icon: i.category === '助餐' ? 'rice' : 'heart',
      softBg: i.risky ? '#fff5de' : '#e8f3ef', tag: i.risky ? '双确认' : i.category, tagClass: i.risky ? 'tag-danger' : 'tag-elder',
      desc: i.category + ' · ' + i.minutes + ' 分钟', fromText: i.price ? '¥'+(i.price/100).toFixed(2) : '免费',
    }))
    this.setData({ current: profile || null, services, response:'' })
    if (profile) this.loadResponse(profile.id)
  },
  async loadResponse(id:string) {
    const response=await care.response(id).catch(()=> '')
    if (this.data.current?.id===id) this.setData({response})
  },
  change(e: WechatMiniprogram.PickerChange) { this.select(this.data.profiles[Number(e.detail.value)]) },
  goBooking(e: WechatMiniprogram.TouchEvent) {
    if (!userStore.token) return this.setData({ showAuthModal: true })
    if (!this.data.current) return wx.showToast({ title: '请先联系物业建档', icon: 'none' })
    void openElderBooking(e.currentTarget.dataset.id, this.data.current.id)
  },
  goHealth() { navigateTo('/subpackages/elder_pkg/health/health?id='+this.data.current?.id) },
  goRecords() { navigateTo('/subpackages/elder_pkg/records/records?profile='+this.data.current?.id) },
  dial() {
    if (userStore.demo) { wx.showToast({title:'演示模式不拨打电话',icon:'none'}); return }
    if (this.data.hotline) wx.makePhoneCall({phoneNumber:this.data.hotline}).catch(()=>{})
  },
  async sos() {
    const profile = this.data.current
    if (!profile || !(await wx.showModal({ title: '登记物业求助', content: '将登记求助请求，需等待物业查看。紧急情况请直接拨打当地紧急服务电话。' })).confirm) return
    try {
      await care.write('sos/'+profile.id, {}, 'POST')
      this.loadResponse(profile.id)
      wx.showToast({ title: '已登记，待物业响应', icon: 'none' })
    } catch { wx.showToast({ title: '登记失败，请直接电话联系', icon: 'none' }) }
  },
})
