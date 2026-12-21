import { operations, type Settlement } from '../../../api/modules/operations'
import { yuan } from '../../../store/communityStore'
Page({
  data:{rows:[] as Array<Settlement & {gross:string;cost:string;net:string}>,busy:true,failed:false},
  async onShow() {
    this.setData({rows:[],busy:true,failed:false})
    try {
      const rows=await operations.statements()
      this.setData({rows:rows.map(r=>({...r,gross:yuan(r.amount),cost:yuan(r.commission),net:yuan(r.amount-r.commission)}))})
    } catch {this.setData({failed:true})}
    finally {this.setData({busy:false})}
  },
})
