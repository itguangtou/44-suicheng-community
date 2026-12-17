<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import KpiStrip, { type KpiItem } from '@/components/business/KpiStrip.vue'
import PageSearchCard from '@/components/business/PageSearchCard.vue'
import PageTableCard from '@/components/business/PageTableCard.vue'
import { useTablePagination } from '@/composables/web/useTablePagination'
import { useAdminDataStore } from '@/store/modules/adminData'
import type { RepairRow } from '@/types/admin'

const store = useAdminDataStore()

const query = reactive({
  keyword: '',
  areaType: '',
  status: '',
})

const filtered = computed(() =>
  store.repairs.filter((r) => {
    if (query.status && r.status !== query.status) return false
    if (query.areaType && r.areaType !== query.areaType) return false
    if (query.keyword.trim()) {
      const kw = query.keyword.trim()
      if (!r.no.includes(kw) && !r.room.includes(kw) && !r.category.includes(kw) && !r.desc.includes(kw)) return false
    }
    return true
  }),
)

const { page, pageSize, total, list, resetPage } = useTablePagination(filtered, 8)

const kpis = computed<KpiItem[]>(() => [
  { label: '累计报修工单', value: `${store.repairs.length} 单`, sub: '含业主报修与巡检上报', icon: 'wrench' },
  { label: '待派单工单', value: `${store.repairs.filter((r) => r.status === 'pending').length} 单`, sub: '要求 30 分钟内响应派单', icon: 'bell', tone: 'danger' },
  { label: '处理中 / 待验收', value: `${store.repairs.filter((r) => r.status === 'processing' || r.status === 'done').length} 单`, sub: '维修师傅跟进中', icon: 'activity', tone: 'warning' },
  { label: '平均完工满意率', value: '98.1%', sub: '室内/公区分类考核', icon: 'check', tone: 'primary' },
])

const dispatchVisible = ref(false)
const traceVisible = ref(false)
const perfVisible = ref(false)
const activeRepair = ref<RepairRow | null>(null)
const selectedWorker = ref('')

const STATUS_MAP: Record<RepairRow['status'], { text: string; tag: 'danger' | 'warning' | 'success' | 'info' }> = {
  pending: { text: '待派单', tag: 'danger' },
  processing: { text: '处理中', tag: 'warning' },
  done: { text: '已完工', tag: 'success' },
  closed: { text: '已结单', tag: 'info' },
}

function statusMeta(status: RepairRow['status']) {
  return STATUS_MAP[status] || { text: status, tag: 'info' as const }
}

function openDispatch(raw: unknown) {
  activeRepair.value = raw as RepairRow
  selectedWorker.value = store.workers[0]?.name || ''
  dispatchVisible.value = true
}

function confirmDispatch() {
  if (!activeRepair.value || !selectedWorker.value) return
  store.dispatchRepair(activeRepair.value.id, selectedWorker.value)
  dispatchVisible.value = false
  ElMessage.success(`已派单给 ${selectedWorker.value}`)
}

