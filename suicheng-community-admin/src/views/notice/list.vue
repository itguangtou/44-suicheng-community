<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import AppIcon from '@/components/common/AppIcon.vue'
import PageSearchCard from '@/components/business/PageSearchCard.vue'
import PageTableCard from '@/components/business/PageTableCard.vue'
import { useTablePagination } from '@/composables/web/useTablePagination'
import { useAdminDataStore } from '@/store/modules/adminData'
import type { NoticeRow } from '@/types/admin'

const store = useAdminDataStore()

const query = reactive({
  keyword: '',
  type: '',
})

const filtered = computed(() =>
  store.notices.filter((n) => {
    if (query.type && n.type !== query.type) return false
    if (query.keyword.trim() && !n.title.includes(query.keyword.trim())) return false
    return true
  }),
)

const { page, pageSize, total, list, resetPage } = useTablePagination(filtered, 8)

const pubVisible = ref(false)
const detailVisible = ref(false)
const activeNotice = ref<NoticeRow | null>(null)

function openDetail(raw: unknown) {
  activeNotice.value = raw as NoticeRow
  detailVisible.value = true
}
const form = reactive({
  title: '',
  type: '停水停电' as NoticeRow['type'],
  top: false,
  content: '',
})

function submitPublish() {
  if (!form.title.trim() || !form.content.trim()) {
    ElMessage.warning('请填写公告标题与正文内容')
    return
  }
  store.publishNotice({
    title: form.title.trim(),
    type: form.type,
    top: form.top,
    content: form.content.trim(),
    publisher: '陈经理',
  })
  pubVisible.value = false
  form.title = ''
  form.content = ''
  form.top = false
  ElMessage.success('公告已发布并同步推送至小程序业主端')
}

function resetSearch() {
  query.keyword = ''
  query.type = ''
  resetPage()
}
</script>

<template>
  <div class="grid h-full grid-cols-1 gap-4 overflow-hidden xl:grid-cols-12">
    <!-- 左列：搜索区 + 列表区 -->
    <div class="flex min-h-0 flex-col gap-4 xl:col-span-9">
      <PageSearchCard title="公告检索" @search="resetPage" @reset="resetSearch">
        <el-form :inline="true" :model="query" class="flex flex-wrap items-center">
          <el-form-item label="公告标题">
            <el-input v-model="query.keyword" placeholder="请输入公告关键字" clearable style="width: 210px" />
          </el-form-item>
          <el-form-item label="公告类型">
            <el-select v-model="query.type" placeholder="全部类型" clearable style="width: 140px">
              <el-option v-for="t in ['停水停电', '缴费提醒', '安全检查', '社区活动']" :key="t" :label="t" :value="t" />
            </el-select>
          </el-form-item>
        </el-form>
      </PageSearchCard>

      <PageTableCard
        v-model:page="page"
        v-model:page-size="pageSize"
        title="已发布社区公告列表"
        :total="total"
      >
        <template #actions>
          <el-button type="primary" @click="pubVisible = true">发布公告</el-button>
        </template>

        <el-table :data="list" height="100%" border>
          <el-table-column label="公告标题" min-width="230">
            <template #default="{ row }">
              <div class="flex items-center gap-1.5">
                <el-tag v-if="row.top" type="danger" size="small">置顶</el-tag>
                <span class="truncate font-medium text-[#111827]">{{ row.title }}</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column prop="type" label="分类" width="94" align="center" />
          <el-table-column label="业主触达率" width="160">
            <template #default="{ row }">
              <div class="flex items-center gap-2">
                <el-progress
                  :percentage="Math.round((row.readCount / row.totalCount) * 100)"
                  :stroke-width="6"
                  :show-text="false"
                  class="flex-1"
                />
                <span class="tabular text-xs text-[#6b7280]">{{ row.readCount }}/{{ row.totalCount }}</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="发布时间" width="142">
            <template #default="{ row }"><span class="tabular">{{ row.publishTime }}</span></template>
          </el-table-column>
          <el-table-column label="操作" width="150" fixed="right" align="center">
            <template #default="{ row }">
              <el-button link type="primary" @click="openDetail(row)">详情</el-button>
              <el-button link type="warning" @click="ElMessage.success(`已向未读住户二次推送「${row.title}」`)">二次提醒</el-button>
            </template>
          </el-table-column>
        </el-table>
      </PageTableCard>
    </div>

    <!-- 右列：发布须知与合规规范卡 -->
    <div class="xl:col-span-3">
      <section class="rounded-lg border border-[#e5e7eb] bg-white">
        <div class="flex items-center gap-2 border-b border-[#eef0f3] px-5 py-3 text-[14px] font-semibold text-[#111827]">
          <AppIcon name="megaphone" :size="15" class="text-[#0e8a5f]" />
          <span>公告发布合规须知</span>
        </div>
        <div class="space-y-3 p-5 text-[12.5px] leading-relaxed text-[#4b5563]">
          <div class="rounded-md border border-[#eef0f3] bg-[#fafafb] p-3">
            <div class="font-semibold text-[#111827]">1. 停水停电提前告知</div>
            <div class="mt-1 text-[#6b7280]">计划性设备检修停水停电须提前至少 24 小时发布，并建议开启置顶展示。</div>
          </div>
          <div class="rounded-md border border-[#eef0f3] bg-[#fafafb] p-3">
            <div class="font-semibold text-[#111827]">2. 政务措辞与落款规范</div>
            <div class="mt-1 text-[#6b7280]">不得包含未经核实的商业广告内容，落款须明确物业服务中心联系方式。</div>
          </div>
          <div class="rounded-md border border-[#eef0f3] bg-[#fafafb] p-3">
            <div class="font-semibold text-[#111827]">3. 触达率复盘</div>
            <div class="mt-1 text-[#6b7280]">紧急通知发布 4 小时后如已读率低于 60%，可使用「二次提醒」定向补发。</div>
          </div>
        </div>
      </section>
    </div>

    <el-dialog v-model="pubVisible" title="发布社区公告" width="520px">
      <el-form :model="form" label-width="84px">
        <el-form-item label="公告标题">
          <el-input v-model="form.title" placeholder="请输入清晰准确的公告标题" />
        </el-form-item>
        <el-form-item label="公告分类">
          <el-select v-model="form.type" class="w-full">
            <el-option v-for="t in ['停水停电', '缴费提醒', '安全检查', '社区活动']" :key="t" :label="t" :value="t" />
          </el-select>
        </el-form-item>
        <el-form-item label="首页置顶">
          <el-switch v-model="form.top" />
        </el-form-item>
        <el-form-item label="公告正文">
          <el-input v-model="form.content" type="textarea" :rows="5" placeholder="请输入详细通知内容及联系方式" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="pubVisible = false">取消</el-button>
        <el-button type="primary" @click="submitPublish">确认发布</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="detailVisible" title="公告正文详情" width="500px">
      <div v-if="activeNotice" class="space-y-3">
        <div class="text-[16px] font-semibold text-[#111827]">{{ activeNotice.title }}</div>
        <div class="text-xs text-[#8c959f]">
          {{ activeNotice.type }} · {{ activeNotice.publisher }} · {{ activeNotice.publishTime }}
        </div>
        <div class="whitespace-pre-line rounded-md border border-[#eef0f3] bg-[#fafafb] p-4 text-[13px] leading-relaxed text-[#374151]">
          {{ activeNotice.content }}
        </div>
      </div>
    </el-dialog>
  </div>
</template>
