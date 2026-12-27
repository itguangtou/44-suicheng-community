import { settlement } from '../../../api/modules/operations'
import { model, account, rate } from './model'

Component({
  properties:{propertyMode:Boolean},
  data:{summary:model({stores:[],batches:[]}),busy:true,failed:false,acting:false,expanded:'',
    editing:false,shopName:'',category:'',bank:'',tail:'',account:'',contract:''},
  lifetimes:{attached(){this.load()}},
  pageLifetimes:{show(){if(!this.data.busy&&!this.data.editing)this.load()}},
  methods:{
    async load(){
      this.setData({busy:true,failed:false})
      try{
        const data=await settlement.center(this.data.propertyMode)
        const s=data.stores[0]
        this.setData({summary:model(data),expanded:''})
        if(!this.data.propertyMode&&s)this.setData({
          shopName:s.shop,category:s.category||'',bank:s.bank||'',tail:s.tail||'',account:account(s),
          contract:s.rateBps==null?'合同待配置':'服务费 '+rate(s.rateBps)+' · 起结 ¥'+((s.thresholdFen??0)/100).toFixed(2)+(s.feeIncluded?' · 含配送费计费':' · 配送费不计费')})
      }catch{this.setData({failed:true})}
      finally{this.setData({busy:false})}
    },
    expand(e:WechatMiniprogram.TouchEvent){
      const id=e.currentTarget.dataset.id
      this.setData({expanded:this.data.expanded===id?'':id})
    },
    edit(){this.setData({editing:!this.data.editing})},
    change(e:WechatMiniprogram.Input){this.setData({[e.currentTarget.dataset.key]:e.detail.value})},
    async save(){
      if(this.data.acting)return
      this.setData({acting:true})
      const {category,bank,tail}=this.data
      try{
        await settlement.profile({category,bank,tail})
        this.setData({editing:false})
        await this.load()
      }catch{/* 请求层显示校验错误 */}finally{this.setData({acting:false})}
    },
    rules(){
      wx.showModal({title:'结算规则',showCancel:false,content:'订单完成满 7 天后，按合同逐笔计算服务费。达到起结金额后可生成结算单，同一订单只入账一次。3 星及以下评价超过 24 小时未跟进将暂缓结算。模拟订单复核后计入签约商家和平台测试账户，不实际划款。'})
    },
    async submit(e:WechatMiniprogram.TouchEvent){
      if(this.data.acting)return
      const {id}=e.currentTarget.dataset
      const row=this.data.summary.groups[0].rows.find(b=>b.id===id) || this.data.summary.groups[1].rows.find(b=>b.id===id)
      if(!row||row.reason||(!row.open&&(!row.pending||!this.data.propertyMode)))return
      this.setData({acting:true})
      try{
        const r=await wx.showModal({title:row.open?'生成本期结算单':'确认内部复核',
          content:row.shop+' · '+(row.open?row.dueCount+' 笔到期订单，应结 ¥'+row.eligible:'应结 ¥'+row.net)+'。模拟订单按复核结果记账，不实际划款。'})
        if(!r.confirm)return
        if(row.open)await settlement.generate(this.data.propertyMode,row.shopId)
        else await settlement.approve(row.id)
        wx.showToast({title:row.open?'已生成，待复核':'已复核，未划款',icon:'none'})
      }catch{/* 服务端会重新校验门槛和状态 */}finally{await this.load();this.setData({acting:false})}
    },
  },
})
