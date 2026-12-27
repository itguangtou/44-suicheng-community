<script setup lang="ts">
import SimulationAccounts from '../mall/SimulationAccounts.vue'
import { computed, reactive, ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useRoute } from 'vue-router'
import PricingFields from './PricingFields.vue'
import { fetchLedger, emptyStandard, loadPricing, scopeText, useScopeHomes, type Standard, type BillRow } from './ledger'
import PageSearchCard from '@/components/business/PageSearchCard.vue'
import PageTableCard from '@/components/business/PageTableCard.vue'
import { useTablePagination } from '@/composables/web/useTablePagination'
import { fenToYuan } from '@/store/modules/adminData'
import { http } from '@/utils/http'

const route = useRoute()
const bills = ref<BillRow[]>([])
async function reload() {
  bills.value = await fetchLedger()
  selectedIds.value = []
}
onMounted(reload)

const query = reactive({
  cycle: typeof route.query.cycle === 'string' ? route.query.cycle : '',
  keyword: '',
  status: route.query.status === 'unpaid' ? 'unpaid' : '',
})

const selectedIds = ref<string[]>([])
const genVisible = ref(false)
const genCycle = ref('')
const rules = ref<Standard[]>([])
const temporary = ref(emptyStandard())
const ruleId = ref('')
const pricing = computed(() => rules.value.find(r => r.id === ruleId.value))
const saving = ref(false)
const manual = ref(false)
const { homes, loadingHomes } = useScopeHomes(() =>
  genVisible.value && manual.value ? temporary.value.scope : undefined)
interface IssueSummary {
  households: number
  existing: number
  added: number
  total: number
  previewKey: string
}
const preview = ref<IssueSummary>()
const rangeLabel = computed(() => {
  const rule = manual.value ? temporary.value : pricing.value
  return rule ? scopeText(rule) : ''
})
const quoted = ref<{
  cycle: string; item: string; amount: number; byArea: boolean; houseIds?: string[]
  standardId?: string; revision: number
}>()

async function openIssue(id = '') {
  saving.value = true
  try {
    rules.value = (await loadPricing()).filter(r => r.enabled)
    if (id && !rules.value.some(r => r.id === id)) return ElMessage.warning('该标准已停用或不存在')
    manual.value = !rules.value.length
    ruleId.value = id
    temporary.value = emptyStandard()
    genCycle.value = ''
    preview.value = undefined
    genVisible.value = true
  } finally { saving.value = false }
}
onMounted(() => {
  if (typeof route.query.standard === 'string') openIssue(route.query.standard)
})

const filtered = computed(() =>
  bills.value.filter((b) => {
    if (query.cycle && b.cycleText !== query.cycle) return false
    if (query.status && b.status !== query.status) return false
    if (query.keyword.trim()) {
      const kw = query.keyword.trim()
      if (!b.room.includes(kw) && !b.owner?.includes(kw) && !b.item.includes(kw) && !b.receiptNo?.includes(kw)) return false
    }
    return true
  }),
)

const { page, pageSize, total, list, resetPage } = useTablePagination(filtered, 8)

function onSelectionChange(rows: BillRow[]) {
  selectedIds.value = rows.filter((r) => r.status === 'unpaid').map((r) => r.id)
}

async function batchDun(ids: string[]) {
  if (!ids.length) return ElMessage.warning('请先勾选未缴账单')
  const r = await ElMessageBox.prompt('请填写跟进方式和结果', '登记催缴', {
    inputValidator: (s: string) => !!s?.trim() && s.length <= 200 || '请输入 1 至 200 字',
  }).catch(() => null)
  if (!r) return
  await http.post('/fees/follow', { ids, note: r.value.trim() })
  ElMessage.success('已记录跟进')
  await reload()
}

async function correct(row:BillRow) {
  const input=await ElMessageBox.prompt(row.room+' · '+row.item+' · 原金额 ¥'+fenToYuan(row.amount),'更正未缴金额（元）',{
    inputPattern:/^\d{1,7}(\.\d{1,2})?$/,inputErrorMessage:'请输入金额，最多两位小数',
  }).catch(()=>null)
  if (!input) return
  const amount=Math.round(Number(input.value)*100)
  if (!amount || amount===row.amount) return ElMessage.warning('请填写有效的新金额')
  const reason=await ElMessageBox.prompt('更正为 ¥'+fenToYuan(amount)+'，请填写原因','确认更正',{
    inputValidator:(value:string)=>!!value?.trim() && value.length<=200 || '请输入 1 至 200 字',
  }).catch(()=>null)
  if (!reason) return
  await http.put('/fees/'+row.id+'/amount',{previous:row.amount,amount,reason:reason.value})
  await reload()
}

