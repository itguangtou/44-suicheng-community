// 隔离微信和网络，仅验证结算页面状态及提交参数。
const assert = require('node:assert/strict')
const fs = require('node:fs')
const ts = require('typescript')
const code = ts.transpileModule(fs.readFileSync('miniprogram/subpackages/mall_pkg/checkout/checkout.ts','utf8'), {
  compilerOptions: { target: ts.ScriptTarget.ES2020, module: ts.ModuleKind.CommonJS },
}).outputText
const userStore = { token:'a', communityId:1, userInfo:{id:'a',name:'本人',phone:'13800000001'} }
const a = {id:1,recipient:'家人',phone:'13800000002',detail:'东区',primary:true}
const b = {id:2,recipient:'朋友',phone:'13800000003',detail:'西区',primary:false}
let addresses = [b,a], open, fail = false, saving = 100
const requests = [], removed = [], storage = new Map()
const catalog = {rows:[{id:'1',merchantId:'11',price:900,stock:5},{id:'2',merchantId:'22',price:300,stock:4}],load:async()=>catalog.rows}
const trade = {
  rule: async()=>({shopId:'11',fee:200}),
  deliveries: async()=>[
    {shopId:'11',shop:'生鲜店',location:'东门1号',deliveryEnabled:true,pickupEnabled:true,fee:200,eta:'30分钟达'},
    {shopId:'22',shop:'便利店',location:'南门2号',deliveryEnabled:false,pickupEnabled:true,fee:0,eta:'2小时达'},
  ],
  offers: async()=>[{id:'offer',saving}],
  checkout: async data=>{requests.push(data); if(fail) throw Error(); return 'order'},
}
const communityStore = {
  cartDetailed:()=>[{goodsId:'1',qty:2,checked:true},{goodsId:'2',qty:1,checked:true}],
  setCartQty:id=>removed.push(id),
  coverOf:()=> '',
}
const deps = {trade:{trade},userStore:{userStore},personal:{personalApi:{addresses:async()=>addresses}},
  catalog:{catalog},storage:{storage},communityStore:{communityStore,yuan:n=>(n/100).toFixed(2)},
  router:{redirectTo:()=>{}},marketing:{marketing:{wallet:async()=>[150,250].map(amount=>({
    id:String(amount),amount,type:'mall',status:'usable',threshold:0,
  }))}}}
