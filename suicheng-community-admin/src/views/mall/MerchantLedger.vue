<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { http } from '@/utils/http'
import { exportCsv } from '@/utils/exportCsv'
import KpiStrip from '@/components/business/KpiStrip.vue'
import PageSearchCard from '@/components/business/PageSearchCard.vue'
import PageTableCard from '@/components/business/PageTableCard.vue'
import { useFilteredTable } from '@/composables/web/useFilteredTable'

const props = defineProps<{ management?: boolean }>()

interface Shop {
  id: string
  shop: string
  status: string
  paused: boolean
  category: string
  net30: number
  submitted?: string
  reviewed?: string
  orders: number
  products: number
  score: number | null
  overdue: number
  rateBps: number | null
}

const payLabels: Record<string,string> = {
  unopened: '未开通', draft: '草稿', verifying: '待验证', auditing: '审核中',
  rejected: '已驳回', signing: '待签约', simulated: '申请流程已完成', active: '已开通', frozen: '收款受限',
}
interface Collection { id: string; state: string }
interface Progress extends Collection {
  shop: string
  applyNo?: string
  merchantNo?: string
  accountTail?: string
  reason?: string
  subject?: string
  history: { time: string; detail: string }[]
}
const payMap = ref<Record<string,string>>({})
const selected = ref<Shop>()
const progress = ref<Progress>()
const syncing = ref(false)
const drawer = ref(false)
let sequence = 0
async function showProgress(shop: Shop) {
  const current = ++sequence
  selected.value = shop
  drawer.value = true
  syncing.value = true
  progress.value = undefined
  try {
    const result = await http.get<Progress>('/merchant/collections/' + shop.id + '/detail')
    if (current !== sequence) return
    payMap.value[shop.id] = result.state
    progress.value = result
  } finally {
    if (current === sequence) syncing.value = false
  }
}

interface ShopDeliveryConfig {
  shopId: string
  shop: string
  location: string
  deliveryEnabled: boolean
  pickupEnabled: boolean
  fee: number
  eta: string
}

const shops = ref<Shop[]>([])
const deliveryMap = ref<Record<string, ShopDeliveryConfig>>({})
const loading = ref(false)
const states: Record<string, string> = { approved: '营业中', paused: '已停业', ...(props.management ? { preparing:'待开通', limited:'收款受限' } : { pending: '待审核', rejected: '已驳回' }) }
function state(s: Shop) {
  if (s.paused) return 'paused'
  const payment = payMap.value[s.id]
  if (props.management && payment && !['active','simulated'].includes(payment))
    return payment === 'frozen' ? 'limited' : 'preparing'
  return s.status
}
const rate = (s: Shop) => (s.rateBps == null ? '未签约' : s.rateBps / 100 + '%')
const score = (s: Shop) => (s.score == null ? '暂无评价' : Number(s.score).toFixed(2))

function deliverySummary(s: Shop): string {
  if (s.status !== 'approved') return '—'
  const cfg = deliveryMap.value[String(s.id)]
  if (!cfg || !cfg.deliveryEnabled) return '仅自提'
  const feeText = cfg.fee > 0 ? `¥${(cfg.fee / 100).toFixed(2)}` : '免运费'
  const etaText = cfg.eta ? ` · ${cfg.eta}` : ''
  return cfg.pickupEnabled ? `配送 ${feeText}${etaText} / 自提` : `仅配送 ${feeText}${etaText}`
}

type SortKey = 'products' | 'orders' | 'score' | 'overdue' | 'net30'
const manualSort = ref<{ prop: SortKey; order: 'ascending' | 'descending' | null }>()
const table = ref<{ clearSort(): void }>()

function compareShops(a: Shop, b: Shop) {
  const sort = manualSort.value
  if (sort?.order) {
    const left = a[sort.prop], right = b[sort.prop]
    if (left == null && right != null) return 1
    if (left != null && right == null) return -1
    const delta = Number(left) - Number(right)
    if (delta) return sort.order === 'ascending' ? delta : -delta
  }
  if (!props.management) return 0 // 保留后端按近 30 天净成交排序的结果
  return Number(a.paused) - Number(b.paused) ||
    (b.reviewed || b.submitted || '').localeCompare(a.reviewed || a.submitted || '') ||
    String(b.id).localeCompare(String(a.id), 'en', { numeric: true })
}

