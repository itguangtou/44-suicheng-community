<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import KpiStrip, { type KpiItem } from '@/components/business/KpiStrip.vue'
import NoticeBanner from '@/components/business/NoticeBanner.vue'
import PageSearchCard from '@/components/business/PageSearchCard.vue'
import PageTableCard from '@/components/business/PageTableCard.vue'
import { useTablePagination } from '@/composables/web/useTablePagination'
import { fenToYuan, useAdminDataStore } from '@/store/modules/adminData'

const store = useAdminDataStore()

const query = reactive({
  keyword: '',
  status: '',
})

const ruleVisible = ref(false)
const rateDescVisible = ref(false)
const ruleForm = reactive({
  cycleDays: 7,
  minAmountYuan: 100,
  autoSettle: true,
})

const filtered = computed(() =>
  store.settlements.filter((s) => {
    if (query.status && s.status !== query.status) return false
    if (query.keyword.trim() && !s.merchantName.includes(query.keyword.trim()) && !s.cycle.includes(query.keyword.trim())) return false
    return true
  }),
)

const { page, pageSize, total, list, resetPage } = useTablePagination(filtered, 8)

const kpis = computed<KpiItem[]>(() => {
  const waitGen = store.settlements.filter((s) => s.status === 'wait_gen').reduce((a, b) => a + b.netAmount, 0)
  const waitPay = store.settlements.filter((s) => s.status === 'wait_pay').reduce((a, b) => a + b.netAmount, 0)
  const paid = store.settlements.filter((s) => s.status === 'paid').reduce((a, b) => a + b.netAmount, 0)
  const fees = store.settlements.reduce((a, b) => a + b.feeAmount, 0)
  return [
    { label: '待生成结算单', value: `¥${fenToYuan(waitGen)}`, sub: '已过售后期可归集', icon: 'wallet', tone: 'warning' },
    { label: '待打款分账金额', value: `¥${fenToYuan(waitPay)}`, sub: '待物业财务核验打款', icon: 'coins', tone: 'danger' },
    { label: '累计已打款净额', value: `¥${fenToYuan(paid)}`, sub: '直达商户对公/二级账户', icon: 'check', tone: 'primary' },
    { label: '平台管理服务费收入', value: `¥${fenToYuan(fees)}`, sub: '按商户签约费率计提', icon: 'receipt', tone: 'info' },
  ]
})

function generateAll() {
  const targets = store.settlements.filter((s) => s.status === 'wait_gen')
  if (!targets.length) {
    ElMessage.info('当前暂无待生成结算单')
    return
  }
  targets.forEach((t) => store.advanceSettlement(t.id, 'wait_pay'))
  ElMessage.success(`已为 ${targets.length} 家商户批量生成结算单`)
}

function resetSearch() {
  query.keyword = ''
  query.status = ''
  resetPage()
}
</script>

