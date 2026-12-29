// 微信页面离线联动测试，不提交真实预约或求助。
const assert = require('node:assert/strict')
const ts = require('typescript')
const fs = require('node:fs')
const userStore = {token:'', communityId:1}
const communityStore = {
  setServiceTab(tab,group=0,profile='') {
    Object.assign(this,{serviceTab:tab,serviceGroup:group,requestedProfile:profile})
  }
}
let route, booked, written, profileCalls=0
let profiles = [{id:'a',ability:'自理'}, {id:'b',ability:'失能'}]
const rows = [
  {id:'1', serviceType:'NORMAL'},
  {id:'2', serviceType:'ELDER', levels:'自理'},
  {id:'3', serviceType:'ELDER', levels:'失能'},
]
const care = {
  profiles:async()=>{profileCalls++;return profiles},
  visits:async()=>[{serviceType:'ELDER',state:'delivered'}],
  response:async id=>'求助'+id,
  write:async path=>{written=path},
}
const deps = {
  '../../store/userStore':{userStore}, '../../store/communityStore':{communityStore},
  '../../config/env':{envConfig:{env:'DEV'}}, '../../utils/feeGroups':{feeGroups:()=>({})},
  '../../utils/media':{resolveMediaUrl:s=>s}, '../../utils/residence':{myResidence:async()=>null},
  '../../api/modules/auth':{authApi:{restoreSession:async()=>{}}},
  '../../api/modules/repairs':{repairsApi:{list:async()=>[]}},
  '../../api/modules/care':{care,homeServices:async()=>rows},
  '../../utils/router':{switchTab:path=>{route=path},navigateTo:path=>{route=path}},
  '../../utils/elderBooking':{openElderBooking:(...args)=>{booked=args}},
}
function load(name){
  let page
  const js=ts.transpileModule(fs.readFileSync('miniprogram/pages/'+name+'/'+name+'.ts','utf8'),{
    compilerOptions:{target:ts.ScriptTarget.ES2020,module:ts.ModuleKind.CommonJS},
  }).outputText
  const wx={showModal:async()=>({confirm:true}),showToast(){},pageScrollTo(){}}
  new Function('exports','require','Page','wx',js)({},key=>deps[key],p=>{
    page=p
    page.setData=data=>Object.assign(page.data,data)
  },wx)
  return page
}
const home=load('index'), service=load('service')
const tap=dataset=>({currentTarget:{dataset}})
const ids=()=>service.data.services.map(row=>row.id)
const tick=()=>new Promise(resolve=>setImmediate(resolve))
async function show(){
  assert.equal(route,'/pages/service/service')
  await service.onShow()
  await tick()
  assert.equal(service.data.tab,'homeService')
}
async function test(){
  home.onQuick(tap({key:'elder'}))
  await show()
  assert.deepEqual(ids(),['2','3'])
  assert.equal(profileCalls,0)
  await service.book(tap({id:'2'}))
  assert(service.data.showAuthModal)
  userStore.token='test'
  service.afterLogin()
  await tick()
  assert.deepEqual(ids(),['2'])
  assert.equal(service.data.pendingConfirm[1],1)
  service.changeProfile({detail:{value:1}})
  await tick()
  assert.deepEqual(ids(),['3'])
  assert.equal(service.data.response,'求助b')
  await service.book(tap({id:'3'}))
  assert.deepEqual(booked,['3','b'])
  await service.sos()
  assert.equal(written,'sos/b')
  service.goRecords()
  assert(route.endsWith('records?profile=b'))
  service.goHealth()
  assert(route.endsWith('health?id=b'))
  service.onHide()
  home.onQuick(tap({key:'service'}))
  await show()
  assert.deepEqual(ids(),['1'])
  service.onHide()
  home.onBannerTap(tap({action:'elder'}))
  await show()
  assert.deepEqual(ids(),['3'])
  service.onHide()
  communityStore.setServiceTab('homeService',1,'a')
  await show()
  assert.equal(service.data.profile.id,'a')
  assert.equal(communityStore.requestedProfile,'')
  profiles=[]
  await service.loadProfiles()
  assert.deepEqual(ids(),['2','3'])
  assert.equal(service.data.profile,null)
  service.chooseGroup(tap({index:0}))
  assert.deepEqual(ids(),['1'])
  console.log('养老入口、游客、登录、长者筛选、预约、求助、消息定位、无档案和便民切换通过')
}
test().catch(e=>{console.error(e);process.exitCode=1})
