// 在本机独立实例创建短期批次。测试结束回收本次签发的凭据。
const assert = require('node:assert/strict')
const base = 'http://127.0.0.1:18136/api'
async function call(token, path, data, negative = false, method) {
  const reply = await fetch(base + path, {
    method: method || (data ? 'POST' : 'GET'),
    headers: { 'Content-Type': 'application/json', Authorization: 'Bearer ' + token },
    body: data && JSON.stringify(data)
  })
  const {code, msg, data: value} = await reply.json()
  if (negative) assert(code >= 400 && code < 500, path + ' unexpected ' + code)
  else assert.equal(code, 200, path + ' ' + msg)
  return value
}
const login = ({name,password}, role, type = 'MP', negative = false) =>
  call('', '/demo/login', {name,password,type,role,agreed:true}, negative)
const me = (s, negative) => call(s.token, '/auth/me', undefined, negative)
async function main() {
  const {token} = await login({name:'supervisor',password:process.env.SC_DEMO_OPERATOR_PASSWORD},'', 'ADMIN')
  const accounts = []
  async function issue(purpose,roles,batch) {
    const row = await call(token, '/demo/accounts', {label:'自动回归 ' + Date.now(), days:1, purpose, roles, batch})
    accounts.push(row.name)
    return row
  }
  const manage = (row, op) => call(token,'/demo/accounts/' + row.name + '/' + op, {})
  try {
    const row = await issue('internal', ['owner','staff','manager'])
    const peer = await issue('internal', ['manager'], row.batch)
    const review = await issue('review', ['owner','staff'])
    await call('', '/demo/login', {...row, type:'MP', agreed:false}, true)
    await login(review,'manager','PC',true)
    const a = await login(row,'owner'), b = await login(peer,'manager','PC'), c = await login(review,'owner')
    await call(a.token, '/demo/batches', undefined, true)
    await call(a.token, '/demo/switch', {role:'manager'}, true)
    await call(a.token, '/demo/switch', {role:'family'}, true)
    await call(a.token, '/demo/batches/'+row.batch+'/reset',{},true)
    await call(c.token, '/demo/batches/'+row.batch+'/reset',{},true)
    const desc = '联调隔离检查水管渗漏' + Date.now()
    await call(a.token,'/repairs/mine',{houseId:3001,area:'indoor',type:'水电',desc,expect:'2小时内上门',photoUrls:[]})
    const has = async (s,path) => JSON.stringify(await call(s.token,path)).includes(desc)
    assert(await has(a,'/repairs/mine'))
    assert(await has(b,'/repairs/desk'))
    assert(!await has(c,'/repairs/mine'))
    const d = await call(a.token,'/demo/switch',{role:'staff'})
    assert(await has(d,'/repairs/desk'))
    await me(a,true)
    await me(b)
    console.log('PASS consent, roles, two devices, MP-PC sharing, batch isolation, switch')
    for (const [auth, space] of [[c.token,review],[token,row]]) {
      const endpoint = '/demo/batches/' + space.batch + '/reset'
      const impact = await call(auth, endpoint, {})
      assert(impact.records>0)
      assert.equal(impact.accounts,space===review ? 1 : 2)
      await call(auth,endpoint,{version:impact.version+1},true)
      await call(auth,endpoint,{version:impact.version})
      if(space===review) { await me(c,true); await me(b) }
    }
    await me(d,true)
    await me(b,true)
    const after = await login(row,'owner')
    assert(!await has(after,'/repairs/mine'))
    await manage(row,'disable')
    await me(after,true)
    await login(row,'owner','MP',true)
    await manage(row,'enable')
    const old = await login(row,'owner')
    const fresh = await manage(row,'rotate')
    await me(old,true)
    await login(row,'owner','MP',true)
    const latest = await login(fresh,'owner')
    await call(latest.token,'/demo/logout',{})
    await me(latest,true)
    for(let n=0;n<5;n++) await login({...fresh,password:'invalid'},'owner','MP',true)
    await login(fresh,'owner','MP',true)
    console.log('PASS reset, stale version, session revocation, rotate, lockout')
  } finally {
    for(const name of accounts) await manage({name},'disable')
    await call(token,'/demo/logout',{})
  }
}
module.exports = {call,login,base}
if (require.main === module) main().catch(error=>{console.error(error.message);process.exitCode=1})
