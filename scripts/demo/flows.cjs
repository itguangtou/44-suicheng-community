// 每次使用独立、短期、可回收的全角色批次。只允许本地演示实例。
const {call, login, base} = require('./check.cjs')
const assert = require('node:assert/strict')
const today = n => new Date(Date.now()+n*86400000+8*3600000).toISOString().slice(0,10)
const put = 'PUT'
async function main() {
  const admin=await login({name:'supervisor',password:process.env.SC_DEMO_OPERATOR_PASSWORD},'', 'ADMIN')
  const account=await call(admin.token,'/demo/accounts',{purpose:'internal', label:'跨端回归 '+today(0), days:1,roles:admin.choices.map(c=>c.key)})
  const sessions={}
  const q=(role,path,data,method)=>call(sessions[role],path,data,false,method)
  const deny=(role,path,data,method)=>call(sessions[role],path,data,true,method)
  let failures=0
  async function test(title,task) {
    try {await task();console.log('PASS',title)}
    catch(e) {failures++; console.error('FAIL',title,e.message.slice(0,180),e.stack.split('\n').find(l=>l.includes('flows.cjs:')))}
  }
  try {
    for(const c of admin.choices){
      const token=(await login(account,c.key,c.type)).token
      sessions[c.key]=token
      const info=await q(c.key,'/auth/me')
      assert.equal((info.mpUser||info.sysUser).id,c.principal)
    }
    console.log('PASS',admin.choices.length,'identities')
    await test('岗位、绑定和撤销',async()=>{
      const path='/repairs/desk'
      await q('field',path)
      await deny('unbound',path)
      const staff=(await q('manager','/sys/user/page')).records.find(r=>r.id===1005)
      const role=(await q('manager','/sys/role/list')).find(r=>r.roleCode===staff.roleCode)
      const perm=permKeys=>q('manager','/sys/role/perm',{communityId:1,roleCode:role.roleCode,permKeys},put)
      await perm('verify')
      await deny('field',path)
      await deny('repair',path)
      await perm(role.permKeys)
      await q('repair',path)
      await q('manager','/sys/user/1005/unbind/'+staff.bindingId,{})
      await deny('field',path)
      await q('manager','/sys/user/1005/wechat/900009',{})
      await q('field',path)
      await q('manager','/sys/user/1005/status',{status:'disabled'},put)
      await deny('repair',path)
      await deny('field',path)
      await q('manager','/sys/user/1005/status',{status:'enabled'},put)
      await q('field',path)
    })
    await test('跨小区、跨户及过期授权',async()=>{
      assert.deepEqual((await q('neighbor','/notices')).map(r=>r.title),['西苑通知'])
      assert(!(await q('owner','/notices')).some(r=>r.title==='西苑通知'))
      assert((await q('managerB','/fees/ledger')).every(r=>Number(r.houseId)===3101))
      assert((await q('other','/fees/mine')).every(r=>Number(r.houseId)===3002))
      await deny('other','/house-member/main/909007',{},put)
      await deny('neighbor','/house-member/main/909001',{},put)
      await deny('guest','/repairs/mine',{houseId:3001,area:'indoor',type:'水电',desc:'不允许跨户报修',expect:'2小时内上门'})
      await deny('managerB','/house-member/approve/4001',{},put)
      await q('manager','/house-member/approve/4001',{},put)
      await q('pending','/house-member/main/4001',{},put)
    })
    await test('地址增删改查与隐私',async()=>{
      const path='/address'
      const form={recipient:'联调用户',phone:'13800000001',detail:'联调小区一栋二层',tag:'家',primary:true}
      await q('owner',path,form)
      const address=(await q('owner',path)).find(a=>a.detail===form.detail)
      assert(address)
      await q('owner',path,{...address,detail:'联调小区三栋一层'})
      assert((await q('owner',path)).some(a=>a.id===address.id&&a.detail==='联调小区三栋一层'))
      await deny('manager',path)
      await deny('managerB',path)
      await deny('other',path+'/'+address.id,undefined,'DELETE')
      await q('owner',path+'/'+address.id,undefined,'DELETE')
      assert(!(await q('owner',path)).some(a=>a.id===address.id))
    })
    await test('公告发布、更新、已读、下架',async()=>{
      const path='/notices'
      const notice={title:'联调公告',type:'社区活动',content:'模拟检修',top:true}
      await q('staff',path,notice)
      const {id}=(await q('manager',path)).find(r=>r.title===notice.title)
      await q('manager',path,{...notice,id,title:'更新公告'})
      await q('owner',path+'/'+id+'/read',{})
      assert((await q('staff',path)).some(r=>r.title==='更新公告'&&r.read===1))
      await q('manager',path+'/'+id,undefined,'DELETE')
      assert(!(await q('owner',path)).some(r=>r.id===id))
      await deny('owner',path+'/'+id+'/read',{})
    })
    await test('账期校验、并发出账、用券并发支付和收据',async()=>{
      const path='/fees/issue'
      const b={cycle:today(0).slice(0,7),item:'回归用券',revision:0,amount:2000,houseIds:[3001],byArea:false}
      await deny('manager',path,{...b,cycle:'2026-13'})
      await deny('managerB',path,b)
      const {previewKey}=await q('finance',path,b)
      await Promise.allSettled([1,2].map(()=>q('finance',path+'?preview=false',{...b,previewKey})))
      const rows=(await q('owner','/fees/mine')).filter(r=>r.item===b.item)
      assert.equal(rows.length,1)
      const voucher=(await q('owner','/marketing/wallet')).find(r=>r.name==='物业演示券')
      const pay={ids:[rows[0].id],expectedAmount:1500,houseId:3001,voucherId:voucher.id}
      await deny('other','/fees/simulate',pay)
      const receipts=await Promise.all([1,2].map(()=>q('owner','/fees/simulate',pay)))
      assert(receipts[0].startsWith('SIM-'))
      assert.equal(receipts[0],receipts[1])
      const record=(await q('manager','/fees/ledger')).find(r=>r.id===rows[0].id)
      assert.equal(record.receiptAmount,1500)
      assert.equal(record.receiptNo,receipts[0])
      await deny('owner','/fees/simulate',{...pay,expectedAmount:2000})
    })
    await test('营销券审批、发放、库存和冒领',async()=>{
      const path='/marketing/vouchers'
      const data={name:'限领服务券',type:'service',amount:500,threshold:1000,total:1,validDays:7,perUser:1,desc:'联调',status:'pending'}
      await q('operator',path,data)
      const {id}=(await q('manager','/marketing/dashboard')).coupons.find(r=>r.name===data.name)
      const edit=path+'/'+id
      await deny('operator',edit,{action:'approve'},put)
      for(const action of ['approve','publish']) await q('manager',edit,{action},put)
      await q('owner',edit+'/claim?received=0',{})
      await deny('owner',edit+'/claim?received=0',{})
      await deny('other',edit+'/claim?received=0',{})
      assert.equal((await q('owner','/marketing/wallet')).filter(r=>r.name===data.name).length,1)
    })
    await test('门店隔离、暂停期间履约和跨店合付',async()=>{
      const products=await q('owner','/catalog/products')
      const a=products.find(r=>r.merchantId==='860001'&&r.stock>0)
      const b=products.find(r=>r.merchantId==='860002'&&r.stock>0)
      assert(a&&b)
      const cart={key:'demo_order_0001',items:[a,b].map(p=>({id:p.id,qty:1})),delivery:'pickup',phone:'13800000001',recipient:'演示',address:'门店自提',remark:'',amount:a.price+b.price}
      const id=await q('owner','/trade/checkout',cart)
      assert.equal(id,await q('owner','/trade/checkout',cart))
      for(let i=0;i<2;i++) await q('owner','/simulation/mall',{id,amount:cart.amount})
      const mine=(await q('owner','/trade/mine')).filter(r=>r.tradeId===id)
      assert.equal(mine.length,2)
      assert.equal(mine.reduce((s,v)=>s+v.amount,0),cart.amount)
      for(const role of ['shopA','shopB']) assert.equal((await q(role,'/trade/shop')).filter(r=>r.tradeId===id).length,1)
      const order=mine.find(r=>r.shopId==='860001')
      await deny('shopB','/trade/shop/'+order.id,{action:'accept'})
      await deny('shopB','/trade/shop?branch=860001')
      const pause='/operations/shops/860001/pause?paused='
      await q('manager',pause+'true',{},put)
      await deny('owner','/trade/checkout',{...cart,key:'demo_order_0002'})
      for(const action of ['accept','start','deliver']) await q('shopA','/trade/shop/'+order.id,{action,note:''})
      await q('owner','/trade/mine/'+order.id,{action:'confirm'})
      await q('manager',pause+'false',{},put)
      assert((await q('manager','/operations/orders')).some(r=>r.id===order.id&&r.state==='completed'))
    })
    await test('长者与家属代付上限、过期家属、停用和撤权',async()=>{
      const path='/care/consent/860001'
      const auth={scope:'booking_pay',enabled:true,delegate:900002,ceiling:10000}
      const booking={profileId:860001,itemId:860014,slot:today(2)+'T10:00:00',benefit:true,remark:'模拟预约'}
      const pack={booking,days:30,interval:7}
      await deny('elder',path,{...auth,delegate:900003},put)
      await deny('family','/care/packs/quote',pack)
      await q('manager','/care/items/860014/enabled?enabled=false',{},put)
      await deny('family','/care/visits',booking)
      await q('manager','/care/items/860014/enabled?enabled=true',{},put)
      await q('elder',path,{...auth,enabled:false},put)
      await deny('family','/care/visits',booking)
      await q('elder',path,auth,put)
      const id=await q('family','/care/visits',booking)
      await deny('family','/care/visits',booking)
      await deny('other','/care/visits/'+id)
      await q('family','/simulation/visit',{id,amount:8300,expectedShop:860001})
      assert((await q('manager','/care/desk')).some(r=>r.id===id))
      await q('elder',path,{...auth,enabled:false},put)
      await deny('family','/care/visits',{...booking,slot:today(3)+'T10:00:00'})
    })
    await test('月包报价、提交、模拟支付、PC回读',async()=>{
      const booking={profileId:860001,itemId:860013,slot:today(3)+'T12:00:00',benefit:true,remark:'模拟月包'}
      const pack={booking,days:30,interval:7}
      const quote=await q('elder','/care/packs/quote',pack)
      assert.equal(quote.count,5)
      await deny('elder','/care/packs',{...pack,total:quote.net-1})
      const id=await q('elder','/care/packs',{...pack,total:quote.net})
      await q('elder','/simulation/pack',{id,amount:quote.net,expectedShop:860002})
      const rows=await q('manager','/care/desk')
      assert(rows.some(r=>r.id===id))
      console.log('pack',quote.net,'fen')
    })
    await test('健康趋势、家属隐私',async()=>{
      const path='/care/readings/860001'
      await q('elder',path,{metric:'心率',value:81})
      for(const days of [7,30]) assert((await q('elder',path+'?days='+days)).some(r=>r.value===81))
      await deny('family',path+'?days=30')
      await deny('other',path+'?days=30')
    })
    if(failures) process.exitCode=1
  } finally {
    await call(admin.token,'/demo/accounts/'+account.name+'/disable',{})
    await call(admin.token,'/demo/logout',{})
  }
}
main().catch(e=>{console.error(e.message);process.exitCode=1})