async function confirmGenerate() {
  const r = manual.value ? temporary.value : pricing.value
  const cycle = genCycle.value
  if (!r || !cycle || !r.item.trim() || !r.amount) return ElMessage.warning('请选择账期并填写收费信息')
  if (r.id && (cycle < r.startMonth || (r.endMonth && cycle > r.endMonth))) return ElMessage.warning('请选择标准生效范围内的账期')
  const houseIds = r.id || r.scope === 'all' ? undefined : r.scope === 'houses' ? r.houseIds
    : homes.value.filter(h => h.building === r.building).map(h => h.id)
  if (houseIds && !houseIds.length) return ElMessage.warning('请选择出账范围')
  const body = { standardId:r.id, revision:r.revision, cycle, item:r.item.trim(), amount:r.amount, byArea:r.byArea, houseIds }
  saving.value=true
  try {
    quoted.value=body
    preview.value = await http.post<IssueSummary>('/fees/issue?preview=true', body)
  } finally {saving.value=false}
}

async function issue() {
  if (!preview.value?.added || !quoted.value || saving.value) return
  saving.value = true
  try {
    const created = await http.post<IssueSummary>('/fees/issue?preview=false', {
      ...quoted.value, previewKey: preview.value.previewKey,
    })
    genVisible.value = false
    ElMessage.success('已生成 ' + created.added + ' 笔账单')
    await reload()
  } catch {
    preview.value = undefined
  } finally { saving.value = false }
}

function resetSearch() {
  query.cycle = ''
  query.keyword = ''
  query.status = ''
  resetPage()
}
</script>

