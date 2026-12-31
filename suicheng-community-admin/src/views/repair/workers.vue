<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import PageSearchCard from '@/components/business/PageSearchCard.vue'
import PageTableCard from '@/components/business/PageTableCard.vue'
import WechatUserBindDialog from '@/components/business/WechatUserBindDialog.vue'
import { http } from '@/utils/http'

interface RepairWorkerRow {
  id: string
  name: string
  phone: string
  skill: string
  load: number
  enabled: boolean
  userId?: string
  wechatLabel?: string
}

const loading = ref(false)
const saving = ref(false)
const page = ref(1)
const pageSize = ref(10)
const total = ref(0)
const rows = ref<RepairWorkerRow[]>([])

const query = reactive({
  keyword: '',
  skill: '',
  bound: '' as '' | 'true' | 'false',
  enabled: '' as '' | 'true' | 'false',
})

const dialogVisible = ref(false)
const editingId = ref('')
const form = reactive({ name: '', phone: '', skill: '' })
const bindDialog = ref<InstanceType<typeof WechatUserBindDialog>>()

async function load() {
  loading.value = true
  try {
    const params: Record<string, unknown> = { current: page.value, size: pageSize.value }
    if (query.keyword.trim()) params.keyword = query.keyword.trim()
    if (query.skill.trim()) params.skill = query.skill.trim()
    if (query.bound) params.bound = query.bound === 'true'
    if (query.enabled) params.enabled = query.enabled === 'true'
    const data = await http.get<{ records: RepairWorkerRow[]; total: number }>('/repairs/workers/page', params)
    rows.value = data.records || []
    total.value = Number(data.total || 0)
  } finally {
    loading.value = false
  }
}

function search() {
  page.value = 1
  void load()
}

function reset() {
  query.keyword = ''
  query.skill = ''
  query.bound = ''
  query.enabled = ''
  search()
}

function openForm(row?: RepairWorkerRow) {
  editingId.value = row?.id || ''
  form.name = row?.name || ''
  form.phone = row?.phone || ''
  form.skill = row?.skill || ''
  dialogVisible.value = true
}

