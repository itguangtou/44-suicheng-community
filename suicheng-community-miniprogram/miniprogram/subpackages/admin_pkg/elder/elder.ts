import { demoImage } from '../../../utils/demoImage'
import { userStore } from '../../../store/userStore'
import { care, type Alert, type Worker } from '../../../api/modules/care'
import { uploadFile } from '../../../api/request'

async function visitLocation() {
  const choice=await wx.showModal({
    title:'附上本次大致位置？',
    content:'大致经纬度将保存在工单中，供物业、服务对象和有权查看工单的家属核对。只获取这一次，您可以返回选择直接提交。',
    confirmText:'同意获取',
  })
  if (!choice.confirm) return null
  const result=await new Promise<string | null>(resolve=>{
    if (userStore.demo || typeof wx.getFuzzyLocation!=='function') return resolve(null)
    wx.getFuzzyLocation({ type:'gcj02',
      success:r=>resolve('大致位置（GCJ-02）'+r.latitude.toFixed(3)+'，'+r.longitude.toFixed(3)),
      fail:()=>resolve(null),
    })
  })
  if (!result) wx.showToast({title:'位置不可用，可重新选择直接提交',icon:'none'})
  return result
}

async function visitPhoto() {
  if (userStore.demo) {
    const path=await demoImage()
    return path ? (await uploadFile('/common/upload',path)).url : ''
  }
  const media=await wx.chooseMedia({count:1,mediaType:['image'],sourceType:['camera']}).catch(()=>null)
  if (!media) return ''
  return (await uploadFile('/common/upload',media.tempFiles[0].tempFilePath)).url
}

Page({
  orders: [] as Awaited<ReturnType<typeof care.visits>>,
  notices: [] as Alert[],
  data: { groups:['全部','便民服务','居家养老','待复核'], group:0, rows: [] as Awaited<ReturnType<typeof care.visits>>, alerts:[] as Alert[], workers:[] as Worker[],
    failed:false, busy:false, history:false },
  async onShow() {
    this.setData({busy:true,failed:false,rows:[],alerts:[]})
    try {
      const [rows,alerts,workers]=await Promise.all([care.visits(true),care.alerts(),care.workers()])
      this.orders=rows; this.notices=alerts
      this.setData({workers})
      this.filterOrders()
    } catch { this.setData({failed:true}) }
    finally { this.setData({busy:false}) }
  },
  filterOrders() {
    const {group,history}=this.data
    const alerts=this.notices.filter(a=>!group && (history || !a.resolution))
    const rows=this.orders.filter(v=> {
      if (group===3) return v.reviewDue
      if (group && v.serviceType !== (group===1?'NORMAL':'ELDER')) return false
      return history || ['pending','assigned','serving','delivered'].includes(v.state) || !!v.complaint
    })
    this.setData({rows,alerts})
  },
  selectGroup(e:WechatMiniprogram.PickerChange) {
    this.setData({group:Number(e.detail.value)})
    this.filterOrders()
  },
  toggle() { this.setData({history:!this.data.history}); this.filterOrders() },
  async action(e:WechatMiniprogram.TouchEvent) {
    const {id,action,category}=e.currentTarget.dataset
    let note='', workerId='', photo='', partnerId=''
    if (action==='assign') {
      const row=this.orders.find(v=>v.id===id)
      const workers=this.data.workers.filter(w=>w.skills.split(',').includes(category)
        && (!row?.providerShopId || (w.shopId===row.providerShopId && w.userId &&
          (!row.preferredGender || row.preferredGender==='不限' || w.gender===row.preferredGender)))
        && (!w.serviceScope || w.serviceScope==='BOTH' || w.serviceScope===row?.serviceType))
        .sort((a,b)=>Number(b.gender===row?.preferredGender)-Number(a.gender===row?.preferredGender))
      if (!workers.length) { wx.showToast({title:'请在后台录入对应资质人员',icon:'none'}); return }
      let start=0
      while (!workerId) {
        const list=workers.slice(start,start+5)
        const itemList=list.map(w=>w.name+' · '+w.gender+' · 在办'+w.workload+' · '+w.qualification)
        if (workers.length>5) itemList.push('下一组')
        const choice=await wx.showActionSheet({itemList}).catch(()=>null)
        if (!choice) return
        workerId=list[choice.tapIndex]?.id || ''
        start=start+5>=workers.length ? 0 : start+5
      }
      if (row?.pairRequired) {
        const partners=workers.filter(w=>w.id!==workerId)
        if (!partners.length) return void wx.showToast({title:'请补充协同人员',icon:'none'})
        let index=0
        while(!partnerId) {
          const list=partners.slice(index,index+5)
          const itemList=list.map(w=>'协同 · '+w.name+' · '+w.gender)
          if (partners.length>5) itemList.push('下一组')
          const choice=await wx.showActionSheet({itemList}).catch(()=>null)
          if (!choice) return
          partnerId=list[choice.tapIndex]?.id || ''
          index=index+5>=partners.length?0:index+5
        }
      }
    } else if (action==='start'||action==='finish') {
      const choice=await wx.showActionSheet({itemList:['拍照并提交','直接提交'+(action==='start'?'签到':'签退'),'附大致位置','拍照并附大致位置']}).catch(()=>null)
      if (!choice) return
      if (choice.tapIndex>=2) {
        const location=await visitLocation()
        if (!location) return
        note=location
      }
      if (choice.tapIndex===0 || choice.tapIndex===3) {
        photo=await visitPhoto()
        if (!photo) return
      }
    } else {
      const res=await wx.showModal({title:action==='resolve'?'登记处置结果':action==='abort'?'异常中止原因':action==='follow'?'填写投诉处理和回访结果':action==='progress'?'记录进度、耗材或陪诊节点':'抽查记录',editable:true})
      if (!res.confirm || !res.content?.trim()) return
      note=res.content.trim()
      if (action==='progress') {
        const choice=await wx.showActionSheet({itemList:['仅提交文字','附服务凭证照片']}).catch(()=>null)
        if (!choice) return
        if (choice.tapIndex===1) {
          if (!(await wx.showModal({title:'提交服务凭证？',content:'工单相关人员可查看，请勿拍摄病历、证件、人脸或其他敏感信息。'})).confirm) return
          photo=await visitPhoto()
          if (!photo) return
        }
      }
    }
    await care.write((action==='resolve'?'alerts/':'desk/')+id,{action,note,photo,workerId:workerId||null,partnerId:partnerId||null})
    await this.onShow()
  },
})
