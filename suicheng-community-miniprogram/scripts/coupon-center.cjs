const fs = require('node:fs')
const ts = require('typescript')
const assert = require('node:assert/strict')
let route, tab, eligible = false, claimed = 0, fail = false
const wx = { switchTab: o => { route = o.url }, showToast() {} }
const marketing = {
  async center() {
    if (fail) throw Error('offline')
    const offer = { id:'1', amount:1234, threshold:5000, type:'mall', perUser:1, received:claimed, state:claimed?'claimed':'available' }
    return { eligible, offers: eligible ? [offer] : [] }
  },
  async claim(id, count) {
    assert.equal(id,'1')
    assert.equal(count,0)
    claimed++
  },
  wallet: async () => claimed ? [{status:'usable'}, {status:'used'}] : [],
}
const mocks = {
  marketing, userStore:{ token:'test', isLoggedIn:true, userInfo:{id:1,name:'测试'} },
  communityStore:{ setServiceTab:v=>{ tab=v } }, authApi:{ ensureLogin:async()=>true, restoreSession:async()=>{} },
  navigateTo:u=>{ route=u }, yuanShort:v=>String(v/100),
  fees:{ mine:async()=>[{houseId:'1',status:'unpaid'},{houseId:'1',status:'paid'},{houseId:'1',status:'unpaid'},{houseId:'2',status:'unpaid'}] },
  orderCenter:{ counts:async()=>({}) }, myResidence:async()=>({localMain:{id:1},count:2}), settlement:{ branches:async()=>[{shop:"测试门店"}] },
}
function load(name) {
  const code=ts.transpile(fs.readFileSync('miniprogram/'+name+'.ts','utf8'),{module:ts.ModuleKind.CommonJS,target:ts.ScriptTarget.ES2020})
  const exp={}
  let page
  new Function('Page','require','exports','wx',code)(p=>{
    page=p
    p.setData=d=>Object.assign(p.data,d)
  },()=>mocks,exp,wx)
  return page || exp
}
async function test() {
  Object.assign(mocks,load('utils/feeNavigation'))
  const wxml=fs.readFileSync('miniprogram/pages/profile/profile.wxml','utf8')
  assert.equal(wxml.match(/class="shortcut"/g).length,8)
  for (const [,path] of wxml.matchAll(/class="tile" src="([^"]+)"/g)) assert(fs.existsSync('miniprogram'+path))
  const profile=load('pages/profile/profile')
  await profile.onShow()
  await new Promise(resolve=>setImmediate(resolve))
  assert.equal(profile.data.unpaidCount,'2')
  assert.equal(profile.data.canMerchant,true)
  assert(wxml.includes('商家入驻') && !wxml.includes('商家工作台'))
  await profile.merchantEntry()
  assert.equal(route,'/subpackages/merchant_pkg/apply/apply')
  await profile.goUnpaid()
  assert.equal(route,'/pages/service/service')
  assert.equal(tab,'fee')
  await profile.goCouponCenter()
  assert.equal(route,'/subpackages/community_pkg/couponCenter/couponCenter')
  const center=load(route.slice(1))
  await center.load()
  assert(!center.data.eligible)
  eligible=true
  await center.load()
  assert.equal(center.data.rows[0].amountText,'12.34')
  const event={currentTarget:{dataset:{index:0}}}
  await Promise.all([center.claim(event),center.claim(event)])
  assert.equal(claimed,1)
  assert.equal(center.data.rows[0].action,'已领取')
  center.goWallet()
  assert(route.endsWith('coupons/coupons'))
  await profile.onShow()
  assert.equal(profile.data.couponCount,1)
  fail=true
  await center.load()
  assert(center.data.failed)
  fail=false
  await center.load()
  assert(!center.data.failed)
  console.log('待缴统计、缴费跳转、领券资格、防重复领取、券包刷新、失败重试测试通过')
}
test().catch(e=>{console.error(e);process.exitCode=1})
