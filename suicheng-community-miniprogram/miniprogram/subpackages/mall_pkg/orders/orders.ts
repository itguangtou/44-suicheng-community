import { orderCenter, modules, filtersFor } from '../../../api/modules/orderCenter'
import { goToBill } from '../../../utils/feeNavigation'
import { navigateTo } from '../../../utils/router'
import { userStore } from '../../../store/userStore'

type Row = Awaited<ReturnType<typeof orderCenter.list>>['rows'][number]
Page({
  data: {
    modules, module:'all', filters:filtersFor('all'), active:'all',
    rows:[] as Row[], busy:false, failed:false, more:false,
    navHeight: (wx.getWindowInfo().statusBarHeight || 20) + 44,
  },
  version:0,
  page:0,
  onLoad(query:Record<string,string|undefined>) {
    const module=modules.find(m=>m.key===query.module)?.key || 'all'
    const filters=filtersFor(module)
    const active=filters.find(f=>f.key===query.filter)?.key || 'all'
    this.setData({module,filters,active})
  },
  onShow() { return this.load(1) },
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
  goPay(e:WechatMiniprogram.TouchEvent) { goToBill(e.currentTarget.dataset.id) },
  open(e:WechatMiniprogram.TouchEvent) { navigateTo(e.currentTarget.dataset.url) },
})
