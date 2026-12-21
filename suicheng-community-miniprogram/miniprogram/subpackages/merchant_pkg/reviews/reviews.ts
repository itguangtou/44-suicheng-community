import { operations, type Review } from '../../../api/modules/operations'
Page({
  data:{viewMode:false,rows:[] as Array<Partial<Review>>,busy:true,failed:false,score:'—'},
  shop:'',
  onLoad(query) { this.shop=query.id||''; this.setData({viewMode:query.view==='1'}) },
  async onShow() {
    this.setData({rows:[],busy:true,failed:false,score:'—'})
    try {
      const rows=this.data.viewMode?await operations.storefront(this.shop):await operations.reviews()
      this.setData({rows,score:rows.length?(rows.reduce((s,r)=>s+r.stars,0)/rows.length).toFixed(1):'—'})
    } catch {this.setData({failed:true})}
    finally {this.setData({busy:false})}
  },
  async reply(e:WechatMiniprogram.TouchEvent) {
    const res=await wx.showModal({title:'商家回复',editable:true,placeholderText:'填写回复内容'})
    if (!res.confirm || !res.content?.trim()) return
    await operations.reply(e.currentTarget.dataset.id,res.content.trim())
    await this.onShow()
  },
})