function openTrace(raw: unknown) {
  activeRepair.value = raw as RepairRow
  traceVisible.value = true
}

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
            <el-option label="室内" value="室内" />
            <el-option label="公共区域" value="公共区域" />
          </el-select>
        </el-form-item>
        <el-form-item label="工单状态">
          <el-radio-group v-model="query.status" @change="resetPage">
            <el-radio-button value="">全部</el-radio-button>
            <el-radio-button value="pending">待派单</el-radio-button>
            <el-radio-button value="processing">处理中</el-radio-button>
            <el-radio-button value="done">已完工</el-radio-button>
            <el-radio-button value="closed">已结单</el-radio-button>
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
        <el-button @click="perfVisible = true">人员绩效与规范</el-button>
        <el-button @click="ElMessage.success('已导出本月工单台账')">导出台账</el-button>
      </template>

      <el-table :data="list" height="100%" border>
        <el-table-column prop="no" label="工单编号" width="136">
          <template #default="{ row }"><span class="tabular font-medium">{{ row.no }}</span></template>
        </el-table-column>
        <el-table-column prop="areaType" label="区域" width="84" align="center" />
        <el-table-column prop="category" label="故障类目" width="90" align="center" />
        <el-table-column prop="room" label="位置 / 房号" min-width="150" />
        <el-table-column prop="desc" label="故障描述" min-width="200" show-overflow-tooltip />
        <el-table-column prop="expectTime" label="期望时段" width="145" />
        <el-table-column label="维修师傅" width="102" align="center">
          <template #default="{ row }">
            <span>{{ row.workerName || '待指派' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="86" align="center">
          <template #default="{ row }">
            <el-tag :type="statusMeta(row.status).tag" size="small">{{ statusMeta(row.status).text }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="175" fixed="right" align="center">
          <template #default="{ row }">
            <el-button v-if="row.status === 'pending'" link type="primary" @click="openDispatch(row)">派单</el-button>
            <el-button
              v-else-if="row.status === 'processing'"
              link
              type="warning"
              @click="store.advanceRepair(row.id, 'done', '维修师傅已现场修复并上传结果，标记完工'); ElMessage.success('已标记完工')"
            >
              完工
            </el-button>
            <el-button
              v-else-if="row.status === 'done'"
              link
              type="primary"
              @click="store.advanceRepair(row.id, 'closed', '客服回访业主确认修复满意，正式结单'); ElMessage.success('已结单归档')"
            >
              结单
            </el-button>
            <el-button link type="info" @click="openTrace(row)">流转详情</el-button>
          </template>
        </el-table-column>
      </el-table>
    </PageTableCard>

    <el-dialog v-model="perfVisible" title="工程班组维修绩效与流转规范" width="760px">
      <div class="space-y-4">
        <el-table :data="store.workers" size="small" border>
          <el-table-column prop="name" label="人员/班组" width="110" />
          <el-table-column prop="skill" label="擅长专业" min-width="120" />
          <el-table-column label="在办单" width="76" align="center">
            <template #default="{ row }"><span class="tabular">{{ row.activeCount }}</span></template>
          </el-table-column>
          <el-table-column label="本月完工" width="82" align="center">
            <template #default="{ row }"><span class="tabular">{{ row.monthDone }}</span></template>
          </el-table-column>
          <el-table-column label="均耗时" width="78" align="center">
            <template #default="{ row }"><span class="tabular">{{ row.avgHours }}h</span></template>
          </el-table-column>
          <el-table-column label="好评率" width="84" align="right">
            <template #default="{ row }"><span class="tabular font-medium text-[#0e8a5f]">{{ row.satisfaction }}%</span></template>
          </el-table-column>
        </el-table>
        <div class="space-y-1.5 rounded-md border border-[#eef0f3] bg-[#fafafb] p-3.5 text-[12.5px] text-[#4b5563]">
          <div class="font-semibold text-[#111827]">物业工程工单流转规范</div>
          <div>1. 紧急停水停电、电梯困人或漏水险情：要求 15 分钟内响应派单。</div>
          <div>2. 公共区域报修归物业维保承担；室内专有部分按配件报价经业主确认后施工。</div>
          <div>3. 标记「已完工」后须推送业主端评价确认，回访无异议后由主管「已结单」归档。</div>
        </div>
      </div>
    </el-dialog>

    <el-dialog v-model="dispatchVisible" title="指派维修师傅" width="460px">
      <div class="space-y-3">
        <div class="text-xs text-[#6b7280]">工单：{{ activeRepair?.no }} · {{ activeRepair?.room }}</div>
        <el-radio-group v-model="selectedWorker" class="flex w-full flex-col gap-2">
          <el-radio
            v-for="w in store.workers"
            :key="w.name"
            :value="w.name"
            class="mr-0! w-full rounded-md border border-[#eef0f3] px-3 py-2"
          >
            <span class="font-medium text-[#111827]">{{ w.name }}</span>
            <span class="ml-2 text-xs text-[#6b7280]">{{ w.skill }} · 当前在办 {{ w.activeCount }} 单</span>
          </el-radio>
        </el-radio-group>
      </div>
      <template #footer>
        <el-button @click="dispatchVisible = false">取消</el-button>
        <el-button type="primary" @click="confirmDispatch">确认派单</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="traceVisible" title="工单处理时间轴" width="480px">
      <el-timeline v-if="activeRepair">
        <el-timeline-item
          v-for="(t, i) in activeRepair.timeline"
          :key="i"
          :timestamp="t.time"
          placement="top"
        >
          {{ t.text }}
        </el-timeline-item>
      </el-timeline>
    </el-dialog>
  </div>
</template>