<template>
  <div class="flex h-full flex-col gap-4 overflow-auto">
    <PageSearchCard title="账单检索" @search="resetPage" @reset="resetSearch">
      <template #head-extra>
        <el-tooltip content="按房屋、账期和科目出账。催缴记录同步至小程序账单，不发送短信。">
          <span class="cursor-help">账单说明 ⓘ</span>
        </el-tooltip>
      </template>
      <el-form :inline="true" :model="query" class="flex flex-wrap items-center">
        <el-form-item label="关键词">
          <el-input v-model="query.keyword" placeholder="房号 / 业主 / 项目 / 收据号" clearable style="width: 224px" />
        </el-form-item>
        <el-form-item label="账期">
          <el-select v-model="query.cycle" placeholder="全部账期" clearable style="width: 130px">
            <el-option v-for="cycle in [...new Set(bills.map(b => b.cycleText))]" :key="cycle" :label="cycle" :value="cycle" />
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
        <SimulationAccounts property @reversed="reload" />
        <el-button @click="reload">刷新</el-button>
        <el-button type="warning" plain @click="batchDun(selectedIds)">批量催缴</el-button>
        <el-button type="primary" :disabled="saving" @click="openIssue()">生成月度账单</el-button>
      </template>

      <el-table :data="list" :cell-style="{ padding: '7px 0' }" height="100%" border @selection-change="onSelectionChange">
        <el-table-column type="selection" width="46" align="center" />
        <el-table-column prop="cycleText" label="账期" width="88" align="center" />
        <el-table-column prop="room" label="房号" min-width="180" show-overflow-tooltip />
        <el-table-column prop="owner" label="业主" width="86" show-overflow-tooltip />
        <el-table-column prop="item" label="收费项目" min-width="140" show-overflow-tooltip />
        <el-table-column prop="payTime" label="入账时间" min-width="168" show-overflow-tooltip />
        <el-table-column label="应缴金额" width="104" align="right">
          <template #default="{ row }">
            <span class="tabular font-semibold text-[#111827]">¥{{ fenToYuan(row.amount) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="74" align="center">
          <template #default="{ row }">
            <el-tag v-if="row.status === 'paid'" type="success" size="small">{{ row.method === '模拟支付' ? '模拟已缴' : '已缴' }}</el-tag>
            <el-tag v-else type="danger" size="small">待缴</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="催缴/收据" min-width="125" show-overflow-tooltip>
          <template #default="{ row }">
            <span v-if="row.receiptNo" class="tabular text-xs text-[#0e8a5f]">收据 {{ row.receiptNo }}</span>
            <span v-else class="tabular text-xs text-[#8c959f]">{{ row.urged ? '已跟进' : '未跟进' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="116" fixed="right" align="center">
          <template #default="{ row }">
            <template v-if="row.status === 'unpaid'">
              <el-button link type="warning" @click="batchDun([row.id])">跟进</el-button>
              <el-button link type="primary" @click="correct(row as BillRow)">纠错</el-button>
            </template>
            <span v-else class="text-xs text-[#8c959f]">已入账</span>
          </template>
        </el-table-column>
      </el-table>
    </PageTableCard>

    <el-dialog v-model="genVisible" :title="preview ? '确认出账' : '生成月度账单'" width="580px" :close-on-click-modal="false" :show-close="!saving" :close-on-press-escape="!saving" @closed="preview = undefined">
      <el-form v-if="!preview" label-width="114px" :disabled="saving || loadingHomes">
        <el-form-item label="出账方式">
          <el-radio-group v-model="manual">
            <el-radio-button :value="false" :disabled="!rules.length">按收费标准</el-radio-button>
            <el-radio-button :value="true">临时收费</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="目标账期"><el-date-picker v-model="genCycle" type="month" value-format="YYYY-MM" /></el-form-item>
        <el-form-item v-if="!manual" label="收费标准">
          <el-select v-model="ruleId" filterable placeholder="选择已启用的标准">
            <el-option v-for="r in rules" :key="r.id" :value="r.id!"
              :label="r.item + ' · ' + scopeText(r) + ' · ' + fenToYuan(r.amount) + (r.byArea ? ' 元/㎡' : ' 元/户') + ' · ' + r.startMonth + ' 起'" />
          </el-select>
        </el-form-item>
        <template v-if="manual">
          <PricingFields v-model="temporary" :homes="homes" />
          <p class="ml-[114px] text-xs leading-5 text-gray-500">临时项目仅本次出账。同一房屋当月可收取多个不同项目。</p>
        </template>
        <el-form-item v-else-if="pricing" label="适用账期">
          {{ pricing.startMonth }} 至 {{ pricing.endMonth || '长期' }}
        </el-form-item>
      </el-form>
      <div v-else-if="quoted" class="flex flex-col gap-4">
        <div class="flex items-center gap-2">
          <span class="break-all text-base font-semibold text-gray-900">{{ quoted.item }}</span>
          <el-tag class="shrink-0" size="small" :type="manual ? 'warning' : 'success'">{{ manual ? '临时收费' : '按收费标准' }}</el-tag>
        </div>
        <dl class="grid grid-cols-[auto_1fr] gap-x-6 gap-y-3 text-sm text-gray-500">
          <dt>目标账期</dt><dd class="text-gray-900">{{ quoted.cycle }}</dd>
          <dt>出账范围</dt><dd class="text-gray-900">{{ rangeLabel }} · 共 {{ preview.households }} 户</dd>
          <dt>计费方式</dt><dd class="text-gray-900">{{ quoted.byArea ? '按建筑面积' : '按户固定' }} · {{ fenToYuan(quoted.amount) }} 元/{{ quoted.byArea ? '㎡' : '户' }}</dd>
        </dl>
        <div class="flex flex-wrap justify-between gap-3 rounded-lg bg-[#eff9f4] px-5 py-4 text-sm text-[#34604f]">
          <div>本次新增<div class="mt-1 text-xl font-semibold text-[#087653]">{{ preview.added }} 户</div></div>
          <div class="text-right">本次应收<div class="mt-1 text-xl font-semibold text-[#087653]">¥{{ fenToYuan(preview.total) }}</div></div>
        </div>
        <p v-if="!preview.households" class="text-sm text-gray-500">当前范围内暂无房屋，请修改出账范围。</p>
        <p v-else-if="preview.existing" class="text-sm leading-6 text-amber-700">
          {{ preview.existing }} 户在该账期已有「{{ quoted.item }}」账单，不重复收费。{{ preview.added ? '本次仅向其余房屋出账。' : '本次无新增账单。' }}
        </p>
      </div>
      <template #footer>
        <el-button :disabled="saving" @click="genVisible = false">取消</el-button>
        <el-button v-if="preview" :disabled="saving" @click="preview = undefined">返回修改</el-button>
        <el-button v-if="preview" type="primary" :loading="saving" :disabled="!preview.added" @click="issue">确认出账</el-button>
        <el-button v-else type="primary" :loading="saving" :disabled="loadingHomes" @click="confirmGenerate">出账预览</el-button>
      </template>
    </el-dialog>
  </div>
</template>
