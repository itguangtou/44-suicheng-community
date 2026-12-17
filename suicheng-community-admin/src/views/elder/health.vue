<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import KpiStrip, { type KpiItem } from '@/components/business/KpiStrip.vue'
import NoticeBanner from '@/components/business/NoticeBanner.vue'
import PageSearchCard from '@/components/business/PageSearchCard.vue'
import PageTableCard from '@/components/business/PageTableCard.vue'
import { useTablePagination } from '@/composables/web/useTablePagination'
import { useAdminDataStore } from '@/store/modules/adminData'
import type { ElderAlertRow } from '@/types/admin'

const store = useAdminDataStore()

const query = reactive({
  keyword: '',
  level: '',
  status: '',
})

const filtered = computed(() =>
  store.elderAlerts.filter((a) => {
    if (query.level && a.level !== query.level) return false
    if (query.status && a.status !== query.status) return false
    if (query.keyword.trim() && !a.elderName.includes(query.keyword.trim()) && !a.detail.includes(query.keyword.trim())) return false
    return true
  }),
)

const { page, pageSize, total, list, resetPage } = useTablePagination(filtered, 8)

const kpis = computed<KpiItem[]>(() => [
  { label: '待处置告警', value: `${store.elderAlerts.filter((a) => a.status === 'pending').length} 起`, sub: '要求 5 分钟内接警回拨', icon: 'bell', tone: 'danger' },
  { label: '本周体征录入总数', value: '64 次', sub: '含血压/血糖/心率/血氧', icon: 'pulse', tone: 'primary' },
  { label: '定制监测计划', value: `${store.elderArchives.length} 份`, sub: '按基础慢病风险定制', icon: 'clipboard', tone: 'info' },
  { label: '告警闭环处置率', value: '100%', sub: '每次随访均需填报结论', icon: 'check' },
])

const monitorPlans = [
  { elder: '陈奶奶', room: '1栋2单元302室', items: '每日早晚血压 + 每周三血氧', doctor: '社区家庭医生林主任', status: '执行中' },
  { elder: '张大爷', room: '3栋2单元501室', items: '每周2次空腹血糖 + 血压记录', doctor: '社区家庭医生林主任', status: '执行中' },
]

const handleVisible = ref(false)
const planVisible = ref(false)
const activeAlert = ref<ElderAlertRow | null>(null)
const handleNote = ref('')

function openHandle(raw: unknown) {
  activeAlert.value = raw as ElderAlertRow
  handleNote.value = ''
  handleVisible.value = true
}

function submitHandle() {
  if (!activeAlert.value || !handleNote.value.trim()) {
    ElMessage.warning('请填写接警处置与随访结论')
    return
  }
  store.handleElderAlert(activeAlert.value.id, handleNote.value.trim())
  handleVisible.value = false
  ElMessage.success('已完结告警处置并写入健康档案')
}

function resetSearch() {
  query.keyword = ''
  query.level = ''
  query.status = ''
  resetPage()
}
</script>

<template>
  <div class="flex h-full flex-col gap-4 overflow-hidden">
    <KpiStrip :items="kpis" :cols="4" />

    <NoticeBanner
      type="info"
      title="医疗合规与数据边界"
      text="体征监测预警仅用于居家日常风险早筛与物业紧急联动核实，不替代正规医院临床诊断；出现持续异常须同步建议家属送医。"
    />

    <PageSearchCard title="健康告警检索" @search="resetPage" @reset="resetSearch">
      <el-form :inline="true" :model="query" class="flex flex-wrap items-center">
        <el-form-item label="长者/详情">
          <el-input v-model="query.keyword" placeholder="长者姓名 / 告警详情" clearable style="width: 190px" />
        </el-form-item>
        <el-form-item label="告警级别">
          <el-select v-model="query.level" placeholder="全部级别" clearable style="width: 120px">
            <el-option label="紧急" value="紧急" />
            <el-option label="关注" value="关注" />
          </el-select>
        </el-form-item>
        <el-form-item label="处置状态">
          <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 120px">
            <el-option label="待接警" value="pending" />
            <el-option label="已闭环" value="resolved" />
          </el-select>
        </el-form-item>
      </el-form>
    </PageSearchCard>

    <PageTableCard
      v-model:page="page"
      v-model:page-size="pageSize"
      title="健康监测超阈与 SOS 预警台账"
      :total="total"
    >
      <template #actions>
        <el-button @click="planVisible = true">定制监测计划</el-button>
        <el-button @click="store.simulateAlert(); ElMessage.warning('已模拟触发一条体征超阈预警')">模拟新增预警</el-button>
      </template>

      <el-table :data="list" height="100%" border>
        <el-table-column prop="elderName" label="长者" width="88" />
        <el-table-column prop="room" label="房号" width="136" />
        <el-table-column prop="alertType" label="预警来源" width="96" align="center" />
        <el-table-column label="级别" width="76" align="center">
          <template #default="{ row }">
            <el-tag :type="row.level === '紧急' ? 'danger' : 'warning'" size="small">{{ row.level }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="detail" label="异常指标 / 触发说明" min-width="220" />
        <el-table-column prop="targetNotify" label="推送对象" min-width="180" show-overflow-tooltip />
        <el-table-column label="触发时间" width="142">
          <template #default="{ row }"><span class="tabular">{{ row.createTime }}</span></template>
        </el-table-column>
        <el-table-column label="状态" width="88" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 'pending' ? 'danger' : 'success'" size="small">
              {{ row.status === 'pending' ? '待接警' : '已处置' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="110" fixed="right" align="center">
          <template #default="{ row }">
            <el-button
              v-if="row.status === 'pending'"
              link
              type="danger"
              @click="openHandle(row)"
            >
              接警处置
            </el-button>
            <span v-else class="text-xs text-[#6b7280]" :title="row.handleNote">已归档</span>
          </template>
        </el-table-column>
      </el-table>
    </PageTableCard>

    <el-dialog v-model="planVisible" title="长者定制健康监测计划表" width="680px">
      <el-table :data="monitorPlans" size="small" border>
        <el-table-column prop="elder" label="长者" width="90" />
        <el-table-column prop="room" label="房号" width="145" />
        <el-table-column prop="items" label="监测频次与指标" min-width="190" />
        <el-table-column prop="doctor" label="责任家庭医生" width="150" />
        <el-table-column prop="status" label="状态" width="84" align="center" />
      </el-table>
    </el-dialog>

    <el-dialog v-model="handleVisible" title="异常预警接警处置" width="440px">
      <div v-if="activeAlert" class="space-y-3">
        <div class="rounded bg-[#fef2f2] p-3 text-xs text-[#991b1b]">
          {{ activeAlert.elderName }}（{{ activeAlert.room }}）：{{ activeAlert.detail }}
        </div>
        <el-input v-model="handleNote" type="textarea" :rows="3" placeholder="记录电话回访、上门核实及通知家属情况" />
      </div>
      <template #footer>
        <el-button @click="handleVisible = false">取消</el-button>
        <el-button type="primary" @click="submitHandle">确认处置完结</el-button>
      </template>
    </el-dialog>
  </div>
</template>
