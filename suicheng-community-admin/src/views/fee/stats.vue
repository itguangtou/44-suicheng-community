<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import KpiStrip, { type KpiItem } from '@/components/business/KpiStrip.vue'
import PageSearchCard from '@/components/business/PageSearchCard.vue'
import PageTableCard from '@/components/business/PageTableCard.vue'
import { useTablePagination } from '@/composables/web/useTablePagination'
import { fenToYuan } from '@/store/modules/adminData'
import { fetchLedger, type BillRow } from './ledger'

const bills = ref<BillRow[]>([])
const loading = ref(false)
const failed = ref(false)
const range = ref<[string, string] | null>(null)
const applied = ref<[string, string] | null>(null)

async function reload() {
  loading.value = true
  failed.value = false
  try {
    bills.value = await fetchLedger()
  } catch {
    failed.value = true
  } finally {
    loading.value = false
  }
}
onMounted(reload)

const filtered = computed(() => {
  const period = applied.value
  return period ? bills.value.filter(b => b.cycleText >= period[0] && b.cycleText <= period[1]) : bills.value
})

function summarize(rows: BillRow[]) {
  let due = 0
  let paid = 0
  let unpaidCount = 0
  const receipts = new Set<string>()
  for (const bill of rows) {
    due += bill.amount
    if (bill.status === 'paid') paid += bill.amount
    else unpaidCount++
    if (bill.receiptNo) receipts.add(bill.receiptNo)
  }
  return {
    count: rows.length, due, paid, unpaid: due - paid, unpaidCount,
    receipts: receipts.size, rate: due ? (paid * 100 / due).toFixed(1) + '%' : '—',
  }
}

const kpis = computed<KpiItem[]>(() => {
  const s = summarize(filtered.value)
  return [
    { label: '应收总额', value: '¥' + fenToYuan(s.due), sub: s.count + ' 笔账单', icon: 'receipt' },
    { label: '已销账金额', value: '¥' + fenToYuan(s.paid), sub: '收缴率 ' + s.rate, icon: 'check', tone: 'primary' },
    { label: '待收欠费', value: '¥' + fenToYuan(s.unpaid), sub: '未缴 ' + s.unpaidCount + ' 笔', icon: 'warn', tone: 'danger' },
    { label: '电子收据', value: s.receipts + ' 张', sub: '按收据号去重', icon: 'report', tone: 'info' },
  ]
})

const monthly = computed(() => {
  const groups = new Map<string, BillRow[]>()
  for (const bill of filtered.value) {
    const group = groups.get(bill.cycleText)
    if (group) group.push(bill)
    else groups.set(bill.cycleText, [bill])
  }
  return Array.from(groups, ([cycle, rows]) => ({ cycle, ...summarize(rows) }))
    .sort((a, b) => b.cycle.localeCompare(a.cycle))
})
const { page, pageSize, total, list, resetPage } = useTablePagination(monthly)

function search() {
  applied.value = range.value
  resetPage()
}
function reset() {
  range.value = null
  search()
}
</script>

<template>
  <div v-loading="loading" class="flex h-full flex-col gap-3 overflow-auto">
    <PageSearchCard title="账单统计" @search="search" @reset="reset">
      <el-form inline @submit.prevent="search">
        <el-form-item label="账期范围">
          <el-date-picker v-model="range" type="monthrange" value-format="YYYY-MM"
            start-placeholder="开始月份" end-placeholder="结束月份" range-separator="至" />
        </el-form-item>
      </el-form>
    </PageSearchCard>
    <el-result v-if="failed" icon="error" title="账单读取失败">
      <template #extra><el-button @click="reload">重新加载</el-button></template>
    </el-result>
    <template v-else>
      <KpiStrip :items="kpis" :cols="4" />
      <PageTableCard v-model:page="page" v-model:page-size="pageSize" :total="total"
        title="各账期收缴情况" subtitle="按账单所属月份汇总，已销账金额含优惠券抵扣">
        <template #actions><el-button @click="reload">刷新统计</el-button></template>
        <el-table :data="list" height="100%" border>
          <el-table-column prop="cycle" label="账期" width="100" align="center" />
          <el-table-column prop="count" label="账单数" align="center" />
          <el-table-column v-for="col in [{key:'due', label:'应收'}, {key:'paid', label:'已销账'}, {key:'unpaid', label:'待收'}]"
            :key="col.key" :label="col.label + '（元）'" align="center" min-width="125">
            <template #default="{ row }">
              <span class="tabular" :class="{ 'text-red-600': col.key === 'unpaid' && row.unpaid }">{{ fenToYuan(row[col.key]) }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="rate" label="收缴率" align="center" min-width="94" />
          <el-table-column prop="unpaidCount" label="未缴笔数" align="center" min-width="96" />
          <el-table-column label="操作" width="175" fixed="right" align="center">
            <template #default="{ row }">
              <el-button link type="primary" @click="$router.push({ name: 'FeeBills', query: { cycle: row.cycle } })">明细</el-button>
              <el-button link type="primary" :disabled="!row.unpaidCount"
                @click="$router.push({ name: 'FeeBills', query: { cycle: row.cycle, status: 'unpaid' } })">查看未缴</el-button>
            </template>
          </el-table-column>
        </el-table>
      </PageTableCard>
    </template>
  </div>
</template>
