import { userStore } from '../../../store/userStore'
import { resolveMediaUrl } from '../../../utils/media'
import { marketing } from '../../../api/modules/marketing'
import type { MyCouponItem } from '../../../types/entity'
import dayjs from 'dayjs'
import { care, type Item, type Recipient, type BookingOptions, type Agency, type AvailablePerson } from '../../../api/modules/care'
import { redirectTo } from '../../../utils/router'
import { explainBooking } from '../../../utils/elderBooking'
import { serviceCover, elderCards } from '../../../utils/serviceCover'

const money = (fen: number) => (fen / 100).toFixed(2)
function totals(price: number, profile: Recipient, benefit: boolean) {
  const discount = benefit ? profile.subsidy : 0
  return { discount: money(discount), payable: money(price - discount), expectedPayable: price - discount }
}

Page({
  data: {
    agencies: [] as Agency[], agency:null as Agency|null, person:null as AvailablePerson|null,
    partner:null as AvailablePerson|null, finding:false, lookupFailed:false, sheet:'',
    term: 0, terms: ['单次','周包 · 7 天','月包 · 30 天'], everyWeek: false,
    diet:'', meal:0, meals:['普通餐','低盐餐','低糖餐'],
    options:[] as Array<{name:string;price:number;yuan:string;selected:boolean}>, extraFee:0,
    gender:0, genders:['不限','女','男'],
    hospital:'', department:'', pair:false, informed:false,
    normal: false, contact: '', phone: '', coupons: [] as MyCouponItem[], couponLabels: ['不使用优惠券'], couponIndex: 0,
    loading: true, failed: false, busy: false, reason: '' as BookingOptions['reason'],
    item: null as Item | null, profile: null as Recipient | null, profiles: [] as Recipient[],
    profileIndex: 0, labels: [] as string[], hours: [] as string[], hour: '',
    cover: '', description: '', today: '', date: '', note: '', benefit: true,
    price: '', discount: '', payable: '', expectedPayable: 0,
  },
  lookupVersion: 0, itemId: '', requested: '', preferredHouse: '', version: 0,
  onLoad(query: Record<string,string | undefined>) {
    this.itemId = query.id || ''
    this.requested = query.profile || ''
    this.preferredHouse = query.house || ''
    const user = userStore.userInfo
    this.setData({ normal: query.normal === '1', contact: user?.realName || user?.name || '', phone: user?.phone || '',
      today: dayjs().format('YYYY-MM-DD'), date: dayjs().add(1,'day').format('YYYY-MM-DD') })
    return this.loadBooking()
  },
  onUnload() { this.version++; this.lookupVersion++ },
  async loadBooking() {
    const version = ++this.version
    const { date, profile, benefit } = this.data
    this.lookupVersion++
    this.setData({ loading: true, failed: false, hour: '', finding:false, lookupFailed:false, agencies:[], agency:null, person:null, partner:null, sheet:'' })
    try {
      const { item, recipients, reason, hours } = await care.bookingOptions(this.itemId, date, this.requested)
      const normal = item.serviceType === 'NORMAL'
      const wallet = normal && item.price ? await marketing.wallet(true).catch(() => []) : []
      if (version !== this.version) return
      const coupons = wallet.filter(c => c.type === 'service' && c.status === 'usable' && c.threshold <= item.price)
      const couponLabels = ['不使用优惠券', ...coupons.map(c => c.name + ' −¥' + money(c.amount))]
      const preferred = normal ? recipients.findIndex(p => p.id === this.preferredHouse) : 0
      const index = profile ? recipients.findIndex(p => p.id === profile.id) : Math.max(0, preferred)
      const selected = recipients[index]
      if (!selected) {
        this.setData({ normal, profile: null, profiles: [], note: '', reason: reason || 'permission' })
        return
      }
      const card = elderCards.find(c => c.category === item.category && c.name === item.name)
      this.setData({
        options:(item.extras||[]).map(e=>({...e,yuan:money(e.price),selected:false})),extraFee:0,
        normal, coupons, couponLabels, couponIndex: 0, item, hours, reason, profiles: recipients, profileIndex: index, profile: selected,
        labels: recipients.map(p => normal ? p.room : p.name + (p.self ? '（本人）' : '（代约）')),
        cover: resolveMediaUrl(item.coverUrl) || serviceCover(item.category), description: item.detail || item.description || card?.desc || item.category,
        price: money(item.price), ...totals(item.price, selected, benefit),
      })
    } catch {
      if (version === this.version) this.setData({ failed: true })
    } finally {
      if (version === this.version) this.setData({ loading: false })
    }
  },
  explain() {
    if (this.data.normal) return redirectTo('/subpackages/community_pkg/house/house')
    return explainBooking(this.data.reason)
  },
  contactInput(e: WechatMiniprogram.Input) { this.setData({contact:e.detail.value}) },
  phoneInput(e: WechatMiniprogram.Input) { this.setData({phone:e.detail.value}) },
  couponChange(e: WechatMiniprogram.PickerChange) {
    const { item, coupons } = this.data
    if (!item) return
    const couponIndex = Number(e.detail.value)
    const discount = Math.min(item.price, coupons[couponIndex-1]?.amount || 0)
    this.setData({couponIndex, discount:money(discount), payable: money(item.price-discount), expectedPayable:item.price-discount})
  },
  profileChange(e: WechatMiniprogram.PickerChange) {
    const index = Number(e.detail.value)
    const { item, profiles, profileIndex, busy } = this.data
    const profile = profiles[index]
    if (!item || busy || !profile || index === profileIndex) return
    if (this.data.normal) this.setData({profileIndex:index, profile})
    else this.setData({ profileIndex: index, profile, diet:'', informed:false, pair:false, gender:0, meal:0, term:0, everyWeek:false,
      options:this.data.options.map(e=>({...e,selected:false})),extraFee:0, hospital:'', department:'', note: '', benefit: true, ...totals(item.price, profile, true) })
    return this.findPeople()
  },
  dateChange(e: WechatMiniprogram.PickerChange) {
    if (this.data.busy || this.data.date === e.detail.value) return
    this.setData({ date: String(e.detail.value) })
    return this.loadBooking()
  },
  chooseHour(e: WechatMiniprogram.TouchEvent) {
    if (this.data.busy) return
    this.setData({ hour: e.currentTarget.dataset.hour })
    return this.findPeople()
  },
  async findPeople() {
    const d=this.data
    const version=++this.lookupVersion
    const {agency,person,partner,item,profile,hour,date,pair}=d
    if (!hour || !item || !profile) return
    this.setData({finding:true,lookupFailed:false,agencies:[],agency:null,person:null,partner:null,sheet:''})
    try {
      const agencies=await care.availableStaff({
        itemId:item.id,slot:date+'T'+hour+':00',...(d.normal?{}:{profileId:profile.id}),
        days:d.term===1?7:d.term===2?30:1,interval:d.everyWeek?7:1,pair,gender:d.genders[d.gender],
      })
      if (version!==this.lookupVersion) return
      const selected=agencies.find(a=>a.id===agency?.id)||agencies[0]
      const first=selected?.people.find(p=>p.id===person?.id)||selected?.people[0]
      const others=selected?.people.filter(p=>p.id!==first?.id)||[]
      this.setData({agencies,agency:selected||null,person:first||null,
        partner:pair ? others.find(p=>p.id===partner?.id)||others[0]||null : null})
    } catch {
      if (version===this.lookupVersion) this.setData({lookupFailed:true})
    } finally {
      if (version===this.lookupVersion) this.setData({finding:false})
    }
  },
  openChoice(e:WechatMiniprogram.TouchEvent) {
    if (this.data.agency && !this.data.busy) this.setData({sheet:e.currentTarget.dataset.kind})
  },
  closeChoice() {this.setData({sheet:''})},
  selectChoice(e:WechatMiniprogram.TouchEvent) {
    const {agency,agencies,person,partner,sheet,pair}=this.data
    const id=e.currentTarget.dataset.id
    if (!agency || !sheet || this.data.busy) return
    if (sheet==='agency') {
      const next=agencies.find(a=>a.id===id)
      if(next && next.id!==agency.id) this.setData({agency:next,person:next.people[0],partner:pair?next.people[1]:null})
    } else {
      const next=agency.people.find(p=>p.id===id)
      if(!next) return
      if(sheet==='partner') {
        if (next.id===person?.id) return
        this.setData({partner:next})
      } else this.setData({person:next,partner:next.id===partner?.id?person:partner})
    }
    this.closeChoice()
  },
  note(e: WechatMiniprogram.Input) { this.setData({ note: e.detail.value }) },
  benefit(e: WechatMiniprogram.SwitchChange) {
    const { item, profile, busy } = this.data
    if (!item || !profile || busy) return
    const benefit = e.detail.value
    this.setData({ benefit, ...totals(item.price+this.data.extraFee, profile, benefit) })
  },
  toggle(e: WechatMiniprogram.SwitchChange) {
    const key = e.currentTarget.dataset.key
    if (this.data.busy || !['everyWeek','informed','pair'].includes(key)) return
    this.setData({[key]:e.detail.value})
    if(key!=='informed') return this.findPeople()
  },
  extra(e: WechatMiniprogram.SwitchChange) {
    const { item, profile, benefit, busy } = this.data
    if (!item || !profile || busy) return
    const options=this.data.options.map((o,i)=>i===Number(e.currentTarget.dataset.index)?{...o,selected:e.detail.value}:o)
    const extraFee=options.reduce((sum,o)=>sum+(o.selected?o.price:0),0)
    this.setData({options,extraFee,...totals(item.price+extraFee,profile,benefit)})
  },
  option(e: WechatMiniprogram.PickerChange) {
    const key = e.currentTarget.dataset.key
    if (this.data.busy || !['term','meal','gender'].includes(key)) return
    this.setData({[key]:Number(e.detail.value)})
    if(key!=='meal') return this.findPeople()
  },
  async submit() {
    const { item, profile, hours, hour, date, benefit, note, busy, loading, failed, expectedPayable, payable } = this.data
    if (!item || !profile || busy || loading || failed || !hours.includes(hour)) return
    const { normal, coupons, couponIndex, agency,person,partner,pair,finding } = this.data
    if(finding || !agency || !person || (pair && !partner)) return
    const contact = this.data.contact.trim()
    const phone = this.data.phone.trim()
    if (normal && (!contact || !/^1[3-9]\d{9}$/.test(phone))) {
      wx.showToast({title:'请填写联系人和有效手机号',icon:'none'})
      return
    }
    this.setData({ busy: true })
    try {
      const d=this.data
      let extra=''
      if (item.category==='助餐') extra=d.meals[d.meal]+(d.diet.trim()?' · 忌口 '+d.diet.trim():'')
      const extras=d.options.filter(o=>o.selected).map(({name,price})=>({name,price}))
      if (item.category==='助浴') {
        if (!d.informed) return void wx.showToast({title:'请确认家属已知情',icon:'none'})
        extra='家属已知情 · '+(d.pair?'双人上门':'单人上门')+' · 人员偏好 '+d.genders[d.gender]
      }
      if (item.category==='助医') {
        if (!d.hospital.trim() || !d.department.trim()) return void wx.showToast({title:'请填写医院和科室',icon:'none'})
        extra=d.hospital.trim()+' · '+d.department.trim()
      }
      const remark=[extra,note.trim()].filter(Boolean).join('；')
      if (remark.length>200) return void wx.showToast({title:'请缩短备注',icon:'none'})
      const booking={
        shopId:agency.id,workerId:person.id,...(partner?{partnerId:partner.id}:{}),
        itemId: item.id, ...(normal ? {houseId:profile.id,contact,phone,voucherId:coupons[couponIndex-1]?.id} : {profileId:profile.id}), slot: date + 'T' + hour + ':00',
        benefit: !normal && !!item.price && benefit, remark, expectedPayable, extras,
        ...(item.category==='助浴'?{bath:{informed:d.informed,pair:d.pair,gender:d.genders[d.gender]}}:{}),
      }
      const info=[item.name + ' · ' + (normal ? contact : profile.name), profile.room, date + ' ' + hour]
      info.push(agency.name+' · '+person.name+(partner?'、'+partner.name:''))
      if(extras.length) info.push('每次加选 '+extras.map(o=>o.name+' ¥'+money(o.price)).join('、'))
      if(item.category==='助浴') info.push(extra)
      let orderId:string
      if (!normal && d.term && ['助餐','助洁'].includes(item.category)) {
        const pack={booking, days:d.term===1?7:30, interval:d.everyWeek?7:1}
        const quote=await care.quote(pack)
        info.push((d.everyWeek?'每周':'每天')+'同一时段，共 '+quote.count+' 次',
          '原价 ¥'+money(quote.gross)+'，补贴 ¥'+money(quote.subsidy)+'，应付 ¥'+money(quote.net),
          '按次核销，未付款工单 30 分钟后关闭。')
        if (!(await wx.showModal({title:'确认服务包',content:info.join('\n'),confirmText:'确认预约'})).confirm) return
        orderId=await care.book('packs',{...pack,total:quote.net})
      } else {
        info.push(expectedPayable ? '应付 ¥' + payable + '，未支付订单 30 分钟后关闭。' : '无需支付')
        if (!(await wx.showModal({ title: '确认预约', content:info.join('\n'), confirmText: '提交预约' })).confirm) return
        orderId=await care.book('visits',booking)
      }
      redirectTo('/subpackages/elder_pkg/records/records?id='+orderId)
    } catch {
      await this.findPeople()
    } finally { this.setData({ busy: false }) }
  },
})