async function save() {
  if (!form.name.trim() || !/^1[3-9]\d{9}$/.test(form.phone.trim()) || !form.skill.trim()) {
    ElMessage.warning('请填写姓名、正确的 11 位手机号与班组技能')
    return
  }
  saving.value = true
  try {
    const payload = { name: form.name.trim(), phone: form.phone.trim(), skill: form.skill.trim() }
    if (editingId.value) {
      await http.put('/repairs/workers/' + editingId.value, payload)
      ElMessage.success('维修人员已更新')
    } else {
      await http.post('/repairs/workers', payload)
      ElMessage.success('维修人员已登记')
    }
    dialogVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function toggleEnabled(row: RepairWorkerRow) {
  const next = !row.enabled
  const ok = await ElMessageBox.confirm(
    next ? `确认启用维修人员「${row.name}」？启用后可参与派单并进入小程序维修工作台。`
      : `确认停用维修人员「${row.name}」？停用后将暂停派单并立即收回其小程序维修工作台权限。`,
    next ? '启用维修人员' : '停用维修人员',
    { type: 'warning' },
  ).then(() => true).catch(() => false)
  if (!ok) return
  await http.put(`/repairs/workers/${row.id}/status?enabled=${next}`)
  ElMessage.success(next ? '已启用' : '已停用')
  await load()
}

function openBind(row: RepairWorkerRow) {
  if (!row.enabled) {
    ElMessage.warning('请先启用该维修人员后再绑定微信')
    return
  }
  bindDialog.value?.open({
    targetLabel: '维修人员',
    targetTitle: row.name,
    targetSubtitle: `${row.phone} · ${row.skill}`,
    searchUrl: '/repairs/workers/wechat/search',
    bindUrl: `/repairs/workers/${row.id}/wechat`,
    successText: '已绑定微信，师傅可在小程序「我的 → 切换身份」进入维修工作台',
  })
}

async function unbind(row: RepairWorkerRow) {
  const ok = await ElMessageBox.confirm(
    `确认解除「${row.name}」与微信「${row.wechatLabel || row.userId}」的绑定？解绑后该微信将立即退出维修工作台。`,
    '解绑微信',
    { type: 'warning', confirmButtonText: '确认解绑' },
  ).then(() => true).catch(() => false)
  if (!ok) return
  await http.delete(`/repairs/workers/${row.id}/wechat`)
  ElMessage.success('已解绑微信')
  await load()
}

onMounted(load)
</script>

<template>
  <div class="flex h-full flex-col gap-4 overflow-hidden">
    <PageSearchCard title="维修人员检索" @search="search" @reset="reset">
      <el-form inline :model="query" @submit.prevent="search">
        <el-form-item label="姓名 / 手机">
          <el-input v-model="query.keyword" clearable placeholder="姓名或手机号" style="width: 170px" @keyup.enter="search" />
        </el-form-item>
        <el-form-item label="班组技能">
          <el-input v-model="query.skill" clearable placeholder="如 水电 / 门窗" style="width: 150px" @keyup.enter="search" />
        </el-form-item>
        <el-form-item label="微信绑定">
          <el-select v-model="query.bound" clearable placeholder="全部" style="width: 115px">
            <el-option label="已绑定" value="true" />
            <el-option label="未绑定" value="false" />
          </el-select>
        </el-form-item>
        <el-form-item label="账号状态">
          <el-select v-model="query.enabled" clearable placeholder="全部" style="width: 115px">
            <el-option label="启用中" value="true" />
            <el-option label="已停用" value="false" />
          </el-select>
        </el-form-item>
      </el-form>
    </PageSearchCard>

    <PageTableCard
      v-model:page="page"
      v-model:page-size="pageSize"
      title="维修班组与人员台账"
      icon="users"
      :total="total"
      @update:page="load"
      @update:page-size="search"
    >
      <template #actions>
        <el-button @click="load">刷新列表</el-button>
        <el-button type="primary" @click="openForm()">登记维修人员</el-button>
      </template>

      <el-table v-loading="loading" :data="rows" row-key="id" height="100%" border empty-text="暂无维修人员">
        <el-table-column prop="name" label="姓名" width="120" show-overflow-tooltip />
        <el-table-column prop="phone" label="联系电话" width="135" align="center">
          <template #default="{ row }"><span class="tabular">{{ row.phone }}</span></template>
        </el-table-column>
        <el-table-column prop="skill" label="班组技能" min-width="150" show-overflow-tooltip />
        <el-table-column label="绑定微信" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">
            <span v-if="row.userId" class="text-[#0e8a5f]">{{ row.wechatLabel || `ID ${row.userId}` }}</span>
            <span v-else class="text-[#9ca3af]">未绑定</span>
          </template>
        </el-table-column>
        <el-table-column prop="load" label="在办工单" width="96" align="center">
          <template #default="{ row }"><span class="tabular">{{ row.load }}</span></template>
        </el-table-column>
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="row.enabled ? 'success' : 'info'">{{ row.enabled ? '启用中' : '已停用' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="210" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="openForm(row as RepairWorkerRow)">编辑</el-button>
            <el-button v-if="!row.userId" link type="primary" @click="openBind(row as RepairWorkerRow)">绑定微信</el-button>
            <el-button v-else link type="warning" @click="unbind(row as RepairWorkerRow)">解绑微信</el-button>
            <el-button link :type="row.enabled ? 'danger' : 'success'" @click="toggleEnabled(row as RepairWorkerRow)">
              {{ row.enabled ? '停用' : '启用' }}
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </PageTableCard>

    <el-dialog v-model="dialogVisible" :title="editingId ? '编辑维修人员' : '登记维修人员'" width="460px" align-center>
      <el-form label-width="86px">
        <el-form-item label="姓名" required>
          <el-input v-model="form.name" maxlength="40" placeholder="请输入师傅姓名" />
        </el-form-item>
        <el-form-item label="手机号" required>
          <el-input v-model="form.phone" maxlength="11" placeholder="11 位手机号" />
        </el-form-item>
        <el-form-item label="班组技能" required>
          <el-input v-model="form.skill" maxlength="40" placeholder="如：水电 / 门窗 / 管道疏通" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button :disabled="saving" @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>

    <WechatUserBindDialog ref="bindDialog" @changed="load" />
  </div>
</template>