const tick = ()=>new Promise(resolve=>setImmediate(resolve))
async function start(goodsId='') {
  let page
  new Function('exports','require','wx','Page',code)({},key=>deps[key.split('/').pop()],
    {navigateTo:o=>{open=o}},p=>{page=p;p.setData=data=>Object.assign(p.data,data)})
  page.onLoad({goodsId})
  page.onShow()
  await tick()
  assert.equal(page.data.ready,true)
  return page
}
async function test(){
  let addressLoads = 0
  deps.personal.personalApi.addresses = async () => { addressLoads++; return addresses }
  let p=await start()
  assert.equal(p.data.addressRow,a)
  assert.equal(p.data.deliveryType,'mixed')
  assert.equal(p.data.hasDelivery,true)
  assert.equal(p.data.hasPickup,true)
  assert.equal(p.data.deliveryCount,1)
  assert.equal(p.data.rawPay,2050)
  assert.equal(p.data.shopTotals.length,2)
  assert.equal(p.data.shopTotals[0].mode,'delivery')
  assert.equal(p.data.shopTotals[1].mode,'pickup')
  assert.equal(p.data.shopTotals[1].location,'南门2号')
  // 不可配送店铺强切 delivery 被忽略
  p.chooseShopDelivery({currentTarget:{dataset:{shop:'22',type:'delivery'}}})
  assert.equal(p.data.shopTotals[1].mode,'pickup')
  // 可切换店铺单独切到自提后再切回配送
  p.chooseShopDelivery({currentTarget:{dataset:{shop:'11',type:'pickup'}}})
  assert.equal(p.data.hasDelivery,false)
  assert.equal(p.data.deliveryType,'pickup')
  assert.equal(p.data.deliveryFee,'0.00')
  p.chooseShopDelivery({currentTarget:{dataset:{shop:'11',type:'delivery'}}})
  assert.equal(p.data.deliveryType,'mixed')
  assert.equal(p.data.deliveryFee,'2.00')
  p.chooseAddress()
  open.events.address(b)
  p.onShow()
  await tick()
  assert.equal(p.data.addressRow,b)
  const loadsBeforeVoucher = addressLoads
  p.onRemark({detail:{value:'少盐'}})
  p.openVouchers()
  assert.match(open.url,/voucherSelect/)
  const listeners = {...open.events}
  const channel = {on:(k,f)=>{listeners[k]=f},emit:(k,v)=>listeners[k](v)}
  const picker = ts.transpileModule(fs.readFileSync('miniprogram'+open.url+'.ts','utf8'), {
    compilerOptions: {target:ts.ScriptTarget.ES2020,module:ts.ModuleKind.CommonJS},
  }).outputText
  let page
  new Function('exports','require','wx','Page',picker)({},()=>deps.communityStore,{navigateBack(){}},view=>{
    page=view
    view.getOpenerEventChannel=()=>channel
    view.setData=data=>Object.assign(view.data,data)
  })
  page.onLoad()
  open.success({eventChannel:channel})
  assert.equal(page.data.selected,'250')
  page.select('150')
  assert.equal(page.data.saving,'1.50')
  assert.equal(p.data.rawPay,2050)
  // 直接返回不点确定：原金额、已选券、地址、备注均保持不变，且不重复拉取地址
  p.onShow()
  await tick()
  assert.equal(p.data.rawPay,2050)
  assert.equal(p.data.voucherId,'250')
  assert.equal(p.data.addressRow,b)
  assert.equal(p.data.remark,'少盐')
  assert.equal(addressLoads,loadsBeforeVoucher)
  // 点确定后更新跨店分摊金额，且返回结算页仍保留地址与备注
  page.confirm()
  p.onShow()
  await tick()
  assert.equal(p.data.rawPay,2150)
  assert.equal(p.data.shopTotals.reduce((sum,s)=>sum+Math.round(Number(s.amount)*100),0),2150)
  assert.match(page.data.available[0].amount,/2.50/)
  page.switchList({currentTarget:{dataset:{tab:'blocked'}}})
  assert.equal(page.data.showBlocked,true)
  page.switchList({currentTarget:{dataset:{tab:'available'}}})
  assert.equal(p.data.remark,'少盐')
  assert.equal(p.data.addressRow,b)
  assert.equal(addressLoads,loadsBeforeVoucher)
  page.select('')
  page.confirm()
  assert.equal(p.data.rawPay,2300)
  fail=true
  await p.pay()
  assert.equal(removed.length,0)
  fail=false
  await Promise.all([p.pay(),p.pay()])
  assert.equal(requests.length,2)
  assert.deepEqual(requests[0],requests[1])
  assert.equal(requests[1].address,b.detail)
  assert.equal(requests[1].phone,b.phone)
  assert.equal(requests[1].delivery,'mixed')
  assert.deepEqual(requests[1].shopDeliveries,{'11':'delivery','22':'pickup'})
  assert.deepEqual(removed,['1','2'])
  addresses=[{...a,primary:false},b]
  p=await start('1')
  assert.equal(p.data.addressRow,b)
  addresses=[addresses[0]]
  await p.loadAddresses()
  assert.equal(p.data.addressRow.id,1)
  addresses=[]
  await p.loadAddresses()
  await p.pay()
  assert.equal(requests.length,2)
  p.chooseDelivery({currentTarget:{dataset:{type:'pickup'}}})
  assert.equal(p.data.deliveryFee,'0.00')
  assert.equal(p.data.pickup.phone,userStore.userInfo.phone)
  p.editPickup()
  p.chooseContact()
  open.events.address(a)
  p.savePickup()
  await p.pay()
  assert.equal(requests[2].address,'')
  assert.equal(requests[2].phone,a.phone)
  assert.deepEqual(requests[2].items,[{id:'1',qty:1}])
  assert.equal(removed.length,2)
  saving=260
  p=await start('2')
  assert.equal(p.data.pickup.phone,a.phone)
  assert.equal(p.data.deliveryType,'pickup')
  assert.equal(p.data.promoIndex,1)
  assert.equal(p.data.voucherId,'')
  userStore.userInfo={id:'b',name:'新账号',phone:''}
  p.onShow()
  await tick()
  assert.equal(p.data.pickup.phone,'')
  await p.pay()
  assert.equal(p.data.editing,true)
  assert.equal(requests.length,3)
  console.log('地址优先级、联系人隔离、直接购买、优惠互斥、运费及重试通过')
}
test().catch(e=>{console.error(e); process.exitCode=1})
