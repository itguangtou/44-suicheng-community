// 运行实际状态管理、请求和登录模块，仅模拟微信环境与网络。
const assert = require('node:assert/strict')
const fs = require('node:fs')
const ts = require('typescript')
const cache = new Map()
let calls = 0, checks = 0, mode = 'ok', uploadFails = false
const profile = { id: 12, nickname: '小城', agreedTerms: true, profileCompleted: true }
const wx = {
  setStorageSync: (k,v) => cache.set(k,v),
  getStorageSync: k => cache.get(k),
  removeStorageSync: k => cache.delete(k),
  showLoading() {}, hideLoading() {}, showToast() {},
  login({ success }) { calls++; success({ code: 'test' }) },
  uploadFile(o) {
    if (uploadFails) return o.fail(new Error('upload failed'))
    o.success({ statusCode: 200, data: JSON.stringify({code:200, data:{url:'/avatar'}}) })
  },
  request(o) {
    const ok = data => o.success({statusCode:200, data:{code:200, data}})
    if (o.url === '/auth/wx-login') {
      assert(!o.header.Authorization)
      if (mode === 'unknown') return ok({needCompleteProfile:true})
      return ok({token:'session-' + calls, mpUser:profile})
    }
    if (o.url === '/user/profile') {
      assert.equal(o.header.Authorization, 'Bearer session-' + calls)
      return ok(profile)
    }
    if (o.url === '/auth/me') checks++
    if (mode === 'offline') return o.fail(new Error('offline'))
    if (o.header.Authorization === 'Bearer expired' || mode === 'reject') {
      return o.success({statusCode:o.url === '/http' ? 401 : 200, data:{code:401}})
    }
    ok({mpUser:profile})
  },
}
function load(name,deps={}) {
  const source = fs.readFileSync('miniprogram/'+name+'.ts','utf8')
  const js = ts.transpileModule(source,{compilerOptions:{
    target:ts.ScriptTarget.ES2020, module:ts.ModuleKind.CommonJS,
  }}).outputText
  const out = {}
  new Function('wx','exports','require',js)(wx,out,key=>deps[key])
  return out
}
function boot() {
  const disk = load('utils/storage')
  const store = load('store/userStore',{
    '../utils/storage':disk,
    './cartStore':{cartStore:{clear(){},restore(){}}},
    'mobx-miniprogram':require('mobx-miniprogram'),
  })
  const api = load('api/request',{
    '../store/userStore':store, '../utils/media':{resolveMediaUrl:v=>v},
    './config':{API_CONFIG:{baseUrl:'',demoBaseUrl:'https://demo.invalid',tokenHeader:'Authorization',tokenPrefix:'Bearer '}},
  })
  const {authApi} = load('api/modules/auth',{'../../store/userStore':store,'../request':api})
  api.setSessionRecovery(async()=>Boolean(await authApi.wxLogin(true)))
  return {authApi, ...store, request:api.request, ...disk}
}
async function test() {
  const first = boot()
  await first.authApi.restoreSession()
  assert.equal(await first.authApi.ensureLogin(),false)
  assert.equal(calls,0)
  uploadFails = true
  await assert.rejects(first.authApi.finishOnboarding('小城','avatar',true))
  assert(!boot().userStore.token)
  uploadFails = false
  await first.authApi.finishOnboarding('小城','avatar',true)
  const {authApi,userStore,request} = boot()
  assert(userStore.hasAuthorized)
  await Promise.all([authApi.restoreSession(),authApi.restoreSession()])
  assert.equal(checks,1)
  assert.equal(calls,2)
  mode = 'offline'
  await authApi.restoreSession()
  assert(userStore.token)
  mode = 'ok'
  userStore.setSession('expired',userStore.userInfo)
  await Promise.all([request({url:'/http'}),request({url:'/biz'}),authApi.restoreSession()])
  assert.equal(calls,3)
  assert.equal(userStore.token,'session-3')
  userStore.logout()
  const manual = boot()
  await manual.authApi.restoreSession()
  assert.equal(await manual.authApi.wxLogin(true),null)
  assert.equal(calls,3)
  assert(await manual.authApi.ensureLogin())
  assert.equal(calls,4)
  mode = 'reject'
  await assert.rejects(manual.request({url:'/http'}))
  assert.equal(calls,5)
  assert(!manual.userStore.token && !manual.userStore.manualLoggedOut)
  mode = 'unknown'
  assert.equal(await manual.authApi.ensureLogin(),false)
  mode = 'ok'
  manual.userStore.setSession('expired',profile)
  const pending = manual.request({url:'/http'})
  manual.userStore.logout()
  await assert.rejects(pending)
  assert(!manual.userStore.token && manual.userStore.manualLoggedOut)
  const demo = boot()
  demo.userStore.setSession('official',profile)
  const before = calls
  const original = wx.request
  const info = {role:'owner', batch:'test', choices:[]}
  demo.storage.set('house',12)
  demo.userStore.useDemo(info,'D1.a',{...profile,id:21})
  assert.equal(demo.storage.get('house'),null)
  demo.storage.set('house',21)
  let late
  wx.request = req => {
    assert.equal(req.url,'https://demo.invalid/business')
    assert.equal(req.header.Authorization,'Bearer D1.a')
    late = req.success
  }
  const old = demo.request({url:'/business'})
  demo.userStore.useDemo({...info,role:'staff'},'D1.b',{...profile,id:22})
  late({statusCode:200,data:{code:200,data:'old'}})
  await assert.rejects(old,/身份已切换/)
  assert.equal(demo.storage.get('house'),null)
  mode = 'reject'
  wx.request = original
  await assert.rejects(demo.request({url:'/http'}),/演示会话已失效/)
  assert.equal(calls,before)
  assert.equal(demo.userStore.demo,null)
  assert.equal(demo.userStore.token,'official')
  assert.equal(demo.storage.get('house'),12)
  assert.equal(boot().userStore.token,'official')
  console.log('演示身份隔离、迟到响应、失效不续微信和普通会话恢复通过')
  console.log('首次授权、上传失败、有效会话、断网、并发 401、重试上限、主动退出和延迟返回测试通过')
}
test().catch(e=>{console.error(e);process.exitCode=1})
