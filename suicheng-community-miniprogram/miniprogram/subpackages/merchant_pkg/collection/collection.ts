import { request, resolveMediaUrl } from '../../../api/request'
import { currentBranch } from '../../../api/modules/branch'
import { groups, invalid, submissionFields, type Fields, type Group, type Issue } from './form'

const titles = {
  unopened:'待开通收款', draft:'继续填写资料', verifying:'待身份验证', auditing:'资料审核中',
  rejected:'请修改收款资料', signing:'待商家签约', simulated:'申请流程已完成', active:'已开通微信收款', frozen:'收款受限',
}
type Subject = 'individual' | 'company'
type State = keyof typeof titles
const stages: Record<State,number> = {
  unopened:0, draft:0, rejected:0, verifying:1, auditing:2, signing:3, simulated:4, active:4, frozen:-1,
}
interface Status {
  id:string; shop:string; state:State; reason:string; subject:Subject | ''; simulation:boolean
  revision:number; fields:Fields; permit:boolean; license:string; phone:string; contact:string; accountTail:string
  history:{time:string;detail:string;key?:string}[]
}
function hint(title:string) { wx.showToast({ title,icon:'none' }) }

Page({
  data: {
    steps:['提交资料','身份验证','资料审核','商家签约'], stage:0, title:'',
    status:null as Status|null, subject:'individual' as Subject, fields:{} as Fields,
    sections:[] as Group[], agreed:false, busy:false, failed:false, admin:'', dirty:false,
    issue:null as Issue|null, issueIndex:-1,
  },
  id:'',
  timer:0,
  visible:false,
  onLoad(options) { this.id = options.id || '' },
  onShow() {
    this.visible = true
    if (this.data.dirty && currentBranch()===this.id && !this.data.failed) return
    void this.load()
  },
  onHide() { this.visible=false; clearTimeout(this.timer) },
  onUnload() { this.onHide() },
  async load() {
    if (this.data.busy) return
    clearTimeout(this.timer)
    this.setData({busy:true,failed:false})
    try {
      if (!this.id || currentBranch() !== this.id) throw Error()
      const status = await request<Status>({url:'/merchant/collections/'+this.id,showLoading:false})
      if (status.id!==currentBranch() || status.id!==this.id) throw Error()
      const subject = status.subject || 'individual'
      const fields:Fields = {same:'yes',mobile:'contact',...status.fields}
      // 旧版样本标记没有实际图片，需重新上传。
      for (const key of ['front','back','permit']) {
        if (['clear','blur','sample'].includes(fields[key])) delete fields[key]
      }
      const admin = fields.same==='yes' ? fields.owner : fields.admin
      status.history = (status.history || []).map((e,index)=>({...e,key:String(index),time:e.time.replace('T',' ').slice(0,19)}))
      this.setData({status, subject, fields, issue:null, issueIndex:-1, title:titles[status.state], stage:stages[status.state],
        sections:groups(fields,subject==='company',status.permit,!!status.license), agreed:false, dirty:false,
        admin:admin ? admin.slice(0,1)+'**' : '门店管理员'})
      if (status.state==='auditing' && this.visible)
        this.timer = setTimeout(()=>void this.load(),4000)
    } catch { this.setData({failed:true,status:null}) }
    finally { this.setData({busy:false}) }
  },
  update(fields:Fields,subject:Subject,index=-1) {
    this.setData({subject, fields, dirty:true, agreed:false,
      ...(index===-1 || index===this.data.issueIndex ? {issue:null,issueIndex:-1} : {}),
      sections:groups(fields,subject==='company',!!this.data.status?.permit,!!this.data.status?.license)})
  },
  showIssue(issue:Issue) {
    const issueIndex = issue.field==='license' ? 0 : this.data.sections.findIndex(s=>s.keys.includes(issue.field))
    if (issueIndex<0) return hint(issue.message)
    this.setData({issue,issueIndex})
    hint(issue.message)
  },
  async choose(e:WechatMiniprogram.TouchEvent) {
    const subject = e.currentTarget.dataset.subject
    if (this.data.busy || this.data.stage!==0 || this.data.subject===subject) return
    if (Object.keys(this.data.fields).length>2) {
      const {confirm} = await wx.showModal({title:'切换经营主体？',content:'已填写的主体、证件与账户资料将清空。'})
      if (!confirm) return
    }
    this.update({same:'yes',mobile:'contact'},subject)
  },
  open(e:WechatMiniprogram.TouchEvent) {
    const {status,subject,fields,stage,busy} = this.data
    if (busy || stage!==0 || !status?.simulation || this.id!==currentBranch()) return
    const index = Number(e.currentTarget.dataset.index)
    wx.navigateTo({
      url:'/subpackages/merchant_pkg/collection/material',
      events:{complete:(values:Fields)=>{ if (this.id===currentBranch()) this.update(values,subject,index) }},
      success:({eventChannel})=>eventChannel.emit('options',{
        index,company:subject==='company',fields,id:this.id,license:resolveMediaUrl(status.license),
        phone:status.phone,contact:status.contact,issue:this.data.issueIndex===index ? this.data.issue : null,
      }),
    })
  },
  backHome() { wx.navigateBack() },
  agree() { this.setData({agreed:!this.data.agreed,dirty:true}) },
  terms() {
    wx.showModal({title:'收款申请须知',showCancel:false,
      content:'请确认门店与经营主体一致。提交的证件、联系方式及结算账户将用于本店收款申请。身份验证前可返回修改。收款能力以微信支付实际开通结果为准。'})
  },
  async stepTap(e:WechatMiniprogram.TouchEvent) {
    if (Number(e.currentTarget.dataset.index)===0 && this.data.stage===1) await this.revise()
  },
  async revise() {
    const {status,busy} = this.data
    if (busy || !status?.simulation || status.state!=='verifying' || this.id!==currentBranch()) return
    this.setData({busy:true})
    try {
      const result = await wx.showModal({
        title:'返回修改资料？',content:'已填写的资料和图片会保留。修改后请重新提交，再进行身份验证。',
        confirmText:'返回修改',cancelText:'取消',
      })
      if (!result.confirm || currentBranch()!==this.id) return
      await request({url:'/merchant/collections/'+this.id+'/revise',method:'POST',data:{revision:status.revision}})
    } catch { /* 请求层显示错误，重新获取进度 */ }
    finally { this.setData({busy:false}) }
    await this.load()
    if (this.data.stage===0) wx.pageScrollTo({ scrollTop:0, duration:0 })
  },
  async proceed(e:WechatMiniprogram.TouchEvent) {
    const { status, stage, fields, subject, sections, agreed, busy } = this.data
    if (busy || !status?.simulation || this.id!==currentBranch() || ![0,1,3].includes(stage)) return
    const draft = stage===0 && e.currentTarget.dataset.action==='draft'
    if (stage===0 && !draft) {
      for (const section of sections) {
        const issue = invalid(section.keys,fields,subject==='company')
        if (issue) return this.showIssue(issue)
      }
      if (!agreed) return hint('请先阅读并同意申请须知')
    }
    const action = draft ? 'draft' : stage===0 ? 'simulate' : stage===1 ? 'simulate-verify' : 'simulate-sign'
    const title = stage===0 ? '提交收款申请' : stage===1 ? '确认完成验证' : '确认签约'
    const prompt = stage===0 ? '确认提交当前资料？' : stage===1 ? '请确认身份信息和结算账户。' : '确认当前门店的经营主体和结算账户信息无误？'
    this.setData({busy:true})
    try {
      if (!draft && !(await wx.showModal({title,content:status.shop+' · '+prompt})).confirm) return
      if (currentBranch()!==this.id) return
      await request({url:'/merchant/collections/'+this.id+'/'+action,method:draft?'PUT':'POST',
        onFieldError:stage===0 ? (field,message)=>this.showIssue({field,message}) : undefined,
        data:stage===0 ? {subject,fields:submissionFields(sections,fields),agreed,revision:status.revision} : {revision:status.revision}})
      if (draft) wx.showToast({title:'草稿已保存'})
    } catch (error) {
      // 版本冲突时读取最新状态。其他表单错误保留当前输入，供商家修正。
      if (stage===0 && !(error instanceof Error && error.message.includes('进度已更新'))) return
    } finally { this.setData({busy:false}) }
    await this.load()
  },
})
