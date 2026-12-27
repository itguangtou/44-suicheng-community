// 运行真实首页、会话和请求模块，仅替换微信运行环境与响应。
const assert = require('node:assert/strict')
const ts = require('typescript')
const fs = require('node:fs')
const path = require('node:path')
const cache = new Map()
const storage = new Map()
const responses = {
  '/public/notices': [{id:'9',title:'开放日'}],
  '/public/catalog/products': [{id:'1',status:'on',cover:'https://example.com/a.jpg',price:100}],
  '/public/care/items': [{id:'2',name:'日常保洁',minutes:60,enabled:true,category:'保洁',price:200,serviceType:'NORMAL'}],
}
const calls = []
const wx = {
  getStorageSync:k=>storage.get(k),setStorageSync:(k,v)=>storage.set(k,v),removeStorageSync:k=>storage.delete(k),
  request(o) {
    const url = new URL(o.url).pathname.replace(/^\/api/,'')
    calls.push(url)
    assert.equal(o.method,'GET')
    assert.equal(o.header.Authorization,undefined)
    assert.equal(o.data.communityId,1)
    o.success({statusCode:200,data:{code:200,data:responses[url]}})
  },
}
let page
function load(file) {
  if (cache.has(file)) return cache.get(file)
  const exports = {}
  cache.set(file,exports)
  const js = ts.transpileModule(fs.readFileSync('miniprogram/'+file+'.ts','utf8'),{
    compilerOptions:{target:ts.ScriptTarget.ES2020,module:ts.ModuleKind.CommonJS,esModuleInterop:true},
  }).outputText
  new Function('exports','require','wx','Page',js)(exports,
    key=>key.startsWith('.') ? load(path.join(path.dirname(file),key)) : require(key),
    wx,p=>{page=p;p.setData=data=>Object.assign(p.data,data)})
  return exports
}
async function run(){
  cache.set('store/communityStore',{communityStore:{},yuan:n=>(n/100).toFixed(2)})
  load('pages/index/index')
  await page.onShow()
  await new Promise(resolve=>setImmediate(resolve))
  assert.deepEqual(calls.sort(),Object.keys(responses).sort())
  assert.equal(page.data.goods[0].id,'1')
  assert.equal(page.data.services[0].id,'2')
  assert.equal(page.data.notice.id,'9')
  assert.equal(page.data.showAuthModal,false)
  const {cartStore}=load('store/cartStore')
  const {userStore}=load('store/userStore')
  cartStore.setItems([{goodsId:'1',qty:2,checked:true}])
  userStore.setSession('test',{id:'12',communityId:1})
  assert.equal(cartStore.totalCount,2)
  userStore.logout()
  assert.equal(cartStore.totalCount,0)
  console.log('游客首页公开请求、内容展示、登录保留同小区购物车和退出清空测试通过')
}
run().catch(e=>{console.error(e);process.exitCode=1})
