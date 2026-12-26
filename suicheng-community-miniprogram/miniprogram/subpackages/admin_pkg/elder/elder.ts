import { care, type Alert, type Worker } from '../../../api/modules/care'
import { uploadFile } from '../../../api/request'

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
    let note='', workerId='', photo=''
    if (action==='assign') {
      const workers=this.data.workers.filter(w=>w.skills.split(',').includes(category))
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
    } else if (action==='start'||action==='finish') {
      const choice=await wx.showActionSheet({itemList:['拍照并提交','直接提交'+(action==='start'?'签到':'签退')]}).catch(()=>null)
      if (!choice) return
      if (!choice.tapIndex) {
        const media=await wx.chooseMedia({count:1,mediaType:['image'],sourceType:['camera']}).catch(()=>null)
        if (!media) return
        photo=(await uploadFile('/common/upload',media.tempFiles[0].tempFilePath)).url
      }
    } else {
      const res=await wx.showModal({title:action==='resolve'?'登记处置结果':action==='abort'?'异常中止原因':'抽查记录',editable:true})
      if (!res.confirm || !res.content?.trim()) return
      note=res.content.trim()
    }
    await care.write((action==='resolve'?'alerts/':'desk/')+id,{action,note,photo,workerId:workerId||null})
    await this.onShow()
  },
})
