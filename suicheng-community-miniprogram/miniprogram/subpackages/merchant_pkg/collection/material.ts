import { currentBranch } from '../../../api/modules/branch'
import { uploadFile } from '../../../api/request'
import { API_CONFIG } from '../../../api/config'
import { userStore } from '../../../store/userStore'
import { demoImage } from '../../../utils/demoImage'
import { dateError, groups, invalid, labels, placeholders, termStarts, todayString, type Fields } from './form'

interface Options {
  id: string; index: number; company: boolean; fields: Fields; license: string; contact: string; phone: string
}
const slots = [['license'],['front','back'],[],[],['permit']]
const hints = [
  '请按营业执照上的“营业期限”填写。标注“长期”的只需选择起始日期。',
  '请按身份证国徽面的“有效期限”填写。标注“长期”的只需选择起始日期。',
  '请核对开户名称、银行账号和开户支行。',
  '请填写管理员常用的手机号码和邮箱。',
  '请上传经营类目所需的有效资质图片。',
]
function toast(title:string) { wx.showToast({title,icon:'none'}) }

Page({
  data: {
    fields: {} as Fields, labels, placeholders, termStarts, keys: [] as string[], title:'进件资料', company:false,
    index:-1, license:'', contact:'', phone:'', slots:[] as string[], previews:{} as Fields,
    errors:{} as Record<string,boolean>, uploading:'', hint:'', today:'',
  },
  id:'',
  lastExpiry:'',
  onLoad() {
    this.getOpenerEventChannel?.()?.on?.('options',(options: Options)=>{
      if (options.id !== currentBranch()) return
      const { id,index,company,license,contact,phone } = options
      this.id = id
      const fields = {...options.fields}
      const { keys,title } = groups(fields,company,true,!!license)[index]
      const today = todayString()
      this.setData({ index,company,fields,keys,title,license,contact,phone,slots:slots[index],hint:hints[index],today,
        previews:license && !fields.license ? {license} : {} })
      for (const key of slots[index]) if (fields[key]) this.download(key,fields[key])
    })
  },
  download(key:string,name:string) {
    if (!/^(small-)?[a-f0-9]{32}\.(jpg|png)$/.test(name)) return
    const session = userStore.sessionVersion
    const set = (path:string)=>{
      if (this.id!==currentBranch() || session!==userStore.sessionVersion || this.data.fields[key]!==name) return
      this.setData({['previews.'+key]:path,['errors.'+key]:!path})
    }
    wx.downloadFile({
      url:(userStore.demo ? API_CONFIG.demoBaseUrl : API_CONFIG.baseUrl)+'/merchant/collections/'+this.id+'/images/'+key+'/'+name,
      header:{[API_CONFIG.tokenHeader]:API_CONFIG.tokenPrefix+userStore.token},
      success:res=>set(res.statusCode===200 ? res.tempFilePath : ''),
      fail:()=>set(''),
    })
  },
  update(fields:Fields) {
    const { index,company,license } = this.data
    this.setData({fields,keys:groups(fields,company,true,!!license)[index].keys})
  },
  edit(e:WechatMiniprogram.Input) {
    const key = e.currentTarget.dataset.key
    const value = key==='account' ? e.detail.value.replace(/ /g,'') : e.detail.value
    this.setData({ ['fields.'+key]:key==='document' || key==='credit' ? value.toUpperCase() : value })
  },
  toggle(e:WechatMiniprogram.TouchEvent) {
    const { fields } = this.data
    if (e.currentTarget.dataset.key === 'same') this.update({...fields,same:fields.same==='yes'?'no':'yes',admin:''})
    else this.update({...fields,mobile:fields.mobile==='contact'?'':'contact'})
  },
  date(e:WechatMiniprogram.PickerChange) {
    this.setData({['fields.'+e.currentTarget.dataset.key]:e.detail.value})
  },
  chooseTerm(e:WechatMiniprogram.TouchEvent) {
    const {key,mode} = e.currentTarget.dataset
    const value = this.data.fields[key]
    const long = mode==='long'
    if (long === (value==='长期')) return
    if (long) this.lastExpiry = value || ''
    this.setData({['fields.'+key]:long?'长期':this.lastExpiry})
  },
  async upload(e:WechatMiniprogram.TouchEvent) {
    const key = String(e.currentTarget.dataset.key)
    if (this.data.uploading || !this.data.slots.includes(key) || currentBranch()!==this.id) return
    this.setData({uploading:key})
    try {
      let path = ''
      if (userStore.demo) path = await demoImage()
      else {
        const result = await wx.chooseMedia({count:1,mediaType:['image'],sourceType:['camera','album'],sizeType:['compressed']})
        const image = result.tempFiles[0]
        if (!image) return
        if (image.size>5*1024*1024) return toast('图片不能超过 5 MB')
        path = image.tempFilePath
      }
      if (!path || currentBranch()!==this.id) return
      const {filename} = await uploadFile('/merchant/collections/'+this.id+'/images/'+key,path)
      if (currentBranch()!==this.id) return
      this.setData({['fields.'+key]:filename,['previews.'+key]:path,['errors.'+key]:false})
    } catch (error) {
      const message = (error as {errMsg?:string})?.errMsg
      if (message && !message.includes('cancel')) toast('图片选择或上传失败，请重试')
    } finally { this.setData({uploading:''}) }
  },
  preview(e:WechatMiniprogram.TouchEvent) {
    const key = e.currentTarget.dataset.key
    const path = this.data.previews[key]
    if (path && currentBranch()===this.id) wx.previewImage({urls:[path]})
  },
  restore() {
    if (this.data.uploading) return
    this.setData({'fields.license':'','previews.license':this.data.license,'errors.license':false})
  },
  imageError(e:WechatMiniprogram.BaseEvent) {
    this.setData({['errors.'+e.currentTarget.dataset.key]:true})
  },
  finish() {
    if (!this.id || currentBranch()!==this.id || this.data.uploading) return
    const { fields,keys } = this.data
    const bad = invalid(keys,fields,this.data.company)
    if (bad) return toast(bad.message || dateError(bad.field,fields) || (this.data.slots.includes(bad.field)?'请上传':'请检查')+labels[bad.field])
    this.getOpenerEventChannel?.()?.emit?.('complete',fields)
    wx.navigateBack()
  },
})
