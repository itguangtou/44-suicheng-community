<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import * as echarts from 'echarts'
import AppIcon from '@/components/common/AppIcon.vue'
import KpiStrip, { type KpiItem } from '@/components/business/KpiStrip.vue'
import NoticeBanner from '@/components/business/NoticeBanner.vue'
import PageTableCard from '@/components/business/PageTableCard.vue'
import { useTablePagination } from '@/composables/web/useTablePagination'
import { useAdminDataStore } from '@/store/modules/adminData'

const store = useAdminDataStore()
const chartRef = ref<HTMLElement>()
let chart: echarts.ECharts | null = null

const kpis: KpiItem[] = [
  { label: '本月养老服务单', value: '148 单', sub: '环比上月 +14%', icon: 'elder', tone: 'primary' },
  { label: '补贴覆盖率', value: '82.4%', sub: '政府采购补贴抵扣', icon: 'wallet', tone: 'info' },
  { label: '双确认合规率', value: '100%', sub: '高风险服务无跳过确认', icon: 'check', tone: 'primary' },
  { label: '平均响应时长', value: '18 分钟', sub: '紧急接警 ≤5 分钟', icon: 'activity' },
  { label: '长者整体满意率', value: '99.2%', sub: '近90日服务评价均值', icon: 'review', tone: 'warning' },
]

const categoryRows = [
  { name: '老年助餐配送', count: 68, share: '45.9%', subsidy: '¥952.00' },
  { name: '上门助洁整理', count: 34, share: '23.0%', subsidy: '¥1,120.00' },
  { name: '专业安全助浴', count: 19, share: '12.8%', subsidy: '¥950.00' },
  { name: '陪同就医取药', count: 15, share: '10.1%', subsidy: '¥750.00' },
  { name: '健康体征监测', count: 12, share: '8.2%', subsidy: '¥0.00' },
]

const caregivers = computed(() => store.elderCaregivers)
const { page, pageSize, total, list } = useTablePagination(caregivers, 8)

onMounted(() => {
  if (!chartRef.value) return
  chart = echarts.init(chartRef.value)
  chart.setOption({
    tooltip: { trigger: 'axis' },
    grid: { left: 42, right: 16, top: 24, bottom: 26 },
    xAxis: { type: 'category', data: ['7月', '8月', '9月', '10月', '11月', '12月'], axisLine: { lineStyle: { color: '#e5e7eb' } }, axisLabel: { color: '#6b7280' } },
    yAxis: { type: 'value', splitLine: { lineStyle: { color: '#f3f4f6' } }, axisLabel: { color: '#6b7280' } },
    series: [{ name: '服务单量', type: 'bar', barWidth: 26, data: [96, 108, 118, 125, 130, 148], itemStyle: { color: '#0e8a5f', borderRadius: [4, 4, 0, 0] } }],
  })
})

onBeforeUnmount(() => chart?.dispose())
</script>

<template>
  <div class="flex min-h-full flex-col gap-4">
    <KpiStrip :items="kpis" :cols="5" />

    <div class="grid grid-cols-1 gap-4 lg:grid-cols-2">
      <section class="rounded-lg border border-[#e5e7eb] bg-white">
        <div class="flex items-center justify-between border-b border-[#eef0f3] px-5 py-3">
          <div class="flex items-center gap-2 text-[14px] font-semibold text-[#111827]">
            <AppIcon name="chart" :size="15" class="text-[#0e8a5f]" />
            <span>近6个月居家养老服务量趋势</span>
          </div>
          <span class="text-xs text-[#8c959f]">单位：单</span>
        </div>
        <div ref="chartRef" class="h-[245px] w-full px-2 py-2" />
      </section>

      <section class="rounded-lg border border-[#e5e7eb] bg-white">
        <div class="flex items-center gap-2 border-b border-[#eef0f3] px-5 py-3 text-[14px] font-semibold text-[#111827]">
          <AppIcon name="list" :size="15" class="text-[#0e8a5f]" />
          <span>各类养老服务结构分布</span>
        </div>
        <div class="p-5">
          <el-table :data="categoryRows" size="small" border>
            <el-table-column prop="name" label="服务类别" min-width="120" />
            <el-table-column label="本月单量" width="84" align="center">
              <template #default="{ row }"><span class="tabular font-medium">{{ row.count }}</span></template>
            </el-table-column>
            <el-table-column prop="share" label="占比" width="76" align="center" />
            <el-table-column prop="subsidy" label="补贴核销额" width="104" align="right" />
          </el-table>
        </div>
      </section>
    </div>

    <PageTableCard
      v-model:page="page"
      v-model:page-size="pageSize"
      title="护理员服务评分考核表"
      :total="total"
    >
      <el-table :data="list" height="100%" border>
        <el-table-column prop="name" label="护理员姓名" width="110" />
        <el-table-column prop="cert" label="持证资质" min-width="180" />
        <el-table-column label="从业年限" width="90" align="center">
          <template #default="{ row }"><span class="tabular">{{ row.years }} 年</span></template>
        </el-table-column>
        <el-table-column label="本月完单" width="94" align="center">
          <template #default="{ row }"><span class="tabular">{{ row.monthOrders }} 单</span></template>
        </el-table-column>
        <el-table-column label="今日已接" width="94" align="center">
          <template #default="{ row }"><span class="tabular">{{ row.todayOrders }} 单</span></template>
        </el-table-column>
        <el-table-column label="服务评分" width="94" align="center">
          <template #default="{ row }"><span class="tabular font-semibold text-[#0e8a5f]">{{ row.score.toFixed(2) }}</span></template>
        </el-table-column>
        <el-table-column label="在岗状态" width="96" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === '服务中' ? 'warning' : 'success'" size="small">{{ row.status }}</el-tag>
          </template>
        </el-table-column>
      </el-table>
    </PageTableCard>

    <NoticeBanner
      type="info"
      title="统计口径说明"
      text="养老服务单量按已完成双确认（或普通单本人确认）的订单统计；政府补贴额与护理员绩效直接关联每月民政对账归档。"
    />
  </div>
</template>
