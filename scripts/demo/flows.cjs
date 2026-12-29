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
      await deny('managerB','/house/3001')
      await deny('managerB','/house-member/4001/logs')
      for (const path of ['/house-member/page','/house/page']) {
        const rows=await q('managerB',path+'?communityId=1')
        assert(rows.records.length>0 && rows.records.every(r=>Number(r.communityId)===2))
      }
      for(const id of [909008,909001]) {
        await q('owner','/house-member/main/'+id,{},put)
        assert.equal(Number((await q('owner','/house-member/my')).find(r=>r.isMain).id),id)
      }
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
      // 同一业主有两个有效房号，重复阅读不能重复计户。
      await q('owner',path+'/'+id+'/read',{})
      await q('owner',path+'/'+id+'/read',{})
      assert((await q('staff',path)).some(r=>r.title==='更新公告'&&r.read===2))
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
      const issued=await Promise.allSettled([1,2].map(()=>q('finance',path+'?preview=false',{...b,previewKey})))
      assert.equal(issued.filter(r=>r.status==='fulfilled' && r.value.added===1).length,1)
      for(const r of issued) if (r.status==='rejected') assert.match(r.reason.message,/400|409/)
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
      const property=(await q('finance','/simulation/property')).filter(r=>r.reference===receipts[0])
      assert.equal(property.length,1)
      assert.equal(property[0].amount,1500)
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
      const credits=await q('finance','/simulation/accounts')
      for(const r of mine) {
        const matched=credits.filter(c=>c.reference===r.id&&c.account.endsWith('#'+r.shopId))
        assert.equal(matched.length,1)
        assert.equal(matched[0].amount,r.amount)
      }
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
      assert((await q('finance','/simulation/accounts')).some(c=>c.reference===id&&c.amount===8300&&c.account.endsWith('#860001')))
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
    await test('资料更新、个人数据隔离、月报范围',async()=>{
      await q('owner','/user/profile',{nickname:'联调业主'},put)
      assert.equal((await q('owner','/auth/me')).mpUser.nickname,'联调业主')
      await deny('owner','/user/profile',{communityId:2},put)
      await deny('manager','/inbox')
      await deny('finance','/user/profile',{nickname:'不可修改'},put)
      for(const months of [1,3,12]) {
        const data=await q('manager','/overview/monthly?end='+today(0).slice(0,7)+'&months='+months)
        assert.equal(data.length,months)
      }
    })
    await test('预置样图、入驻驳回、重报和审核',async()=>{
      const media=new FormData()
      const sample=await fetch('http://127.0.0.1:18136/api/uploads/banners/banner_market.jpg')
      assert(sample.ok)
      media.append('file',await sample.blob(),'sample.jpg')
      const upload=await fetch(base+'/common/upload',{method:'POST',body:media,headers:{Authorization:'Bearer '+sessions.applicant}})
      const reply=await upload.json()
      assert.equal(reply.code,200)
      const path='/merchant/application'
      const d={shop:'联调小店',contact:'演示人',phone:'13800000008',location:'演示小区',agreed:true,license:reply.data.url,category:'生鲜'}
      await q('applicant',path,d)
      const {id}=await q('applicant',path)
      const review=path+'s/'+id
      await deny('managerB',review,{approve:true},put)
      await q('manager',review,{approve:false,reason:'请确认门店名'},put)
      assert.equal((await q('applicant',path)).status,'rejected')
      await q('applicant',path,{...d,shop:'联调水果店'})
      await q('manager',review,{approve:true,reason:''},put)
      assert.equal((await q('applicant',path)).status,'approved')
    })
    await test('长者等级、跨月补贴限额与家属回读',async()=>{
      const p=(await q('elder','/care/mine'))[0]
      await q('manager','/care/profiles',{...p,ability:'半失能',monthLimit:600,visitLimit:500})
      assert.equal((await q('family','/care/mine'))[0].ability,'半失能')
      const first=today(1).slice(0,7)
      const next=new Date(first+'-01T00:00:00Z')
      next.setUTCMonth(next.getUTCMonth()+1)
      next.setUTCDate(next.getUTCDate()-1)
      const slot=next.toISOString().slice(0,10)+'T16:00:00'
      const quote=await q('elder','/care/packs/quote',{booking:{profileId:860001,itemId:860013,slot,benefit:true},days:7,interval:1})
      assert.equal(quote.amounts.length,7)
      assert(quote.amounts.slice(1).reduce((a,b)=>a+b,0)>=6*1500-600)
    })
    await test('结算门槛及到期单复核',async()=>{
      const path='/operations/settlements'
      const set=thresholdFen=>q('manager','/operations/contract',{shopId:860002,rateBps:500,thresholdFen,feeIncluded:false},put)
      await set(10000000)
      await deny('manager',path+'/860002',{})
      await set(1)
      await q('manager',path+'/860002',{})
      const pending=(await q('finance',path)).find(r=>r.shop==='老陈家常菜'&&r.state==='pending')
      assert(pending && pending.amount>0)
      await q('finance',path+'/'+pending.id,{},put)
      assert((await q('shopB','/operations/shop/settlements')).some(r=>r.id===pending.id&&r.state==='approved'))
    })
    if(failures) process.exitCode=1
  } finally {
    await call(admin.token,'/demo/accounts/'+account.name+'/disable',{})
    await call(admin.token,'/demo/logout',{})
  }
}
main().catch(e=>{console.error(e.message);process.exitCode=1})
