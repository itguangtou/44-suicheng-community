<script setup lang="ts">
import { computed, reactive, ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import PageSearchCard from '@/components/business/PageSearchCard.vue'
import PageTableCard from '@/components/business/PageTableCard.vue'
import { useTablePagination } from '@/composables/web/useTablePagination'
import { http } from '@/utils/http'

interface NoticeRow {
  id: string
  type: string
  title: string
  content: string
  time: string
  read: number
  total: number
  top: boolean
  servicePhone?: string
  remindCount?: number
  lastRemindTime?: string | null
}

interface NoticeRemindRow {
  id: string
  noticeId: string
  channel: string
  targetHouses: number
  sentCount: number
  skippedCount: number
  operatorName: string
  note: string
  time: string
  simulated: boolean
}

interface NoticeCategoryOption {
  id: string
  name: string
  enabled: boolean
}

const DEFAULT_TYPES = ['停水停电', '缴费提醒', '安全检查', '社区活动', '公开公告']
const notices = ref<NoticeRow[]>([])
const categoryOptions = ref<NoticeCategoryOption[]>([])

const enabledCategoryNames = computed(() => {
  const list = categoryOptions.value.filter((c) => c.enabled).map((c) => c.name)
  return list.length > 0 ? list : DEFAULT_TYPES
})

const allCategoryNames = computed(() => {
  const names = new Set<string>(categoryOptions.value.map((c) => c.name))
  for (const n of notices.value) {
    if (n.type) names.add(n.type)
  }
  return names.size > 0 ? Array.from(names) : DEFAULT_TYPES
})

async function loadCategories() {
  try {
    categoryOptions.value = (await http.get<NoticeCategoryOption[]>('/notices/categories', { all: true })) || []
  } catch {
    categoryOptions.value = []
  }
}

async function load() {
  await Promise.all([
    http.get<NoticeRow[]>('/notices').then((res) => { notices.value = res || [] }),
    loadCategories(),
  ])
}
onMounted(load)
function edit(row?: NoticeRow) {
  const fallbackType = enabledCategoryNames.value[0] || '停水停电'
  Object.assign(form, { id: row?.id || '', type: row?.type || fallbackType, title: row?.title || '', content: row?.content || '', top: row?.top || false })
  pubVisible.value = true
}
async function remove(id: string) {
  if (!await ElMessageBox.confirm('确认下架这条公告？').catch(() => false)) return
  await http.delete('/notices/' + id)
  ElMessage.success('公告已下架')
  await load()
}

const remindVisible = ref(false)
const reminding = ref(false)
const remindTarget = ref<NoticeRow | null>(null)
const remindNote = ref('')

function openRemind(raw: unknown) {
  const row = raw as NoticeRow
  if ((row.total || 0) > 0 && (row.read || 0) >= row.total) {
    ElMessage.info('本小区所有在册房屋均已阅读，无需二次提醒')
    return
  }
  remindTarget.value = row
  remindNote.value = ''
  remindVisible.value = true
}

async function submitRemind() {
  if (!remindTarget.value || reminding.value) return
  reminding.value = true
  try {
    const res = await http.post<NoticeRemindRow>(`/notices/${remindTarget.value.id}/remind`, {
      note: remindNote.value.trim(),
    })
    remindVisible.value = false
    const skipTip = res.skippedCount > 0 ? `，另有 ${res.skippedCount} 户无有效手机号已跳过` : ''
    ElMessage.success(`【模拟短信】已向 ${res.sentCount} 个未读户手机号推送提醒（未读共 ${res.targetHouses} 户${skipTip}）`)
    await load()
  } finally {
    reminding.value = false
  }
}

const query = reactive({
  keyword: '',
  type: '',
})

const filtered = computed(() =>
  notices.value.filter((n) => {
    if (query.type && n.type !== query.type) return false
    if (query.keyword.trim() && !n.title.includes(query.keyword.trim())) return false
    return true
  }),
)

const { page, pageSize, total, list, resetPage } = useTablePagination(filtered, 8)

const pubVisible = ref(false)
const detailVisible = ref(false)
const activeNotice = ref<NoticeRow | null>(null)
const detailReminds = ref<NoticeRemindRow[]>([])
const detailRemindLoading = ref(false)

async function openDetail(raw: unknown) {
  const row = raw as NoticeRow
  activeNotice.value = row
  detailVisible.value = true
  detailReminds.value = []
  detailRemindLoading.value = true
  try {
    detailReminds.value = (await http.get<NoticeRemindRow[]>(`/notices/${row.id}/reminds`)) || []
  } catch {
    detailReminds.value = []
  } finally {
    detailRemindLoading.value = false
  }
}
const form = reactive({
  id: '',
  title: '',
  type: '停水停电' as NoticeRow['type'],
  top: false,
  content: '',
})

async function submitPublish() {
  if (!form.title.trim() || !form.content.trim()) {
    ElMessage.warning('请填写公告标题与正文内容')
    return
  }
  const isEdit = Boolean(form.id)
  await http.post('/notices', { ...form })
  await load()
  pubVisible.value = false
  form.id = ''
  form.title = ''
  form.content = ''
  form.top = false
  ElMessage.success(isEdit ? '公告已更新' : '公告已发布')
}

function resetSearch() {
  query.keyword = ''
  query.type = ''
  resetPage()
}
</script>

<template>
  <div class="flex h-full flex-col gap-4 overflow-hidden">
    <PageSearchCard title="公告检索" @search="resetPage" @reset="resetSearch">
        <el-form :inline="true" :model="query" class="flex flex-wrap items-center">
          <el-form-item label="公告标题">
            <el-input v-model="query.keyword" placeholder="请输入公告关键字" clearable style="width: 210px" />
          </el-form-item>
          <el-form-item label="公告类型">
            <el-select v-model="query.type" placeholder="全部类型" clearable style="width: 140px">
              <el-option v-for="t in allCategoryNames" :key="t" :label="t" :value="t" />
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
          <el-button type="primary" @click="edit()">发布公告</el-button>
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
          <el-table-column label="业主触达率" width="182">
            <template #default="{ row }">
              <div class="space-y-1">
                <div class="flex items-center gap-2">
                  <el-progress
                    :percentage="row.total ? Math.min(100, Math.round((row.read / row.total) * 100)) : 0"
                    :stroke-width="6"
                    :show-text="false"
                    class="flex-1"
                  />
                  <span class="tabular text-xs text-[#6b7280]">{{ row.read }}/{{ row.total }} 户</span>
                </div>
                <div v-if="row.remindCount > 0" class="text-[11px] text-[#0e8a5f]">
                  已短信提醒 {{ row.remindCount }} 次
                </div>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="发布时间" width="170" align="center">
            <template #default="{ row }"><span class="tabular">{{ row.time }}</span></template>
          </el-table-column>
          <el-table-column label="操作" width="215" fixed="right" align="center">
            <template #default="{ row }">
              <el-button link type="primary" @click="openDetail(row)">详情</el-button>
              <el-button
                link
                type="warning"
                :disabled="row.total > 0 && row.read >= row.total"
                @click="openRemind(row)"
              >
                二次提醒
              </el-button>
              <el-button link @click="edit(row as NoticeRow)">编辑</el-button>
              <el-button link type="danger" @click="remove(row.id)">下架</el-button>
            </template>
          </el-table-column>
        </el-table>
      </PageTableCard>

    <el-dialog v-model="pubVisible" :title="form.id ? '编辑社区公告' : '发布社区公告'" width="520px">
      <el-form :model="form" label-width="84px">
        <el-form-item label="公告标题">
          <el-input v-model="form.title" placeholder="请输入清晰准确的公告标题" />
        </el-form-item>
        <el-form-item label="公告分类">
          <el-select v-model="form.type" class="w-full">
            <el-option v-for="t in enabledCategoryNames" :key="t" :label="t" :value="t" />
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
        <el-button type="primary" @click="submitPublish">{{ form.id ? '保存修改' : '确认发布' }}</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="remindVisible" title="公告短信二次提醒" width="480px">
      <div v-if="remindTarget" class="space-y-3.5">
        <div class="rounded-md border border-[#eef0f3] bg-[#fafafb] px-3.5 py-2.5 text-[13px]">
          <div class="font-medium text-[#111827]">{{ remindTarget.title }}</div>
          <div class="mt-1 text-xs text-[#6b7280]">
            当前已读 {{ remindTarget.read }} / {{ remindTarget.total }} 户，待提醒未读户约 {{ Math.max(0, remindTarget.total - remindTarget.read) }} 户
          </div>
        </div>
        <el-alert
          type="info"
          :closable="false"
          title="短信接口审核中：本次将执行模拟短信推送并留存发送记录"
        />
        <el-form label-position="top">
          <el-form-item label="提醒附言（选填）">
            <el-input
              v-model="remindNote"
              type="textarea"
              :rows="3"
              maxlength="200"
              show-word-limit
              placeholder="如：请尽快查阅今日停水检修通知，做好蓄水准备"
            />
          </el-form-item>
        </el-form>
      </div>
      <template #footer>
        <el-button :disabled="reminding" @click="remindVisible = false">取消</el-button>
        <el-button type="primary" :loading="reminding" @click="submitRemind">发送模拟短信提醒</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="detailVisible" title="公告正文详情" width="560px">
      <div v-if="activeNotice" class="space-y-3">
        <div class="text-[16px] font-semibold text-[#111827]">{{ activeNotice.title }}</div>
        <div class="flex items-center justify-between text-xs text-[#8c959f]">
          <span>{{ activeNotice.type }} · {{ activeNotice.time }}</span>
          <span class="tabular">已读 {{ activeNotice.read }} / {{ activeNotice.total }} 户</span>
        </div>
        <div class="whitespace-pre-line rounded-md border border-[#eef0f3] bg-[#fafafb] p-4 text-[13px] leading-relaxed text-[#374151]">
          {{ activeNotice.content }}
        </div>
        <div class="pt-1">
          <div class="mb-2 flex items-center justify-between">
            <span class="text-[13px] font-semibold text-[#111827]">二次提醒记录</span>
            <span class="text-xs text-[#6b7280]">共 {{ detailReminds.length }} 次</span>
          </div>
          <el-table v-loading="detailRemindLoading" :data="detailReminds" border size="small" max-height="190" empty-text="暂无二次提醒记录">
            <el-table-column prop="time" label="发送时间" width="148" align="center" />
            <el-table-column label="通道" width="84" align="center">
              <template #default="{ row }">
                <el-tag :type="row.simulated ? 'info' : 'success'" size="small">
                  {{ row.simulated ? '模拟短信' : '短信' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="推送结果" min-width="140" align="center">
              <template #default="{ row }">
                <span class="tabular">未读 {{ row.targetHouses }} 户 / 发 {{ row.sentCount }} 条</span>
              </template>
            </el-table-column>
            <el-table-column prop="operatorName" label="操作人" width="82" align="center" />
          </el-table>
        </div>
      </div>
    </el-dialog>
  </div>
</template>
