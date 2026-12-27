// 离线验证订单入口、两层筛选、分页、迟到响应和详情跳转。
const fs = require('node:fs')
const assert = require('node:assert/strict')
const ts = require('typescript')
let page, path
const pending = []
const wx = {getWindowInfo:()=>({statusBarHeight:20}),pageScrollTo(){}}
function load(file,deps) {
  const code = ts.transpileModule(fs.readFileSync('miniprogram/'+file+'.ts','utf8'), {
    compilerOptions:{target:ts.ScriptTarget.ES2020,module:ts.ModuleKind.CommonJS},
  }).outputText
  const exports = {}
  new Function('exports','require','wx','Page',code)(exports,key=>deps[key],wx,p=>{
    page=p
    page.setData=data=>Object.assign(page.data,data)
  })
  return exports
}
const api=load('api/modules/orderCenter',{
  '../request':{request:args=>new Promise(resolve=>pending.push({args,resolve})),resolveMediaUrl:s=>s},
  './trade':{labels:{pending:'待接单'}},
})
load('subpackages/mall_pkg/orders/orders',{
  '../../../api/modules/orderCenter':api,
  '../../../utils/router':{navigateTo:url=>{path=url}},
  '../../../store/userStore':{userStore:{token:'local'}},
})
const tap=key=>({currentTarget:{dataset:{key}}})
const row=(module,id)=>({module,id,tradeId:'trade',state:'pending',amount:100,benefit:0,lines:[{name:'测试',qty:1}]})
async function test() {
  page.onLoad({filter:'confirm'})
  const first=page.onShow()
  assert.deepEqual(pending[0].args.data,{module:'all',filter:'confirm',page:1})
  const second=page.chooseModule(tap('elder'))
  assert.equal(page.data.active,'all')
  assert.ok(page.data.filters.some(f=>f.key==='inspect'))
  pending[1].resolve({rows:[row('elder','A')],more:true})
  await second
  pending[0].resolve({rows:[row('mall','B')],more:false})
  await first
  assert.equal(page.data.rows[0].label,'待派单')
  assert.ok(page.data.rows[0].url.endsWith('records?id=A'))
  const next=page.onReachBottom()
  assert.equal(pending[2].args.data.page,2)
  pending[2].resolve({rows:[row('elder','A'),row('elder','C')],more:false})
  await next
  assert.equal(page.data.rows.length,2)
  const mall=page.chooseModule(tap('mall'))
  pending[3].resolve({rows:[],more:false})
  await mall
  assert.ok(!page.data.filters.some(f=>f.key==='inspect'))
  const filter=page.chooseFilter(tap('pending'))
  assert.deepEqual(pending[4].args.data,{module:'mall',filter:'pending',page:1})
  pending[4].resolve({rows:[row('mall','D')],more:false})
  await filter
  assert.equal(page.data.rows[0].label,'待接单')
  page.open({currentTarget:{dataset:page.data.rows[0]}})
  assert.ok(path.endsWith('trade?id=trade'))
  const fee=page.chooseModule(tap('fee'))
  assert.deepEqual(page.data.filters.map(f=>f.name),['全部','待缴费','已缴费'])
  const bill={houseId:'A',cycleText:'2026-10',billId:'1',item:'物业费',room:'101',cycle:'2026-10',amount:250}
  pending[5].resolve({rows:[{module:'fee',id:'1',state:'completed',amount:250,benefit:0,lines:[],bills:[bill]}],more:false})
  await fee
  assert.equal(page.data.rows[0].label,'已缴费')
  assert.ok(page.data.rows[0].url.endsWith('feeRecord?bill=1'))
  let toast=''
  wx.showToast=({title})=>{toast=title}
  wx.switchTab=({url})=>{path=url}
  const userStore={token:'session'}
  const communityStore={setServiceTab(t){this.serviceTab=t}}
  const nav=load('utils/feeNavigation',{'../store/userStore':{userStore},'../store/communityStore':{communityStore}})
  const yuan=n=>(n/100).toFixed(2)
  const bills=[{...bill,id:'1',receiptNo:'R',status:'paid'},{...bill,id:'2',receiptNo:'R',status:'paid'},
    {...bill,id:'3',status:'unpaid'}]
  const fees={review:async(house,ids)=>bills.filter(b=>b.houseId===house && ids.includes(b.id)),mine:async()=>bills.slice(),homes:async()=>[{id:'A',room:'101'},{id:'B',room:'102'}]}
  load('subpackages/community_pkg/feeRecord/feeRecord',{
    '../../../utils/media':{resolveMediaUrl:s=>s},
    '../../../utils/feeNavigation':nav,'../../../api/modules/fees':{fees},'../../../store/communityStore':{yuan},
  })
  page.onLoad({bill:'1',receipt:'1'})
  await page.onShow()
  assert.equal(page.data.total,'5.00')
  assert.equal(page.data.details.length,2)
  page.onLoad({bill:'3'})
  await page.onShow()
  page.pay()
  assert.equal(path,'/pages/service/service')
  assert.equal(communityStore.serviceTab,'fee')
  const groups=load('utils/feeGroups',{'../store/communityStore':{yuan}})
  load('pages/service/service',{
    '../../utils/media':{resolveMediaUrl:s=>s},
    '../../api/modules/marketing':{marketing:{wallet:async()=>[{id:'8',name:'折抵',type:'fee',threshold:700,amount:100,status:'usable'}]}},
    '../../config/env':{envConfig:{env:'DEV'}},
    '../../utils/feeGroups':groups,
    '../../utils/residence':{myResidence:async()=>({localMain:{id:'B'}})},
    '../../api/modules/fees':{fees},'../../utils/feeNavigation':nav,'../../store/communityStore':{yuan},
    '../../store/userStore':{userStore},
  })
  page.setData({tab:'fee'})
  await page.loadFees()
  assert.deepEqual(page.data.checked,['3'])
  assert.equal(page.data.months[0].lines[0].id,'3')
  assert.equal(page.data.checkedTotal,'2.50')
  assert.equal(nav.takeBill(),undefined)
  bills.push({...bill,id:'4',status:'unpaid',cycleText:'2026-09'},
    {...bill,id:'5',status:'unpaid',houseId:'B',amount:850},
    {...bill,id:'6',status:'unpaid',cycleText:'2026-09'})
  await page.loadFees()
  const toggle=dataset=>page.toggleBill({currentTarget:{dataset}})
  assert.deepEqual(page.data.checked,['3'])
  toggle({id:'3'})
  toggle({cycle:'2026-09'})
  assert.deepEqual(page.data.checked,['4','6'])
  toggle({})
  assert.equal(page.data.checkedTotal,'7.50')
  assert.equal(page.data.allChecked,true)
  await page.openPay()
  assert.equal(page.data.showPay,true)
  assert.equal(page.data.payStage,'cashier')
  assert.equal(page.data.payIds.length,3)
  page.chooseFeeVoucher({detail:{value:'1'}})
  assert.equal(page.data.paymentText,'6.50')
  page.chooseFeeVoucher({detail:{value:'0'}})
  assert.equal(page.data.paymentText,'7.50')
  page.switchFeeHouse({detail:{value:'1'}})
  assert.equal(page.data.checkedTotal,'0.00')
  assert.equal(page.data.showPay,false)
  assert.equal(page.data.unpaidTotal,'8.50')
  toggle({id:'3'})
  assert.equal(page.data.checked.length,0)
  page.switchFeeHouse({detail:{value:'0'}})
  nav.goToBill({houseId:'A',count:3,total:'7.50'})
  await page.loadFees()
  assert.deepEqual(page.data.checked,['3','4','6'])
  assert.equal(page.data.checkedTotal,'7.50')
  toggle({id:'4'})
  await page.loadFees()
  assert.deepEqual(page.data.checked,['3','6'])
  nav.goToBill({houseId:'A',count:3,total:'7.00'})
  await page.loadFees()
  assert.deepEqual(page.data.checked,[])
  assert.ok(toast.includes('账单有变动'))
  nav.goToBill()
  await page.loadFees()
  assert.equal(page.data.feeHouseId,'B')
  const grouped=groups.feeGroups(bills,'A',false,['1','5'],new Date(2026,8,1))
  assert.equal(grouped.currentTotal,'5.00')
  assert.equal(grouped.futureTotal,'2.50')
  assert.equal(grouped.checkedTotal,'0.00')
  toggle({id:'5'})
  bills.find(b=>b.id==='5').amount=1000
  fees.review=async()=>[{...bills.find(b=>b.id==='5'),amount:1200}]
  await page.openPay()
  assert.equal(page.data.showPay,false)
  assert.equal(page.data.checked.length,0)
  assert.ok(toast.includes('账单有变动'))
  for(const id of ['1','missing']){
    toast=''
    nav.goToBill(id)
    await page.loadFees()
    assert.deepEqual(page.data.checked,[])
    assert.ok(toast.includes('账单已缴清或房屋绑定已变更'))
  }
  const pendingA = bills.filter(b=>b.houseId==='A' && b.status==='unpaid')
  pendingA.forEach((b,i)=>{ b.amount=[1100,1200,22400][i] })
  nav.goToBill({houseId:'A',count:3,total:'247.00'})
  await page.loadFees()
  assert.equal(page.data.checkedTotal,'247.00')
  assert.equal(page.data.allChecked,true)
  page.switchTab({currentTarget:{dataset:{tab:'fee'}}})
  assert.equal(page.data.checkedTotal,'247.00')
  delete page.feeRows
  delete page.feeVersion
  await toggle({id:'3'})
  assert.equal(page.data.checkedTotal,'236.00')
  assert.deepEqual(page.data.checked,['4','6'])
  assert.equal(page.data.unpaidCount,3)
  page.feeRows=[]
  await toggle({})
  assert.equal(page.data.checkedTotal,'247.00')
  delete page.feeRows
  fees.review=async(house,ids)=>bills.filter(b=>b.houseId===house && ids.includes(b.id))
  await page.openPay()
  assert.equal(page.data.showPay,true)
  assert.equal(page.data.payStage,'cashier')
  assert.equal(page.data.payIds.length,3)
  page.chooseFeeVoucher({detail:{value:'1'}})
  assert.equal(page.data.paymentText,'246.00')
  page.chooseFeeVoucher({detail:{value:'0'}})
  assert.equal(page.data.paymentText,'247.00')
  assert.equal(page.data.payAmount,24700)
  page.closePay()
  assert.equal(page.data.showPay,false)
  assert.equal(page.data.checkedTotal,'247.00')
  page.data.simulateFees=false
  let message=''
  wx.showModal=options=>{message=options.title}
  await page.openPay()
  assert.equal(page.data.showPay,false)
  assert.equal(message,'暂未开通线上缴费')
  page.data.simulateFees=true
  delete page.feeRows
  pendingA[0].amount += 100
  pendingA[1].amount -= 100
  await toggle({})
  assert.deepEqual(page.data.checked,['6'])
  assert.ok(toast.includes('账单已刷新'))
  assert.equal(page.data.checkedTotal,'224.00')
  nav.goToBill('3')
  userStore.token='another'
  assert.equal(nav.takeBill(),undefined)
  console.log('订单中心、合并收据、选中账单、失效账单及切换账号回归通过')
}
test().catch(error=>{console.error(error);process.exitCode=1})
