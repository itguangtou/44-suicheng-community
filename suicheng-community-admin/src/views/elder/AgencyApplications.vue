<script setup lang="ts">
import { ref } from 'vue'
import { ElMessageBox, ElMessage } from 'element-plus'
import { http } from '@/utils/http'
interface Application {
  serviceId:string; shopId:string; shop:string; project:string
  state:'approved'|'rejected'|'pending'; reason:string; accepting:number
}
const visible=ref(false)
const busy=ref(false)
const rows=ref<Application[]>([])
async function load() {
  visible.value=true
  busy.value=true
  rows.value=[]
  try { rows.value=await http.get('/care/applications') }
  finally { busy.value=false }
}
async function review(row:Application,approved:boolean) {
  if(busy.value) return
  const title=row.shop+' · '+row.project
  let reason=''
  if(approved) {
    if(!await ElMessageBox.confirm('确认允许该机构承接此项目并作为收款方？',title).catch(()=>false)) return
  } else {
    const r=await ElMessageBox.prompt('请填写驳回原因',title,{inputPattern:/^.{1,160}$/,inputErrorMessage:'请输入 1 至 160 字'}).catch(()=>null)
    if(!r) return
    reason=r.value.trim()
  }
  busy.value=true
  try {
    await http.put('/care/applications/'+row.serviceId+'/'+row.shopId,{approved,reason})
    ElMessage.success(approved?'已开通':'已驳回')
    await load()
  } finally {busy.value=false}
}
</script>

<template>
  <el-button @click="load">服务承接审批</el-button>
  <el-dialog v-model="visible" title="服务承接审批" width="min(900px, 90vw)" append-to-body>
    <el-table :data="rows" v-loading="busy" max-height="58vh" empty-text="暂无承接申请">
      <el-table-column label="服务机构" prop="shop" min-width="165"/>
      <el-table-column label="服务项目" prop="project" min-width="165"/>
      <el-table-column label="状态" width="106">
        <template #default="{row}">{{row.state==='approved'?(row.accepting?'已开通':'暂停接单'):row.state==='pending'?'待审核':'已驳回'}}</template>
      </el-table-column>
      <el-table-column label="操作 / 驳回原因" min-width="162">
        <template #default="{row}">
          <template v-if="row.state==='pending'">
            <el-button type="primary" link @click="review(row as Application,true)">通过</el-button>
            <el-button type="danger" link @click="review(row as Application,false)">驳回</el-button>
          </template>
          <span v-else>{{row.reason || '—'}}</span>
        </template>
      </el-table-column>
    </el-table>
  </el-dialog>
</template>