function changeSort({ prop, order }: { prop: string | null; order: string | null }) {
  manualSort.value = prop && ['products', 'orders', 'score', 'overdue', 'net30'].includes(prop)
    && (order === 'ascending' || order === 'descending') ? { prop: prop as SortKey, order } : undefined
  page.value = 1
}

function resetFilters() {
  table.value?.clearSort()
  manualSort.value = undefined
  resetSearch()
}

const { query, filtered, applyFilters, resetFilters: resetSearch, page, pageSize, list, total } = useFilteredTable(
  { keyword: '', status: '', pay: '', overdue: false },
  (f) =>
    shops.value.filter(
      (s) =>
        (!f.status || state(s) === f.status) &&
        (!f.pay || payMap.value[s.id] === f.pay) &&
        (!f.overdue || s.overdue > 0) &&
        [s.shop, s.category].some((v) => (v || '').includes(f.keyword.trim())),
    ).sort(compareShops),
)

const metrics = computed(() => [
  { label: '营业中', value: filtered.value.filter((s) => state(s) === 'approved').length, sub: '按当前筛选统计' },
  { label: '已上架商品', value: filtered.value.reduce((n, s) => n + Number(s.products), 0) },
  { label: '已支付子单', value: filtered.value.reduce((n, s) => n + Number(s.orders), 0), sub: '含售后订单' },
  { label: '低分超时未处理', value: filtered.value.reduce((n, s) => n + Number(s.overdue), 0), sub: '3 星及以下超过 24 小时' },
])

async function load() {
  loading.value = true
  try {
    const [perf, deliveries, collections] = await Promise.all([
      http.get<Shop[]>('/operations/performance'),
      http.get<ShopDeliveryConfig[]>('/operations/deliveries').catch(() => []),
      props.management ? http.get<Collection[]>('/merchant/collections').catch(() => {
        ElMessage.warning('收款状态加载失败，请刷新重试')
        return []
      }) : [],
    ])
    payMap.value = Object.fromEntries(collections.map(item => [item.id,item.state]))
    shops.value = props.management ? perf.filter(shop => shop.status === 'approved') : perf
    const nextMap: Record<string, ShopDeliveryConfig> = {}
    for (const d of deliveries || []) {
      nextMap[String(d.shopId)] = d
    }
    deliveryMap.value = nextMap
  } catch {
    shops.value = []
  } finally {
    loading.value = false
  }
}

onMounted(load)

async function toggle(s: Shop) {
  if (
    !(await ElMessageBox.confirm(
      s.paused ? '恢复该店的新订单？' : '暂停后不再接受新订单，已付款订单仍须履约。',
      s.shop,
    ).catch(() => false))
  ) {
    return
  }
  await http.put('/operations/shops/' + s.id + '/pause?paused=' + !s.paused)
  ElMessage.success('经营状态已更新')
  await load()
}

const deliveryVisible = ref(false)
const savingDelivery = ref(false)
const deliveryForm = reactive({
  shopId: '',
  shopName: '',
  deliveryEnabled: false,
  pickupEnabled: true,
  feeYuan: 0,
  eta: '30分钟达',
})

function openDelivery(raw: unknown) {
  const s = raw as Shop
  const cfg = deliveryMap.value[String(s.id)]
  deliveryForm.shopId = String(s.id)
  deliveryForm.shopName = s.shop
  deliveryForm.deliveryEnabled = cfg ? cfg.deliveryEnabled : false
  deliveryForm.pickupEnabled = cfg ? cfg.pickupEnabled : true
  deliveryForm.feeYuan = cfg ? Number((cfg.fee / 100).toFixed(2)) : 0
  deliveryForm.eta = cfg?.eta || '30分钟达'
  deliveryVisible.value = true
}

