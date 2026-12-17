<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import KpiStrip, { type KpiItem } from '@/components/business/KpiStrip.vue'
import NoticeBanner from '@/components/business/NoticeBanner.vue'
import PageSearchCard from '@/components/business/PageSearchCard.vue'
import PageTableCard from '@/components/business/PageTableCard.vue'
import { useTablePagination } from '@/composables/web/useTablePagination'
import { fenToYuan, useAdminDataStore } from '@/store/modules/adminData'
import type { BillRow } from '@/types/admin'

const store = useAdminDataStore()

const query = reactive({
  cycle: '',
  keyword: '',
  status: '',
})

const selectedIds = ref<string[]>([])
const genVisible = ref(false)
const refVisible = ref(false)
const genCycle = ref('2026-11')

const filtered = computed(() =>
  store.bills.filter((b) => {
    if (query.cycle && b.cycle !== query.cycle) return false
    if (query.status && b.status !== query.status) return false
    if (query.keyword.trim()) {
      const kw = query.keyword.trim()
      if (!b.room.includes(kw) && !b.ownerName.includes(kw) && !b.item.includes(kw)) return false
    }
    return true
  }),
)

const { page, pageSize, total, list, resetPage } = useTablePagination(filtered, 8)

const receivable = computed(() => store.bills.reduce((s, b) => s + b.amount, 0))
const paidSum = computed(() => store.bills.filter((b) => b.status === 'paid').reduce((s, b) => s + b.amount, 0))
const unpaidSum = computed(() => receivable.value - paidSum.value)
const rate = computed(() => (receivable.value ? ((paidSum.value / receivable.value) * 100).toFixed(1) : '0.0'))

const kpis = computed<KpiItem[]>(() => [
  { label: '应收总额', value: `¥${fenToYuan(receivable.value)}`, sub: `${store.bills.length} 笔账单`, icon: 'receipt' },
  { label: '已收金额', value: `¥${fenToYuan(paidSum.value)}`, sub: `实缴率 ${rate.value}%`, icon: 'check', tone: 'primary' },
  { label: '待收欠费', value: `¥${fenToYuan(unpaidSum.value)}`, sub: `未缴 ${store.bills.filter((b) => b.status === 'unpaid').length} 笔`, icon: 'warn', tone: 'danger' },
  { label: '电子收据累计', value: `${store.bills.filter((b) => b.receiptNo).length} 张`, sub: '缴费成功后自动签发', icon: 'report', tone: 'info' },
])

const todayPaidRows = computed(() => store.bills.filter((b) => b.status === 'paid').slice(0, 5))

function onSelectionChange(rows: BillRow[]) {
  selectedIds.value = rows.filter((r) => r.status === 'unpaid').map((r) => r.id)
}

function batchDun() {
  if (!selectedIds.value.length) {
    ElMessage.warning('请先在列表勾选待缴账单')
    return
  }
  store.dunBill(selectedIds.value)
  ElMessage.success(`已向 ${selectedIds.value.length} 笔未缴账单发送微信+短信催缴提醒`)
}

function confirmGenerate() {
  const count = store.generateMonthlyBills(genCycle.value)
  genVisible.value = false
  if (count === 0) {
    ElMessage.info(`账期 ${genCycle.value} 已存在出账记录`)
  } else {
    ElMessage.success(`已批量生成 ${genCycle.value} 账期 ${count} 笔账单`)
  }
}

function resetSearch() {
  query.cycle = ''
  query.keyword = ''
  query.status = ''
  resetPage()
}
</script>

