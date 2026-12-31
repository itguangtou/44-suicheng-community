<script setup lang="ts">
import SimulationAccounts from './SimulationAccounts.vue'
import { exportCsv } from '@/utils/exportCsv'
import PageSearchCard from '@/components/business/PageSearchCard.vue'
import PageTableCard from '@/components/business/PageTableCard.vue'
import { useFilteredTable } from '@/composables/web/useFilteredTable'
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { http } from '@/utils/http'

const props = defineProps<{ section: 'orders' | 'settlements' | 'reviews' }>()
const titles = { orders: '订单与服务售后仲裁', settlements: '分账复核', reviews: '评价管理与跟进' }
const states: Record<string,string> = {
  unpaid: '待付款', pending: '待接单', accepted: '已接单', preparing: '备货中', ready: '待自提', delivering: '配送中', delivered: '待确认',
  completed: '已完成', closed: '已关闭', refunding: '售后中', refund_pending: '待原路退款', arbitrating: '待仲裁', refunded: '已退款',
}
interface Row {
  id: string
  shop: string
  amount?: number
  commission?: number
  created?: string
  orderId?: string
  tradeId?: string
  state?: string
  stars?: number
  content?: string
  tags?: string
  reply?: string
  reports?: string
  reportThrough?: number
  replyVersion?: number
  photoCount?: number
  visibility?: string
  replyVisibility?: string
  products?: {name:string}[]
  time?: string
}
interface Shop { id: string | number; shop: string; status: string }
const data = ref<Row[]>([])
const shops = ref<Shop[]>([])
const shop = ref('')
const rule = ref({ rateBps: 0, thresholdFen: 0, feeIncluded: false })

const form = ref(false)
const url = '/operations/' + props.section
const money = (n: number) => (n / 100).toFixed(2)
const { query, applyFilters, resetFilters, filtered, page, pageSize, total, list } = useFilteredTable(
  { keyword: '', pending: false, moderation:false, reported:false },
  ({ keyword, pending, moderation, reported }) => data.value.filter(r => {
    if (reported && !r.reports) return false
    if (moderation && !needsAudit(r)) return false
    if (![r.shop, r.orderId, r.tradeId, r.id, r.content].some(v => String(v ?? '').includes(keyword.trim()))) return false
    if (!pending) return true
    if (props.section === 'orders') return r.state === 'arbitrating'
    return props.section === 'reviews' ? (r.stars ?? 5) <= 3 : r.state === 'pending'
  }),
)
function download() {
  exportCsv('商户对账单',[['结算单号','商家','结算总额','服务费','应得金额','状态','生成时间'],
    ...filtered.value.map(r=>[r.id,r.shop,money(r.amount!),money(r.commission!),money(r.amount!-r.commission!),r.state==='approved'?'已复核':'待复核',r.created])])
}
async function reload() {
  data.value = await http.get<Row[]>(url)
  if (props.section === 'settlements') {
    const list = await http.get<Shop[]>('/operations/shops')
    shops.value = list.filter(s => s.status === 'approved')
  }
}
onMounted(reload)
const auditRow=ref<Row>()
const auditOpen=ref(false)
const loadingPhotos=ref(false)
const saving=ref(false)
const photos=ref<string[]>([])
const visibilityNames: Record<string,string> = { checking:'图片检测中', rejected:'需用户修改', pending:'待人工复核', approved:'已公开', hidden:'已隐藏' }
function needsAudit(r:Row) {
  return r.visibility==='pending' || (r.visibility==='approved' && r.reply && r.replyVisibility==='pending')
}
let inspection=0
async function inspect(row:Row) {
  const version=++inspection
  auditRow.value=row
  auditOpen.value=true
  photos.value=[]
  loadingPhotos.value=true
  try {
    const images=await Promise.all(Array.from({length:row.photoCount||0},(_,i)=>
      http.get<string>(url+'/'+row.orderId+'/photos/'+i)))
    if (version===inspection) photos.value=images
  } catch {
    if(version===inspection) ElMessage.error('图片加载失败，暂不能公开评价')
  } finally { if(version===inspection) loadingPhotos.value=false }
}
async function resolveReports() {
  const row=auditRow.value
  if (!row?.reportThrough || saving.value) return
  saving.value=true
  try {
    if (!await ElMessageBox.confirm('确认已核实这些举报？此操作会保留当前公开状态。','完成举报处理').catch(()=>false)) return
    await http.put(url+'/'+row.orderId+'/reports?through='+row.reportThrough,{})
    ElMessage.success('举报已处理')
    auditOpen.value=false
    await reload()
  } finally { saving.value=false }
}
async function moderate(reply:boolean,approve:boolean) {
  const row=auditRow.value
  if(!row || saving.value)return
  const label=(approve?'公开':'隐藏')+(reply?'商家回复':'用户评价')
  saving.value=true
  try {
    if (!await ElMessageBox.confirm('确认'+label+'？',label).catch(()=>false)) return
    await http.put(url+'/'+row.orderId+'/visibility',{reply,version:row.replyVersion||0,approve})
    ElMessage.success('审核结果已保存')
    auditOpen.value=false
    await reload()
  } finally { saving.value=false }
}
async function handle(id: string, approve: boolean) {
  const title = props.section === 'reviews' ? '评价跟进' : approve ? '支持业主退款' : '驳回售后'
  const res = await ElMessageBox.prompt('请填写处理依据和结果',title,{
    inputValidator: (v: string) => !!v?.trim() && v.length <= 180 || '请填写 1 至 180 字',
  }).catch(() => null)
  if (!res) return
  await http.put(url+'/'+id,{ approve,note:res.value.trim() })
  await reload()
}
async function contract() {
  await http.put('/operations/contract',{ ...rule.value,shopId:shop.value })
  form.value = false
  ElMessage.success('合同参数已保存')
}
async function generate() {
  await http.post(url+'/'+shop.value)
  await reload()
}
async function approveBill(id: string) {
  if (!await ElMessageBox.confirm('确认完成对账？模拟订单将记入对应测试账户，不实际划款。','复核结算单').catch(() => false)) return
  await http.put(url+'/'+id)
  await reload()
}
</script>

