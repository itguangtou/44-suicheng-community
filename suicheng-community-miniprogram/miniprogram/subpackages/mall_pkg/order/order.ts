import { trade } from '../../../api/modules/trade'
import { redirectTo } from '../../../utils/router'

// 旧订单链接仅用于定位用户自己的合付单。
Page({
  async onLoad(query) {
    const orders=await trade.list('mine').catch(()=>[])
    const row=orders.find(o=>o.id===query.id||o.tradeId===query.id)
    redirectTo(row?'/subpackages/mall_pkg/trade/trade?id='+row.tradeId:'/subpackages/mall_pkg/orders/orders')
  },
})
