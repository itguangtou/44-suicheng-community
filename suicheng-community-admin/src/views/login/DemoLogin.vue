<script setup lang="ts">
import { computed, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { http } from '@/utils/http'
import { enterDemo, type Ticket } from '@/api/modules/demo'

interface Account { name: string; enabled: boolean; roles: string[] }
interface Batch { id: string; label: string; expires: string; purpose: string; accounts: Account[] }
interface Credential { name: string; password?: string; batch: string }
const manage = ref(location.search.includes('manage=1'))
const name = ref('')
const password = ref('')
const agreed = ref(false)
const busy = ref(false)
const admin = ref<Ticket>()
const batches = ref<Batch[]>([])
const label = ref('')
const days = ref(14)
const purpose = ref('internal')
const batch = ref('')
const roles = ref<string[]>([])
const credential = ref<Credential>()
const choices = computed(() => admin.value?.choices.filter(c => purpose.value === 'internal' || c.type === 'MP') || [])
const joinable = computed(() => batches.value.filter(b => b.purpose === 'internal' && Date.parse(b.expires) > Date.now()))
function clearForm() {
  batch.value = ''
  roles.value = []
  label.value = ''
  credential.value = undefined
}
async function run(action: () => Promise<void>) {
  if (busy.value) return
  busy.value = true
  try { await action() }
  catch { /* HTTP 错误由请求层提示，取消确认时保持当前数据。 */ }
  finally { busy.value = false }
}
function options() {
  return { headers: { Authorization:'Bearer ' + admin.value?.token }, timeout:60000 }
}
async function refresh() {
  batches.value = await http.get<Batch[]>('/demo/batches', {}, options())
}
async function login() {
  if (!agreed.value || !name.value || !password.value) {
    ElMessage.warning('请填写账号、口令并确认使用说明')
    return
  }
  const data = {name:name.value, password:password.value, type:manage.value ? 'ADMIN' : 'PC', agreed:true}
  password.value = ''
  const ticket = await http.post<Ticket>('/demo/login', data)
  if (!manage.value) return enterDemo(ticket)
  admin.value = ticket
  await refresh()
}
async function issue() {
  const data = {purpose:purpose.value, label:label.value, days:days.value, roles:roles.value, batch:batch.value}
  credential.value = await http.post<Credential>('/demo/accounts',data,options())
  await refresh()
}
async function update(account: Account, op: string) {
  if (op !== 'enable') await ElMessageBox.confirm('将撤销 '+account.name+' 的所有会话，确定继续？', op === 'rotate' ? '轮换口令' : '停用账号')
  credential.value = await http.post<Credential>('/demo/accounts/'+account.name+'/'+op,{},options())
  await refresh()
}
async function reset(b: Batch) {
  const path = '/demo/batches/'+b.id+'/reset'
  const impact = await http.post<{version:number;accounts:number;records:number}>(path,{},options())
  await ElMessageBox.confirm('替换约 '+impact.records+' 条记录，'+impact.accounts+' 个账号将退出所有设备。确认恢复初始数据？',b.label+' · '+b.id,{type:'warning'})
  await http.post(path,{version:impact.version},options())
  await refresh()
  ElMessage.success('批次已恢复，请重新登录')
}
async function logout() {
  try { await http.post('/demo/logout',{},options()) }
  finally { location.replace('/login') }
}
</script>

<template>
  <main class="demo">
    <section v-if="!admin" class="login">
      <p>绥城智慧社区 · 独立演示环境</p>
      <h1>{{ manage ? '测试账号管理' : '物业工作台体验' }}</h1>
      <p>演示数据仅供联调与审核。批次内共享业务记录，支付及通知均为模拟。请勿填写真实个人资料。</p>
      <form @submit.prevent="run(login)">
        <el-input v-model.trim="name" class="demo-name" placeholder="账号" autocomplete="off" />
        <el-input v-model="password" class="demo-password" type="password" placeholder="临时口令" autocomplete="off" />
        <el-checkbox v-model="agreed" class="demo-agree">我已阅读并同意演示数据使用说明</el-checkbox>
        <el-button type="primary" native-type="submit" class="demo-login" :loading="busy">{{ manage ? '进入账号管理' : '进入演示' }}</el-button>
      </form>
      <el-button link @click="manage=!manage; password=''; name=''; agreed=false">{{ manage ? '返回工作台登录' : '负责人管理测试账号' }}</el-button>
    </section>
    <div v-else class="console">
      <div class="row"><h1>测试账号管理</h1><el-button @click="run(logout)">退出管理</el-button></div>
      <section>
        <el-radio-group v-model="purpose" @change="clearForm">
          <el-radio-button value="internal">内部联调</el-radio-button>
          <el-radio-button value="review">小程序审核</el-radio-button>
        </el-radio-group>
        <div class="fields">
          <el-select v-if="purpose==='internal'" v-model="batch" placeholder="新建批次" clearable>
            <el-option v-for="b in joinable" :key="b.id" :value="b.id" :label="b.label+' · '+b.id" />
          </el-select>
          <template v-if="!batch">
            <el-input v-model.trim="label" maxlength="50" placeholder="新批次名称" />
            <el-input-number v-model="days" :min="1" :max="90" :precision="0" /> 天
          </template>
        </div>
        <p>统一使用社区业务样本。审核账号独享新批次，内部人员可加入已有批次。</p>
        <el-checkbox-group v-model="roles">
          <el-checkbox v-for="c in choices" :key="c.key" :value="c.key">{{ c.type === 'MP' ? '小程序' : 'PC' }} · {{ c.label }}</el-checkbox>
        </el-checkbox-group>
        <el-button :disabled="!roles.length || (!batch && !label)" type="primary" :loading="busy" @click="run(issue)">签发体验账号</el-button>
      </section>
      <section v-for="b in batches" :key="b.id">
        <div class="row">
          <h2>{{ b.label }} · {{ b.id }}</h2>
          <el-button v-if="b.purpose==='internal'" :disabled="busy" @click="run(()=>reset(b))">重置批次</el-button>
        </div>
        <p>{{ b.purpose==='review'?'小程序审核':'内部联调' }} · 有效至 {{ new Date(b.expires).toLocaleString() }}</p>
        <div v-for="a in b.accounts" :key="a.name" class="row account">
          <strong>{{ a.name }} · {{ a.enabled ? '启用中' : '已停用' }}</strong>
          <span>{{ a.roles.map(k=>admin?.choices.find(c=>c.key===k)?.label).join('、') }}</span>
          <el-button :disabled="busy" @click="run(()=>update(a,'rotate'))">轮换口令</el-button>
          <el-button :disabled="busy" @click="run(()=>update(a,a.enabled?'disable':'enable'))">{{ a.enabled?'停用':'启用' }}</el-button>
        </div>
      </section>
      <el-dialog :model-value="!!credential?.password" title="请单独保存，口令只显示一次" width="460" @close="credential=undefined">
        <p>批次 {{ credential?.batch }}</p><p>账号 {{ credential?.name }}</p><p>口令 {{ credential?.password }}</p>
      </el-dialog>
    </div>
  </main>
</template>

<style scoped>
.demo { min-height:100vh; background:#edf5f1; padding:48px 24px; color:#193d32; --el-color-primary:#087658; }
section { background:white; border:1px solid #dbe8e1; border-radius:18px; padding:28px; margin:16px 0; }
.login { max-width:430px; margin:10vh auto; padding:38px; }
h1 { font-size:26px; font-weight:650; }
h2 { font-size:18px; font-weight:600; }
p { color:#536861; line-height:1.7; margin:12px 0; }
form { display:grid; gap:15px; margin:24px 0 16px; }
form .el-input, form button { height:44px; }
.console { max-width:1110px; margin:auto; }
.fields, .row { display:flex; align-items:center; gap:16px; justify-content:space-between; }
.fields { margin:18px 0; justify-content:flex-start; }
.fields .el-select, .fields .el-input { width:300px; }
.el-checkbox-group { margin-bottom:24px; }
.account { border-top:1px solid #e3ebe9; padding:14px 0; }
.account span { flex:1; font-size:13px; line-height:1.7; }
</style>
