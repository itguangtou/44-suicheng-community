<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import KpiStrip, { type KpiItem } from '@/components/business/KpiStrip.vue'
import NoticeBanner from '@/components/business/NoticeBanner.vue'
import PageSearchCard from '@/components/business/PageSearchCard.vue'
import PageTableCard from '@/components/business/PageTableCard.vue'
import { useTablePagination } from '@/composables/web/useTablePagination'
import { useAdminDataStore } from '@/store/modules/adminData'
import type { ReviewRow } from '@/types/admin'

const store = useAdminDataStore()

const query = reactive({
  keyword: '',
  handledStatus: '',
})

const filtered = computed(() =>
  store.reviews.filter((r) => {
    if (query.handledStatus && r.handledStatus !== query.handledStatus) return false
    if (query.keyword.trim()) {
      const kw = query.keyword.trim()
      if (!r.merchantName.includes(kw) && !r.content.includes(kw) && !r.ownerName.includes(kw)) return false
    }
    return true
  }),
)

const { page, pageSize, total, list, resetPage } = useTablePagination(filtered, 8)

const kpis = computed<KpiItem[]>(() => {
  const avg = store.reviews.length ? (store.reviews.reduce((s, r) => s + r.score, 0) / store.reviews.length).toFixed(1) : '5.0'
  const good = store.reviews.filter((r) => r.score >= 4).length
  const badPending = store.reviews.filter((r) => r.handledStatus === 'pending_fix').length
  return [
    { label: '累计真实评价', value: `${store.reviews.length} 条`, sub: '仅限已完结交易订单评价', icon: 'review' },
    { label: '综合平均评分', value: `${avg} 分`, sub: '满分 5.0 分', icon: 'check', tone: 'primary' },
    { label: '好评占比', value: `${store.reviews.length ? Math.round((good / store.reviews.length) * 100) : 100}%`, sub: '4-5星评价占比', icon: 'chart', tone: 'info' },
    { label: '待跟进差评', value: `${badPending} 条`, sub: '需24小时内联系业主处理', icon: 'warn', tone: badPending > 0 ? 'danger' : 'default' },
  ]
})

const replyVisible = ref(false)
const fixVisible = ref(false)
const activeReview = ref<ReviewRow | null>(null)
const replyText = ref('')
const fixNote = ref('')

function openReply(raw: unknown) {
  const row = raw as ReviewRow
  activeReview.value = row
  replyText.value = row.reply || ''
  replyVisible.value = true
}

function openFix(raw: unknown) {
  activeReview.value = raw as ReviewRow
  fixNote.value = ''
  fixVisible.value = true
}

function submitReply() {
  if (!activeReview.value || !replyText.value.trim()) return
  store.replyReview(activeReview.value.id, replyText.value.trim())
  replyVisible.value = false
  ElMessage.success('已发布官方回复')
}

function submitFix() {
  if (!activeReview.value || !fixNote.value.trim()) return
  store.handleReviewFix(activeReview.value.id, fixNote.value.trim())
  fixVisible.value = false
  ElMessage.success('已记录差评跟进结果并解除分账挂起')
}

function resetSearch() {
  query.keyword = ''
  query.handledStatus = ''
  resetPage()
}
</script>

<template>
  <div class="flex h-full flex-col gap-4 overflow-hidden">
    <KpiStrip :items="kpis" :cols="4" />

    <NoticeBanner
      type="info"
      title="评价与结算联动规则"
      text="1-2 星差评将自动触发「待跟进」工单并联动结算中心暂缓当期分账；商家与物业共同联系业主完成补发、赔付或整改闭环后，方可释放结算打款。"
    />

    <PageSearchCard title="评价记录检索" @search="resetPage" @reset="resetSearch">
      <el-form :inline="true" :model="query" class="flex flex-wrap items-center">
        <el-form-item label="关键词">
          <el-input v-model="query.keyword" placeholder="商家 / 业主 / 评价内容" clearable style="width: 210px" />
        </el-form-item>
        <el-form-item label="处置状态">
          <el-radio-group v-model="query.handledStatus" @change="resetPage">
            <el-radio-button value="">全部</el-radio-button>
            <el-radio-button value="pending_fix">待跟进差评</el-radio-button>
            <el-radio-button value="resolved">已闭环解决</el-radio-button>
            <el-radio-button value="normal">常规好评</el-radio-button>
          </el-radio-group>
        </el-form-item>
      </el-form>
    </PageSearchCard>

    <PageTableCard
      v-model:page="page"
      v-model:page-size="pageSize"
      title="业主评价与差评治理列表"
      :total="total"
    >
      <template #actions>
        <el-button @click="ElMessage.success('已导出评价明细')">导出评价</el-button>
      </template>

      <el-table :data="list" height="100%" border>
        <el-table-column prop="orderNo" label="关联单号" width="144">
          <template #default="{ row }"><span class="tabular">{{ row.orderNo }}</span></template>
        </el-table-column>
        <el-table-column prop="merchantName" label="商家" min-width="135" />
        <el-table-column prop="ownerName" label="业主" width="84" />
        <el-table-column label="评分" width="130" align="center">
          <template #default="{ row }">
            <el-rate :model-value="row.score" disabled size="small" />
          </template>
        </el-table-column>
        <el-table-column prop="content" label="评价内容与标签" min-width="230">
          <template #default="{ row }">
            <div class="text-[13px] text-[#111827]">{{ row.content }}</div>
            <div v-if="row.reply" class="mt-1 rounded bg-[#fafafb] px-2 py-1 text-xs text-[#4b5563]">
              回复：{{ row.reply }}
            </div>
          </template>
        </el-table-column>
        <el-table-column label="治理状态" width="102" align="center">
          <template #default="{ row }">
            <el-tag v-if="row.handledStatus === 'pending_fix'" type="danger" size="small">待跟进</el-tag>
            <el-tag v-else-if="row.handledStatus === 'resolved'" type="success" size="small">已处理</el-tag>
            <el-tag v-else type="info" size="small">正常</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="160" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="openReply(row)">
              官方回复
            </el-button>
            <el-button
              v-if="row.handledStatus === 'pending_fix'"
              link
              type="danger"
              @click="openFix(row)"
            >
              差评处理
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </PageTableCard>

    <el-dialog v-model="replyVisible" title="物业/平台官方回复" width="440px">
      <el-input v-model="replyText" type="textarea" :rows="3" placeholder="请输入专业诚恳的回复内容" />
      <template #footer>
        <el-button @click="replyVisible = false">取消</el-button>
        <el-button type="primary" @click="submitReply">发送回复</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="fixVisible" title="差评跟进闭环登记" width="440px">
      <el-input v-model="fixNote" type="textarea" :rows="3" placeholder="记录联系业主情况、商家整改或补偿结论" />
      <template #footer>
        <el-button @click="fixVisible = false">取消</el-button>
        <el-button type="primary" @click="submitFix">标记已闭环处理</el-button>
      </template>
    </el-dialog>
  </div>
</template>
