<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { houseApi, type HouseKpiVo, type HouseVo } from '@/api/modules/house'
import KpiStrip, { type KpiItem } from '@/components/business/KpiStrip.vue'
import PageSearchCard from '@/components/business/PageSearchCard.vue'
import PageTableCard from '@/components/business/PageTableCard.vue'
import { useTablePagination } from '@/composables/web/useTablePagination'
import { fenToYuan } from '@/store/modules/adminData'

const loading = ref(false)
const failed = ref(false)
const houses = ref<HouseVo[]>([])
const kpiData = ref<HouseKpiVo>({
  totalCount: 0,
  approvedCount: 0,
  unverifiedCount: 0,
  totalArrearsFen: 0,
})

const query = reactive({
  building: '',
})
const appliedBuilding = ref('')

async function reload() {
  loading.value = true
  failed.value = false
  try {
    const [kpi, pageRes] = await Promise.all([
      houseApi.getKpi(1),
      houseApi.pageHouses({ communityId: 1, current: 1, size: 500 }),
    ])
    kpiData.value = kpi
    houses.value = pageRes.records || []
  } catch {
    failed.value = true
  } finally {
    loading.value = false
  }
}

onMounted(reload)

const buildingOptions = computed(() => {
  const set = new Set<string>()
  for (const h of houses.value) {
    if (h.building) set.add(h.building)
  }
  return Array.from(set).sort((a, b) => a.localeCompare(b, 'zh-CN', { numeric: true }))
})

const filteredHouses = computed(() =>
  appliedBuilding.value ? houses.value.filter((h) => h.building === appliedBuilding.value) : houses.value,
)

const kpis = computed<KpiItem[]>(() => {
  if (!appliedBuilding.value) {
    return [
      { label: '在册房屋总数', value: `${kpiData.value.totalCount} 户`, sub: '含住宅及底层商铺', icon: 'home', tone: 'default' },
      { label: '已通过认证', value: `${kpiData.value.approvedCount} 户`, sub: '可正常线上缴费与报修', icon: 'check', tone: 'primary' },
      { label: '待审核 / 未认证', value: `${kpiData.value.unverifiedCount} 户`, sub: '需管家协助核验产权', icon: 'verify', tone: 'warning' },
      { label: '当前欠费总额', value: `¥${fenToYuan(kpiData.value.totalArrearsFen)}`, sub: '实时同步房屋台账余额', icon: 'receipt', tone: 'danger' },
    ]
  }
  const rows = filteredHouses.value
  const approved = rows.filter((h) => h.authStatus === 'approved').length
  const arrears = rows.reduce((sum, h) => sum + (h.arrearsFen || 0), 0)
  return [
    { label: '在册房屋总数', value: `${rows.length} 户`, sub: `${appliedBuilding.value} 范围`, icon: 'home', tone: 'default' },
    { label: '已通过认证', value: `${approved} 户`, sub: '可正常线上缴费与报修', icon: 'check', tone: 'primary' },
    { label: '待审核 / 未认证', value: `${rows.length - approved} 户`, sub: '需管家协助核验产权', icon: 'verify', tone: 'warning' },
    { label: '当前欠费总额', value: `¥${fenToYuan(arrears)}`, sub: `${appliedBuilding.value} 欠费汇总`, icon: 'receipt', tone: 'danger' },
  ]
})

const buildingRows = computed(() => {
  const groups = new Map<string, HouseVo[]>()
  for (const h of filteredHouses.value) {
    const key = h.building || '未分配楼栋'
    const bucket = groups.get(key)
    if (bucket) bucket.push(h)
    else groups.set(key, [h])
  }
  return Array.from(groups, ([building, rows]) => {
    const approved = rows.filter((r) => r.authStatus === 'approved').length
    const unverified = rows.length - approved
    const arrearsCount = rows.filter((r) => (r.arrearsFen || 0) > 0).length
    const arrearsFen = rows.reduce((sum, r) => sum + (r.arrearsFen || 0), 0)
    const rate = rows.length ? `${((approved * 100) / rows.length).toFixed(1)}%` : '—'
    return {
      building,
      total: rows.length,
      approved,
      unverified,
      rate,
      arrearsCount,
      arrearsFen,
    }
  }).sort((a, b) => a.building.localeCompare(b.building, 'zh-CN', { numeric: true }))
})

const { page, pageSize, total, list, resetPage } = useTablePagination(buildingRows, 8)

function search() {
  appliedBuilding.value = query.building
  resetPage()
}

function reset() {
  query.building = ''
  search()
}
</script>

<template>
  <div v-loading="loading" class="flex h-full flex-col gap-3 overflow-hidden">
    <PageSearchCard title="房屋统计检索" @search="search" @reset="reset">
      <el-form :inline="true" :model="query" class="flex flex-wrap items-center">
        <el-form-item label="所属楼栋">
          <el-select v-model="query.building" placeholder="全部楼栋" clearable style="width: 150px">
            <el-option v-for="b in buildingOptions" :key="b" :label="b" :value="b" />
          </el-select>
        </el-form-item>
      </el-form>
    </PageSearchCard>

    <el-result v-if="failed" icon="error" title="房屋统计读取失败">
      <template #extra><el-button @click="reload">重新加载</el-button></template>
    </el-result>

    <template v-else>
      <KpiStrip :items="kpis" :cols="4" />

      <PageTableCard
        v-model:page="page"
        v-model:page-size="pageSize"
        :total="total"
        title="各楼栋房屋认证与欠费统计"
      >
        <template #actions>
          <el-button @click="reload">刷新统计</el-button>
        </template>

        <el-table :data="list" height="100%" border>
          <el-table-column prop="building" label="楼栋" min-width="110" align="center" />
          <el-table-column prop="total" label="房屋户数" width="105" align="center" />
          <el-table-column prop="approved" label="已认证" width="100" align="center" />
          <el-table-column prop="unverified" label="待审 / 未认证" width="120" align="center" />
          <el-table-column prop="rate" label="认证率" width="100" align="center" />
          <el-table-column prop="arrearsCount" label="欠费户数" width="100" align="center" />
          <el-table-column label="欠费总额（元）" min-width="130" align="center">
            <template #default="{ row }">
              <span class="tabular" :class="{ 'font-medium text-red-600': row.arrearsFen > 0 }">
                {{ fenToYuan(row.arrearsFen) }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="120" fixed="right" align="center">
            <template #default="{ row }">
              <el-button
                link
                type="primary"
                @click="$router.push({ name: 'HouseList', query: { building: row.building } })"
              >
                查看台账
              </el-button>
            </template>
          </el-table-column>
        </el-table>
      </PageTableCard>
    </template>
  </div>
</template>
