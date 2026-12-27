// 在 Node 中用本地数据验证物业入口、权限和实际页面跳转，不调用业务接口。
const assert = require('node:assert/strict')
const fs = require('node:fs')
const ts = require('typescript')
const base = 'miniprogram'
const admin = '/subpackages/admin_pkg/'
const user = {staffRole:'manager', staffPermissions:[]}
const overview = {pendingRepairs:1, pendingVerify:3, arbitrating:2, pendingSettleCount:1, settleShops:2, settleNet:12345, unpaidAmount:15500}
const routes = []
const deps = {
  '../store/userStore': {userStore:{userInfo:user, communityName:'测试小区'}},
  '../../../api/modules/auth': {authApi:{getMe:async () => user}},
  '../../../api/request': {request:async () => overview},
  '../../../utils/router': {navigateTo:url => routes.push(url)},
}
deps['../../../store/userStore'] = deps['../store/userStore']
function load(path) {
  let definition
  const register = d => { definition = d }
  const js = ts.transpileModule(fs.readFileSync(base + path + '.ts','utf8'), {
    compilerOptions:{target:ts.ScriptTarget.ES2020, module:ts.ModuleKind.CommonJS},
  }).outputText
  const exports = {}
  new Function('Page','Component','require','exports',js)(register,register,key => deps[key],exports)
  if (!definition) return exports
  return {...definition, setData(patch){ Object.assign(this.data,patch) }}
}
deps['../../../utils/staff'] = load('/utils/staff')
const home = load(admin+'home/home')
const bar = load('/components/ui/role-tabbar/role-tabbar')
const shop = load(admin+'shop/shop')
function tabs(role='admin') {
  bar.observers.role.call(bar,role)
  return bar.data.tabs.map(t => t.key)
}
async function test() {
  await home.refresh()
  assert.equal(home.data.settleText,'123.45')
  assert.equal(home.data.unpaidText,'155.00')
  assert.equal(home.data.todoSummary,'共 8 项待处理')
  assert.deepEqual(tabs(),['home','repairs','bills','shop'])
  assert.deepEqual(tabs('merchant'),['home','goods','settlement','reviews'])
  for (const item of [...home.data.todos,...home.data.quick]) {
    assert.ok(fs.existsSync(base+item.icon),item.icon)
    home.goTodo({currentTarget:{dataset:{url:item.url}}})
  }
  home.goElder()
  assert.deepEqual(routes, [
    'repairs/repairs','verify/verify','shop/shop?tab=orders&pending=1','shop/shop?tab=settle',
    'repairs/repairs','bills/bills','verify/verify','shop/shop','notices/notices',
    'marketing/marketing','elder/elder','shop/shop?tab=orders','shop/shop?tab=settle','shop/shop?tab=review','elder/elder',
  ].map(url => admin+url))
  for (const tab of ['settle','orders']) {
    shop.onLoad({tab})
    assert.equal(shop.data.active,tab)
  }
  user.staffRole='finance'
  user.staffPermissions=['bill','settle']
  await home.refresh()
  assert.deepEqual(tabs(),['home','bills','shop'])
  assert.deepEqual(home.data.todos.map(item => item.key),['settle'])
  assert.deepEqual(home.data.quick.map(item => item.permission),['bill','settle'])
  shop.onLoad({tab:'orders'})
  assert.equal(shop.data.active,'settle')
  user.staffRole=''
  await home.refresh()
  assert.equal(home.data.failed,true)
  let opened = false
  home.selectComponent = id => id === '#identities' && {open(){ opened=true }}
  home.switchIdentity()
  assert.equal(opened,true)
  console.log('物业工作台入口、岗位过滤、商城子页签、身份入口通过')
}
test().catch(err => { console.error(err); process.exitCode=1 })
