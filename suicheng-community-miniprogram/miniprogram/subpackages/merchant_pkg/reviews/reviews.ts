import { currentShopName } from '../../../api/modules/branch'
import { operations, settlement, type Review } from '../../../api/modules/operations'
Page({
  data:{shopName:'',bars:[] as {stars:number;count:number;width:number}[],good:'—',rate:'—',viewMode:false,rows:[] as Array<Partial<Review> & { tagList: string[] }>,busy:true,failed:false,score:'—'},
  shop:'',
  onLoad(query) { this.shop=query.id||''; this.setData({viewMode:query.view==='1'}) },
  async onShow() {
    this.setData({shopName:this.data.viewMode?'':currentShopName(),bars:[],good:'—',rate:'—',rows:[],busy:true,failed:false,score:'—'})
    try {
      const reviews=this.data.viewMode?await operations.storefront(this.shop):await operations.reviews()
      const rows = reviews.map(review => ({
        ...review,
        tagList: (review.tags || '').split(/[,，、]/).map(tag => tag.trim()).filter(Boolean),
      }))
      const bars=[5,4,3,2,1].map(stars=>{
        const count=rows.filter(r=>r.stars===stars).length
        return {stars,count,width:100*count/(rows.length||1)}
      })
      const good=rows.length?Math.round(1000*(bars[0].count+bars[1].count)/rows.length)/10+'%':'—'
      this.setData({rows,bars,good,score:rows.length?(rows.reduce((s,r)=>s+r.stars,0)/rows.length).toFixed(1):'—'})
      if(!this.data.viewMode){
        const center=await settlement.center().catch(()=>null)
        const rate=center?.stores[0]?.rateBps
        this.setData({rate:rate==null?'未配置':rate/100+'%'})
      }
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
