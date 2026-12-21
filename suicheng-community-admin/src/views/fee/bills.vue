<script setup lang="ts">
import { computed, reactive, ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import KpiStrip, { type KpiItem } from '@/components/business/KpiStrip.vue'
import NoticeBanner from '@/components/business/NoticeBanner.vue'
import PageSearchCard from '@/components/business/PageSearchCard.vue'
import PageTableCard from '@/components/business/PageTableCard.vue'
import { useTablePagination } from '@/composables/web/useTablePagination'
import { fenToYuan } from '@/store/modules/adminData'
import { http } from '@/utils/http'
interface BillRow {
  id: string
  room: string
  owner: string
  item: string
  amount: number
  cycleText: string
  status: string
  receiptNo: string
  urged: boolean
}

const bills = ref<BillRow[]>([])
async function reload() {
  bills.value = await http.get<BillRow[]>('/fees/ledger')
  selectedIds.value = []
}
onMounted(reload)

const query = reactive({
  cycle: '',
  keyword: '',
  status: '',
})

const selectedIds = ref<string[]>([])
const genVisible = ref(false)
const item = ref('物业费')
const amount = ref(0)
const genCycle = ref('')
const byArea = ref(false)
interface Charge {houseId:string;room:string;amount:number}
const preview = ref<Charge[]>([])
const quoted = ref({cycle:'',item:'',amount:0,byArea:false})
const saving = ref(false)

const filtered = computed(() =>
  bills.value.filter((b) => {
    if (query.cycle && b.cycleText !== query.cycle) return false
    if (query.status && b.status !== query.status) return false
    if (query.keyword.trim()) {
      const kw = query.keyword.trim()
      if (!b.room.includes(kw) && !b.owner.includes(kw) && !b.item.includes(kw)) return false
    }
    return true
  }),
)

const { page, pageSize, total, list, resetPage } = useTablePagination(filtered, 8)

const receivable = computed(() => bills.value.reduce((s, b) => s + b.amount, 0))
const paidSum = computed(() => bills.value.filter((b) => b.status === 'paid').reduce((s, b) => s + b.amount, 0))
const unpaidSum = computed(() => receivable.value - paidSum.value)
const rate = computed(() => (receivable.value ? ((paidSum.value / receivable.value) * 100).toFixed(1) : '0.0'))

const kpis = computed<KpiItem[]>(() => [
  { label: '应收总额', value: `¥${fenToYuan(receivable.value)}`, sub: `${bills.value.length} 笔账单`, icon: 'receipt' },
  { label: '已收金额', value: `¥${fenToYuan(paidSum.value)}`, sub: `实缴率 ${rate.value}%`, icon: 'check', tone: 'primary' },
  { label: '待收欠费', value: `¥${fenToYuan(unpaidSum.value)}`, sub: `未缴 ${bills.value.filter((b) => b.status === 'unpaid').length} 笔`, icon: 'warn', tone: 'danger' },
  { label: '电子收据累计', value: `${new Set(bills.value.map(b => b.receiptNo).filter(Boolean)).size} 张`, sub: '缴费成功后自动签发', icon: 'report', tone: 'info' },
])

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
  const body={cycle:genCycle.value,item:item.value.trim(),amount:Math.round(amount.value*100),byArea:byArea.value}
  if (!body.cycle || !body.item || !body.amount) return ElMessage.warning('请填写账期、科目和金额')
  saving.value=true
  try {
    quoted.value=body
    preview.value=await http.post<Charge[]>('/fees/issue?preview=true',body)
    if (!preview.value.length) ElMessage.info('没有需要新增的账单')
  } finally {saving.value=false}
}

async function issue() {
  saving.value=true
  try {
    const created=await http.post<Charge[]>('/fees/issue?preview=false',{...quoted.value,expected:preview.value})
    genVisible.value=false
    ElMessage.success('已生成 '+created.length+' 笔账单')
    await reload()
  } finally {saving.value=false;preview.value=[]}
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
      title="账单说明"
      text="本页按房屋、账期、科目出账。催缴记录同步至小程序账单，未接入短信服务。"
    />

    <PageSearchCard title="账单筛选查询" @search="resetPage" @reset="resetSearch">
      <el-form :inline="true" :model="query" class="flex flex-wrap items-center">
        <el-form-item label="关键词">
          <el-input v-model="query.keyword" placeholder="房号 / 业主 / 收费项目" clearable style="width: 190px" />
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
        <el-button @click="reload">刷新</el-button>
        <el-button type="warning" plain @click="batchDun(selectedIds)">批量催缴</el-button>
        <el-button type="primary" @click="genVisible = true">生成月度账单</el-button>
      </template>

      <el-table :data="list" height="100%" border @selection-change="onSelectionChange">
        <el-table-column type="selection" width="46" align="center" />
        <el-table-column prop="cycleText" label="账期" width="88" align="center" />
        <el-table-column prop="room" label="房号" min-width="145" />
        <el-table-column prop="owner" label="业主" width="98" />
        <el-table-column prop="item" label="收费项目" min-width="150" />
        <el-table-column prop="payTime" label="入账时间" min-width="140" show-overflow-tooltip />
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
            <span v-else class="tabular text-xs text-[#8c959f]">{{ row.urged ? '已跟进' : '未跟进' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="130" fixed="right" align="center">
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

    <el-dialog v-model="genVisible" title="小区月度出账" width="520px" @closed="preview=[]">
      <el-form v-if="!preview.length" label-width="135px" :disabled="saving">
        <el-form-item label="目标账期"><el-date-picker v-model="genCycle" type="month" value-format="YYYY-MM" /></el-form-item>
        <el-form-item label="收费科目"><el-input v-model="item" maxlength="60" /></el-form-item>
        <el-form-item label="按建筑面积计费"><el-switch v-model="byArea"/></el-form-item>
        <el-form-item :label="byArea?'每平方米（元）':'每户金额（元）'"><el-input-number v-model="amount" :min="0" :precision="2" /></el-form-item>
      </el-form>
      <template v-else>
        <p>{{quoted.cycle}} · {{quoted.item}} · {{quoted.byArea?'每平方米':'每户'}} ¥{{fenToYuan(quoted.amount)}}</p>
        <el-table :data="preview" max-height="300">
          <el-table-column prop="room" label="房屋"/>
          <el-table-column label="应缴金额"><template #default="{row}">¥{{fenToYuan(row.amount)}}</template></el-table-column>
        </el-table>
        <p>跳过已出账房屋。新增 {{preview.length}} 笔，合计 ¥{{fenToYuan(preview.reduce((s,r)=>s+r.amount,0))}}</p>
      </template>
      <template #footer>
        <el-button @click="genVisible = false">取消</el-button>
        <el-button v-if="preview.length" type="primary" :loading="saving" @click="issue">确认出账</el-button>
        <el-button v-else type="primary" :loading="saving" @click="confirmGenerate">出账预览</el-button>
      </template>
    </el-dialog>
  </div>
</template>
