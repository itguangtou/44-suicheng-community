// 离线验证消息分类、跳转和本机已读标记。
const assert = require('node:assert/strict')
const fs = require('node:fs')
const ts = require('typescript')
const base = 'miniprogram/subpackages/community_pkg/personalRecords/'
const user = { userInfo: { id:'a' }, token:'t', communityId:1 }
const storage = new Map()
let page, url
const paths = {fee:'feeRecord', shop:'merchant_pkg/home', repair:'community_pkg/repair', mall:'mall_pkg/trade',
  health:'elder_pkg/health', sos:'pages/service/service', notice:'noticeDetail', visit:'elder_pkg/records'}
const entries = Object.keys(paths).map(kind=>({kind, title:kind, ref:'1', stamp:'2026-12-27 10:00:00'}))
entries.push({...entries[1]})
const deps = {
  '../../../store/userStore':{ userStore:user },
  '../../../utils/storage':{ storage },
  '../../../api/request':{ request:async()=>entries },
  '../../../store/communityStore':{communityStore:{setServiceTab(...args){assert.deepEqual(args,['homeService',1,'1'])}}},
  '../../../utils/router':{ navigateTo:to=>{url=to}, switchTab:to=>{url=to} },
}
function load(name) {
  const out = {}
  const code = ts.transpileModule(fs.readFileSync(base+name+'.ts','utf8'),{
    compilerOptions:{target:ts.ScriptTarget.ES2020,module:ts.ModuleKind.CommonJS},
  }).outputText
  new Function('exports','require','Page',code)(out,key=>deps[key],p=>{
    page=p
    page.setData=data=>Object.assign(page.data,data)
  })
  return out
}
async function test() {
  deps['./inbox']=load('inbox')
  load('personalRecords')
  page.onLoad({kind:'inbox'})
  await page.load()
  assert.equal(page.data.unread,9)
  assert.equal(page.data.groups.length,7)
  for (const group of page.data.groups) {
    assert(fs.existsSync('miniprogram'+group.icon))
    page.openGroup({currentTarget:{dataset:{category:group.key}}})
    assert(url.endsWith('category='+group.key))
    page.onLoad({kind:'inbox',category:group.key})
    await page.load()
    page.data.messages.forEach((m,index)=>{
      page.openMessage({currentTarget:{dataset:{index}}})
      assert(url.includes(paths[m.title]))
    })
  }
  page.onLoad({kind:'inbox'})
  await page.load()
  assert.equal(page.data.unread,0)
  entries[0].stamp='2026-12-28 10:00:00'
  await page.load()
  assert.equal(page.data.unread,1)
  page.readAll()
  await page.load()
  assert.equal(page.data.unread,0)
  user.communityId=2
  await page.load()
  assert.equal(page.data.unread,9)
  page.readAll()
  user.userInfo.id='b'
  await page.load()
  assert.equal(page.data.unread,9)
  entries.length=0
  await page.load()
  assert.equal(page.data.groups.length,0)
  assert.equal(page.data.failed,false)
  console.log('消息分类、八类跳转、重复记录、更新后未读、全部已读、账号小区隔离和空列表通过')
}
test().catch(e=>{console.error(e);process.exitCode=1})
