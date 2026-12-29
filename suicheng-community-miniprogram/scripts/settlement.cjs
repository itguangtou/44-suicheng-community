const assert = require('node:assert/strict')
const fs = require('node:fs')
const ts = require('typescript')
const store = {sessionVersion:1}
function load(file, dependencies = {}) {
  const exports = {}
  const source = fs.readFileSync('miniprogram/'+file+'.ts','utf8')
  const js = ts.transpileModule(source,{compilerOptions:{
    target:ts.ScriptTarget.ES2020,module:ts.ModuleKind.CommonJS,
  }}).outputText
  new Function('exports','require',js)(exports,key=>dependencies[key])
  return exports
}
const {model} = load('components/ui/settlement-center/model')
const branch = load('api/modules/branch',{'../../store/userStore':{userStore:store}})
branch.chooseBranch('123')
assert.equal(branch.forShop('/catalog/mine'),'/catalog/mine?branch=123')
store.sessionVersion++
assert.equal(branch.forShop('/catalog/mine'),'/catalog/mine')
const stores=[{id:1,thresholdFen:5000,bank:'建行',tail:'1234'}]
const batch={id:'open-1',shopId:'1',shop:'测试',rateBps:800,state:'open',amount:22000,commission:1760,
  lines:[2000,4400,7600,8000].map((amount,i)=>({amount,commission:amount*.08,due:true,date:'2026-10-0'+(4-i)}))}
const view=(...batches)=>model({stores,batches})
const result=view(batch)
assert.deepEqual([result.gross,result.cost,result.net,result.count],['220.00','17.60','202.40',4])
assert.equal(result.groups[0].rows[0].reason,'')
assert.equal(view(batch,{...batch,state:'pending',id:'S1'}).shops,1)
assert.equal(view({...batch,commission:null,rateBps:null}).net,'—')
assert.equal(view({...batch,blocked:true}).groups[0].rows[0].reason,'差评超时，暂缓结算')
const approved=view({...batch,state:'approved'})
assert.equal(approved.net,'0.00')
assert.equal(approved.approved,'202.40')
batch.lines.forEach(l=>l.due=false)
assert.equal(view(batch).groups[0].rows[0].reason,'未到结算日')
batch.lines[0].due=true
assert.equal(view(batch).groups[0].rows[0].reason,'未达起结金额')
console.log('跨会话门店清理、金额、周期、门槛、低分暂缓、复核状态与门店去重通过')

async function merchant() {
  const branches=[{id:'1',shop:'甲',current:true,payState:'simulated'},{id:'2',shop:'乙',payState:'verifying'}]
  const rows=[{id:'order1',state:'pending',amount:1200,amountText:'12.00',created:'2026-10-01'}]
  const deps={
    dayjs:{default:()=>({format:()=> '2026-10-01'})},
    '../../../api/modules/trade':{trade:{
      list:async()=>branch.currentBranch()==='1'?rows:[],
      act:async(scope,id,action)=>{
        assert.deepEqual([scope,id,action],['shop','order1','accept'])
        rows[0].state='accepted'
      },
    }},
    '../../../api/modules/operations':{
      settlement:{branches:async()=>branches,center:async()=>({stores,batches:[]})},
      operations:{reviews:async()=>[],visitRefunds:async()=>branch.currentBranch()==='1'?[{id:'V-1',amount:100,state:'refunding'}]:[]},
    },
    '../../../api/modules/branch':branch,
    '../../../store/communityStore':{yuan:v=>(v/100).toFixed(2)},
    '../../../components/ui/settlement-center/model':{model,rate:v=>String(v)},
  }
  let home
  const code=ts.transpileModule(fs.readFileSync('miniprogram/subpackages/merchant_pkg/home/home.ts','utf8'),{
    compilerOptions:{target:ts.ScriptTarget.ES2020,module:ts.ModuleKind.CommonJS},
  }).outputText
  new Function('exports','require','Page','wx',code)({},key=>deps[key],p=>{home=p},
    {showModal:async()=>({confirm:true}),showToast(){}})
  home.setData=data=>Object.assign(home.data,data)
  await home.onShow()
  assert.deepEqual(home.data.reminder,[])
  assert.equal(home.data.today,'12.00')
  assert.equal(home.data.refunds[0].yuan,'1.00')
  assert.equal(branch.currentShopName(),'甲')
  let opened=false
  home.selectComponent=id=>id==='#identities'&&{open(){opened=true}}
  home.switchIdentity()
  assert.equal(opened,true)
  assert.deepEqual(home.data.counts,[1,0,0,0])
  await home.accept({currentTarget:{dataset:{id:'order1'}}})
  assert.equal(home.data.active,1)
  assert.deepEqual(home.data.counts,[0,1,0,0])
  await home.changeShop({detail:{value:1}})
  assert.equal(home.data.shop.id,'2')
  assert.equal(home.data.reminder[1],'去验证')
  assert.equal(home.data.refunds.length,0)
  assert.equal(branch.currentShopName(),'乙')
  const requests=[]
  const mocks={'./branch':branch,'../request':{request:async args=>{requests.push(args.url);return []}}}
  const {trade}=load('api/modules/trade',mocks)
  const {catalog}=load('api/modules/catalog',mocks)
  const {operations,settlement}=load('api/modules/operations',mocks)
  await trade.list('shop')
  await catalog.mine()
  await settlement.center()
  await operations.reviews()
  await operations.reply('abc','感谢支持')
  assert.deepEqual(requests,['/trade/shop','/catalog/mine','/operations/shop/center','/operations/shop/reviews','/operations/shop/reviews/abc'].map(url=>url+'?branch=2'))
  await operations.visitRefunds()
  await operations.refundVisit('V-1')
  assert.equal(requests.pop(),'/operations/shop/visit-refunds/V-1?branch=2')
  assert.equal(requests.pop(),'/operations/shop/visit-refunds?branch=2')
  await trade.list('mine')
  assert.equal(requests.pop(),'/trade/mine')
  store.sessionVersion++
  assert.equal(branch.currentShopName(),'')
  assert.deepEqual(home.data.counts,[0,0,0,0])
  console.log('商家直接接单、状态流转与门店切换通过')
}
merchant().catch(err=>{console.error(err);process.exitCode=1})
