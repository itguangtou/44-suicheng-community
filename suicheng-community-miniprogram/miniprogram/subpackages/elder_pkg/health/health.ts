import { care, type Profile, type Reading } from '../../../api/modules/care'
import { userStore } from '../../../store/userStore'

const weeks=['每天','周一','周二','周三','周四','周五','周六','周日']
const planTypes=['用药','收缩压','舒张压','心率','血氧','血糖','体温']
const scopes = ['health','booking_pay','booking','confirm','contact']
const labels = ['查看健康记录','养老代订代付','代预约（仅零元订单）','代确认（含高风险项目）','紧急联系人双确认']
Page({
  data: {
    baths:[] as Array<{visit:string;phase:string;label:string}>, bathIndex:0, systolic:'', diastolic:'',
    plans:[] as Array<{metric:string;atTime:string;weekday:number;due:boolean}>,
    weeks, planTypes, planType:0, weekday:0, atTime:'08:00', brief:[] as string[],
    account: '', profile: null as Profile|null, rows: [] as Reading[], days: 7,
    metrics: ['收缩压','舒张压','心率','血氧','血糖','体温'], metric: 0, value: '',
    labels, scope: 0, delegate: '', ceiling:'', grants: [] as Array<{delegate:string;scope:string;label:string}>,
    busy: false, status: '', trend: [] as Array<{value:number;height:number}>,
  },
  id: '', version: 0,
  onLoad(options) { this.id = options.id || '' },
  onShow() { this.load() },
  onHide() { this.clear() },
  onUnload() { this.clear() },
  clear() {
    this.version++
    this.setData({ profile:null, rows:[], baths:[], bathIndex:0, systolic:'', diastolic:'', plans:[], brief:[], grants:[], trend:[], value:'', delegate:'', account:'' })
  },
  async load() {
    const version = ++this.version
    this.setData({ rows:[], trend:[], baths:[], bathIndex:0, systolic:'', diastolic:'', plans:[], brief:[], grants:[], profile:null, status:'加载中…' })
    try {
      const profile = (await care.profiles()).find(p => p.id === this.id)
      if (version !== this.version) return
      if (!profile) return this.setData({status:'未找到可访问的档案'})
      this.setData({ profile, account:String(userStore.userInfo?.id || '') })
      const grants = profile.userId ? await care.grants(this.id) : []
      if (version !== this.version) return
      this.setData({ grants:grants.map(g => ({...g,label:labels[scopes.indexOf(g.scope)] + (g.scope==='booking_pay'?g.ceiling?' · 单笔 ¥'+(g.ceiling/100).toFixed(2):' · 待重新授权':'')})) })
      if(profile.userId && profile.collect) {
        const [plans,orders]=await Promise.all([care.plans(this.id),care.baths(this.id)])
        const baths=orders.flatMap(v=>(v.status==='assigned'?['浴前']:v.status==='delivered'?['浴后']:['浴前','浴后'])
          .map(phase=>({visit:v.id,phase,label:v.scheduled.slice(0,16)+' · '+v.name+' · '+phase})))
        if (version !== this.version) return
        const now=new Date()
        this.setData({baths,plans:plans.map(p=>({...p,due:(!p.weekday||p.weekday===(now.getDay()||7)) && p.atTime<=now.toTimeString().slice(0,5)}))})
      }
      const rows = await care.readings(this.id,this.data.days)
      if (version !== this.version) return
      const brief=this.data.metrics.map(metric=>{
        const group=rows.filter(r=>r.metric===metric)
        if(!group.length) return ''
        const values=group.map(r=>Number(r.value))
        return metric+' · '+group.length+' 次 · 范围 '+Math.min(...values)+'～'+Math.max(...values)+' · 均值 '+
          (values.reduce((a,b)=>a+b,0)/values.length).toFixed(2)+' · 提醒 '+group.filter(r=>r.flagged).length+' 次'
      }).filter(Boolean)
      this.setData({brief,rows,status:rows.length ? '' : '这段时间没有记录'})
      this.draw()
    } catch { if (version === this.version) this.setData({ status:'无法读取记录，请检查授权和网络' }) }
  },
  choosePlan(e:WechatMiniprogram.PickerChange) {
    const key=e.currentTarget.dataset.key
    if (key==='atTime') this.setData({atTime:String(e.detail.value)})
    else if (key==='weekday'||key==='planType') this.setData({[key]:Number(e.detail.value)})
  },
  async savePlan(e:WechatMiniprogram.TouchEvent) {
    const metric=e.currentTarget.dataset.remove
    const {planType,atTime,weekday}=this.data
    await this.save('plans',{metric:metric||planTypes[planType],atTime:metric?'':atTime,weekday})
  },
  draw() {
    const list = this.data.rows.filter(r=>r.metric===this.data.metrics[this.data.metric]).slice(0,7).reverse()
    const max = Math.max(1,...list.map(r=>r.value))
    this.setData({trend:list.map(r=>({value:r.value,height:Math.round(110*r.value/max)}))})
  },
  metric(e:WechatMiniprogram.PickerChange) { this.setData({metric:Number(e.detail.value)}); this.draw() },
  scope(e:WechatMiniprogram.PickerChange) { this.setData({scope:Number(e.detail.value)}) },
  period() { this.setData({days:this.data.days===7 ? 30 : 7}); this.load() },
  async save(path:string,data:object,method:'PUT'|'POST'|'DELETE'='PUT') {
    if (this.data.busy) return
    this.setData({busy:true})
    const version = this.version
    try {
      await care.write(path+'/'+this.id,data,method)
      if (version===this.version) { this.setData({value:'',delegate:'',ceiling:''}); await this.load() }
    } finally { this.setData({busy:false}) }
  },
  async consent(e:WechatMiniprogram.TouchEvent) {
    const d = e.currentTarget.dataset
    const scope = d.scope || scopes[this.data.scope]
    const delegate = ['collect','property'].includes(scope) ? null : d.delegate || this.data.delegate
    if (delegate!==null && !/^[1-9]\d{0,18}$/.test(delegate)) { wx.showToast({title:'请填写家属账号 ID',icon:'none'}); return }
    const label = scope==='collect' ? '采集并保存健康记录' : scope==='property' ? '物业查看记录和提醒' : labels[scopes.indexOf(scope)]
    const purpose:Record<string,string> = {
      collect:'保存血压、血糖等测量值与时间，用于跟踪变化和提醒。',
      property:'允许本社区物业查看健康数据与提醒，用于照护跟进。',
      health:'允许该家属查看健康记录，了解您的身体情况。',
    }
    const ceiling = d.enabled && scope==='booking_pay' ? Math.round(Number(this.data.ceiling)*100) : undefined
    if (ceiling!==undefined && (!/^\d+(\.\d{1,2})?$/.test(this.data.ceiling) || ceiling<=0 || ceiling>2147483647))
      return void wx.showToast({title:'请填写有效的单笔代付上限',icon:'none'})
    const notice = d.enabled && scope==='booking_pay' ? '。家属自行付款，每次预约或整包最高 ¥'+(ceiling!/100).toFixed(2)+'。您可随时撤销。' : d.enabled && purpose[scope] ? '。'+purpose[scope]+'健康信息泄露可能导致歧视或诈骗。可在此撤销，拒绝只影响此项功能。' : ''
    if ((await wx.showModal({confirmText:d.enabled?'同意授权':'确认撤销',title:d.enabled?'确认授权':'确认撤销',content:(delegate?'账号 '+delegate+' · ':'')+label+notice+
      (scope==='collect'&&!d.enabled?'。同时清除提醒计划并关闭家属和物业的健康查看权限。':'')})).confirm)
      await this.save('consent',{scope,delegate,enabled:d.enabled,ceiling})
  },
  selectBath(e:WechatMiniprogram.PickerChange) {
    this.setData({bathIndex:Number(e.detail.value),systolic:'',diastolic:''})
  },
  async recordBath() {
    const {baths,bathIndex,systolic,diastolic,busy}=this.data
    const selected=baths[bathIndex]
    if (busy || !selected) return
    if (![systolic,diastolic].every(v=>/^[1-9][0-9]{0,2}$/.test(v)))
      return void wx.showToast({title:'请填写两项血压读数',icon:'none'})
    const version=this.version
    const answer=await wx.showModal({title:'确认记录血压',content:selected.label+'，'+systolic+'/'+diastolic+' mmHg。仅存入健康档案，按您的授权共享。'})
    if (answer.confirm && version===this.version) {
      await this.save('baths',{visit:selected.visit,phase:selected.phase,systolic:Number(systolic),diastolic:Number(diastolic)},'POST')
    }
  },
  record() {
    if (!Number(this.data.value)) return wx.showToast({title:'请填写测量值',icon:'none'})
    return this.save('readings',{metric:this.data.metrics[this.data.metric],value:this.data.value},'POST')
  },
  async erase() {
    if ((await wx.showModal({title:'清除全部健康记录？',content:'所有日期的测量和相关健康提醒将永久删除，授权与访问日志保留。',confirmText:'确认清除'})).confirm)
      await this.save('readings',{},'DELETE')
  },
  async copy() {
    if (!(await wx.showModal({title:'复制到剪贴板？',content:'健康记录涉及个人隐私，请妥善保管。'})).confirm) return
    const rows = await care.readings(this.id,this.data.days)
    if (this.data.profile?.userId && rows.length) wx.setClipboardData({data:rows.map(r=>[r.time,r.phase||'',r.metric,r.value].join('\t')).join('\n')})
  },
})
