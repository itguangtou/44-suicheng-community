<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import * as echarts from 'echarts'
import AppIcon from '@/components/common/AppIcon.vue'
import KpiStrip, { type KpiItem } from '@/components/business/KpiStrip.vue'
import NoticeBanner from '@/components/business/NoticeBanner.vue'
import { fenToYuan, useAdminDataStore } from '@/store/modules/adminData'

const router = useRouter()
const store = useAdminDataStore()

const barChartRef = ref<HTMLElement>()
const repairChartRef = ref<HTMLElement>()
let barChart: echarts.ECharts | null = null
let repairChart: echarts.ECharts | null = null

const totalReceivable = computed(() => store.bills.reduce((sum, b) => sum + b.amount, 0))
const totalPaid = computed(() => store.bills.filter((b) => b.status === 'paid').reduce((sum, b) => sum + b.amount, 0))
const feeRate = computed(() => (totalReceivable.value ? ((totalPaid.value / totalReceivable.value) * 100).toFixed(1) : '0.0'))
const verifiedHouses = computed(() => store.houses.filter((h) => h.authStatus === 'approved').length)
const mallGmv = computed(() => store.merchants.reduce((sum, m) => sum + m.monthGmv, 0))

const kpis = computed<KpiItem[]>(() => [
  { label: '本期应收物业费', value: `¥${fenToYuan(totalReceivable.value)}`, sub: `共 ${store.bills.length} 笔账单`, icon: 'receipt', tone: 'default' },
  { label: '已收金额与收缴率', value: `¥${fenToYuan(totalPaid.value)}`, sub: `当前收缴率 ${feeRate.value}%`, icon: 'check', tone: 'primary' },
  { label: '已认证房屋户数', value: `${verifiedHouses.value} 户`, sub: `在册房屋总计 ${store.houses.length} 户`, icon: 'home', tone: 'info' },
  { label: '近30天商城 GMV', value: `¥${fenToYuan(mallGmv.value)}`, sub: `活跃入驻商户 ${store.merchants.filter((m) => m.status === 'approved').length} 家`, icon: 'bag', tone: 'warning' },
])

const todoItems = computed(() => [
  { label: '业主认证待审核', count: store.badges.verify, path: '/house/verify', icon: 'verify' },
  { label: '报修工单待派单', count: store.badges.repairs, path: '/repair/list', icon: 'wrench' },
  { label: '商家入驻待初审', count: store.badges.merchants, path: '/mall/merchants', icon: 'store' },
  { label: '售后纠纷待仲裁', count: store.badges.orders, path: '/mall/orders', icon: 'bag' },
  { label: '待结算商户单据', count: store.badges.settlement, path: '/mall/settlement', icon: 'wallet' },
  { label: '养老体征超阈预警', count: store.badges.elderHealth, path: '/elder/health', icon: 'pulse' },
])

const merchantRanks = computed(() =>
  [...store.merchants]
    .filter((m) => m.status === 'approved')
    .sort((a, b) => b.monthGmv - a.monthGmv),
)

function initCharts() {
  if (barChartRef.value) {
    barChart = echarts.init(barChartRef.value)
    barChart.setOption({
      tooltip: { trigger: 'axis' },
      grid: { left: 42, right: 16, top: 24, bottom: 28 },
      xAxis: {
        type: 'category',
        data: ['7月', '8月', '9月', '10月', '11月', '12月'],
        axisLine: { lineStyle: { color: '#e5e7eb' } },
        axisLabel: { color: '#6b7280', fontSize: 12 },
      },
      yAxis: {
        type: 'value',
        max: 100,
        axisLabel: { color: '#6b7280', formatter: '{value}%', fontSize: 11 },
        splitLine: { lineStyle: { color: '#f3f4f6' } },
      },
      series: [
        {
          name: '收缴率',
          type: 'bar',
          barWidth: 26,
          data: [91.2, 93.4, 94.8, 92.6, 95.1, Number(feeRate.value)],
          itemStyle: { color: '#0e8a5f', borderRadius: [4, 4, 0, 0] },
        },
      ],
    })
  }

  if (repairChartRef.value) {
    repairChart = echarts.init(repairChartRef.value)
    repairChart.setOption({
      tooltip: { trigger: 'axis' },
      grid: { left: 72, right: 24, top: 14, bottom: 24 },
      xAxis: {
        type: 'value',
        axisLabel: { color: '#6b7280', fontSize: 11 },
        splitLine: { lineStyle: { color: '#f3f4f6' } },
      },
      yAxis: {
        type: 'category',
        data: ['管道疏通', '电梯维保', '门窗维修', '公共照明', '室内水电'],
        axisLine: { lineStyle: { color: '#e5e7eb' } },
        axisLabel: { color: '#374151', fontSize: 12 },
      },
      series: [
        {
          name: '本月工单量',
          type: 'bar',
          barWidth: 14,
          data: [14, 19, 24, 31, 48],
          itemStyle: { color: '#3b82f6', borderRadius: [0, 4, 4, 0] },
        },
      ],
    })
  }
}

