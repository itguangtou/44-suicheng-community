import { trade } from '../../../api/modules/trade'
import { orderCenter, modules, filtersFor } from '../../../api/modules/orderCenter'
import { goToBill } from '../../../utils/feeNavigation'
import { detailUrl } from '../payment'
import { navigateTo } from '../../../utils/router'
import { userStore } from '../../../store/userStore'

type Row = Awaited<ReturnType<typeof orderCenter.list>>['rows'][number]
Page({
  data: {
    modules, module:'all', filters:filtersFor('all'), active:'all',
    rows:[] as Row[], busy:false, failed:false, more:false,
    navHeight: (wx.getWindowInfo().statusBarHeight || 20) + 44,
  },
  acting: false,
  initialTrade: '',
  version:0,
  page:0,
  onLoad(query:Record<string,string|undefined>) {
    const module=modules.find(m=>m.key===query.module)?.key || 'all'
    const filters=filtersFor(module)
    const active=filters.find(f=>f.key===query.filter)?.key || 'all'
    this.initialTrade = query.openTrade || ''
    this.setData({module,filters,active})
  },
  onReady() {
    // 支付结果进入详情时保留订单列表作为返回页，仅首次打开。
    if (this.initialTrade) {
      const url = detailUrl(this.initialTrade)
      this.initialTrade = ''
      navigateTo(url)
    }
  },
  onShow() {
    if (this.initialTrade) return
    return this.load(1)
  },
  onHide() { this.version++ },
  onUnload() { this.version++ },
  onReachBottom() {
    if (this.data.more && !this.data.busy && !this.data.failed) return this.load(this.page+1)
  },
  retry() { return this.load(this.page+1) },
  async load(page:number) {
    const version=++this.version
    const {module,active}=this.data
    const token=userStore.token
    if (page===1) {
      this.page=0
      this.setData({rows:[],more:false})
    }
    this.setData({busy:true,failed:false})
    try {
      const result=await orderCenter.list(module,active,page)
      if (this.version!==version || userStore.token!==token) return
      const keys=new Set(this.data.rows.map(o=>o.key))
      this.page=page
      this.setData({rows:this.data.rows.concat(result.rows.filter(o=>!keys.has(o.key))),more:result.more})
    } catch {
      if (this.version===version) this.setData({failed:true})
    } finally {
      if (this.version===version) this.setData({busy:false})
    }
  },
  chooseModule(e:WechatMiniprogram.TouchEvent) {
    const module=String(e.currentTarget.dataset.key)
    if (module===this.data.module) return
    this.setData({module,filters:filtersFor(module),active:'all'})
    return this.refresh()
  },
  chooseFilter(e:WechatMiniprogram.TouchEvent) {
    const active=String(e.currentTarget.dataset.key)
    if (active===this.data.active) return
    this.setData({active})
    return this.refresh()
  },
  refresh() {
    wx.pageScrollTo({scrollTop:0,duration:0})
    return this.load(1)
  },
  async orderAction(e:WechatMiniprogram.TouchEvent) {
    const {id,action}=e.currentTarget.dataset
    const row=this.data.rows.find(item=>item.mall && item.id===id)
    if (!row || this.acting || !row.actions.includes(action)) return
    if (action==='review' || action==='viewReview') return navigateTo('/subpackages/mall_pkg/review/review?id='+id)
    if (action!=='refund' && action!=='confirm') return navigateTo(row.url+'&action='+action)
    const version=this.version
    this.acting=true
    try {
      const refund=action==='refund'
      const response=await wx.showModal({
        title:refund?'申请售后':'确认收货', editable:refund, placeholderText:'请填写售后原因',
        content:refund?'':'确认已收到「'+row.shop+'」的商品？确认后订单将进入结算。',
      })
      if (!response.confirm || version!==this.version) return
      await trade.act('mine',id,action,response.content?.trim() || '')
      wx.showToast({title:refund?'已提交售后':'已确认收货'})
    } catch { /* 请求层提示 */ }
    finally {
      this.acting=false
      if (version===this.version) await this.refresh()
    }
  },
  goPay(e:WechatMiniprogram.TouchEvent) { goToBill(e.currentTarget.dataset.id) },
  open(e:WechatMiniprogram.TouchEvent) { navigateTo(e.currentTarget.dataset.url) },
})
