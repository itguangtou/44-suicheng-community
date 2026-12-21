import dayjs from 'dayjs'
import { personalApi, type Application } from '../../../api/modules/personal'
import { trade } from '../../../api/modules/trade'
import { operations } from '../../../api/modules/operations'
import { yuan } from '../../../store/communityStore'

Page({
  data: {shop:null as Application|null,failed:false,waiting:0,serving:0,score:'—',today:'',pending:''},
  async onShow() {
    this.setData({shop:null,failed:false})
    try {
      const shop=await personalApi.application()
      if (shop?.status!=='approved') { this.setData({failed:true}); return }
      const [orders,statements,reviews]=await Promise.all([trade.list('shop'),operations.statements(),operations.reviews()])
      const today=dayjs().format('YYYY-MM-DD')
      this.setData({
        shop,waiting:orders.filter(r=>r.state==='pending').length,
        serving:orders.filter(r=>['accepted','delivering','delivered'].includes(r.state)).length,
        score:reviews.length?(reviews.reduce((s,r)=>s+r.stars,0)/reviews.length).toFixed(1):'—',
        today:yuan(orders.filter(o=>o.created.startsWith(today)&&o.state!=='refunded').reduce((s,o)=>s+o.amount,0)),
        pending:yuan(statements.filter(r=>r.state==='pending').reduce((s,r)=>s+r.amount-r.commission,0)),
      })
    } catch { this.setData({failed:true}) }
  },
})
