import { appointments } from '../visits'
import dayjs from 'dayjs'
import { trade } from '../../../api/modules/trade'
import { operations, settlement, type Branch, type LedgerEntry } from '../../../api/modules/operations'
import { chooseBranch, currentBranch } from '../../../api/modules/branch'
import { yuan } from '../../../store/communityStore'
import { model, rate } from '../../../components/ui/settlement-center/model'

const reminders: Record<string,string[]> = {
  unopened: ['尚未开通微信收款','去开通'], draft: ['收款资料尚未填写完成','继续填写'],
  verifying: ['请完成身份验证','去验证'], auditing: ['收款资料审核中','查看进度'],
  rejected: ['收款资料需要修改','去修改'], signing: ['收款待签约','去签约'],
  frozen: ['门店收款受限','查看详情'],
}
const groups=[
  {name:'待接单',states:['pending']},
  {name:'进行中',states:['accepted','preparing','ready','delivering','delivered']},
  {name:'已完成',states:['completed']},
  {name:'售后',states:['refunding','arbitrating','refund_pending','refunded']},
]
type Orders=Awaited<ReturnType<typeof trade.list>>
Page({
  data:{visits:[] as Awaited<ReturnType<typeof appointments>>,reminder:[] as string[],refunds:[] as Array<LedgerEntry & {yuan:string}>,shop:null as Branch|null,branches:[] as Branch[],index:0,failed:false,busy:false,score:'—',
    today:'',net:'',rate:'',active:0,counts:[] as number[],tabs:groups,rows:[] as Orders},
  orders:[] as Orders,
  requested:'',
  onLoad(q:Record<string,string|undefined>) {this.requested=q.branch||''},
  async refundVisit(e:WechatMiniprogram.TouchEvent) {
    const {busy,shop,refunds}=this.data
    const row=refunds.find(r=>r.id===e.currentTarget.dataset.id)
    if (!row || !shop || busy || row.state!=='refunding') return
    this.setData({busy:true})
    try {
      const answer=await wx.showModal({title:'确认服务退款？',content:shop.shop+' · 模拟退回 ¥'+row.yuan+'，该次服务不计入结算。'})
      if (!answer.confirm || currentBranch()!==shop.id) return
      await operations.refundVisit(row.id)
      wx.showToast({title:'已模拟退款'})
    } catch { /* 请求层提示 */ }
    finally {await this.onShow()}
  },
  switchIdentity(){
    this.selectComponent('#identities')?.open()
  },
  async onPullDownRefresh() {
    try { if (!this.data.busy) await this.onShow() }
    finally { wx.stopPullDownRefresh() }
  },
  verifyPickup(e: WechatMiniprogram.TouchEvent) {
    if (this.data.busy) return
    const row = this.data.rows.find(item => item.id === e.currentTarget.dataset.id)
    if (row?.state === 'ready' && row.delivery === 'pickup') {
      this.selectComponent('#pickupVerifier')?.open(row.id, row.shopId)
    }
  },
  async onShow() {
    this.orders=[]
    this.setData({shop:null,failed:false,busy:true,rows:[],counts:[],refunds:[]})
    try {
      const branches=(await settlement.branches()).map(s=>({
        ...s, caption:s.shop+' · '+(s.location||'门店 '+s.id),
      }))
      const shop=branches.find(s=>s.id===this.requested)||branches.find(s=>s.id===currentBranch())||branches.find(s=>s.current)||branches[0]
      this.requested=''
      if(!shop)throw Error()
      chooseBranch(shop.id,shop.shop,shop.serviceStore)
      const [orders,center,reviews,cases,visits]=await Promise.all([
        shop.serviceStore ? [] : trade.list('shop'),settlement.center(),shop.serviceStore ? [] : operations.reviews(),
        operations.visitRefunds(),shop.serviceStore ? appointments() : []])
      const ratings=shop.serviceStore ? visits.filter(v=>v.stars) : reviews
      if(currentBranch()!==shop.id)return
      const today=dayjs().format('YYYY-MM-DD')
      const summary=model(center)
      this.orders=orders
      this.setData({
        refunds:cases.filter(r=>['refunding','arbitrating'].includes(r.state)).map(r=>({...r,yuan:yuan(r.amount)})),
        reminder:reminders[shop.payState || 'unopened'] || [],
        shop,branches,index:branches.indexOf(shop),rate:rate(center.stores[0]?.rateBps??null),
        counts:groups.map(g=>orders.filter(o=>g.states.includes(o.state)).length),
        rows:orders.filter(o=>groups[this.data.active].states.includes(o.state)),
        visits,score:ratings.length?(ratings.reduce((s,r)=>s+r.stars,0)/ratings.length).toFixed(1):'—',
        today:shop.serviceStore ? yuan(visits.filter(v=>v.paidAt?.startsWith(today)&&v.status!=='refunded').reduce((s,v)=>s+v.amount,0)) : yuan(orders.filter(o=>o.created.startsWith(today)&&o.state!=='refunded').reduce((s,o)=>s+o.amount,0)),
        net:summary.net,
      })
    }catch{this.setData({failed:true})}
    finally{this.setData({busy:false})}
  },
  changeShop(e:WechatMiniprogram.PickerChange){
    const shop=this.data.branches[Number(e.detail.value)]
    if(!shop||this.data.busy||shop.id===currentBranch())return
    chooseBranch(shop.id,shop.shop,shop.serviceStore)
    this.setData({active:0,shop:null,rows:[]})
    return this.onShow()
  },
  select(e:WechatMiniprogram.TouchEvent){
    const active=Number(e.currentTarget.dataset.index)
    this.setData({active,rows:this.orders.filter(o=>groups[active].states.includes(o.state))})
  },
  async handleOrder(e:WechatMiniprogram.TouchEvent){
    if(this.data.busy)return
    const row=this.data.rows.find(o=>o.id===e.currentTarget.dataset.id)
    if(!row)return
    const ready=row.delivery==='pickup' && row.state==='preparing'
    if(!ready && row.state!=='pending')return
    this.setData({busy:true})
    try{
      const r=await wx.showModal({title:ready?'确认备货完成':'确认接单',
        content:ready?'确认后，顾客可在订单详情查看取货码。':row.shop+' · ¥'+row.amountText})
      if(!r.confirm || currentBranch()!==row.shopId)return
      await trade.act('shop',row.id,ready?'ready':'accept','')
      this.setData({active:1})
      wx.showToast({title:ready?'备货完成':'接单成功'})
    }catch{/* 请求层提示 */}
    finally{await this.onShow()}
  },
})
