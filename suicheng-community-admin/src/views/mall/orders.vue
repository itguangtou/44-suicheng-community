<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import KpiStrip, { type KpiItem } from '@/components/business/KpiStrip.vue'
import NoticeBanner from '@/components/business/NoticeBanner.vue'
import PageSearchCard from '@/components/business/PageSearchCard.vue'
import PageTableCard from '@/components/business/PageTableCard.vue'
import { useTablePagination } from '@/composables/web/useTablePagination'
import { fenToYuan, useAdminDataStore } from '@/store/modules/adminData'
import type { OrderAuditRow } from '@/types/admin'

const store = useAdminDataStore()

const query = reactive({
  keyword: '',
  type: '',
  status: '',
})

const filtered = computed(() =>
  store.orders.filter((o) => {
    if (query.type && o.type !== query.type) return false
    if (query.status && o.status !== query.status) return false
    if (query.keyword.trim()) {
      const kw = query.keyword.trim()
      if (!o.no.includes(kw) && !o.merchantName.includes(kw) && !o.buyer.includes(kw)) return false
    }
    return true
  }),
)

const { page, pageSize, total, list, resetPage } = useTablePagination(filtered, 8)

const topStats = computed<KpiItem[]>(() => {
  const disputeCount = store.orders.filter((o) => o.status === 'refunding' || o.status === 'refunded').length
  const disputeRate = (disputeCount / Math.max(1, store.orders.length)) * 100
  return [
    { label: '平台累计订单额', value: `¥${fenToYuan(store.orders.reduce((s, o) => s + o.payAmount, 0))}`, sub: '已全部走微信担保交易', icon: 'bag', tone: 'primary' },
    {
      label: '售后纠纷率',
      value: `${disputeRate.toFixed(1)}%`,
      sub: disputeRate > 2 ? `当前待仲裁 ${store.badges.orders} 笔，建议及时结案` : '处于 2% 警戒线以内',
      icon: 'warn',
      tone: disputeRate > 2 ? 'warning' : 'primary',
    },
    { label: '平均仲裁处理时长', value: '2.4 小时', sub: '承诺 24 小时内给与裁决结论', icon: 'activity', tone: 'info' },
  ]
})

const detailVisible = ref(false)
const arbVisible = ref(false)
const activeOrder = ref<OrderAuditRow | null>(null)
const arbDecision = ref<'full_refund' | 'half_refund' | 'rework' | 'reject'>('half_refund')

function openDetail(raw: unknown) {
  activeOrder.value = raw as OrderAuditRow
  detailVisible.value = true
}

function openArb(raw: unknown) {
  activeOrder.value = raw as OrderAuditRow
  arbVisible.value = true
}

const ARB_MAP: Record<typeof arbDecision.value, { label: string; status: OrderAuditRow['status'] }> = {
  full_refund: { label: '支持买家全额退款', status: 'refunded' },
  half_refund: { label: '支持部分补偿/半额退款', status: 'refunded' },
  rework: { label: '责令商家重送/返工处理', status: 'serving' },
  reject: { label: '证据不足，驳回售后申请', status: 'completed' },
}

const STATUS_MAP: Record<OrderAuditRow['status'], { text: string; tag: 'info' | 'warning' | 'success' | 'danger' }> = {
  pending: { text: '待接单', tag: 'warning' },
  serving: { text: '履约中', tag: 'info' },
  delivered: { text: '待业主确认', tag: 'warning' },
  completed: { text: '已完成', tag: 'success' },
  refunding: { text: '售后待仲裁', tag: 'danger' },
  refunded: { text: '已退款', tag: 'info' },
}

function statusMeta(status: OrderAuditRow['status']) {
  return STATUS_MAP[status] || { text: status, tag: 'info' as const }
}

function submitArbitration() {
  if (!activeOrder.value) return
  const cfg = ARB_MAP[arbDecision.value]
  store.arbitrateOrder(activeOrder.value.id, cfg.label, cfg.status)
  arbVisible.value = false
  ElMessage.success(`仲裁完成：${cfg.label}`)
}

function resetSearch() {
  query.keyword = ''
  query.type = ''
  query.status = ''
  resetPage()
}
</script>

