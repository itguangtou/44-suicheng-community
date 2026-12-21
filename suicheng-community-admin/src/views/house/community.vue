<script setup lang="ts">
import { onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { communityApi, type CommunityVo } from '@/api/modules/community'
import PageSearchCard from '@/components/business/PageSearchCard.vue'
import PageTableCard from '@/components/business/PageTableCard.vue'

const loading = ref(false)
const list = ref<CommunityVo[]>([])
const total = ref(0)
const page = ref(1)
const pageSize = ref(8)

const query = reactive({
  keyword: '',
  status: '' as 'enabled' | 'disabled' | '',
})

async function loadList() {
  loading.value = true
  try {
    const res = await communityApi.pageCommunities({
      current: page.value,
      size: pageSize.value,
      keyword: query.keyword.trim() || undefined,
      status: query.status || undefined,
    })
    list.value = res.records || []
    total.value = res.total || 0
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  if (page.value !== 1) {
    page.value = 1
  } else {
    loadList()
  }
}

function resetSearch() {
  query.keyword = ''
  query.status = ''
  handleSearch()
}

watch([page, pageSize], () => {
  loadList()
})

onMounted(() => {
  loadList()
})

const formVisible = ref(false)
const isEditMode = ref(false)
const submitting = ref(false)
const form = reactive({
  id: '' as string | number,
  name: '',
  address: '',
  managerName: '',
  managerPhone: '',
  serviceTime: '08:00-20:00',
  status: 'enabled' as 'enabled' | 'disabled',
  remark: '',
})

function openCreate() {
  isEditMode.value = false
  form.id = ''
  form.name = ''
  form.address = ''
  form.managerName = ''
  form.managerPhone = ''
  form.serviceTime = '08:00-20:00'
  form.status = 'enabled'
  form.remark = ''
  formVisible.value = true
}

function openEdit(raw: unknown) {
  const row = raw as CommunityVo
  isEditMode.value = true
  form.id = row.id
  form.name = row.name
  form.address = row.address || ''
  form.managerName = row.managerName || ''
  form.managerPhone = row.managerPhone || ''
  form.serviceTime = row.serviceTime || '08:00-20:00'
  form.status = row.status
  form.remark = row.remark || ''
  formVisible.value = true
}

async function submitForm() {
  if (!form.name.trim()) {
    ElMessage.warning('请填写小区名称')
    return
  }
  submitting.value = true
  try {
    const payload = {
      id: isEditMode.value ? form.id : undefined,
      name: form.name.trim(),
      address: form.address.trim(),
      managerName: form.managerName.trim(),
      managerPhone: form.managerPhone.trim(),
      serviceTime: form.serviceTime.trim() || '08:00-20:00',
      status: form.status,
      remark: form.remark.trim(),
    }
    if (isEditMode.value) {
      await communityApi.updateCommunity(payload)
      ElMessage.success('已更新小区信息')
    } else {
      await communityApi.createCommunity(payload)
      ElMessage.success('已新增小区档案')
    }
    formVisible.value = false
    loadList()
  } finally {
    submitting.value = false
  }
}

async function toggleStatus(raw: unknown) {
  const row = raw as CommunityVo
  const nextStatus = row.enabled ? 'disabled' : 'enabled'
  await communityApi.updateCommunity({
    id: row.id,
    name: row.name,
    address: row.address,
    managerName: row.managerName,
    managerPhone: row.managerPhone,
    serviceTime: row.serviceTime,
    status: nextStatus,
    remark: row.remark,
  })
  ElMessage.success(nextStatus === 'enabled' ? '已启用小区' : '已停用小区')
  loadList()
}

async function handleDelete(raw: unknown) {
  const row = raw as CommunityVo
  try {
    await ElMessageBox.confirm(`确认删除小区「${row.name}」吗？有关联房屋或用户时将无法删除。`, '删除确认', {
      type: 'warning',
    })
  } catch {
    return
  }
  await communityApi.deleteCommunity(row.id)
  ElMessage.success('已删除小区')
  loadList()
}
</script>

<template>
  <div class="flex h-full flex-col gap-4 overflow-hidden">
    <PageSearchCard title="小区信息检索" @search="handleSearch" @reset="resetSearch">
      <el-form :inline="true" :model="query" class="flex flex-wrap items-center">
        <el-form-item label="关键词">
          <el-input v-model="query.keyword" placeholder="小区名称 / 负责人 / 联系电话" clearable style="width: 220px" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 120px">
            <el-option label="启用中" value="enabled" />
            <el-option label="已停用" value="disabled" />
          </el-select>
        </el-form-item>
      </el-form>
    </PageSearchCard>

    <PageTableCard
      v-model:page="page"
      v-model:page-size="pageSize"
      title="小区档案列表"
      :total="total"
    >
      <template #actions>
        <el-button @click="loadList">刷新列表</el-button>
        <el-button type="primary" @click="openCreate">新增小区</el-button>
      </template>

      <el-table v-loading="loading" :data="list" height="100%" border>
        <el-table-column prop="name" label="小区名称" min-width="140" />
        <el-table-column prop="address" label="详细地址" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">{{ row.address || '—' }}</template>
        </el-table-column>
        <el-table-column prop="managerName" label="物业负责人" width="110" align="center">
          <template #default="{ row }">{{ row.managerName || '—' }}</template>
        </el-table-column>
        <el-table-column label="联系电话" width="136">
          <template #default="{ row }">
            <span class="tabular">{{ row.managerPhone || '—' }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="serviceTime" label="办公时间" width="116" align="center" />
        <el-table-column label="在册房屋" width="96" align="right">
          <template #default="{ row }">
            <span class="tabular font-medium">{{ row.houseCount || 0 }} 户</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="88" align="center">
          <template #default="{ row }">
            <el-tag :type="row.enabled ? 'success' : 'info'" size="small">{{ row.enabled ? '启用中' : '已停用' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="180" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link :type="row.enabled ? 'warning' : 'success'" @click="toggleStatus(row)">
              {{ row.enabled ? '停用' : '启用' }}
            </el-button>
            <el-button link type="danger" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </PageTableCard>

    <el-dialog v-model="formVisible" :title="isEditMode ? '编辑小区信息' : '新增小区档案'" width="500px">
      <el-form :model="form" label-width="96px">
        <el-form-item label="小区名称" required>
          <el-input v-model="form.name" placeholder="如：荷香东苑" />
        </el-form-item>
        <el-form-item label="详细地址">
          <el-input v-model="form.address" placeholder="请输入小区所在地址" />
        </el-form-item>
        <el-form-item label="物业负责人">
          <el-input v-model="form.managerName" placeholder="如：陈经理" />
        </el-form-item>
        <el-form-item label="联系电话">
          <el-input v-model="form.managerPhone" placeholder="服务中心热线或负责人手机" />
        </el-form-item>
        <el-form-item label="办公时间">
          <el-input v-model="form.serviceTime" placeholder="如：08:00-20:00" />
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio value="enabled">启用</el-radio>
            <el-radio value="disabled">停用</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" placeholder="可选填写服务范围等说明" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="formVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitForm">
          {{ isEditMode ? '保存修改' : '确认新增' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>