<template>
  <div class="flex h-full flex-col gap-3 overflow-hidden">
    <KpiStrip :items="kpis" :cols="4" />

    <NoticeBanner
      type="success"
      title="资金路径说明"
      text="物业费直缴至建宁城投物业企业收款账户，不经第三方商城资金池；系统自动对账并签发电子收据，支持微信支付与线下对公转账核销。"
    />

    <PageSearchCard title="账单筛选查询" @search="resetPage" @reset="resetSearch">
      <el-form :inline="true" :model="query" class="flex flex-wrap items-center">
        <el-form-item label="关键词">
          <el-input v-model="query.keyword" placeholder="房号 / 业主 / 收费项目" clearable style="width: 190px" />
        </el-form-item>
        <el-form-item label="账期">
          <el-select v-model="query.cycle" placeholder="全部账期" clearable style="width: 130px">
            <el-option label="2026-10" value="2026-10" />
            <el-option label="2026-11" value="2026-11" />
          </el-select>
        </el-form-item>
        <el-form-item label="缴费状态">
          <el-radio-group v-model="query.status" @change="resetPage">
            <el-radio-button value="">全部</el-radio-button>
            <el-radio-button value="unpaid">未缴</el-radio-button>
            <el-radio-button value="paid">已缴</el-radio-button>
          </el-radio-group>
        </el-form-item>
      </el-form>
    </PageSearchCard>

    <PageTableCard
      v-model:page="page"
      v-model:page-size="pageSize"
      title="物业账单明细表"
      :total="total"
    >
      <template #actions>
        <el-button @click="refVisible = true">收费标准与流水</el-button>
        <el-button @click="ElMessage.success('已导出当前筛选流水 CSV')">导出流水</el-button>
        <el-button @click="ElMessage.success('微信商户对账完成，无异常差错流水')">支付对账</el-button>
        <el-button type="warning" plain @click="batchDun">批量催缴</el-button>
        <el-button type="primary" @click="genVisible = true">生成月度账单</el-button>
      </template>

      <el-table :data="list" height="100%" border @selection-change="onSelectionChange">
        <el-table-column type="selection" width="46" align="center" />
        <el-table-column prop="cycle" label="账期" width="88" align="center" />
        <el-table-column prop="room" label="房号" min-width="145" />
        <el-table-column prop="ownerName" label="业主" width="98" />
        <el-table-column prop="item" label="收费项目" min-width="150" />
        <el-table-column prop="formula" label="计费公式" min-width="140" show-overflow-tooltip />
        <el-table-column label="应缴金额" width="104" align="right">
          <template #default="{ row }">
            <span class="tabular font-semibold text-[#111827]">¥{{ fenToYuan(row.amount) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="84" align="center">
          <template #default="{ row }">
            <el-tag v-if="row.status === 'paid'" type="success" size="small">已缴</el-tag>
            <el-tag v-else type="danger" size="small">待缴</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="催缴/收据" min-width="125">
          <template #default="{ row }">
            <span v-if="row.receiptNo" class="tabular text-xs text-[#0e8a5f]">收据 {{ row.receiptNo }}</span>
            <span v-else class="tabular text-xs text-[#8c959f]">已催 {{ row.dunCount }} 次</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="130" fixed="right" align="center">
          <template #default="{ row }">
            <template v-if="row.status === 'unpaid'">
              <el-button link type="warning" @click="store.dunBill([row.id]); ElMessage.success(`已催缴 ${row.room}`)">催缴</el-button>
              <el-button link type="primary" @click="store.markBillPaid(row.id); ElMessage.success('已线下核销')">核销</el-button>
            </template>
            <span v-else class="text-xs text-[#8c959f]">已入账</span>
          </template>
        </el-table-column>
      </el-table>
    </PageTableCard>

    <el-dialog v-model="refVisible" title="收费标准与近期已入账收款流水" width="760px">
      <div class="grid grid-cols-1 gap-5 md:grid-cols-2">
        <div>
          <div class="mb-2.5 text-[13px] font-semibold text-[#111827]">小区现行收费标准明细</div>
          <div class="space-y-2.5 rounded-md border border-[#eef0f3] bg-[#fafafb] p-3.5 text-[13px] text-[#4b5563]">
            <div class="flex justify-between border-b border-[#eef0f3] pb-2">
              <span>住宅日常物业管理费</span>
              <span class="tabular font-medium text-[#111827]">2.00 元 / ㎡ · 月</span>
            </div>
            <div class="flex justify-between border-b border-[#eef0f3] pb-2">
              <span>底层沿街商铺物业费</span>
              <span class="tabular font-medium text-[#111827]">4.50 元 / ㎡ · 月</span>
            </div>
            <div class="flex justify-between border-b border-[#eef0f3] pb-2">
              <span>地下车库固定车位管理费</span>
              <span class="tabular font-medium text-[#111827]">50.00 元 / 车位 · 月</span>
            </div>
            <div class="flex justify-between">
              <span>电梯运行公摊电费</span>
              <span class="tabular font-medium text-[#111827]">按楼层梯度分摊</span>
            </div>
          </div>
        </div>
        <div>
          <div class="mb-2.5 text-[13px] font-semibold text-[#111827]">近期已入账收款流水</div>
          <el-table :data="todayPaidRows" size="small" border>
            <el-table-column prop="room" label="房号" min-width="110" />
            <el-table-column prop="payChannel" label="渠道" min-width="115" show-overflow-tooltip />
            <el-table-column label="实收" width="84" align="right">
              <template #default="{ row }">
                <span class="tabular font-semibold text-[#0e8a5f]">¥{{ fenToYuan(row.amount) }}</span>
              </template>
            </el-table-column>
          </el-table>
        </div>
      </div>
    </el-dialog>

    <el-dialog v-model="genVisible" title="批量生成月度物业费账单" width="420px">
      <el-form label-width="96px">
        <el-form-item label="目标账期">
          <el-select v-model="genCycle" class="w-full">
            <el-option label="2026-11" value="2026-11" />
            <el-option label="2026-12" value="2026-12" />
          </el-select>
        </el-form-item>
        <el-form-item label="计费范围">
          <span class="text-xs text-[#6b7280]">按在册房屋建筑面积及绑定车位自动试算</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="genVisible = false">取消</el-button>
        <el-button type="primary" @click="confirmGenerate">立即生成</el-button>
      </template>
    </el-dialog>
  </div>
</template>