<template>
  <div class="flex h-full flex-col gap-4 overflow-hidden">
    <KpiStrip :items="topStats" :cols="3" />

    <NoticeBanner
      type="info"
      title="售后仲裁原则"
      text="业主提交收货/服务确认前资金处于平台担保状态；遇到商品损坏、缺斤少两或上门服务不达标争议时，物业仲裁可在4档裁决中直接触发原路退款或返工。"
    />

    <PageSearchCard title="订单与售后检索" @search="resetPage" @reset="resetSearch">
      <el-form :inline="true" :model="query" class="flex flex-wrap items-center">
        <el-form-item label="单号/商家/业主">
          <el-input v-model="query.keyword" placeholder="订单号 / 商家 / 业主姓名" clearable style="width: 200px" />
        </el-form-item>
        <el-form-item label="订单类型">
          <el-select v-model="query.type" placeholder="全部类型" clearable style="width: 120px">
            <el-option label="商品订单" value="goods" />
            <el-option label="上门服务" value="service" />
          </el-select>
        </el-form-item>
        <el-form-item label="订单状态">
          <el-radio-group v-model="query.status" @change="resetPage">
            <el-radio-button value="">全部</el-radio-button>
            <el-radio-button value="delivered">待确认</el-radio-button>
            <el-radio-button value="refunding">售后仲裁({{ store.badges.orders }})</el-radio-button>
            <el-radio-button value="completed">已完成</el-radio-button>
          </el-radio-group>
        </el-form-item>
      </el-form>
    </PageSearchCard>

    <PageTableCard
      v-model:page="page"
      v-model:page-size="pageSize"
      title="社区商城订单与仲裁列表"
      :total="total"
    >
      <template #actions>
        <el-button @click="ElMessage.success('已导出订单明细')">导出订单</el-button>
      </template>

      <el-table :data="list" height="100%" border>
        <el-table-column prop="no" label="订单编号" min-width="138">
          <template #default="{ row }"><span class="tabular font-medium">{{ row.no }}</span></template>
        </el-table-column>
        <el-table-column label="类型" width="68" align="center">
          <template #default="{ row }">{{ row.type === 'goods' ? '商品' : '服务' }}</template>
        </el-table-column>
        <el-table-column prop="merchantName" label="所属商户" min-width="130" show-overflow-tooltip />
        <el-table-column label="买家信息" min-width="145" show-overflow-tooltip>
          <template #default="{ row }">{{ row.buyer }} · {{ row.room }}</template>
        </el-table-column>
        <el-table-column prop="summary" label="商品/服务明细" min-width="155" show-overflow-tooltip />
        <el-table-column label="实付金额" width="96" align="right">
          <template #default="{ row }"><span class="tabular font-semibold">¥{{ fenToYuan(row.payAmount) }}</span></template>
        </el-table-column>
        <el-table-column label="状态" width="104" align="center">
          <template #default="{ row }">
            <el-tag :type="statusMeta(row.status).tag" size="small">{{ statusMeta(row.status).text }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="128" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">分账详情</el-button>
            <el-button
              v-if="row.status === 'refunding'"
              link
              type="danger"
              @click="openArb(row)"
            >
              仲裁
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </PageTableCard>

    <el-dialog v-model="detailVisible" title="订单资金与分账拆解" width="460px">
      <div v-if="activeOrder" class="space-y-2.5 text-[13px]">
        <div class="flex justify-between border-b border-[#eef0f3] pb-2"><span class="text-[#6b7280]">订单编号</span><span class="tabular font-medium">{{ activeOrder.no }}</span></div>
        <div class="flex justify-between border-b border-[#eef0f3] pb-2"><span class="text-[#6b7280]">下单业主</span><span>{{ activeOrder.buyer }}（{{ activeOrder.room }}）</span></div>
        <div class="flex justify-between border-b border-[#eef0f3] pb-2"><span class="text-[#6b7280]">订单实付总额</span><span class="tabular font-semibold">¥{{ fenToYuan(activeOrder.payAmount) }}</span></div>
        <div class="flex justify-between border-b border-[#eef0f3] pb-2"><span class="text-[#6b7280]">平台管理服务费</span><span class="tabular text-[#d97706]">- ¥{{ fenToYuan(activeOrder.feeAmount) }}</span></div>
        <div class="flex justify-between pb-1"><span class="text-[#6b7280]">商家应得净额</span><span class="tabular font-semibold text-[#0e8a5f]">¥{{ fenToYuan(activeOrder.merchantNet) }}</span></div>
        <div v-if="activeOrder.arbitrationResult" class="rounded bg-[#fafafb] p-2.5 text-xs text-[#4b5563]">
          仲裁记录：{{ activeOrder.arbitrationResult }}
        </div>
      </div>
    </el-dialog>

    <el-dialog v-model="arbVisible" title="售后纠纷物业仲裁（4档结论）" width="460px">
      <div v-if="activeOrder" class="space-y-3">
        <div class="rounded bg-[#fffbeb] p-3 text-xs text-[#92400e]">
          争议原因：{{ activeOrder.afterSaleReason }}
        </div>
        <el-radio-group v-model="arbDecision" class="flex flex-col gap-2">
          <el-radio value="full_refund">全额退款（资金原路退回业主微信）</el-radio>
          <el-radio value="half_refund">部分退款/补偿（按争议比例折算退款）</el-radio>
          <el-radio value="rework">责令商家补发或免费返工服务</el-radio>
          <el-radio value="reject">驳回售后申请（订单继续流转结算）</el-radio>
        </el-radio-group>
      </div>
      <template #footer>
        <el-button @click="arbVisible = false">取消</el-button>
        <el-button type="primary" @click="submitArbitration">确认仲裁结论</el-button>
      </template>
    </el-dialog>
  </div>
</template>
