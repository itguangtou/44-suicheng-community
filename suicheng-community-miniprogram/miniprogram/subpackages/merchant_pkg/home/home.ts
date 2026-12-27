import dayjs from 'dayjs'
import { trade } from '../../../api/modules/trade'
import { operations, settlement, type Branch, type LedgerEntry } from '../../../api/modules/operations'
import { chooseBranch, currentBranch } from '../../../api/modules/branch'
import { yuan } from '../../../store/communityStore'
import { model, rate } from '../../../components/ui/settlement-center/model'

const groups=[
  {name:'待接单',states:['pending']},
  {name:'进行中',states:['accepted','delivering','delivered']},
  {name:'已完成',states:['completed']},
  {name:'售后',states:['refunding','arbitrating','refund_pending','refunded']},
]
type Orders=Awaited<ReturnType<typeof trade.list>>
Page({
  data:{refunds:[] as Array<LedgerEntry & {yuan:string}>,shop:null as Branch|null,branches:[] as Branch[],index:0,failed:false,busy:false,score:'—',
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
  async campaigns() {
    const shop=this.data.shop
    if(!shop || this.data.busy)return
    const offers=await trade.campaigns(shop.id)
    if(!offers.length) {wx.showToast({title:'暂无有效活动',icon:'none'});return}
    let start=0
    while(currentBranch()===shop.id) {
      const list=offers.slice(start,start+5)
      const itemList=list.map(p=>(p.joined?'已参加 · ':'')+p.name)
      if(offers.length>5) itemList.push('下一组')
      const r=await wx.showActionSheet({itemList}).catch(()=>null)
      if(!r)return
      const offer=list[r.tapIndex]
      if(!offer){start=start+5>=offers.length?0:start+5;continue}
      const confirm=await wx.showModal({title:offer.name, content:shop.shop+' · '+offer.rule+'。商家按实际成交分摊优惠，变更仅影响新订单。',
        confirmText:offer.joined?'退出活动':'确认参加'})
      if(!confirm.confirm||currentBranch()!==shop.id)return
      await trade.join(shop.id,offer.id,!offer.joined)
      wx.showToast({title:offer.joined?'已退出':'已参加'})
      return
    }
  },
  switchIdentity(){
    this.selectComponent('#identities')?.open()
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
      chooseBranch(shop.id,shop.shop)
      const [orders,center,reviews,cases]=await Promise.all([trade.list('shop'),settlement.center(),operations.reviews(),operations.visitRefunds()])
      if(currentBranch()!==shop.id)return
      const today=dayjs().format('YYYY-MM-DD')
      const summary=model(center)
      this.orders=orders
      this.setData({
        refunds:cases.filter(r=>['refunding','arbitrating'].includes(r.state)).map(r=>({...r,yuan:yuan(r.amount)})),
        shop,branches,index:branches.indexOf(shop),rate:rate(center.stores[0]?.rateBps??null),
        counts:groups.map(g=>orders.filter(o=>g.states.includes(o.state)).length),
        rows:orders.filter(o=>groups[this.data.active].states.includes(o.state)),
        score:reviews.length?(reviews.reduce((s,r)=>s+r.stars,0)/reviews.length).toFixed(1):'—',
        today:yuan(orders.filter(o=>o.created.startsWith(today)&&o.state!=='refunded').reduce((s,o)=>s+o.amount,0)),
        net:summary.net,
      })
    }catch{this.setData({failed:true})}
    finally{this.setData({busy:false})}
  },
  changeShop(e:WechatMiniprogram.PickerChange){
    const shop=this.data.branches[Number(e.detail.value)]
    if(!shop||this.data.busy||shop.id===currentBranch())return
    chooseBranch(shop.id,shop.shop)
    this.setData({active:0,shop:null,rows:[]})
    return this.onShow()
  },
  select(e:WechatMiniprogram.TouchEvent){
    const active=Number(e.currentTarget.dataset.index)
    this.setData({active,rows:this.orders.filter(o=>groups[active].states.includes(o.state))})
  },
  async accept(e:WechatMiniprogram.TouchEvent){
    if(this.data.busy)return
    const row=this.data.rows.find(o=>o.id===e.currentTarget.dataset.id)
    if(!row||row.state!=='pending')return
    this.setData({busy:true})
    try{
      const r=await wx.showModal({title:'确认接单',content:row.shop+' · ¥'+row.amountText})
      if(!r.confirm)return
      await trade.act('shop',row.id,'accept','')
      this.setData({active:1})
      wx.showToast({title:'接单成功'})
    }catch{/* 请求层提示 */}
    finally{await this.onShow()}
  },
})
