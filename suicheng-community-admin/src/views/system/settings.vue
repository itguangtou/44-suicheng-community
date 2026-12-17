<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import NoticeBanner from '@/components/business/NoticeBanner.vue'
import PageSearchCard from '@/components/business/PageSearchCard.vue'
import PageTableCard from '@/components/business/PageTableCard.vue'
import { useTablePagination } from '@/composables/web/useTablePagination'
import { useAdminDataStore } from '@/store/modules/adminData'
import type { StaffAccountRow } from '@/types/admin'

const store = useAdminDataStore()

const query = reactive({
  keyword: '',
  role: '',
})

const filtered = computed(() =>
  store.staffs.filter((u) => {
    if (query.role && u.role !== query.role) return false
    if (query.keyword.trim() && !u.name.includes(query.keyword.trim()) && !u.username.includes(query.keyword.trim())) return false
    return true
  }),
)

const { page, pageSize, total, list, resetPage } = useTablePagination(filtered, 8)

const PERM_COLS = [
  { key: 'bill', label: '账单核销' },
  { key: 'dun', label: '欠费催缴' },
  { key: 'repair', label: '工单调度' },
  { key: 'verify', label: '房屋审核' },
  { key: 'mall', label: '商城治理' },
  { key: 'settle', label: '分账打款' },
  { key: 'elder', label: '养老调度' },
  { key: 'sys', label: '账号权限' },
]

const addVisible = ref(false)
const matrixVisible = ref(false)
const form = reactive({
  username: '',
  name: '',
  phone: '',
  role: 'service' as StaffAccountRow['role'],
})

const ROLE_LABELS: Record<StaffAccountRow['role'], string> = {
  manager: '物业经理',
  operator: '社区运营',
  service: '社区客服',
  finance: '财务结算',
  repair: '工程主管',
}

function submitAdd() {
  if (!form.username.trim() || !form.name.trim()) {
    ElMessage.warning('请填写登录账号与姓名')
    return
  }
  store.addStaff({
    username: form.username.trim(),
    name: form.name.trim(),
    phone: form.phone.trim() || '138****0000',
    role: form.role,
    roleLabel: ROLE_LABELS[form.role],
    enabled: true,
  })
  addVisible.value = false
  form.username = ''
  form.name = ''
  form.phone = ''
  ElMessage.success('已新增工作人员账号')
}

function resetSearch() {
  query.keyword = ''
  query.role = ''
  resetPage()
}
</script>

<template>
  <div class="flex h-full flex-col gap-4 overflow-hidden">
    <NoticeBanner
      type="warning"
      title="分权与合规原则"
      text="严格实行资金与审核岗位分离：财务结算岗位不可兼任商家准入初审，客服岗位无分账打款权限；所有权限调整实时生效并留存操作日志。"
    />

    <PageSearchCard title="工作人员检索" @search="resetPage" @reset="resetSearch">
      <el-form :inline="true" :model="query" class="flex flex-wrap items-center">
        <el-form-item label="姓名/账号">
          <el-input v-model="query.keyword" placeholder="登录账号 / 姓名" clearable style="width: 190px" />
        </el-form-item>
        <el-form-item label="所属角色">
          <el-select v-model="query.role" placeholder="全部角色" clearable style="width: 130px">
            <el-option v-for="(label, val) in ROLE_LABELS" :key="val" :label="label" :value="val" />
          </el-select>
        </el-form-item>
      </el-form>
    </PageSearchCard>

    <PageTableCard
      v-model:page="page"
      v-model:page-size="pageSize"
      title="物业员工账号管理列表"
      :total="total"
    >
      <template #actions>
        <el-button @click="matrixVisible = true">角色权限矩阵与备份</el-button>
        <el-button type="primary" @click="addVisible = true">新增员工账号</el-button>
      </template>

      <el-table :data="list" height="100%" border>
        <el-table-column prop="username" label="登录账号" width="125" />
        <el-table-column prop="name" label="姓名" width="110" />
        <el-table-column label="手机号" width="126">
          <template #default="{ row }"><span class="tabular">{{ row.phone }}</span></template>
        </el-table-column>
        <el-table-column prop="roleLabel" label="岗位角色" width="110" align="center" />
        <el-table-column label="最近登录时间" min-width="150">
          <template #default="{ row }"><span class="tabular">{{ row.lastLogin }}</span></template>
        </el-table-column>
        <el-table-column label="账号状态" width="96" align="center">
          <template #default="{ row }">
            <el-tag :type="row.enabled ? 'success' : 'info'" size="small">{{ row.enabled ? '启用中' : '已停用' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="120" fixed="right" align="center">
          <template #default="{ row }">
            <el-button
              link
              :type="row.enabled ? 'warning' : 'primary'"
              @click="store.toggleStaff(row.id); ElMessage.success('已切换账号状态')"
            >
              {{ row.enabled ? '停用' : '启用' }}
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </PageTableCard>

    <el-dialog v-model="matrixVisible" title="角色权限矩阵与数据备份设置" width="760px">
      <div class="space-y-4">
        <el-table :data="store.roleMatrix" border size="small">
          <el-table-column prop="roleLabel" label="岗位角色" width="110" />
          <el-table-column v-for="col in PERM_COLS" :key="col.key" :label="col.label" align="center">
            <template #default="{ row }">
              <el-checkbox
                :model-value="Boolean(row.perms[col.key])"
                :disabled="row.role === 'manager'"
                @change="(val) => store.toggleRolePerm(row.role, col.key, Boolean(val))"
              />
            </template>
          </el-table-column>
        </el-table>
        <div class="flex items-center justify-between rounded-md border border-[#eef0f3] bg-[#fafafb] px-4 py-3 text-[13px] text-[#4b5563]">
          <span>每日 02:00 自动执行全量数据快照留存 · 绥城生活运营后台 v1.0.0</span>
          <el-button size="small" @click="ElMessage.success('已立即生成手工备份包')">立即备份</el-button>
        </div>
      </div>
    </el-dialog>

    <el-dialog v-model="addVisible" title="新增工作人员账号" width="420px">
      <el-form :model="form" label-width="88px">
        <el-form-item label="登录账号"><el-input v-model="form.username" placeholder="如：service02" /></el-form-item>
        <el-form-item label="员工姓名"><el-input v-model="form.name" /></el-form-item>
        <el-form-item label="手机号"><el-input v-model="form.phone" /></el-form-item>
        <el-form-item label="所属角色">
          <el-select v-model="form.role" class="w-full">
            <el-option v-for="(label, val) in ROLE_LABELS" :key="val" :label="label" :value="val" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="addVisible = false">取消</el-button>
        <el-button type="primary" @click="submitAdd">确认创建</el-button>
      </template>
    </el-dialog>
  </div>
</template>
