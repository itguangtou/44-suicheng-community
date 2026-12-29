const assert = require('node:assert/strict')
const fs = require('node:fs')
const ts = require('typescript')
let branch='10', simulation=true, state='unopened', revision=0, fields={}, screen, modal=true
const writes=[]
const wx = {
  showModal:async()=>({confirm:modal}),showToast:()=>{},pageScrollTo:()=>{}, navigateBack:()=>{},
  chooseMedia:async()=>({tempFiles:[{tempFilePath:'tmp.png',size:1000}]}),
  downloadFile:({success})=>success({statusCode:200,tempFilePath:'preview.png'}),
  navigateTo:({events,success})=>{
    const channel = {on:(k,fn)=>events[k]=fn,emit:(k,v)=>events[k](v)}
    screen=load('material')
    screen.getOpenerEventChannel=()=>channel
    screen.onLoad()
    success({eventChannel:channel})
  },
}
let small=true
const file='a'.repeat(32)+'.png'
const deps = {
  '../../../api/config':{API_CONFIG:{baseUrl:'',tokenHeader:'Authorization',tokenPrefix:'Bearer '}},
  '../../../store/userStore':{userStore:{token:'dev',sessionVersion:1}},
  '../../../utils/demoImage':{},
  '../../../api/modules/branch':{currentBranch:()=>branch},
  '../../../api/request':{resolveMediaUrl:p=>p,uploadFile:async(url,path)=>{
    assert.equal(path,'tmp.png')
    assert.ok(url.startsWith('/merchant/collections/10/images/'))
    return {filename:small && url.endsWith('/front')?'small-'+file:file}
  },request:async({url,method,data})=>{
    if (!method) return {id:'10',shop:'测试店',license:'store.png',state,simulation,fields,revision,subject:'company',permit:true,history:[]}
    assert.equal(data.revision,revision++)
    const action=url.split('/').pop()
    writes.push(action)
    if (data.fields) fields=data.fields
    state={draft:'draft',revise:'draft',simulate:'verifying','simulate-verify':'auditing','simulate-sign':'simulated'}[action]
  }},
}
function load(name) {
  const code=ts.transpileModule(fs.readFileSync('miniprogram/subpackages/merchant_pkg/collection/'+name+'.ts','utf8'),{
    compilerOptions:{target:ts.ScriptTarget.ES2020,module:ts.ModuleKind.CommonJS},
  }).outputText
  let out={}
  new Function('require','exports','Page','wx',code)(key=>deps[key],out,p=>{out=p},wx)
  out.setData=patch=>{
    for (const [key,value] of Object.entries(patch)) {
      const [name,field]=key.split('.')
      if (field) out.data[name][field]=value
      else out.data[name]=value
    }
  }
  return out
}
deps['./form']=load('form')
const tap=(dataset={})=>({currentTarget:{dataset}})
async function run(){
  const form=deps['./form']
  const today=form.todayString()
  for (const company of [true,false]) {
    const license={business:'门店',credit:'913333333333333333',address:'社区',expiry:today}
    const licenseReady=()=>form.groups(license,company,false,true)[0].ready
    assert.equal(licenseReady(),false)
    license.licenseFrom='2020-02-29'
    assert.equal(licenseReady(),true)
    license.licenseFrom=today
    assert.equal(licenseReady(),false)
    license.expiry='长期'
    assert.equal(licenseReady(),true)
    license.licenseFrom='2099-01-01'
    assert.equal(licenseReady(),false)
    const identity={front:file,back:file,document:'11010519491231002X',owner:'张三',valid:today}
    const ready=()=>form.groups(identity,company,false,true)[1].ready
    assert.equal(ready(),false) // 旧资料保留截止日，需补起始日期
    identity.validFrom='2020-02-29'
    assert.equal(ready(),true)
    identity.validFrom=today
    assert.equal(ready(),false)
    identity.valid='长期'
    assert.equal(ready(),true)
    identity.validFrom='2020-02-30'
    assert.equal(ready(),false)
  }
  const page=load('collection')
  page.onLoad({id:'10'})
  await page.load()
  assert.equal(page.data.sections.length,5)
  await page.proceed(tap())
  assert.equal(writes.length,0)
  const input=(key,value)=>screen.edit({...tap({key}),detail:{value}})
  assert.equal(page.fill,undefined)
  page.open(tap({index:0}))
  assert.equal(screen.data.fields.business,undefined)
  assert.equal(screen.data.previews.license,'store.png')
  await screen.upload(tap({key:'license'}))
  assert.equal(screen.data.previews.license,'tmp.png')
  screen.restore()
  assert.equal(screen.data.previews.license,'store.png')
  await screen.upload(tap({key:'license'}))
  input('business','门店')
  input('credit','913333333333333333')
  input('address','社区')
  screen.chooseTerm(tap({key:'expiry',mode:'long'}))
  screen.finish()
  assert.equal(page.data.fields.business,undefined)
  screen.date({...tap({key:'licenseFrom'}),detail:{value:'2021-03-10'}})
  screen.chooseTerm(tap({key:'expiry',mode:'long'}))
  assert.equal(screen.data.fields.expiry,'长期')
  screen.finish()
  assert.equal(page.data.fields.license,file)
  assert.equal(page.data.fields.expiry,'长期')
  page.open(tap({index:1}))
  await screen.upload(tap({key:'front'}))
  await screen.upload(tap({key:'back'}))
  input('owner','张三')
  input('document','00000019900101001X')
  screen.finish()
  assert.equal(page.data.fields.document,undefined)
  input('document','11010519491231002x')
  screen.chooseTerm(tap({key:'valid',mode:'long'}))
  screen.finish()
  assert.equal(page.data.fields.document,undefined)
  screen.date({...tap({key:'validFrom'}),detail:{value:'2099-12-31'}})
  screen.finish()
  assert.equal(page.data.fields.document,undefined)
  screen.date({...tap({key:'validFrom'}),detail:{value:'2020-05-06'}})
  screen.chooseTerm(tap({key:'valid',mode:'fixed'}))
  assert.equal(screen.data.fields.validFrom,'2020-05-06')
  assert.equal(screen.data.fields.valid,'')
  screen.finish()
  assert.equal(page.data.fields.document,undefined)
  screen.date({...tap({key:'valid'}),detail:{value:'2000-01-01'}})
  screen.finish()
  assert.equal(page.data.fields.document,undefined)
  screen.date({...tap({key:'valid'}),detail:{value:'2090-01-01'}})
  screen.chooseTerm(tap({key:'valid',mode:'long'}))
  assert.equal(screen.data.fields.valid,'长期')
  screen.chooseTerm(tap({key:'valid',mode:'fixed'}))
  assert.equal(screen.data.fields.valid,'2090-01-01')
  screen.finish()
  page.open(tap({index:2}))
  input('account','6222000012346688')
  input('branch','社区支行')
  input('bank','银行')
  screen.finish()
  page.open(tap({index:3}))
  input('email','team@shop.cn')
  screen.finish()
  page.open(tap({index:4}))
  await screen.upload(tap({key:'permit'}))
  screen.finish()
  assert.equal(page.data.fields.front,'small-'+file)
  await page.proceed(tap({action:'draft'}))
  assert.equal(page.data.status.state,'draft')
  await page.load()
  assert.equal(page.data.fields.front,'small-'+file)
  await page.proceed(tap())
  assert.equal(writes.length,1)
  page.agree()
  await page.proceed(tap())
  assert.equal(page.data.stage,1)
  branch='11'
  await page.proceed(tap())
  assert.equal(writes.length,2)
  branch='10'
  modal=false
  await page.proceed(tap())
  assert.equal(writes.length,2)
  await page.revise()
  assert.equal(writes.length,2)
  modal=true
  await page.stepTap(tap({index:0}))
  assert.equal(page.data.stage,0)
  assert.equal(page.data.fields.front,'small-'+file)
  assert.equal(page.data.fields.document,'11010519491231002X')
  assert.equal(page.data.fields.valid,'2090-01-01')
  assert.equal(page.data.fields.validFrom,'2020-05-06')
  assert.equal(page.data.fields.expiry,'长期')
  assert.equal(page.data.fields.licenseFrom,'2021-03-10')
  assert.equal(page.data.agreed,false)
  page.open(tap({index:0}))
  assert.equal(screen.data.fields.licenseFrom,'2021-03-10')
  screen.chooseTerm(tap({key:'expiry',mode:'fixed'}))
  screen.date({...tap({key:'expiry'}),detail:{value:'2041-03-09'}})
  screen.chooseTerm(tap({key:'expiry',mode:'long'}))
  screen.chooseTerm(tap({key:'expiry',mode:'fixed'}))
  assert.equal(screen.data.fields.expiry,'2041-03-09')
  screen.finish()
  page.open(tap({index:1}))
  assert.equal(screen.data.fields.validFrom,'2020-05-06')
  screen.chooseTerm(tap({key:'valid',mode:'long'}))
  screen.finish()
  assert.equal(page.data.fields.valid,'长期')
  page.open(tap({index:3}))
  screen.toggle(tap({key:'mobile'}))
  input('mobile','13900000001')
  input('email','a@corp.cn')
  screen.finish()
  page.agree()
  await page.proceed(tap())
  assert.equal(page.data.stage,1)
  assert.equal(fields.email,'a@corp.cn')
  assert.equal(fields.mobile,'13900000001')
  assert.equal(fields.validFrom,'2020-05-06')
  assert.equal(fields.valid,'长期')
  assert.equal(fields.licenseFrom,'2021-03-10')
  assert.equal(fields.expiry,'2041-03-09')
  await page.proceed(tap())
  assert.equal(page.data.stage,2)
  await page.revise()
  await page.proceed(tap())
  assert.equal(writes.length,5)
  state='rejected'
  await page.load()
  assert.equal(page.data.stage,0)
  assert.equal(page.data.fields.front,'small-'+file)
  small=false
  page.open(tap({index:1}))
  assert.equal(screen.data.previews.front,'preview.png')
  await screen.upload(tap({key:'front'}))
  screen.finish()
  page.agree()
  await page.proceed(tap())
  await page.proceed(tap())
  state='signing'
  await page.load()
  assert.equal(page.data.stage,3)
  await page.proceed(tap())
  assert.equal(page.data.stage,4)
  assert.deepEqual(writes,['draft','simulate','revise','simulate','simulate-verify','simulate','simulate-verify','simulate-sign'])
  simulation=false
  state='unopened'
  await page.load()
  page.agree()
  await page.proceed(tap())
  assert.equal(writes.length,8)
  console.log('资料分组、证件上传、回显与更换、草稿、撤回修改、验证、审核、驳回重提、签约和环境隔离通过')
}
run().catch(e=>{console.error(e);process.exitCode=1})
