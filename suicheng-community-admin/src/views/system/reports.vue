<script setup lang="ts">
import { computed, ref } from 'vue'
import { ElMessage } from 'element-plus'
import AppIcon from '@/components/common/AppIcon.vue'
import KpiStrip, { type KpiItem } from '@/components/business/KpiStrip.vue'

const period = ref<'month' | 'quarter' | 'year'>('month')

const kpis = computed<KpiItem[]>(() => {
  const mult = period.value === 'year' ? 12 : period.value === 'quarter' ? 3 : 1
  return [
    { label: '物业基础收费额', value: `¥${(18420 * mult).toLocaleString()}`, sub: '综合收缴率 95.4%', icon: 'receipt', tone: 'primary' },
    { label: '社区商城服务费', value: `¥${(4680 * mult).toLocaleString()}`, sub: '商家成交按约计提', icon: 'coins', tone: 'info' },
    { label: '便民上门营收', value: `¥${(6280 * mult).toLocaleString()}`, sub: '物业自营家政/维保', icon: 'wrench' },
    { label: '工单按时闭环率', value: '97.8%', sub: '平均响应 21 分钟', icon: 'check', tone: 'primary' },
  ]
})

const monthlyRows = [
  { month: '2026-10', feeRate: '95.4%', mallGmv: '¥129,430', repairDone: '136 单', mom: '+6.8%' },
  { month: '2026-09', feeRate: '94.8%', mallGmv: '¥121,180', repairDone: '129 单', mom: '+4.2%' },
  { month: '2026-08', feeRate: '93.4%', mallGmv: '¥116,200', repairDone: '142 单', mom: '+3.1%' },
  { month: '2026-07', feeRate: '91.2%', mallGmv: '¥112,700', repairDone: '118 单', mom: '+2.5%' },
]

const efficiencyList = [
  { label: '报修 30 分钟派单率', val: 96 },
  { label: '物业费线上自助缴费占比', val: 89 },
  { label: '居家养老双确认规范率', val: 100 },
  { label: '社区公告 24h 触达率', val: 84 },
]

const revenueMix = [
  { source: '社区直营上门服务（保洁/管道/清洗）', orders: 142, revenue: '¥13,680.00', share: '46.5%' },
  { source: '周边入驻商户平台技术服务费', orders: 615, revenue: '¥4,680.00', share: '15.9%' },
  { source: '居家养老政府购买服务结算', orders: 148, revenue: '¥8,920.00', share: '30.3%' },
  { source: '访客临时停车与便民充电运维分成', orders: 310, revenue: '¥2,140.00', share: '7.3%' },
]
</script>

<template>
  <div class="space-y-4">
    <!-- 顶部周期切换与导出条 -->
    <section class="flex flex-wrap items-center justify-between gap-3 rounded-lg border border-[#e5e7eb] bg-white px-5 py-3">
      <div class="flex items-center gap-3">
        <span class="text-[14px] font-semibold text-[#111827]">统计周期</span>
        <el-radio-group v-model="period" size="small">
          <el-radio-button value="month">本月</el-radio-button>
          <el-radio-button value="quarter">本季度</el-radio-button>
          <el-radio-button value="year">本年度</el-radio-button>
        </el-radio-group>
      </div>
      <div class="flex items-center gap-2">
        <el-button @click="ElMessage.success('已导出经营分析 Excel 报表')">导出报表</el-button>
        <el-button type="primary" @click="ElMessage.success('正在生成社区经营汇总 PDF')">导出 PDF</el-button>
      </div>
    </section>

    <KpiStrip :items="kpis" :cols="4" />

    <div class="grid grid-cols-1 gap-4 lg:grid-cols-2">
      <section class="rounded-lg border border-[#e5e7eb] bg-white">
        <div class="flex items-center gap-2 border-b border-[#eef0f3] px-5 py-3 text-[14px] font-semibold text-[#111827]">
          <AppIcon name="report" :size="15" class="text-[#0e8a5f]" />
          <span>月度经营指标环比明细</span>
        </div>
        <div class="p-5">
          <el-table :data="monthlyRows" size="small" border>
            <el-table-column prop="month" label="统计月份" width="96" align="center" />
            <el-table-column prop="feeRate" label="收缴率" width="84" align="center" />
            <el-table-column prop="mallGmv" label="商城 GMV" width="110" align="right" />
            <el-table-column prop="repairDone" label="完工工单" width="90" align="center" />
            <el-table-column label="营收环比" align="right">
              <template #default="{ row }"><span class="tabular font-medium text-[#0e8a5f]">{{ row.mom }}</span></template>
            </el-table-column>
          </el-table>
        </div>
      </section>

      <section class="rounded-lg border border-[#e5e7eb] bg-white">
        <div class="flex items-center gap-2 border-b border-[#eef0f3] px-5 py-3 text-[14px] font-semibold text-[#111827]">
          <AppIcon name="activity" :size="15" class="text-[#0e8a5f]" />
          <span>服务响应与数字化运营效率</span>
        </div>
        <div class="space-y-3.5 p-5">
          <div v-for="item in efficiencyList" :key="item.label">
            <div class="mb-1 flex justify-between text-xs text-[#374151]">
              <span>{{ item.label }}</span>
              <span class="tabular font-semibold text-[#0e8a5f]">{{ item.val }}%</span>
            </div>
            <el-progress :percentage="item.val" :show-text="false" :stroke-width="8" />
          </div>
        </div>
      </section>
    </div>

    <section class="rounded-lg border border-[#e5e7eb] bg-white">
      <div class="flex items-center gap-2 border-b border-[#eef0f3] px-5 py-3 text-[14px] font-semibold text-[#111827]">
        <AppIcon name="coins" :size="15" class="text-[#0e8a5f]" />
        <span>社区增值服务营收构成</span>
      </div>
      <div class="p-5">
        <el-table :data="revenueMix" border>
          <el-table-column prop="source" label="营收来源项" min-width="220" />
          <el-table-column label="关联笔数" width="104" align="center">
            <template #default="{ row }"><span class="tabular">{{ row.orders }}</span></template>
          </el-table-column>
          <el-table-column label="本期实收" width="130" align="right">
            <template #default="{ row }"><span class="tabular font-semibold text-[#111827]">{{ row.revenue }}</span></template>
          </el-table-column>
          <el-table-column label="占比" width="100" align="right">
            <template #default="{ row }"><span class="tabular text-[#0e8a5f]">{{ row.share }}</span></template>
          </el-table-column>
        </el-table>
      </div>
    </section>
  </div>
</template>
