// 离线交互回归，不访问本地开发库。
const assert = require('node:assert/strict')
const fs = require('node:fs')
const ts = require('typescript')
let page, options, confirm = false, calls = 0, path = '', payload, modal
const stack = [{}]
const wx = { showModal: async args => { modal = args; return { confirm } } }
const care = {
  bookingOptions: async () => options,
  write: async (route, data) => { assert.equal(route, 'visits'); payload = data },
}
const router = { navigateTo(url) { path = url }, redirectTo(url) { path = url } }
function load(file, deps) {
  const code = ts.transpileModule(fs.readFileSync('miniprogram/' + file + '.ts', 'utf8'), {
    compilerOptions: { target: ts.ScriptTarget.ES2020, module: ts.ModuleKind.CommonJS, esModuleInterop: true },
  }).outputText
  const out = {}
  new Function('exports', 'require', 'wx', 'Page', 'getCurrentPages', code)(
    out, key => key === 'dayjs' ? require('dayjs') : deps[key], wx,
    p => { page = p; page.setData = data => Object.assign(page.data, data) }, () => stack)
  return out
}
async function test() {
  const helper = load('utils/elderBooking', {
    '../api/modules/care': { care }, './router': router, './hotline': { callService: async () => { calls++ } },
  })
  options = { recipients: [], reason: 'profile' }
  await helper.openElderBooking('7')
  assert.equal(path, '')
  assert.equal(calls, 0)
  assert.equal(modal.confirmText, '联系物业')
  confirm = true
  await helper.openElderBooking('7')
  assert.equal(calls, 1)
  assert.equal(path, '')
  options = {
    item: { id: '7', serviceType: 'ELDER', category: '助洁', name: '助洁服务', price: 8800, extras:[{name:'清洁剂',price:120}] },
    recipients: [
      { id: '1', name: '甲', self: true, room: '101', subsidy: 2000 },
      { id: '2', name: '乙', self: false, room: '102', subsidy: 0 },
    ],
    reason: '', hours: ['09:00','14:00'],
  }
  await helper.openElderBooking('7')
  assert.ok(path.endsWith('/booking/booking?id=7'))
  load('subpackages/elder_pkg/booking/booking', {
    '../../../api/modules/care': { care }, '../../../utils/router': router,
    '../../../utils/elderBooking': helper,
    '../../../store/userStore': {userStore:{userInfo:{name:'测试',phone:'13800000000'}}},
    '../../../utils/media': {resolveMediaUrl:()=>''},
    '../../../api/modules/marketing': {marketing:{wallet:async()=>[
      {id:'9',type:'service',status:'usable',threshold:5000,amount:500,name:'服务'},
      {id:'10',type:'mall',status:'usable',threshold:0,amount:500,name:'商城'},
    ]}},
    '../../../utils/serviceCover': { serviceCover: () => 'cover', elderCards: [] },
  })
  await page.onLoad({ id: '7' })
  const detail = value => ({ detail: { value } })
  assert.equal(page.data.payable, '68.00')
  page.extra({...detail(true),currentTarget:{dataset:{index:0}}})
  assert.equal(page.data.payable, '69.20')
  page.benefit(detail(false))
  assert.equal(page.data.payable, '89.20')
  page.extra({...detail(false),currentTarget:{dataset:{index:0}}})
  assert.equal(page.data.payable, '88.00')
  page.note(detail('个人备注'))
  page.profileChange(detail(1))
  assert.equal(page.data.note, '')
  assert.equal(page.data.profile.room, '102')
  await page.submit()
  assert.equal(payload, undefined)
  const select = () => page.chooseHour({ currentTarget: { dataset: { hour: '09:00' } } })
  select()
  await page.dateChange(detail('2030-05-10'))
  assert.equal(page.data.hour, '')
  select()
  confirm = false
  await page.submit()
  assert.equal(payload, undefined)
  confirm = true
  await page.submit()
  assert.equal(payload.profileId, '2')
  assert.equal(payload.slot, '2030-05-10T09:00:00')
  assert.equal(payload.expectedPayable, 8800)
  assert.ok(path.endsWith('orders?module=elder'))
  options.item.serviceType='NORMAL'
  options.recipients=[{id:'8',room:'201',subsidy:0}]
  page.setData({profile:null})
  await page.onLoad({id:'7',normal:'1'})
  assert.equal(page.data.coupons.length,1)
  page.couponChange(detail(1))
  select()
  await page.submit()
  assert.equal(payload.houseId,'8')
  assert.equal(payload.voucherId,'9')
  assert.equal(payload.expectedPayable,8300)
  assert.equal(payload.profileId,undefined)
  assert.equal(payload.benefit,false)
  assert.ok(path.endsWith('orders?module=normal'))
  care.visits = async () => [
    {id:'a', serviceType:'NORMAL', state:'assigned'},
    {id:'b', serviceType:'ELDER', state:'pending', profileId:'2'},
    {id:'c', serviceType:'ELDER', state:'completed', profileId:'3'},
  ]
  load('subpackages/elder_pkg/records/records', {
    '../../../api/modules/simulation': {simulation: true},
    '../../../api/modules/care': {care}, '../../../utils/router': router,
  })
  page.onLoad({all:'1'})
  await page.onShow()
  const ids = () => page.data.rows.map(row => row.id).join('')
  const tap = index => ({currentTarget:{dataset:{index}}})
  assert.equal(ids(),'abc')
  page.chooseStatus(tap(2))
  assert.equal(ids(),'ab')
  page.chooseGroup(tap(2))
  assert.equal(ids(),'b')
  page.chooseGroup(tap(1))
  assert.equal(ids(),'a')
  page.chooseStatus(tap(0))
  page.chooseGroup(tap(0))
  page.onLoad({profile:'2'})
  await page.onShow()
  assert.equal(ids(),'b')
  let pressure
  const health={
    profiles:async()=>[{id:'1',userId:'1',collect:true}],
    grants:async()=>[],plans:async()=>[],readings:async()=>[],
    baths:async()=>[{id:'B',name:'助浴',scheduled:'2026-12-21 11:00:00',status:'serving'}],
    write:async(path,data,method)=>{pressure={path,data,method}},
  }
  load('subpackages/elder_pkg/health/health',{
    '../../../api/modules/care':{care:health},
    '../../../store/userStore':{userStore:{userInfo:{id:'1'}}},
  })
  page.onLoad({id:'1'})
  await page.load()
  assert.deepEqual(page.data.baths.map(b=>b.phase),['浴前','浴后'])
  page.selectBath(detail(1))
  page.setData({systolic:'126',diastolic:'82'})
  confirm=false
  await page.recordBath()
  assert.equal(pressure,undefined)
  confirm=true
  await page.recordBath()
  assert.deepEqual(pressure,{path:'baths/1',method:'POST',data:{visit:'B',phase:'浴后',systolic:126,diastolic:82}})
  assert.equal(page.data.systolic,'')
  page.onHide()
  assert.deepEqual(page.data.baths,[])
  console.log('助浴阶段选择、二次确认和健康记录清理通过')
  console.log('统一预约列表、跨分类状态筛选与长者记录测试通过')
  console.log('便民房屋、用券与预约测试通过')
  console.log('养老预约弹窗、权限入口、服务对象、补贴、日期、时段、取消与提交模拟测试通过')
}
test().catch(e => { console.error(e); process.exitCode = 1 })
