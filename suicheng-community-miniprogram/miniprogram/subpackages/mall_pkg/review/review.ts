import { request, resolveMediaUrl, uploadFile } from '../../../api/request'
import { operations, type Review } from '../../../api/modules/operations'
import { userStore } from '../../../store/userStore'
import { navigateBack } from '../../../utils/router'

const scores=['点击星星评分','很不满意','不太满意','一般','满意','非常满意']
function tagsFor(order:Review, score:number) {
  const pickup=order.delivery==='pickup'
  const tags=new Set<string>()
  const negative=score>0 && score<=3
  for(const item of order.products) {
    const category=item.category || ''
    const options=/熟食|热菜|餐饮/.test(category)
      ? negative?['口味不佳','分量不足']:['味道好','分量足']
      : /生鲜|蔬果|水果/.test(category)
      ? negative?['不够新鲜','分量不足']:['新鲜','足斤足两']
      : negative?['质量欠佳','商品不符']:['质量好','实用']
    options.forEach(t=>tags.add(t))
  }
  return [...tags].slice(0,4).concat(negative
    ? ['包装破损','服务待改进',pickup?'取货不便':'配送延迟']
    : ['包装完好','性价比高','服务好',pickup?'取货方便':'配送及时'])
}

Page({
  data:{
    busy:true,failed:false,submitting:false,order:null as Review|null,
    score:0,scoreText:scores[0],tags:[] as {name:string;on:boolean}[],
    content:'',anonymous:true,photos:[] as string[],qty:0,
  },
  orderId:'',session:-1,
  onLoad(query) {
    this.orderId=query.id||''
    this.session=userStore.sessionVersion
    return this.load()
  },
  async load() {
    this.setData({busy:true,failed:false})
    try {
      const [order]=this.orderId ? await operations.mine(this.orderId) : []
      if(!order || this.session!==userStore.sessionVersion)return
      order.products.forEach(p=>{p.cover=resolveMediaUrl(p.cover)})
      if (order.visibility==='rejected') {
        const tags=tagsFor(order,order.stars).map(name=>({name,on:order.tags.split('、').includes(name)}))
        this.setData({score:order.stars,scoreText:scores[order.stars],content:order.content,anonymous:order.anonymous,tags})
      }
      this.setData({order,qty:order.products.reduce((s,p)=>s+p.qty,0)})
    }catch{ this.setData({failed:true}) }
    finally{ this.setData({busy:false}) }
  },
  onStar(e:WechatMiniprogram.TouchEvent) {
    const score=Number(e.currentTarget.dataset.score)
    if(!this.data.order || this.data.submitting)return
    const tags=tagsFor(this.data.order,score).map(name=>({name,on:this.data.tags.some(t=>t.name===name && t.on)}))
    this.setData({score,scoreText:scores[score],tags})
  },
  onTag(e:WechatMiniprogram.TouchEvent) {
    if (this.data.submitting) return
    const index=Number(e.currentTarget.dataset.index)
    this.setData({['tags['+index+'].on']:!this.data.tags[index].on})
  },
  onContent(e:WechatMiniprogram.Input) { this.setData({content:e.detail.value}) },
  toggleAnon(e:WechatMiniprogram.SwitchChange) { this.setData({anonymous:e.detail.value}) },
  async add() {
    if(this.data.submitting || this.data.photos.length>=9)return
    try {
      const {tempFiles}=await wx.chooseMedia({count:9-this.data.photos.length,mediaType:['image'],sizeType:['compressed'],sourceType:['album','camera']})
      const photos=this.data.photos.slice()
      for(const file of tempFiles) {
        let path=file.tempFilePath
        if(file.size>1024*1024) path=(await wx.compressImage({src:path,quality:72})).tempFilePath
        if(photos.length<9)photos.push(path)
      }
      this.setData({photos})
    }catch(err) {
      if(!String((err as {errMsg?:string}).errMsg).includes('cancel'))wx.showToast({title:'无法选择图片，请重试',icon:'none'})
    }
  },
  remove(e:WechatMiniprogram.TouchEvent) {
    if(!this.data.submitting)this.setData({photos:this.data.photos.filter((_,i)=>i!==Number(e.currentTarget.dataset.index))})
  },
  preview(e:WechatMiniprogram.TouchEvent) {
    wx.previewImage({urls:this.data.photos,current:e.currentTarget.dataset.src})
  },
  async submit() {
    const {score,photos,content,tags,anonymous,order,submitting}=this.data
    if(!order || (order.stars && order.visibility!=='rejected') || submitting)return
    if(!score){wx.showToast({title:'请先选择星级',icon:'none'});return}
    this.setData({submitting:true})
    try {
      const {confirm}=await wx.showModal({title:'发布评价',content:'发布后将公开评分、文字、图片和已购商品名称。请勿上传包含人脸、电话或住址等隐私的内容。',confirmText:'确认发布'})
      if(!confirm)return
      const keys:string[]=[]
      for(let i=0;i<photos.length;i++){
        if(this.session!==userStore.sessionVersion)return
        const file=await uploadFile('/operations/reviews/'+this.orderId+'/photos/'+i,photos[i])
        keys.push(file.filename)
      }
      if(this.session!==userStore.sessionVersion)return
      const status=await request<string>({url:'/operations/reviews',method:'POST',data:{
        orderId:this.orderId,stars:score,content:content.trim(),tags:tags.filter(t=>t.on).map(t=>t.name).join('、'),anonymous,photos:keys,
      }})
      wx.showToast({title:status==='approved'?'评价已发布':status==='checking'?'已提交，图片检测中':'已提交，等待复核',icon:'none'})
      navigateBack()
    } catch { /* 请求层提示，保留草稿 */ }
    finally {this.setData({submitting:false})}
  },
})
