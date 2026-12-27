<script setup lang="ts">
import { exportCsv } from '@/utils/exportCsv'
import PageSearchCard from '@/components/business/PageSearchCard.vue'
import PageTableCard from '@/components/business/PageTableCard.vue'
import { useFilteredTable } from '@/composables/web/useFilteredTable'
import { useTablePagination } from '@/composables/web/useTablePagination'
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { http } from '@/utils/http'
import { profiles, type Profile } from './care'

interface Alert { id:string; name:string; room:string; note:string; time:string; resolution:string }
interface Reading { phase?:string; metric:string; value:number; flagged:boolean; time:string }
const people=ref<Profile[]>([]), alerts=ref<Alert[]>([]), rows=ref<Reading[]>([])
const who=ref(''), days=ref(7)
const metric=ref('心率'), lo=ref<number>(), hi=ref<number>()
const historyVisible = ref(false)
const settingsVisible = ref(false)
const reading = ref(false)
const { page: recordPage, pageSize: recordSize, total: recordTotal, list: records } = useTablePagination(rows, 10)
const { query, applyFilters, resetFilters, page, pageSize, total, list } = useFilteredTable(
  { keyword: '', state: '' },
  ({ keyword, state }) => alerts.value.filter(alert =>
    (!state || !!alert.resolution === (state === 'done')) &&
    [alert.name, alert.room, alert.note].some(value => value?.includes(keyword.trim()))),
)
function resetHistory() {
  clear()
  who.value = ''
  days.value = 7
}
let version=0
function clear() { version++; reading.value=false; recordPage.value=1; rows.value=[] }
async function load() {
  clear()
  who.value=''
  alerts.value=[]
  people.value=[]
  alerts.value=await http.get<Alert[]>('/care/alerts')
  people.value=(await profiles()).filter(p=>p.collect&&p.share)
}
onMounted(load)
async function read() {
  clear()
  if (!who.value) return false
  const request = version
  reading.value = true
  try {
    const result = await http.get<Reading[]>('/care/archive/' + who.value, { days: days.value })
    if (version !== request) return false
    rows.value = result
    return true
  } catch {
    // 请求层已提示撤权或网络错误。失败时保持空列表并终止本次导出。
    return false
  } finally {
    if (version === request) reading.value = false
  }
}
async function report(){
  const selection = version
  if(!await ElMessageBox.confirm('健康信息仅用于授权的照护工作，请妥善保管导出文件。','导出健康简报').catch(()=>false)) return
  if(selection !== version || !await read() || !rows.value.length) return
  const metrics=[...new Set(rows.value.map(r=>r.metric))]
  exportCsv('近'+days.value+'天健康简报',[
    ['档案编号',who.value,'统计周期',days.value+' 天'],
    ['指标','测量次数','最低','最高','均值','异常次数'],
    ...metrics.map(m=>{
      const group=rows.value.filter(r=>r.metric===m)
      const values=group.map(r=>Number(r.value))
      return [m,group.length,Math.min(...values),Math.max(...values),(values.reduce((n,v)=>n+v,0)/values.length).toFixed(2),group.filter(r=>r.flagged).length]
    }),
    ['仅供记录，不作诊断'],['时间','助浴阶段','指标','读数','超出配置范围'],
    ...rows.value.map(r=>[r.time,r.phase||'',r.metric,r.value,r.flagged?'是':'否'])
  ])
}
async function handle(id:string) {
  const result=await ElMessageBox.prompt('填写处置结果','事件处置',{inputPattern:/\S/}).catch(()=>null)
  if (!result) return
  await http.put('/care/alerts/'+id,{note:result.value})
  await load()
}
async function save() {
  if (lo.value==null || hi.value==null || lo.value>=hi.value) return ElMessage.warning('请核对上下限')
  await http.put('/care/limit',{metric:metric.value,lo:lo.value,hi:hi.value})
  settingsVisible.value = false
  ElMessage.success('提醒范围已保存')
}
</script>
<template>
  <div class="flex h-full flex-col gap-4 overflow-auto">
    <PageSearchCard :title="historyVisible ? '健康记录检索' : '事件检索'" :show-actions="!historyVisible"
      @search="applyFilters" @reset="resetFilters">
      <template #head-extra>
        <el-radio-group v-model="historyVisible" size="small" @change="resetHistory">
          <el-radio-button :value="false">事件处置</el-radio-button>
          <el-radio-button :value="true">健康记录</el-radio-button>
        </el-radio-group>
      </template>
      <el-form v-if="!historyVisible" inline :model="query" @submit.prevent="applyFilters">
        <el-form-item label="关键词">
          <el-input v-model="query.keyword" clearable placeholder="姓名、房屋或事项" style="width: 230px" />
        </el-form-item>
        <el-form-item label="处置状态">
          <el-select v-model="query.state" clearable placeholder="全部" style="width: 160px">
            <el-option label="待处置" value="pending" />
            <el-option label="已处置" value="done" />
          </el-select>
        </el-form-item>
      </el-form>
      <el-form v-else inline @submit.prevent>
        <el-form-item label="授权档案">
          <el-select v-model="who" filterable placeholder="选择档案" style="width:240px" @change="clear">
            <el-option v-for="p in people" :key="p.id" :label="p.name+' · '+p.room" :value="p.id!" />
          </el-select>
        </el-form-item>
        <el-form-item label="记录范围">
          <el-radio-group v-model="days" @change="clear">
            <el-radio :value="7">近 7 天</el-radio>
            <el-radio :value="30">近 30 天</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="reading" :disabled="!who" @click="read">查询</el-button>
          <el-button @click="resetHistory">重置</el-button>
        </el-form-item>
      </el-form>
    </PageSearchCard>
    <PageTableCard v-if="!historyVisible" v-model:page="page" v-model:page-size="pageSize"
      :page-sizes="[10, 20, 50, 100]" title="事件处置" :total="total">
      <template #actions>
        <el-button @click="load">刷新授权与事件</el-button>
        <el-button type="primary" @click="settingsVisible = true">设置提醒范围</el-button>
      </template>
      <el-table :data="list" height="100%" border>
        <el-table-column prop="time" label="发生时间" width="190"/><el-table-column prop="name" label="姓名"/>
        <el-table-column prop="room" label="房屋"/><el-table-column prop="note" label="事项" min-width="200"/>
        <el-table-column label="结果"><template #default="{row}"><span v-if="row.resolution">{{row.resolution}}</span><el-button v-else type="primary" link @click="handle(row.id)">登记处置</el-button></template></el-table-column>
      </el-table>
    </PageTableCard>
    <PageTableCard v-else v-model:page="recordPage" v-model:page-size="recordSize"
      :page-sizes="[10, 20, 50, 100]" title="健康记录" subtitle="仅限本人授权，查询将留痕" :total="recordTotal">
      <template #actions>
        <el-button @click="load">刷新授权</el-button>
        <el-button :disabled="reading || !rows.length" @click="report">导出健康简报</el-button>
        <el-button @click="clear">清屏</el-button>
      </template>
      <el-table v-loading="reading" :data="records" height="100%" border>
        <el-table-column prop="time" label="记录时间" />
        <el-table-column prop="phase" label="助浴阶段" />
        <el-table-column prop="metric" label="指标" />
        <el-table-column prop="value" label="测量值" />
        <el-table-column label="提示">
          <template #default="{row}">{{row.flagged?'超出配置范围':'—'}}</template>
        </el-table-column>
      </el-table>
    </PageTableCard>
    <el-dialog v-model="settingsVisible" title="设置小区提醒范围 · 仅对后续记录生效" width="580px">
      <el-space wrap>
        <el-select v-model="metric" style="width:140px" @change="lo=undefined;hi=undefined"><el-option v-for="m in ['收缩压','舒张压','心率','血氧','血糖','体温']" :key="m" :value="m"/></el-select>
        <el-input-number v-model="lo" placeholder="下限"/>至<el-input-number v-model="hi" placeholder="上限"/>
      </el-space>
      <template #footer>
        <el-button @click="settingsVisible = false">取消</el-button>
        <el-button type="primary" @click="save">保存范围</el-button>
      </template>
    </el-dialog>
  </div>
</template>
