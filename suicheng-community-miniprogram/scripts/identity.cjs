const assert = require('node:assert/strict')
const ts = require('typescript')
const fs = require('node:fs')
const source = fs.readFileSync('miniprogram/components/ui/identity-sheet/identity-sheet.ts', 'utf8')
const js = ts.transpileModule(source, { compilerOptions: {
  target: ts.ScriptTarget.ES2020, module: ts.ModuleKind.CommonJS,
} }).outputText
let definition, status = 'pending', offline = false
const user = {id:'5', role:'owner', name:'住户', communityName:'测试小区'}
const store = {userInfo:user, sessionVersion:1}
const deps = {
  '../../../api/modules/auth': {authApi:{getMe:async () => {
    if (offline) throw Error()
    return user
  }}},
  '../../../store/userStore': {userStore:store},
  '../../../api/modules/operations': {settlement:{branches:async () => status==='approved'?[{current:false, shop:'测试门店'}]:[]}},
}
const calls = []
const wx = Object.fromEntries(['navigateTo','redirectTo','switchTab'].map(k => [k, o => calls.push([k,o.url])]))
new Function('Component','wx','require','exports',js)(d => {definition=d},wx,key=>deps[key],{})
const sheet = {
  ...definition.methods, data:{...definition.data}, properties:{current:'owner'},
  setData(patch){Object.assign(this.data,patch)}, triggerEvent(){},
}
function select(key) {sheet.choose({currentTarget:{dataset:{key}}})}
async function run() {
  await sheet.open()
  assert.equal(sheet.data.shop,'')
  assert.equal(sheet.data.property,'')
  select('owner')
  assert.equal(calls.length,0)
  user.staffRole='repair';user.staffLabel='工程主管'
  status='approved'
  await sheet.open()
  assert.equal(sheet.data.shop,'测试门店')
  assert.equal(sheet.data.property,'工程主管')
  select('merchant')
  sheet.properties.current='merchant'
  await sheet.open()
  select('admin')
  sheet.properties.current='admin'
  user.staffRole='';user.staffLabel=''
  status='rejected'
  await sheet.open()
  assert.equal(sheet.data.property,'')
  assert.equal(sheet.data.shop,'')
  offline=true
  await sheet.open()
  assert(sheet.data.failed)
  select('owner')
  assert.deepEqual(calls, [
    ['navigateTo','/subpackages/merchant_pkg/home/home'],
    ['redirectTo','/subpackages/admin_pkg/home/home'],
    ['switchTab','/pages/profile/profile'],
  ])
  assert.equal(sheet.data.visible,false)
  console.log('身份过滤、授权撤回、三端切换和离线返回通过')
}
run().catch(e => {console.error(e);process.exitCode=1})
