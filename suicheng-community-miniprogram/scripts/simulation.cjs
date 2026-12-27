const fs = require('node:fs')
const ts = require('typescript')
const assert = require('node:assert/strict')

function load(name, dependencies, wx) {
  const output = {}
  const source = fs.readFileSync('miniprogram/' + name + '.ts', 'utf8')
  const js = ts.transpileModule(source, {
    compilerOptions: {target:ts.ScriptTarget.ES2020, module:ts.ModuleKind.CommonJS},
  }).outputText
  new Function('wx','require','exports','Page',js)(
    wx, name => dependencies[name], output, page => { output.page=page })
  return output
}

async function payments() {
  const userStore = {sessionVersion: 1}
  const requests = [], messages = [], modals = []
  let confirm = true, change = false
  const wx = {
    showModal: async modal => {
      modals.push(modal)
      if (change) userStore.sessionVersion++
      return {confirm}
    },
    showToast: toast => messages.push(toast.title),
  }
  const api = env => load('api/modules/simulation',{
    '../../config/env': { envConfig: {env} },
    '../../store/userStore': {userStore},
    '../request': {request: async req => {
      if(req.url.startsWith('/simulation/payee/')) return {id:'7',shop:'服务商甲'}
      requests.push(req)
      if (req.data.id==='fail') throw Error('订单状态变化')
      if (req.data.id==='switch') userStore.sessionVersion++
    }},
  },wx)
  for (const env of ['TEST','PROD']) await api(env).pay('mall','a',500,'商城')
  const {pay} = api('DEV')
  for(const amount of [-1, NaN, 0.1, 2**54]) await pay('mall','a',amount,'商城')
  assert.equal(modals.length,0)
  confirm=false
  await pay('mall','a',999,'取消')
  confirm=true
  change=true
  await pay('visit','b',999,'期间切换账号')
  change=false
  assert.equal(requests.length,0)
  for(const type of ['mall','visit','pack']) {
    await pay(type,'a',999,'测试')
    assert.deepEqual(requests.at(-1),{method:'POST',url:'/simulation/'+type,data:{id:'a',amount:999,...(type==='mall'?{}:{expectedShop:'7'})}})
    if(type!=='mall') assert.match(modals.at(-1).content,/服务商甲/)
    assert.equal(modals.at(-1).title,'模拟支付 ¥9.99')
  }
  await assert.rejects(pay('visit','fail',999,'错误'))
  await pay('pack','switch',999,'返回时已切换账号')
  assert.equal(messages.length,3)
}

async function attendance() {
  const submissions=[]
  let choice=1, confirm=false, count=0
  const wx = {
    showActionSheet: async ()=>({tapIndex:choice}),
    showModal: async ()=>({confirm}),
    getFuzzyLocation: args=>{
      count++
      args.success({latitude:42.123456,longitude:117.789122})
    },
  }
  const {page} = load('subpackages/admin_pkg/elder/elder',{
    '../../../store/userStore':{userStore:{demo:null}},
    '../../../api/modules/care':{care:{write:async (url,data)=>submissions.push({url,data})}},
    '../../../api/request':{},
  },wx)
  page.onShow=async ()=>{}
  const submit=()=>page.action({currentTarget:{dataset:{action:'start',id:'o'}}})
  await submit()
  assert.equal(submissions[0].data.note,'')
  choice=2
  await submit()
  assert.equal(count,0)
  assert.equal(submissions.length,1)
  confirm=true
  await submit()
  assert.equal(count,1)
  assert.equal(submissions[1].data.note,'大致位置（GCJ-02）42.123，117.789')
}

Promise.all([payments(),attendance()]).then(()=>console.log('模拟支付环境、金额、取消、切换账号与签到位置授权测试通过'))
  .catch(err=>{console.error(err);process.exitCode=1})