<template>
  <div class="flex h-full flex-col gap-4 overflow-auto">
    <PageSearchCard title="条件检索" @search="applyFilters" @reset="resetFilters">
      <el-form inline :model="query" @submit.prevent="applyFilters">
        <el-form-item label="关键词">
          <el-input v-model="query.keyword" clearable placeholder="商户或单号" style="width: 230px" />
        </el-form-item>
        <el-form-item v-if="section==='reviews'">
          <el-checkbox v-model="query.moderation">只看待复核</el-checkbox>
          <el-checkbox v-model="query.reported">只看待处理举报</el-checkbox>
        </el-form-item>
        <el-form-item>
          <el-checkbox v-model="query.pending">
            {{ section === 'reviews' ? '只看低分' : section === 'orders' ? '只看待仲裁' : '只看待复核' }}
          </el-checkbox>
        </el-form-item>
      </el-form>
    </PageSearchCard>

    <PageTableCard
      v-model:page="page"
      v-model:page-size="pageSize"
      :page-sizes="[10, 20, 50, 100]"
      :title="titles[section]"
      :total="total"
    >
      <template #actions>
        <template v-if="section==='settlements'">
          <SimulationAccounts :shops="shops" />
          <el-button :disabled="!filtered.length" @click="download">导出对账单</el-button>
        </template>
        <el-button @click="reload">刷新列表</el-button>
      </template>
      <template v-if="section === 'settlements'" #toolbar>
        <div class="flex flex-wrap items-center gap-3">
          <el-select v-model="shop" placeholder="选择已入驻门店" style="width:210px">
            <el-option v-for="s in shops" :key="s.id" :label="s.shop" :value="String(s.id)" />
          </el-select>
          <el-button :disabled="!shop" @click="form=true">设置合同参数</el-button>
          <el-button :disabled="!shop" type="primary" @click="generate">生成 T+7 结算单</el-button>
          <span>模拟订单复核后记入测试账户，不实际划款</span>
        </div>
      </template>
      <el-table :data="list" height="100%" border>
        <el-table-column prop="shop" label="商家" min-width="130" />
        <el-table-column :prop="section==='reviews' ? 'orderId' : 'id'" label="单号" min-width="170" show-overflow-tooltip />
        <template v-if="section==='reviews'">
          <el-table-column prop="time" label="评价时间" width="170" align="center" />
          <el-table-column prop="stars" label="评分" width="72" />
          <el-table-column label="公开状态" width="118">
            <template #default="{row}">
              <el-tag :type="needsAudit(row as Row)?'warning':row.visibility!=='approved'?'info':'success'">
                {{ row.visibility==='approved' && needsAudit(row as Row)?'回复待复核':visibilityNames[row.visibility] }}
              </el-tag>
              <el-tag v-if="row.reports" type="warning">有举报</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="评价内容" min-width="178" show-overflow-tooltip>
            <template #default="{row}">{{row.content || row.tags || (row.photoCount?'':'仅评分')}}
              <el-button v-if="row.photoCount" type="primary" link @click="inspect(row as Row)">{{row.photoCount}} 张图片</el-button>
            </template>
          </el-table-column>
          <el-table-column prop="reply" label="商家回复" />
          <el-table-column prop="handling" label="跟进记录" />
          <el-table-column fixed="right" width="142" label="操作"><template #default="{row}">
            <el-button type="primary" link @click="inspect(row as Row)">{{row.reports?'处理举报':needsAudit(row as Row)?'复核':'查看'}}</el-button>
            <el-button v-if="row.visibility==='approved'" link @click="handle(row.orderId,false)">跟进</el-button>
          </template></el-table-column>
        </template>
        <template v-else>
          <el-table-column prop="created" label="创建时间" min-width="170" />
          <el-table-column label="金额（元）"><template #default="{row}">{{money(row.amount)}}</template></el-table-column>
          <template v-if="section==='orders'">
            <el-table-column prop="tradeId" label="合付单号" show-overflow-tooltip />
            <el-table-column label="状态"><template #default="{row}">{{ states[row.state] }}</template></el-table-column>
            <el-table-column prop="reason" label="售后原因" min-width="150" />
            <el-table-column fixed="right" label="处理" width="170"><template #default="{row}">
              <template v-if="row.state==='arbitrating'">
                <el-button link @click="handle(row.id,true)">支持退款</el-button>
                <el-button link @click="handle(row.id,false)">驳回</el-button>
              </template>
            </template></el-table-column>
          </template>
          <template v-else>
            <el-table-column label="服务费"><template #default="{row}">{{money(row.commission)}}</template></el-table-column>
            <el-table-column label="商户应得"><template #default="{row}">{{money(row.amount-row.commission)}}</template></el-table-column>
            <el-table-column fixed="right" label="复核" width="110"><template #default="{row}">
              <el-button v-if="row.state==='pending'" link @click="approveBill(row.id)">确认复核</el-button>
              <span v-else>已复核</span>
            </template></el-table-column>
          </template>
        </template>
      </el-table>
    </PageTableCard>
    <el-dialog v-model="auditOpen" title="评价与回复详情" width="min(640px,92vw)" destroy-on-close @closed="photos=[]">
      <div v-if="auditRow" class="audit-body">
        <div class="audit-title"><strong>{{auditRow.shop}} · {{auditRow.stars}} 星</strong><span>{{auditRow.time}}</span></div>
        <div class="muted">已购 · {{auditRow.products?.map(p=>p.name).join('、')}}</div>
        <div class="audit-title">用户评价 · {{visibilityNames[auditRow.visibility || '']}}</div>
        <div v-if="auditRow.tags" class="muted">{{auditRow.tags}}</div>
        <div>{{auditRow.content || (auditRow.photoCount?'':'未填写文字')}}</div>
        <div v-if="loadingPhotos">正在加载图片…</div>
        <div v-else-if="photos.length" class="photo-grid">
          <el-image v-for="(src,i) in photos" :key="i" :src="src" :preview-src-list="photos" :initial-index="i" fit="cover" preview-teleported />
        </div>
        <el-button v-else-if="auditRow.photoCount" link type="primary" @click="inspect(auditRow)">重新加载图片</el-button>
        <div v-if="auditRow.visibility!=='checking' && auditRow.visibility!=='rejected'" class="audit-actions">
          <el-button v-if="auditRow.visibility!=='hidden'" :disabled="saving" @click="moderate(false,false)">隐藏评价</el-button>
          <el-button v-if="auditRow.visibility!=='approved'" type="primary" :disabled="saving || loadingPhotos || photos.length!==(auditRow.photoCount||0)" @click="moderate(false,true)">公开评价</el-button>
        </div>
        <template v-if="auditRow.reply">
          <div class="audit-title">商家回复 · {{visibilityNames[auditRow.replyVisibility || '']}}</div>
          <div>{{auditRow.reply}}</div>
          <div class="audit-actions" v-if="auditRow.visibility==='approved'">
            <el-button v-if="auditRow.replyVisibility!=='hidden'" :disabled="saving" @click="moderate(true,false)">隐藏回复</el-button>
            <el-button v-if="auditRow.replyVisibility!=='approved'" type="primary" :disabled="saving" @click="moderate(true,true)">公开回复</el-button>
          </div>
        </template>
        <div v-if="auditRow.reports" class="audit-title">
          <span>待处理举报 · {{auditRow.reports}}</span>
          <el-button type="primary" :disabled="saving || loadingPhotos || photos.length!==(auditRow.photoCount||0)" @click="resolveReports">完成举报处理</el-button>
        </div>
      </div>
    </el-dialog>
    <el-dialog v-model="form" title="更新所选门店合同参数" width="480px">
        <el-form label-width="180px">
          <el-form-item label="服务费率（100 代表 1%）"><el-input-number v-model="rule.rateBps" :min="0" :max="10000" :precision="0" /></el-form-item>
          <el-form-item label="起结金额（分）"><el-input-number v-model="rule.thresholdFen" :min="0" :precision="0" /></el-form-item>
          <el-form-item label="配送费计入服务费基数"><el-switch v-model="rule.feeIncluded" /></el-form-item>
        </el-form>
        <template #footer><el-button type="primary" @click="contract">确认更新</el-button></template>
      </el-dialog>
  </div>
</template>

<style scoped>
.audit-body { display:grid; gap:12px; overflow-wrap:anywhere; line-height:1.65 }
.audit-title { display:flex; justify-content:space-between; font-weight:600; color:var(--el-text-color-primary) }
.audit-title span,.muted { font-weight:400; color:var(--el-text-color-secondary) }
.audit-actions { text-align:right; padding-bottom:14px; border-bottom:1px solid var(--el-border-color-light) }
.photo-grid { display:grid; grid-template-columns:repeat(3,minmax(0,1fr)); gap:10px }
.photo-grid .el-image { width:100%; aspect-ratio:1; border-radius:8px; cursor:zoom-in }
</style>