<template>
  <div class="flex h-full flex-col gap-4 overflow-hidden">
    <KpiStrip :items="kpis" :cols="4" />

    <NoticeBanner
      type="success"
      title="微信分账合规说明"
      text="订单须经业主确认收货并度过 T+7 售后冷静期后方可归集结算；存在未处理差评或售后仲裁中订单的商户自动暂停分账打款。"
    />

    <PageSearchCard title="结算单查询" @search="resetPage" @reset="resetSearch">
      <el-form :inline="true" :model="query" class="flex flex-wrap items-center">
        <el-form-item label="商户/周期">
          <el-input v-model="query.keyword" placeholder="商户名称 / 结算周期" clearable style="width: 190px" />
        </el-form-item>
        <el-form-item label="结算阶段">
          <el-radio-group v-model="query.status" @change="resetPage">
            <el-radio-button value="">全部</el-radio-button>
            <el-radio-button value="wait_gen">待生成结算单</el-radio-button>
            <el-radio-button value="wait_pay">待打款</el-radio-button>
            <el-radio-button value="paid">已打款</el-radio-button>
          </el-radio-group>
        </el-form-item>
      </el-form>
    </PageSearchCard>

    <PageTableCard
      v-model:page="page"
      v-model:page-size="pageSize"
      title="商户分账结算单台账"
      :total="total"
    >
      <template #actions>
        <el-button @click="rateDescVisible = true">费率与口径</el-button>
        <el-button @click="ruleVisible = true">结算规则设置</el-button>
        <el-button @click="ElMessage.success('已导出本期对账明细表')">导出对账单</el-button>
        <el-button type="primary" @click="generateAll">一键生成全部</el-button>
      </template>

      <el-table :data="list" height="100%" border>
        <el-table-column prop="cycle" label="结算周期" width="118" align="center" />
        <el-table-column prop="merchantName" label="收款商户" min-width="145" />
        <el-table-column label="订单笔数" width="88" align="center">
          <template #default="{ row }"><span class="tabular">{{ row.orderCount }}</span></template>
        </el-table-column>
        <el-table-column label="交易总额" width="104" align="right">
          <template #default="{ row }"><span class="tabular">¥{{ fenToYuan(row.grossAmount) }}</span></template>
        </el-table-column>
        <el-table-column label="平台服务费" width="104" align="right">
          <template #default="{ row }"><span class="tabular text-[#d97706]">-¥{{ fenToYuan(row.feeAmount) }}</span></template>
        </el-table-column>
        <el-table-column label="应结净额" width="110" align="right">
          <template #default="{ row }"><span class="tabular font-semibold text-[#0e8a5f]">¥{{ fenToYuan(row.netAmount) }}</span></template>
        </el-table-column>
        <el-table-column prop="bankAccount" label="入账账户" min-width="180" show-overflow-tooltip />
        <el-table-column label="状态" width="105" align="center">
          <template #default="{ row }">
            <el-tag v-if="row.status === 'wait_gen'" type="warning" size="small">待生成</el-tag>
            <el-tag v-else-if="row.status === 'wait_pay'" type="danger" size="small">待打款</el-tag>
            <el-tag v-else type="success" size="small">已打款</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="140" fixed="right" align="center">
          <template #default="{ row }">
            <el-button
              v-if="row.status === 'wait_gen'"
              link
              type="primary"
              @click="store.advanceSettlement(row.id, 'wait_pay'); ElMessage.success('已生成结算单')"
            >
              生成结算单
            </el-button>
            <el-button
              v-else-if="row.status === 'wait_pay'"
              link
              type="danger"
              @click="store.advanceSettlement(row.id, 'paid'); ElMessage.success('已发起微信分账打款')"
            >
              确认分账打款
            </el-button>
            <span v-else class="tabular text-xs text-[#8c959f]">{{ row.payTime }}</span>
          </template>
        </el-table-column>
      </el-table>
    </PageTableCard>

    <el-dialog v-model="rateDescVisible" title="分品类服务费率与结算周期口径" width="600px">
      <div class="grid grid-cols-1 gap-4 text-[13px] text-[#4b5563] md:grid-cols-2">
        <div class="space-y-2 rounded-md border border-[#eef0f3] bg-[#fafafb] p-3.5">
          <div class="font-semibold text-[#111827]">当前执行结算规则</div>
          <div class="flex justify-between"><span>自动归集周期</span><span class="tabular font-medium text-[#111827]">T + {{ ruleForm.cycleDays }} 天</span></div>
          <div class="flex justify-between"><span>最低起结门槛</span><span class="tabular font-medium text-[#111827]">¥{{ ruleForm.minAmountYuan.toFixed(2) }}</span></div>
          <div class="flex justify-between"><span>周期自动出单</span><span class="font-medium text-[#0e8a5f]">{{ ruleForm.autoSettle ? '已开启' : '手动触发' }}</span></div>
        </div>
        <div class="space-y-2 rounded-md border border-[#eef0f3] bg-[#fafafb] p-3.5">
          <div class="font-semibold text-[#111827]">分品类平台服务费率标准</div>
          <div class="flex justify-between"><span>社区食堂 / 邻里餐饮</span><span class="tabular font-medium text-[#111827]">3.0%</span></div>
          <div class="flex justify-between"><span>生鲜果蔬 / 日用百货</span><span class="tabular font-medium text-[#111827]">3.5% ~ 4.0%</span></div>
          <div class="flex justify-between"><span>物业自营便民上门服务</span><span class="tabular font-medium text-[#0e8a5f]">0.0%（直营免佣）</span></div>
        </div>
      </div>
    </el-dialog>

    <el-dialog v-model="ruleVisible" title="结算规则参数设置" width="420px">
      <el-form :model="ruleForm" label-width="110px">
        <el-form-item label="归集周期(天)">
          <el-input-number v-model="ruleForm.cycleDays" :min="1" :max="30" />
        </el-form-item>
        <el-form-item label="起结金额(元)">
          <el-input-number v-model="ruleForm.minAmountYuan" :min="0" :step="50" />
        </el-form-item>
        <el-form-item label="周期自动归集">
          <el-switch v-model="ruleForm.autoSettle" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="ruleVisible = false">取消</el-button>
        <el-button type="primary" @click="ruleVisible = false; ElMessage.success('已更新结算周期参数')">保存设置</el-button>
      </template>
    </el-dialog>
  </div>
</template>