async function saveDelivery() {
  if (!deliveryForm.deliveryEnabled && !deliveryForm.pickupEnabled) {
    ElMessage.warning('配送到家与到店自提至少开启一种')
    return
  }
  savingDelivery.value = true
  try {
    await http.put(`/operations/deliveries/${deliveryForm.shopId}`, {
      deliveryEnabled: deliveryForm.deliveryEnabled,
      pickupEnabled: deliveryForm.pickupEnabled,
      fee: deliveryForm.deliveryEnabled ? Math.max(0, Math.round((Number(deliveryForm.feeYuan) || 0) * 100)) : 0,
      eta: deliveryForm.eta.trim() || '30分钟达',
    })
    ElMessage.success('配送规则已保存，仅对新订单生效')
    deliveryVisible.value = false
    await load()
  } finally {
    savingDelivery.value = false
  }
}

function download() {
  exportCsv('商家台账', [
    ['编号', '门店', '分类', '经营状态', '配送方式', ...(props.management ? [] : ['近30天净成交（元）']), '上架商品', '已支付子单', '服务分', '逾期差评', '合同费率'],
    ...filtered.value.map((s) => [
      s.id,
      s.shop,
      s.category,
      states[state(s)],
      deliverySummary(s),
      ...(props.management ? [] : [(s.net30 / 100).toFixed(2)]),
      s.products,
      s.orders,
      score(s),
      s.overdue,
      rate(s),
    ]),
  ])
}

async function copy() {
  const path = 'subpackages/merchant_pkg/apply/apply'
  try {
    await navigator.clipboard.writeText(path)
    ElMessage.success('已复制小程序入驻页面路径')
  } catch {
    await ElMessageBox.alert(path, '请复制小程序入驻页面路径')
  }
}
</script>

