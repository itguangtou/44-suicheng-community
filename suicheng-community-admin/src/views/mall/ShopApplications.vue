<script setup lang="ts">
import PageSearchCard from '@/components/business/PageSearchCard.vue'
import PageTableCard from '@/components/business/PageTableCard.vue'
import { useFilteredTable } from '@/composables/web/useFilteredTable'
import { onMounted, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { http } from '@/utils/http'

import { useRoute } from 'vue-router'
import { useMerchantTodos } from '@/store/modules/merchantTodos'

const route = useRoute()
const todos = useMerchantTodos()
interface Application {
  submittedAt?: string
  reviewedAt?: string
  category?: string
  id: string | number
  shop: string
  contact: string
  phone: string
  location: string
  license: string
  status: 'pending' | 'approved' | 'rejected'
  reason: string
}
const status = { pending: '待审核', approved: '已通过', rejected: '已驳回' }
const visible = ref(false)
const busy = ref(false)
const rows = ref<Application[]>([])
const { query, applyFilters, resetFilters, page, pageSize, total, list } = useFilteredTable(
  { keyword: '', status: '' },
  ({ keyword, status }) => rows.value.filter(row =>
    (!status || row.status === status) &&
    [row.shop, row.contact, row.phone, row.location].some(value => value?.includes(keyword.trim()))),
)
const url = '/merchant/applications'

const selected = ref<Application>()
const failed = ref(false)
const licenseFailed = ref(false)

function open(row: Application) {
  selected.value = row
  licenseFailed.value = false
  visible.value = true
}

function displayTime(value?: string) {
  return value?.replace('T', ' ').slice(0, 16) || '—'
}

function queueTime(row: Application) {
  if (row.status === 'pending') return row.submittedAt
  return row.reviewedAt || row.submittedAt
}

function action(row: Application) {
  if (row.status === 'pending') return '入驻审批'
  return '查看详情'
}

watch(() => route.query.status, value => {
  resetFilters()
  if (value === 'pending') {
    query.status = value
    applyFilters()
  }
}, { immediate: true })
onMounted(load)

async function load() {
  busy.value = true
  failed.value = false
  try {
    const applications = await http.get<Application[]>(url)
    rows.value = applications
    todos.setCount(applications.filter(row => row.status === 'pending').length)
  } catch {
    failed.value = true
    rows.value = []
  } finally {
    busy.value = false
  }
}

async function review(row: Application, approve: boolean) {
  let reason = ''
  try {
    if (approve) await ElMessageBox.confirm('确认已核对经营资质？通过后商家可管理商品，开通收款后才可交易。', row.shop)
    else {
      const limit = 255
      const result = await ElMessageBox.prompt('填写驳回原因，申请人可修改后重提', row.shop, {
        inputValidator: (value: string) => !!value?.trim() && value.length <= limit || `请输入 1 至 ${limit} 字的原因`,
      })
      reason = result.value.trim()
    }
  } catch { return }
  busy.value = true
  try {
    const endpoint = url + '/' + row.id
    await http.put(endpoint, { approve, reason })
    visible.value = false
    ElMessage.success('审核已保存')
    await load()
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <div class="flex h-full flex-col gap-4 overflow-auto">
    <PageSearchCard title="申请筛选" @search="applyFilters" @reset="resetFilters">
      <el-form inline :model="query" @submit.prevent="applyFilters">
        <el-form-item label="关键词">
          <el-input v-model="query.keyword" clearable placeholder="店铺、联系人、电话或地址" style="width: 230px" />
        </el-form-item>
        <el-form-item label="入驻状态">
          <el-select v-model="query.status" clearable placeholder="全部" style="width: 160px">
            <el-option v-for="(label, key) in status" :key="key" :value="key" :label="label" />
          </el-select>
        </el-form-item>
      </el-form>
    </PageSearchCard>

    <PageTableCard
      v-model:page="page"
      v-model:page-size="pageSize"
      :page-sizes="[10, 20, 50, 100]"
      title="商家入驻申请"
      :total="total"
    >
      <template #actions>
        <el-button :loading="busy" @click="load">刷新</el-button>
      </template>
      <el-table v-loading="busy" :data="list" height="100%" border :empty-text="failed ? '申请加载失败，请点击刷新' : '暂无符合条件的申请'">
        <el-table-column prop="shop" label="门店名称" min-width="130" show-overflow-tooltip />
        <el-table-column label="经营类目" min-width="105" align="center">
          <template #default="{ row }">{{ row.category || '—' }}</template>
        </el-table-column>
        <el-table-column prop="contact" label="联系人" min-width="95" align="center" />
        <el-table-column prop="phone" label="联系电话" width="126" align="center" />
        <el-table-column label="申请 / 处理时间" width="166" align="center">
          <template #default="{ row }">{{ displayTime(queueTime(row as Application)) }}</template>
        </el-table-column>
        <el-table-column label="入驻状态" width="110" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 'pending' ? 'warning' : row.status === 'approved' ? 'success' : 'danger'">
              {{ status[row.status as Application['status']] }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" fixed="right" width="112" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="open(row as Application)">{{ action(row as Application) }}</el-button>
          </template>
        </el-table-column>
      </el-table>
    </PageTableCard>
    <el-drawer v-model="visible" :title="selected ? action(selected) : '申请详情'"
      size="min(520px, 95vw)" append-to-body destroy-on-close>
      <template v-if="selected">
        <div class="mb-5 flex items-center justify-between gap-3">
          <strong class="text-lg">{{ selected.shop }}</strong>
          <el-tag :type="selected.status === 'pending' ? 'warning' : selected.status === 'approved' ? 'success' : 'danger'">
            {{ status[selected.status] }}
          </el-tag>
        </div>
        <el-descriptions :column="1" border label-width="100px">
          <el-descriptions-item label="申请时间">{{ displayTime(selected.submittedAt) }}</el-descriptions-item>
          <el-descriptions-item v-if="selected.reviewedAt" label="审批时间">{{ displayTime(selected.reviewedAt) }}</el-descriptions-item>
          <el-descriptions-item label="主营业务">{{ selected.category || '—' }}</el-descriptions-item>
          <el-descriptions-item label="经营地址">{{ selected.location }}</el-descriptions-item>
          <el-descriptions-item label="联系人">{{ selected.contact }}</el-descriptions-item>
          <el-descriptions-item label="联系电话">{{ selected.phone }}</el-descriptions-item>
          <el-descriptions-item v-if="selected.status === 'rejected'" label="驳回原因">{{ selected.reason }}</el-descriptions-item>
        </el-descriptions>
        <h3 class="my-4 font-semibold">营业执照</h3>
        <el-image v-if="selected.license && !licenseFailed" :src="selected.license" :preview-src-list="[selected.license]"
          preview-teleported fit="contain" class="h-[260px] w-full rounded-lg bg-gray-50" @error="licenseFailed = true" />
        <div v-else class="rounded-lg bg-gray-50 p-5 text-center text-sm text-gray-500">
          {{ selected.license ? '营业执照暂时无法显示' : '暂无营业执照' }}
          <el-button v-if="selected.license" link type="primary" @click="licenseFailed = false">重新加载</el-button>
        </div>
      </template>
      <template #footer>
        <template v-if="selected && selected.status === 'pending'">
          <el-button type="danger" plain :disabled="busy" @click="review(selected, false)">驳回</el-button>
          <el-button type="primary" :disabled="busy" @click="review(selected, true)">
            通过入驻
          </el-button>
        </template>
        <el-button v-else @click="visible = false">关闭</el-button>
      </template>
    </el-drawer>
  </div>
</template>
