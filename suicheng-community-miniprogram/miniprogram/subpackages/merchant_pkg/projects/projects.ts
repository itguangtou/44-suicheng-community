import { request } from '../../../api/request'
import { currentBranch,currentShopName,forShop } from '../../../api/modules/branch'
import { yuan } from '../../../store/communityStore'
import { appointments } from '../visits'
interface Project {
  serviceId:string; project:string; state:string; accepting:number; reason:string
  minutes:number; price:number; scope:string
}
Page({
  data:{shop:currentShopName(),ratings:false,busy:false,failed:false,available:false,
    rows:[] as (Project & {yuan:string})[],reviews:[] as Awaited<ReturnType<typeof appointments>>},
  onLoad(q:Record<string,string|undefined>){this.setData({ratings:q.ratings==='1',shop:currentShopName()})},
  async onShow(){
    this.setData({busy:true,failed:false})
    try{
      if(this.data.ratings) this.setData({reviews:(await appointments()).filter(v=>v.stars)})
      else {
        const rows=await request<Project[]>({url:forShop('/care/merchant/projects')})
        this.setData({rows:rows.map(r=>({...r,yuan:yuan(r.price)}))})
      }
    }catch{this.setData({failed:true})}
    finally{this.setData({busy:false})}
  },
  switchList(e:WechatMiniprogram.TouchEvent){this.setData({available:e.currentTarget.dataset.tab==='open'})},
  async act(e:WechatMiniprogram.TouchEvent){
    const row=this.data.rows.find(v=>v.serviceId===e.currentTarget.dataset.id)
    if(!row||this.data.busy||row.state==='pending')return
    const id=currentBranch()
    const toggle=row.state==='approved'
    const title=toggle?(row.accepting?'暂停接单':'恢复接单'):'申请承接'
    this.setData({busy:true})
    try{
      if(!(await wx.showModal({title,content:this.data.shop+' · '+row.project})).confirm||id!==currentBranch())return
      await request({url:forShop('/care/merchant/projects/'+row.serviceId)+(toggle?'&accepting='+!row.accepting:''),method:'PUT'})
      if(!toggle)this.setData({available:false})
      await this.onShow()
    }catch{/* 请求层提示 */}
    finally{this.setData({busy:false})}
  },
})