<template>
  <div class="flex h-full flex-col gap-4 overflow-auto">
    <KpiStrip v-if="!management" :items="metrics" />
    <PageSearchCard title="商家检索" @search="applyFilters" @reset="resetFilters">
      <el-form inline @submit.prevent="applyFilters">
        <el-form-item label="门店"><el-input v-model="query.keyword" placeholder="名称或分类" clearable /></el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" clearable style="width: 150px">
            <el-option v-for="(v, k) in states" :key="k" :value="k" :label="v" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="management" label="收款状态">
          <el-select v-model="query.pay" clearable placeholder="全部" style="width: 145px">
            <el-option v-for="(label, key) in payLabels" :key="key" :value="key" :label="label" />
          </el-select>
        </el-form-item>
        <el-checkbox v-model="query.overdue">仅看逾期差评</el-checkbox>
      </el-form>
    </PageSearchCard>
    <PageTableCard
      v-model:page="page"
      v-model:page-size="pageSize"
      :total="total"
      :title="management ? '商家管理' : '商家经营统计'"
      subtitle="服务分取订单评价均分，费率由结算中心的合同统一管理"
    >
      <template #actions>
        <el-button @click="load">刷新</el-button>
        <el-button :disabled="!total" @click="download">导出台账</el-button>
        <template v-if="management">
          <el-button @click="copy">复制入驻路径</el-button>
        </template>
      </template>
      <el-table ref="table" v-loading="loading" @sort-change="changeSort" :data="list" border height="100%">
        <el-table-column prop="shop" label="商家" min-width="145" />
        <el-table-column prop="category" label="分类" width="100" align="center" />
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">{{ states[state(row as Shop)] }}</template>
        </el-table-column>
        <el-table-column v-if="management" label="收款状态" width="140" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="showProgress(row as Shop)">{{ payLabels[payMap[row.id]] || '查看进度' }} ›</el-button>
          </template>
        </el-table-column>
        <el-table-column label="配送方式" min-width="175" align="center" show-overflow-tooltip>
          <template #default="{ row }">{{ deliverySummary(row as Shop) }}</template>
        </el-table-column>
        <el-table-column v-if="!management" label="近30天净成交" prop="net30" sortable="custom" width="146" align="center">
          <template #default="{ row }">¥{{ (row.net30 / 100).toFixed(2) }}</template>
        </el-table-column>
        <el-table-column label="上架商品" prop="products" sortable="custom" width="102" align="center" />
        <el-table-column label="已支付子单" prop="orders" sortable="custom" width="118" align="center" />
        <el-table-column label="服务分" prop="score" sortable="custom" width="96" align="center">
          <template #default="{ row }">{{ score(row as Shop) }}</template>
        </el-table-column>
        <el-table-column label="逾期差评" prop="overdue" sortable="custom" width="102" align="center" />
        <el-table-column label="合同费率" width="96" align="center">
          <template #default="{ row }">{{ rate(row as Shop) }}</template>
        </el-table-column>
        <el-table-column v-if="management" label="操作" fixed="right" width="165" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDelivery(row)">配送设置</el-button>
            <el-button link :type="row.paused ? 'primary' : 'danger'" @click="toggle(row as Shop)">
              {{ row.paused ? '恢复营业' : '暂停营业' }}
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </PageTableCard>

    <el-drawer v-model="drawer" title="门店收款" size="min(480px, 96vw)" append-to-body>
      <div v-loading="syncing" class="min-h-40">
        <template v-if="progress">
          <div class="mb-5 flex items-center justify-between gap-3">
            <strong>{{ progress.shop }}</strong>
            <el-tag>{{ payLabels[progress.state] }}</el-tag>
          </div>
          <el-descriptions :column="1" border label-width="110px">
            <el-descriptions-item label="经营主体">{{ progress.subject ? (progress.subject === 'company' ? '企业' : '个体工商户') : '—' }}</el-descriptions-item>
            <el-descriptions-item label="进件申请单号"><span class="break-all">{{ progress.applyNo || '—' }}</span></el-descriptions-item>
            <el-descriptions-item label="二级商户号">{{ progress.merchantNo || '—' }}</el-descriptions-item>
            <el-descriptions-item label="结算账户">{{ progress.accountTail ? '**** ' + progress.accountTail : '—' }}</el-descriptions-item>
            <el-descriptions-item v-if="progress.reason" label="驳回原因">{{ progress.reason }}</el-descriptions-item>
          </el-descriptions>
          <h3 class="my-5 font-semibold">进件记录</h3>
          <el-timeline v-if="progress.history.length">
            <el-timeline-item v-for="(event,i) in progress.history" :key="i" :timestamp="event.time.replace('T',' ').slice(0,19)">
              {{ event.detail }}
            </el-timeline-item>
          </el-timeline>
          <el-empty v-else description="暂无进件记录" :image-size="64" />
        </template>
        <el-empty v-else-if="!syncing" description="加载失败，请重新同步" />
      </div>
      <template #footer>
        <el-button @click="drawer = false">关闭</el-button>
        <el-button v-if="selected" type="primary" :loading="syncing" @click="showProgress(selected)">同步收款状态</el-button>
      </template>
    </el-drawer>

    <el-dialog v-model="deliveryVisible" :title="`配送设置 · ${deliveryForm.shopName}`" width="440px">
      <el-form :model="deliveryForm" label-width="102px">
        <el-form-item label="支持配送到家">
          <el-switch v-model="deliveryForm.deliveryEnabled" />
        </el-form-item>
        <el-form-item label="支持到店自提">
          <el-switch v-model="deliveryForm.pickupEnabled" />
        </el-form-item>
        <el-form-item label="配送费（元）">
          <el-input-number
            v-model="deliveryForm.feeYuan"
            :min="0"
            :max="999"
            :precision="2"
            :step="0.5"
            :disabled="!deliveryForm.deliveryEnabled"
            class="w-full"
          />
        </el-form-item>
        <el-form-item label="配送时效">
          <el-select
            v-model="deliveryForm.eta"
            filterable
            allow-create
            default-first-option
            :disabled="!deliveryForm.deliveryEnabled"
            class="w-full"
          >
            <el-option label="30分钟达" value="30分钟达" />
            <el-option label="1小时达" value="1小时达" />
            <el-option label="2小时达" value="2小时达" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button :disabled="savingDelivery" @click="deliveryVisible = false">取消</el-button>
        <el-button type="primary" :loading="savingDelivery" @click="saveDelivery">保存设置</el-button>
      </template>
    </el-dialog>
  </div>
</template>
