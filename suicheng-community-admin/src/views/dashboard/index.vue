<script setup lang="ts">
import { useMerchantTodos } from '@/store/modules/merchantTodos'
import { http } from '@/utils/http'
import { nextTick, computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import * as echarts from 'echarts'
import AppIcon from '@/components/common/AppIcon.vue'
import KpiStrip, { type KpiItem } from '@/components/business/KpiStrip.vue'
import NoticeBanner from '@/components/business/NoticeBanner.vue'
import { fenToYuan } from '@/store/modules/adminData'

const router = useRouter()
const todos = useMerchantTodos()
interface Overview {
  total?:number; unpaidAmount?:number; bills?:number; feeRate?:number; verified?:number; houses?:number
  pendingVerify?:number; pendingRepairs?:number; merchants?:number; arbitrating?:number; pendingSettleCount?:number; alertsTodo?:number
  trend?:Record<string,number|null>; categories?:Record<string,number>; ranks?:Array<{name:string;monthGmv:number;refunded:number}>
}
const ov=ref<Overview>({})
const failed=ref(false)
const busy=ref(false)
const merchantRanks=computed(()=>ov.value.ranks||[])

const barChartRef = ref<HTMLElement>()
const repairChartRef = ref<HTMLElement>()
let barChart: echarts.ECharts | null = null
let repairChart: echarts.ECharts | null = null

const kpis = computed<KpiItem[]>(() => {
  const v=ov.value
  const items:KpiItem[]=[]
  if (v.trend) {
    items.push({label:'本月应收物业费',value:'¥'+fenToYuan(v.total||0),sub:'共 '+(v.bills||0)+' 笔账单',icon:'receipt',tone:'default'})
    items.push({label:'已收金额与收缴率',value:'¥'+fenToYuan((v.total||0)-(v.unpaidAmount||0)),sub:v.feeRate==null?'本月暂无账单':'收缴率 '+v.feeRate+'%',icon:'check',tone:'primary'})
  }
  if (v.houses!=null) items.push({label:'已认证房屋户数',value:v.verified+' 户',sub:'在册 '+v.houses+' 户',icon:'home',tone:'info'})
  if (v.ranks) items.push({label:'近30天商城净成交',value:'¥'+fenToYuan(v.ranks.reduce((a,b)=>a+b.monthGmv,0)),
    sub:'已退款 ¥'+fenToYuan(v.ranks.reduce((a,b)=>a+b.refunded,0)),icon:'bag',tone:'warning'})
  return items
})

const todoItems = computed(() => [
  { label: '业主认证待审核', count: ov.value.pendingVerify, path: '/house/verify', icon: 'verify' },
  { label: '报修工单待派单', count: ov.value.pendingRepairs, path: '/repair/list', icon: 'wrench' },
  { label: '商家入驻待初审', count: ov.value.merchants, path: '/mall/applications?status=pending', icon: 'store' },
  { label: '售后纠纷待仲裁', count: ov.value.arbitrating, path: '/mall/orders', icon: 'bag' },
  { label: '待结算商户单据', count: ov.value.pendingSettleCount, path: '/mall/settlement', icon: 'wallet' },
  { label: '待处置服务事件', count: ov.value.alertsTodo, path: '/elder/health', icon: 'pulse' },
].filter(item=>item.count!=null))

function initCharts() {
  if (barChartRef.value) {
    barChart = echarts.init(barChartRef.value)
    barChart.setOption({
      tooltip: { trigger: 'axis' },
      grid: { left: 42, right: 16, top: 24, bottom: 28 },
      xAxis: {
        type: 'category',
        data: Object.keys(ov.value.trend||{}),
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
          data: Object.values(ov.value.trend||{}),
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
        data: Object.keys(ov.value.categories||{}),
        axisLine: { lineStyle: { color: '#e5e7eb' } },
        axisLabel: { color: '#374151', fontSize: 12 },
      },
      series: [
        {
          name: '本月工单量',
          type: 'bar',
          barWidth: 14,
          data: Object.values(ov.value.categories||{}),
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

async function refresh() {
  busy.value=true
  failed.value=false
  barChart?.dispose()
  repairChart?.dispose()
  ov.value={}
  try {
    ov.value=await http.get<Overview>('/overview')
    todos.setCount(ov.value.merchants)
    await nextTick()
    initCharts()
  } catch { failed.value=true }
  finally { busy.value=false }
}
onMounted(() => {
  refresh()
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
    <el-space><el-button :loading="busy" @click="refresh">刷新总览</el-button><span v-if="failed">加载失败，请重试</span></el-space>
    <KpiStrip v-if="kpis.length" :items="kpis" :cols="4" />

    <!-- 中段：2列 ECharts 图表卡 -->
    <div class="grid grid-cols-1 gap-4 lg:grid-cols-2">
      <section v-if="ov.trend" class="rounded-lg border border-[#e5e7eb] bg-white">
        <div class="flex items-center justify-between border-b border-[#eef0f3] px-5 py-3">
          <div class="flex items-center gap-2 text-[14px] font-semibold text-[#111827]">
            <AppIcon name="chart" :size="15" class="text-[#0e8a5f]" />
            <span>近6个月物业费收缴率趋势</span>
          </div>
          <span class="text-xs text-[#8c959f]">单位：%</span>
        </div>
        <div ref="barChartRef" class="h-[250px] w-full px-2 py-2" />
      </section>

      <section v-if="ov.categories" class="rounded-lg border border-[#e5e7eb] bg-white">
        <div class="flex items-center justify-between border-b border-[#eef0f3] px-5 py-3">
          <div class="flex items-center gap-2 text-[14px] font-semibold text-[#111827]">
            <AppIcon name="wrench" :size="15" class="text-[#0e8a5f]" />
            <span>本月报修工单类型分布</span>
          </div>
          <span class="text-xs text-[#8c959f]">按报修分类统计</span>
        </div>
        <div ref="repairChartRef" class="h-[250px] w-full px-2 py-2" />
      </section>
    </div>

    <!-- 下段：2列运营卡（待处理事项跳转清单 + 近30天商家成交排行） -->
    <div class="grid grid-cols-1 gap-4 lg:grid-cols-2">
      <section v-if="todoItems.length" class="rounded-lg border border-[#e5e7eb] bg-white">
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
              :class="(item.count||0) > 0 ? 'bg-[#eef8f4] text-[#0e8a5f]' : 'bg-[#f3f4f6] text-[#6b7280]'"
            >
              {{ item.count }}
            </span>
          </button>
        </div>
      </section>

      <section v-if="ov.ranks" class="rounded-lg border border-[#e5e7eb] bg-white">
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
            <el-table-column label="30日净成交" width="110" align="right">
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
      title="统计说明"
      text="商城按下单日汇总已付款子单，扣除已退款金额。物业费按账单所属月统计，收缴率按金额计算。"
    />
  </div>
</template>
