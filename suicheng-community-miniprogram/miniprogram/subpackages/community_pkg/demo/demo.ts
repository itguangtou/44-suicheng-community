import { demoLogin, leaveDemo, resetDemo, switchDemo } from '../../../api/modules/demo'
import { userStore } from '../../../store/userStore'

Page({
  data: {name:'',password:'',agreed:false,busy:false,error:'',session:userStore.demo,until:''},
  onLoad(options) {
    const session = userStore.demo
    this.setData({session,until:session ? new Date(session.expires).toLocaleString() : '',
      error:options.expired ? '演示会话已失效，请重新登录' : ''})
  },
  nameInput(e:WechatMiniprogram.Input) { this.setData({name:e.detail.value.trim()}) },
  passwordInput(e:WechatMiniprogram.Input) { this.setData({password:e.detail.value}) },
  consent() { this.setData({agreed:!this.data.agreed}) },
  async run(action:()=>Promise<void>) {
    if (this.data.busy) return
    this.setData({busy:true,error:''})
    try { await action() }
    catch (e) { this.setData({error:e instanceof Error ? e.message : '请稍后重试'}) }
    finally { this.setData({busy:false,password:''}) }
  },
  login() {
    const {name,password,agreed} = this.data
    if (!name || !password || !agreed) return this.setData({error:'请填写账号和口令，并确认使用说明'})
    void this.run(()=>demoLogin(name,password,agreed))
  },
  choose(e:WechatMiniprogram.TouchEvent) {
    const role = e.currentTarget.dataset.role
    if (role !== this.data.session?.role) void this.run(()=>switchDemo(role))
  },
  leave() { void this.run(leaveDemo) },
  reset() { void this.run(resetDemo) },
})
