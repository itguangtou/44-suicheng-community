import { demoLogin, leaveDemo, resetDemo, switchDemo } from '../../../api/modules/demo'
import { userStore } from '../../../store/userStore'

Page({
  data: {
    name: '', password: '', agreed: false, visible: false, focusKey: '',
    busy: false, error: '', session: userStore.demo, until: '',
  },

  onLoad(options) {
    const session = userStore.demo
    this.setData({
      session,
      until: session ? new Date(session.expires).toLocaleString() : '',
      error: options.expired ? '演示会话已失效，请重新登录' : '',
    })
  },
  onHide() { this.setData({ visible: false }) },
  onFocus(e: WechatMiniprogram.BaseEvent) {
    this.setData({ focusKey: e.currentTarget.dataset.key })
  },
  onBlur() { this.setData({ focusKey: '' }) },
  nameInput(e: WechatMiniprogram.Input) {
    this.setData({ name: e.detail.value.trim(), error: '' })
  },
  passwordInput(e: WechatMiniprogram.Input) {
    this.setData({ password: e.detail.value, error: '' })
  },
  clearName() { this.setData({ name: '', error: '' }) },
  togglePassword() {
    if (!this.data.busy) this.setData({ visible: !this.data.visible })
  },
  consent() {
    if (!this.data.busy) this.setData({ agreed: !this.data.agreed, error: '' })
  },
  showTerms() {
    wx.showModal({
      title: '体验使用说明',
      content: '可体验报修、缴费、商城和养老服务。支付为模拟操作，不会真实扣款或拨号。\n\n操作记录仅在同一批次内共享。请勿填写真实个人信息或提交证件、健康资料。\n\n单次体验最长 8 小时，账号到期即失效。可在「我的」切换演示身份或退出体验。',
      showCancel: false, confirmText: '我知道了', confirmColor: '#1677ff',
    })
  },
  showHelp() {
    wx.showModal({
      title: '获取体验账号',
      content: '审核人员请使用提审资料中提供的体验账号和临时口令。\n\n内部测试人员请向项目负责人领取。账号过期或口令遗失，请联系负责人重新签发。',
      showCancel: false, confirmText: '我知道了', confirmColor: '#1677ff',
    })
  },
  async run(action: () => Promise<void>) {
    if (this.data.busy) return
    this.setData({ busy: true, visible: false, error: '' })
    try { await action() }
    catch (e) { this.setData({ error: e instanceof Error ? e.message : '请稍后重试' }) }
    finally { this.setData({ busy: false, password: '' }) }
  },
  login() {
    const { name, password, agreed } = this.data
    if (!name) return this.setData({ error: '请输入体验账号' })
    if (!password) return this.setData({ error: '请输入临时口令' })
    if (!agreed) return this.setData({ error: '请先阅读并同意《体验使用说明》' })
    void this.run(() => demoLogin(name, password, agreed))
  },
  choose(e: WechatMiniprogram.TouchEvent) {
    const role = e.currentTarget.dataset.role
    if (role !== this.data.session?.role) void this.run(() => switchDemo(role))
  },
  leave() { void this.run(leaveDemo) },
  reset() { void this.run(resetDemo) },
})
