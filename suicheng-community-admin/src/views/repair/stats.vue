<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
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
}

const tickets = ref<Ticket[]>([])
const loading = ref(false)
const failed = ref(false)

const query = reactive({
  range: null as [string, string] | null,
  areaType: '',
})
const applied = reactive({
  range: null as [string, string] | null,
  areaType: '',
})

async function reload() {
  loading.value = true
  failed.value = false
  try {
    tickets.value = (await http.get<Ticket[]>('/repairs/desk')) || []
  } catch {
    failed.value = true
  } finally {
    loading.value = false
  }
}

onMounted(reload)

const filtered = computed(() =>
  tickets.value.filter((t) => {
    if (applied.areaType && t.areaText !== applied.areaType) return false
    if (applied.range) {
      const month = (t.createTime || '').slice(0, 7)
      if (!month || month < applied.range[0] || month > applied.range[1]) return false
    }
    return true
  }),
)

function avgHours(rows: Ticket[]): string {
  const finished = rows.filter((t) => t.finishedAt && t.createTime)
  if (!finished.length) return '—'
  const ms = finished.reduce((sum, t) => sum + Math.max(0, Date.parse(t.finishedAt!) - Date.parse(t.createTime)), 0)
  return `${(ms / finished.length / 3600000).toFixed(1)} 小时`
}

const kpis = computed<KpiItem[]>(() => {
  const rows = filtered.value
  return [
    { label: '累计报修', value: String(rows.length), sub: '本小区', icon: 'wrench' },
    { label: '待派单', value: String(rows.filter((t) => t.status === 'pending').length), sub: '等待指派', icon: 'bell', tone: 'danger' },
    { label: '处理中', value: String(rows.filter((t) => t.status === 'serving').length), sub: '含已派单', icon: 'activity', tone: 'warning' },
    { label: '平均完工时长', value: avgHours(rows), sub: '提交至完工', icon: 'check', tone: 'primary' },
  ]
})

const categoryRows = computed(() => {
  const groups = new Map<string, Ticket[]>()
  for (const t of filtered.value) {
    const key = t.type || '未分类'
    const bucket = groups.get(key)
    if (bucket) bucket.push(t)
    else groups.set(key, [t])
  }
  return Array.from(groups, ([category, rows]) => {
    const pending = rows.filter((r) => r.status === 'pending').length
    const serving = rows.filter((r) => r.status === 'serving').length
    const finished = rows.filter((r) => r.status === 'finished' || Boolean(r.finishedAt)).length
    const rate = rows.length ? `${((finished * 100) / rows.length).toFixed(1)}%` : '—'
    return {
      category,
      total: rows.length,
      pending,
      serving,
      finished,
      rate,
      avgDuration: avgHours(rows),
    }
  }).sort((a, b) => b.total - a.total)
})

const { page, pageSize, total, list, resetPage } = useTablePagination(categoryRows, 8)

function search() {
  applied.range = query.range
  applied.areaType = query.areaType
  resetPage()
}

function reset() {
  query.range = null
  query.areaType = ''
  search()
}
</script>

<template>
  <div v-loading="loading" class="flex h-full flex-col gap-3 overflow-hidden">
    <PageSearchCard title="工单统计检索" @search="search" @reset="reset">
      <el-form :inline="true" :model="query" class="flex flex-wrap items-center">
        <el-form-item label="报修月份">
          <el-date-picker
            v-model="query.range"
            type="monthrange"
            value-format="YYYY-MM"
            start-placeholder="开始月份"
            end-placeholder="结束月份"
            range-separator="至"
          />
        </el-form-item>
        <el-form-item label="报修区域">
          <el-select v-model="query.areaType" placeholder="全部区域" clearable style="width: 130px">
            <el-option label="室内" value="户内" />
            <el-option label="公共区域" value="公共区域" />
          </el-select>
        </el-form-item>
      </el-form>
    </PageSearchCard>

    <el-result v-if="failed" icon="error" title="工单统计读取失败">
      <template #extra><el-button @click="reload">重新加载</el-button></template>
    </el-result>

    <template v-else>
      <KpiStrip :items="kpis" :cols="4" />

      <PageTableCard
        v-model:page="page"
        v-model:page-size="pageSize"
        :total="total"
        title="各故障类目统计"
      >
        <template #actions>
          <el-button @click="reload">刷新统计</el-button>
        </template>

        <el-table :data="list" height="100%" border>
          <el-table-column prop="category" label="故障类目" min-width="130" align="center" />
          <el-table-column prop="total" label="报修总数" width="110" align="center" />
          <el-table-column label="待派单" width="100" align="center">
            <template #default="{ row }">
              <span class="tabular" :class="{ 'font-medium text-red-600': row.pending > 0 }">{{ row.pending }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="serving" label="处理中" width="100" align="center" />
          <el-table-column prop="finished" label="已完工" width="100" align="center" />
          <el-table-column prop="rate" label="完工率" width="110" align="center" />
          <el-table-column prop="avgDuration" label="平均完工时长" min-width="125" align="center" />
          <el-table-column label="操作" width="120" fixed="right" align="center">
            <template #default="{ row }">
              <el-button
                link
                type="primary"
                @click="$router.push({ name: 'RepairList', query: { keyword: row.category, areaType: applied.areaType || undefined } })"
              >
                查看工单
              </el-button>
            </template>
          </el-table-column>
        </el-table>
      </PageTableCard>
    </template>
  </div>
</template>
