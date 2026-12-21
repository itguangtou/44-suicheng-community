import { resolveMediaUrl } from '../../../api/request'
import { governance } from '../../../api/modules/operations'
import { labels } from '../../../api/modules/trade'

const tabs = [
  { key: 'merchant', name: '商家审核' },{ key: 'orders', name: '订单仲裁' },
  { key: 'settle', name: '分账核对' },{ key: 'review', name: '评价治理' },
] as const
type Tab = typeof tabs[number]['key']
interface Row {id:string;shop:string;label:string;detail:string;image?:string;pending:boolean}
const money=(v:number)=>(v/100).toFixed(2)
async function fetchRows(tab:Tab):Promise<Row[]> {
  switch(tab) {
    case 'merchant': return (await governance.merchant()).map(m=>({
      id:m.id,shop:m.shop,label:m.status==='pending'?'待审核':m.status==='approved'?'已通过':'已驳回',
      detail:[m.contact,m.phone,m.location,m.reason].filter(Boolean).join(' · '),image:resolveMediaUrl(m.license),pending:m.status==='pending',
    }))
    case 'orders': return (await governance.orders()).filter(o=>['refunding','arbitrating','refund_pending','refunded'].includes(o.state)).map(o=>({
      id:o.id,shop:o.shop,label:labels[o.state],detail:o.created+' · ¥'+money(o.amount)+' · '+(o.reason||'未填写说明'),pending:o.state==='arbitrating',
    }))
    case 'settle': return (await governance.settle()).map(s=>({
      id:s.id,shop:s.shop,label:s.state==='pending'?'待复核':'已复核',
      detail:s.created+' · 应结 ¥'+money(s.amount-s.commission)+' · 佣金 ¥'+money(s.commission),pending:s.state==='pending',
    }))
    case 'review': return (await governance.review()).map(r=>({
      id:r.orderId,shop:r.shop,label:r.stars+' 星',detail:[r.content,r.reply&&'商家回复 '+r.reply,r.handling&&'物业跟进 '+r.handling].filter(Boolean).join(' · '),pending:!r.handling,
    }))
  }
}
Page({
  data:{tabs,active:'merchant' as Tab,rows:[] as Row[],busy:false,failed:false},
  onLoad(options) { this.setData({active:tabs.find(t=>t.key===options.tab)?.key||'merchant'}) },
  onShow() { this.load() },
  change(e:WechatMiniprogram.TouchEvent) { this.setData({active:e.currentTarget.dataset.tab}); this.load() },
  async load() {
    const tab=this.data.active
    this.setData({busy:true,failed:false,rows:[]})
    try {
      const rows=await fetchRows(tab)
      if (this.data.active===tab) this.setData({rows:rows.sort((a,b)=>Number(b.pending)-Number(a.pending))})
    } catch { if (this.data.active===tab) this.setData({failed:true}) }
    finally { if (this.data.active===tab) this.setData({busy:false}) }
  },
  preview(e:WechatMiniprogram.TouchEvent) { wx.previewImage({urls:[e.currentTarget.dataset.url]}) },
  async decide(e:WechatMiniprogram.TouchEvent) {
    const {id,approve}=e.currentTarget.dataset
    const tab=this.data.active
    const yes=approve===true
    const editable=!(tab==='merchant'&&yes)
    const result=await wx.showModal({
      title:tab==='review'?'填写跟进记录':tab==='orders'?(yes?'支持退款并等待渠道处理':'驳回并恢复履约'):(yes?'资质已核实，确认通过？':'驳回申请'),
      editable,placeholderText:'请填写说明',
    })
    if (!result.confirm || (editable&&!result.content?.trim())) return
    await governance.decide(tab,id,yes,result.content||'')
    await this.load()
  },
})