function handleResize() {
  barChart?.resize()
  repairChart?.resize()
}

onMounted(() => {
  initCharts()
  window.addEventListener('resize', handleResize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  barChart?.dispose()
  repairChart?.dispose()
})
</script>

<template>
  <div class="space-y-4">
    <KpiStrip :items="kpis" :cols="4" />

    <!-- 中段：2列 ECharts 图表卡 -->
    <div class="grid grid-cols-1 gap-4 lg:grid-cols-2">
      <section class="rounded-lg border border-[#e5e7eb] bg-white">
        <div class="flex items-center justify-between border-b border-[#eef0f3] px-5 py-3">
          <div class="flex items-center gap-2 text-[14px] font-semibold text-[#111827]">
            <AppIcon name="chart" :size="15" class="text-[#0e8a5f]" />
            <span>近6个月物业费收缴率趋势</span>
          </div>
          <span class="text-xs text-[#8c959f]">单位：%</span>
        </div>
        <div ref="barChartRef" class="h-[250px] w-full px-2 py-2" />
      </section>

      <section class="rounded-lg border border-[#e5e7eb] bg-white">
        <div class="flex items-center justify-between border-b border-[#eef0f3] px-5 py-3">
          <div class="flex items-center gap-2 text-[14px] font-semibold text-[#111827]">
            <AppIcon name="wrench" :size="15" class="text-[#0e8a5f]" />
            <span>本月报修工单类型分布</span>
          </div>
          <span class="text-xs text-[#8c959f]">按专业班组统计</span>
        </div>
        <div ref="repairChartRef" class="h-[250px] w-full px-2 py-2" />
      </section>
    </div>

    <!-- 下段：2列运营卡（待处理事项跳转清单 + 近30天商家成交排行） -->
    <div class="grid grid-cols-1 gap-4 lg:grid-cols-2">
      <section class="rounded-lg border border-[#e5e7eb] bg-white">
        <div class="flex items-center justify-between border-b border-[#eef0f3] px-5 py-3">
          <div class="flex items-center gap-2 text-[14px] font-semibold text-[#111827]">
            <AppIcon name="bell" :size="15" class="text-[#0e8a5f]" />
            <span>待处理事项快速调度</span>
          </div>
          <span class="text-xs text-[#8c959f]">点击条目直达业务页</span>
        </div>
        <div class="grid grid-cols-1 gap-2.5 p-5 sm:grid-cols-2">
          <button
            v-for="item in todoItems"
            :key="item.path"
            type="button"
            class="flex cursor-pointer items-center justify-between rounded-md border border-[#eef0f3] bg-[#fafafb] px-3.5 py-2.5 text-left transition hover:border-[#0e8a5f] hover:bg-[#eef8f4]"
            @click="router.push(item.path)"
          >
            <div class="flex items-center gap-2">
              <AppIcon :name="item.icon" :size="15" class="text-[#4b5563]" />
              <span class="text-[13px] font-medium text-[#111827]">{{ item.label }}</span>
            </div>
            <span
              class="tabular rounded-full px-2 py-0.5 text-xs font-semibold"
              :class="item.count > 0 ? 'bg-[#eef8f4] text-[#0e8a5f]' : 'bg-[#f3f4f6] text-[#6b7280]'"
            >
              {{ item.count }}
            </span>
          </button>
        </div>
      </section>

      <section class="rounded-lg border border-[#e5e7eb] bg-white">
        <div class="flex items-center justify-between border-b border-[#eef0f3] px-5 py-3">
          <div class="flex items-center gap-2 text-[14px] font-semibold text-[#111827]">
            <AppIcon name="store" :size="15" class="text-[#0e8a5f]" />
            <span>近30天社区商户成交排行</span>
          </div>
          <el-button link type="primary" @click="router.push('/mall/merchants')">查看台账</el-button>
        </div>
        <div class="p-5">
          <el-table :data="merchantRanks" size="small" border>
            <el-table-column type="index" label="排名" width="58" align="center" />
            <el-table-column prop="name" label="商户名称" min-width="140" />
            <el-table-column prop="category" label="经营类目" width="96" />
            <el-table-column label="服务评分" width="84" align="center">
              <template #default="{ row }">
                <span class="tabular font-medium text-[#d97706]">{{ row.score.toFixed(1) }}</span>
              </template>
            </el-table-column>
            <el-table-column label="30日成交额" width="110" align="right">
              <template #default="{ row }">
                <span class="tabular font-semibold text-[#111827]">¥{{ fenToYuan(row.monthGmv) }}</span>
              </template>
            </el-table-column>
          </el-table>
        </div>
      </section>
    </div>

    <NoticeBanner
      type="success"
      title="资金合规路径说明"
      text="业主物业缴费资金直入物业企业对公/微信商户收款户，社区商城交易经平台担保、业主确认收货后按 T+7 周期分账结算，资金路径清晰可溯。"
    />
  </div>
</template>
