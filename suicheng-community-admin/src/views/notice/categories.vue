<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import PageSearchCard from '@/components/business/PageSearchCard.vue'
import PageTableCard from '@/components/business/PageTableCard.vue'
import { useTablePagination } from '@/composables/web/useTablePagination'
import { http } from '@/utils/http'

interface NoticeCategoryRow {
  id: string
  name: string
  sortOrder: number
  enabled: boolean
  isPublic: boolean
  noticeCount: number
}

const loading = ref(false)
const rows = ref<NoticeCategoryRow[]>([])

const query = reactive({
  keyword: '',
  status: '' as '' | 'enabled' | 'disabled',
})

const filtered = computed(() =>
  rows.value.filter((item) => {
    if (query.status === 'enabled' && !item.enabled) return false
    if (query.status === 'disabled' && item.enabled) return false
    if (query.keyword.trim() && !item.name.includes(query.keyword.trim())) return false
    return true
  }),
)

const { page, pageSize, total, list, resetPage } = useTablePagination(filtered, 8)

async function load() {
  loading.value = true
  try {
    rows.value = (await http.get<NoticeCategoryRow[]>('/notices/categories', { all: true })) || []
  } finally {
    loading.value = false
  }
}

onMounted(load)

function resetSearch() {
  query.keyword = ''
  query.status = ''
  resetPage()
}

const dialogVisible = ref(false)
const saving = ref(false)
const form = reactive({
  id: '',
  name: '',
  sortOrder: 10,
  enabled: true,
})

function openForm(raw?: unknown) {
  const row = raw as NoticeCategoryRow | undefined
  form.id = row?.id || ''
  form.name = row?.name || ''
  form.sortOrder = row ? row.sortOrder : (rows.value.length + 1) * 10
  form.enabled = row ? row.enabled : true
  dialogVisible.value = true
}

async function submitForm() {
  const name = form.name.trim()
  if (!name) {
    ElMessage.warning('请填写分类名称')
    return
  }
  saving.value = true
  try {
    await http.post('/notices/categories', {
      id: form.id || undefined,
      name,
      sortOrder: Number(form.sortOrder) || 0,
      enabled: form.enabled,
    })
    ElMessage.success(form.id ? '公告分类已更新' : '公告分类已新增')
    dialogVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function toggleStatus(raw: unknown) {
  const row = raw as NoticeCategoryRow
  const next = !row.enabled
  await http.put(`/notices/categories/${row.id}/status`, { enabled: next })
  ElMessage.success(next ? '已启用该分类' : '已停用该分类')
  await load()
}

async function handleDelete(raw: unknown) {
  const row = raw as NoticeCategoryRow
  if (!await ElMessageBox.confirm(`确认删除公告分类「${row.name}」？若分类下仍有在架公告将无法删除。`, '删除确认', { type: 'warning' }).catch(() => false)) {
    return
  }
  await http.delete(`/notices/categories/${row.id}`)
  ElMessage.success('公告分类已删除')
  await load()
}
</script>

<template>
  <div class="flex h-full flex-col gap-4 overflow-hidden">
    <PageSearchCard title="公告分类检索" @search="resetPage" @reset="resetSearch">
      <el-form :inline="true" :model="query" class="flex flex-wrap items-center">
        <el-form-item label="分类名称">
          <el-input v-model="query.keyword" placeholder="请输入分类名称" clearable style="width: 200px" />
        </el-form-item>
        <el-form-item label="启用状态">
          <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 130px">
            <el-option label="启用中" value="enabled" />
            <el-option label="已停用" value="disabled" />
          </el-select>
        </el-form-item>
      </el-form>
    </PageSearchCard>

    <PageTableCard
      v-model:page="page"
      v-model:page-size="pageSize"
      title="公告分类管理列表"
      :total="total"
    >
      <template #actions>
        <el-button @click="load">刷新列表</el-button>
        <el-button type="primary" @click="openForm()">新增分类</el-button>
      </template>

      <el-table v-loading="loading" :data="list" height="100%" border>
        <el-table-column prop="name" label="分类名称" min-width="260" align="center" />
        <el-table-column prop="sortOrder" label="排序号" min-width="140" align="center" />
        <el-table-column prop="noticeCount" label="在架公告数" min-width="160" align="center" />
        <el-table-column label="状态" min-width="160" align="center">
          <template #default="{ row }">
            <el-tag :type="row.enabled ? 'success' : 'info'" size="small">
              {{ row.enabled ? '启用中' : '已停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" min-width="220" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="openForm(row)">编辑</el-button>
            <el-button link :type="row.enabled ? 'warning' : 'success'" @click="toggleStatus(row)">
              {{ row.enabled ? '停用' : '启用' }}
            </el-button>
            <el-button link type="danger" :disabled="row.noticeCount > 0" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </PageTableCard>

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑公告分类' : '新增公告分类'" width="440px">
      <el-form :model="form" label-width="90px">
        <el-form-item label="分类名称">
          <el-input v-model="form.name" maxlength="30" placeholder="如：停水停电、电梯维保" />
        </el-form-item>
        <el-form-item label="排序号">
          <el-input-number v-model="form.sortOrder" :min="0" :max="9999" :step="10" class="w-full" />
        </el-form-item>
        <el-form-item label="启用状态">
          <el-switch v-model="form.enabled" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button :disabled="saving" @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitForm">{{ form.id ? '保存修改' : '确认新增' }}</el-button>
      </template>
    </el-dialog>
  </div>
</template>
