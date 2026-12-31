<script setup lang="ts">
import {computed,ref} from 'vue'
import {ElMessage, ElMessageBox} from 'element-plus'
import {http} from '@/utils/http'
import {exportCsv} from '@/utils/exportCsv'
interface Entry { reference:string;account:string;amount:number;state:string }
interface Provider { id:string;name:string;category:string;shopId?:string }
const props=defineProps<{property?:boolean;shops?:{id:number|string;shop:string}[]}>()
const dev=import.meta.env.DEV
const emit=defineEmits<{ reversed: [] }>()
const reversing=ref(false)
const show=ref(false),busy=ref(false),keyword=ref('')
const rows=ref<Entry[]>([]),services=ref<Provider[]>([])
const filtered=computed(()=>rows.value.filter(r=>[r.reference,r.account,r.state].some(v=>v.includes(keyword.value.trim()))))
const money=(v:number)=>(v/100).toFixed(2)
const totals=computed(()=>{
  const result=new Map<string,number>()
  for(const r of filtered.value) if(r.state==='已到账') result.set(r.account,(result.get(r.account)??0)+Number(r.amount))
  return Array.from(result,([account,amount])=>({account,balance:money(amount)}))
})
async function load(){
  show.value=true
  await refresh()
}
async function refresh(){
  busy.value=true
  rows.value=[]
  services.value=[]
  try {
    rows.value=await http.get<Entry[]>(props.property?'/simulation/property':'/simulation/accounts')
    if(!props.property)services.value=await http.get<Provider[]>('/simulation/providers')
  } finally {busy.value=false}
}
async function reverse(row:Entry){
  if(!dev || !props.property || reversing.value || row.state!=='已到账' || !row.reference.startsWith('SIM-')) return
  reversing.value=true
  try {
    const answer=await ElMessageBox.prompt(
      '收据 '+row.reference+' 实付 '+money(row.amount)+' 元。冲销后该收据的全部账单恢复待缴，已用物业券将解除核销。请填写原因。',
      '冲销整张模拟收据',
      {confirmButtonText:'确认冲销',cancelButtonText:'取消',type:'warning',
       inputValidator:(s:string)=>!!s?.trim() && s.length<=200 || '请填写 1 至 200 字的冲销原因'}
    ).catch(()=>null)
    if(!answer)return
    await http.post('/simulation/property/'+encodeURIComponent(row.reference)+'/reverse',{reason:answer.value.trim()})
    ElMessage.success('模拟收据已冲销')
    emit('reversed')
    await refresh()
  } finally {reversing.value=false}
}
async function bind(s:Provider,id:string){
  const shop=props.shops?.find(r=>String(r.id)===id)
  if(!shop||!await ElMessageBox.confirm(s.name+' 旧版未指定机构的预约付款将归入「'+shop.shop+'」，已付款订单保持原收款方。','设置服务收款方').catch(()=>false))return
  await http.put('/simulation/providers/'+s.id+'/'+id)
  s.shopId=id
  ElMessage.success('收款方已保存')
}
function download(){
  exportCsv('模拟账户流水',[['单号','收款账户','金额（元）','状态'],...filtered.value.map(r=>[r.reference,r.account,money(r.amount),r.state])])
}
</script>
<template>
  <el-button v-if="dev" @click="load">{{property?'物业模拟账户':'模拟账户与服务收款方'}}</el-button>
  <el-drawer v-model="show" size="75%" title="模拟账户 · 不涉及真实资金" append-to-body>
    <div v-loading="busy">
      <el-tabs>
        <el-tab-pane label="账户与流水">
          <div class="flex gap-3 mb-4">
            <el-input v-model="keyword" placeholder="按账户、状态或单号检索" clearable/>
            <el-button @click="load">刷新</el-button><el-button @click="download">导出流水</el-button>
          </div>
          <el-table :data="totals" border max-height="220" empty-text="当前筛选下暂无到账款">
            <el-table-column prop="account" label="收款账户"/>
            <el-table-column prop="balance" label="模拟到账合计（元）"/>
          </el-table>
          <el-table :data="filtered" class="mt-4" border max-height="460">
            <el-table-column prop="reference" label="单号" min-width="230"/>
            <el-table-column prop="account" label="归属账户" min-width="140"/>
            <el-table-column label="金额（元）"><template #default="{row}">{{money(row.amount)}}</template></el-table-column>
            <el-table-column prop="state" label="状态" width="130"/>
            <el-table-column v-if="dev && property" label="操作" width="104">
              <template #default="{row}">
                <el-button v-if="row.state==='已到账' && row.reference.startsWith('SIM-')" link type="danger"
                  :disabled="busy || reversing" @click="reverse(row as Entry)">冲销整单</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>
        <el-tab-pane v-if="!property" label="服务收款方">
          <p class="mb-3">仅适用于旧版未选机构的预约。新预约按业主选择的机构收款，请在服务项目中审核承接申请。</p>
          <el-table :data="services" border>
            <el-table-column prop="category" label="类别"/>
            <el-table-column prop="name" label="服务项目"/>
            <el-table-column label="收款商家" min-width="210"><template #default="{row}">
              <el-select :model-value="row.shopId==null?'':String(row.shopId)" filterable placeholder="请选择收款商家" @change="bind(row as Provider,$event)">
                <el-option v-for="s in shops" :key="s.id" :value="String(s.id)" :label="s.shop+' #'+s.id"/>
              </el-select>
            </template></el-table-column>
          </el-table>
        </el-tab-pane>
      </el-tabs>
    </div>
  </el-drawer>
</template>
