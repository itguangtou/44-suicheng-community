<script setup lang="ts">
import { computed, reactive, ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import KpiStrip, { type KpiItem } from '@/components/business/KpiStrip.vue'
import PageSearchCard from '@/components/business/PageSearchCard.vue'
import PageTableCard from '@/components/business/PageTableCard.vue'
import { useTablePagination } from '@/composables/web/useTablePagination'
import { http } from '@/utils/http'

interface Ticket {
  id: string
  areaText: string
  room: string
  desc: string
  type: string
  status: string
  statusText: string
  score?: number
  createTime: string
  finishedAt?: string
  photoUrls: string[]
  timeline: { text: string; time: string }[]
}
interface Worker { id: string; name: string; phone: string; skill: string; load: number }
const workers = ref<Worker[]>([])
const tickets = ref<Ticket[]>([])
const active = ref<Ticket>()
const adding = ref(false)
const assigning = ref(false)
const draft = reactive({ name: '', phone: '', skill: '' })
const workerId = ref('')
const tracing = ref(false)

async function reload() {
  const [all, team] = await Promise.all([http.get<Ticket[]>('/repairs/desk'),http.get<Worker[]>('/repairs/workers')])
  tickets.value = all
  workers.value = team
}
onMounted(reload)

async function addWorker() {
  await http.post('/repairs/workers', { ...draft })
  adding.value = false
  Object.assign(draft, { name: '', phone: '', skill: '' })
  await reload()
}

async function act(id: string, action: string, label: string) {
  let note = ''
  if (['finish','visit','resolve'].includes(action)) {
    const r = await ElMessageBox.prompt('请输入处理记录', label, {
      inputValidator: (s: string) => !!s?.trim() && s.length <= 200 || '请填写 1 至 200 字',
    }).catch(() => null)
    if (!r) return
    note = r.value.trim()
  }
  await http.post('/repairs/desk/' + id, { action, note, workerId: action === 'assign' ? workerId.value : null })
  assigning.value = false
  ElMessage.success(label + '已记录')
  await reload()
}

const query = reactive({
  keyword: '',
  areaType: '',
  status: '',
})

const filtered = computed(() =>
  tickets.value.filter((r) => {
    if (query.status && r.status !== query.status) return false
    if (query.areaType && r.areaText !== query.areaType) return false
    if (query.keyword.trim()) {
      const kw = query.keyword.trim()
      if (!r.id.includes(kw) && !r.room.includes(kw) && !r.type.includes(kw) && !r.desc.includes(kw)) return false
    }
    return true
  }),
)

const { page, pageSize, total, list, resetPage } = useTablePagination(filtered, 8)

const duration = computed(() => {
  const finished = tickets.value.filter(t => t.finishedAt)
  if (!finished.length) return '—'
  const ms = finished.reduce((n,t) => n + Date.parse(t.finishedAt!) - Date.parse(t.createTime), 0)
  return (ms / finished.length / 3600000).toFixed(1) + ' 小时'
})
const kpis = computed<KpiItem[]>(() => [
  { label: '累计报修', value: String(tickets.value.length), sub: '本小区', icon: 'wrench' },
  { label: '待派单', value: String(tickets.value.filter(t => t.status === 'pending').length), sub: '等待指派', icon: 'bell', tone: 'danger' },
  { label: '处理中', value: String(tickets.value.filter(t => t.status === 'serving').length), sub: '含已派单', icon: 'activity', tone: 'warning' },
  { label: '平均完工时长', value: duration.value, sub: '提交至完工', icon: 'check', tone: 'primary' },
])

function resetSearch() {
  query.keyword = ''
  query.areaType = ''
  query.status = ''
  resetPage()
}
</script>

<template>
  <div class="flex h-full flex-col gap-4 overflow-hidden">
    <KpiStrip :items="kpis" :cols="4" />

    <PageSearchCard title="报修工单查询" @search="resetPage" @reset="resetSearch">
      <el-form :inline="true" :model="query" class="flex flex-wrap items-center">
        <el-form-item label="关键词">
          <el-input v-model="query.keyword" placeholder="工单号 / 房号 / 故障描述" clearable style="width: 200px" />
        </el-form-item>
        <el-form-item label="报修区域">
          <el-select v-model="query.areaType" placeholder="全部区域" clearable style="width: 120px">
            <el-option label="室内" value="户内" />
            <el-option label="公共区域" value="公共区域" />
          </el-select>
        </el-form-item>
        <el-form-item label="工单状态">
          <el-radio-group v-model="query.status" @change="resetPage">
            <el-radio-button value="">全部</el-radio-button>
            <el-radio-button value="pending">待派单</el-radio-button>
            <el-radio-button value="serving">处理中</el-radio-button>
            <el-radio-button value="completed">已完工</el-radio-button>

          </el-radio-group>
        </el-form-item>
      </el-form>
    </PageSearchCard>

    <PageTableCard
      v-model:page="page"
      v-model:page-size="pageSize"
      title="工程报修调度台账"
      :total="total"
    >
      <template #actions>
        <el-button @click="reload">刷新</el-button>
        <el-button type="primary" @click="adding = true">登记维修人员</el-button>
      </template>

      <el-table :data="list" height="100%" border>
        <el-table-column prop="id" label="工单编号" width="136">
          <template #default="{ row }"><span class="tabular font-medium">{{ row.id }}</span></template>
        </el-table-column>
        <el-table-column prop="areaText" label="区域" width="84" align="center" />
        <el-table-column prop="type" label="故障类目" width="90" align="center" />
        <el-table-column prop="room" label="位置 / 房号" min-width="150" />
        <el-table-column prop="desc" label="故障描述" min-width="200" show-overflow-tooltip />
        <el-table-column prop="expect" label="期望时段" width="145" />
        <el-table-column label="维修师傅" width="102" align="center">
          <template #default="{ row }">
            <span>{{ row.worker || '待指派' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="86" align="center">
          <template #default="{ row }">
            <el-tag size="small">{{ row.statusText }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="295" fixed="right">
          <template #default="{ row }">
            <el-button link @click="active = row as Ticket; tracing = true">详情</el-button>
            <template v-if="row.status !== 'completed'">
              <el-button link type="primary" @click="active = row as Ticket; workerId = ''; assigning = true">{{ row.worker ? '改派' : '派单' }}</el-button>
              <el-button link @click="act(row.id,'urge','催办')">催办</el-button>
              <el-button v-if="row.statusText === '已派单'" link @click="act(row.id,'arrive','到场')">到场</el-button>
              <el-button v-if="row.statusText === '处理中'" link @click="act(row.id,'finish','完工')">完工</el-button>
            </template>
            <el-button v-else link @click="act(row.id,'visit','回访')">{{ row.visited ? '追加回访' : '回访' }}</el-button>
            <el-button v-if="row.disputed" link type="danger" @click="act(row.id,'resolve','争议处理')">处理争议</el-button>
          </template>
        </el-table-column>
      </el-table>
    </PageTableCard>
    <el-dialog v-model="adding" title="登记维修人员" width="450px">
      <el-form label-width="80px">
        <el-form-item label="姓名"><el-input v-model="draft.name" maxlength="40" /></el-form-item>
        <el-form-item label="手机号"><el-input v-model="draft.phone" maxlength="11" /></el-form-item>
        <el-form-item label="班组技能"><el-input v-model="draft.skill" maxlength="40" /></el-form-item>
      </el-form>
      <template #footer><el-button type="primary" @click="addWorker">保存</el-button></template>
    </el-dialog>
    <el-dialog v-model="assigning" title="按在办负载选择维修人员" width="460px">
      <el-select v-model="workerId" placeholder="选择维修人员">
        <el-option v-for="w in workers" :key="w.id" :label="w.name+' · '+w.skill+' · 在办 '+w.load+' 单'" :value="w.id" />
      </el-select>
      <template #footer><el-button v-if="active" :disabled="!workerId" type="primary" @click="act(active.id,'assign','派单')">确认派单</el-button></template>
    </el-dialog>
    <el-drawer v-model="tracing" title="处理记录">
      <div v-if="active">
        <p>{{ active.room }} · {{ active.type }}</p>
        <p class="my-4">{{ active.desc }}</p>
        <el-image v-for="url in active.photoUrls" :key="url" :src="url" :preview-src-list="active.photoUrls" preview-teleported style="width:90px;height:90px" />
        <el-timeline class="mt-6">
          <el-timeline-item v-for="(event,i) in active.timeline" :key="i" :timestamp="event.time">{{ event.text }}</el-timeline-item>
        </el-timeline>
      </div>
    </el-drawer>
  </div>
</template>
