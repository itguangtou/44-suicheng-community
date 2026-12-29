const assert = require('node:assert/strict')
const fs = require('node:fs')
const ts = require('typescript')
const file = 'miniprogram/subpackages/merchant_pkg/apply/apply.ts'
const code = ts.transpileModule(fs.readFileSync(file,'utf8'), {
  compilerOptions:{target:ts.ScriptTarget.ES2020,module:ts.ModuleKind.CommonJS},
}).outputText
const details = {shop:'原店',category:'生鲜',contact:'李',phone:'13800000001',location:'一栋',license:'license',agreed:true}
const rows = ['甲','乙','丙'].map((communityName,i)=>({communityName,communityId:String(i+1),application:null}))
let page, writes=0, preview, rejectSubmit=false
const deps = {
  '../../../store/userStore':{userStore:{communityId:2}},
  '../../../api/request':{resolveMediaUrl:url=>url},
  '../../../api/modules/personal':{personalApi:{
    onboarding:async()=>structuredClone(rows),
    submit:async(id,draft)=>{
      if (rejectSubmit) throw Error('offline')
      assert(!('bank' in draft || 'tail' in draft))
      writes++
      let row=rows.find(r=>r.communityId===id && (!draft.id || draft.id===r.application?.id))
      if (!draft.id && row.application) {
        row={...row,application:null}
        rows.push(row)
      }
      assert(!row.application || row.application.status==='rejected')
      row.application={...draft,id:draft.id||writes,status:'pending'}
    },
  }},
}
new Function('Page','require','wx','exports',code)(p=>{
  page=p
  p.setData=patch=>Object.assign(p.data,patch)
},key=>deps[key],{showToast(){},pageScrollTo(){},previewImage:opts=>{preview=opts.urls[0]}},{})
async function run(){
  await page.load()
  assert.equal(page.data.target,'2')
  page.chooseCommunity({detail:{value:0}})
  page.setData({draft:{...details}})
  await page.submit()
  assert.equal(rows[0].application.status,'pending')
  assert(!page.data.editing)
  rows[0].application.status='approved'
  await page.load()
  page.add()
  assert.equal(page.data.target,'2')
  assert.equal(page.data.draft.shop,'')
  page.setData({draft:{...details,shop:'新店'}})
  await page.submit()
  assert.equal(rows[0].application.status,'approved')
  assert.equal(rows[1].application.status,'pending')
  rows[1].application.status='rejected'
  await page.load()
  const tap=index=>({currentTarget:{dataset:{index}}})
  page.revise(tap(0))
  assert(!page.data.editing)
  page.revise(tap(1))
  assert.equal(page.data.draft.shop,'新店')
  page.previewLicense()
  assert.equal(preview,'license')
  assert(!page.data.draft.agreed)
  page.chooseCommunity({detail:{value:0}})
  assert.equal(page.data.target,'2')
  await page.submit()
  assert.equal(writes,2)
  page.data.draft.agreed=true
  page.data.draft.bank='旧资料'
  page.data.draft.tail='0088'
  rejectSubmit=true
  await page.submit()
  assert(page.data.editing && !page.data.busy)
  assert.equal(page.data.draft.tail,'0088')
  rejectSubmit=false
  await page.submit()
  assert.equal(writes,3)
  assert.equal(page.data.available.length,3)
  rows.splice(2,1)
  await page.load()
  assert.equal(page.data.available.length,2)
  page.add()
  assert.equal(page.data.target,'2')
  assert.equal(page.data.draft.id,undefined)
  page.setData({draft:{...details,shop:'同小区另一家店'}})
  await page.submit()
  assert.equal(page.data.records.length,3)
  assert.equal(page.data.available.length,2)
  assert.equal(rows[1].application.shop,'新店')
  assert.equal(rows[2].application.shop,'同小区另一家店')
  assert.equal(rows[1].application.status,'pending')
  console.log('首次入驻、切换小区、新店资料隔离、驳回重提与确认须知通过')
}
run().catch(e=>{console.error(e);process.exitCode=1})
