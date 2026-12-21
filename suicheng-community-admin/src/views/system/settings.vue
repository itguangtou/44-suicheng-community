<script setup lang="ts">
import { onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { http } from '@/utils/http'
import type { SysUserVo } from '@/api/modules/auth'
import { sysApi, type MpRoleType, type MpUserVo, type SysRoleVo } from '@/api/modules/sys'
import NoticeBanner from '@/components/business/NoticeBanner.vue'
import PageSearchCard from '@/components/business/PageSearchCard.vue'
import PageTableCard from '@/components/business/PageTableCard.vue'
import type { RoleType } from '@/enums/roleEnum'

async function grantMarketing(userId: string | number, role: string) {
  const title = role === 'manager' ? '物业经理' : role === 'operator' ? '运营专员' : '客服专员'
  if (!await ElMessageBox.confirm('确定将该账号的营销权限设为' + title + '？').catch(() => false)) return
  await http.put('/marketing/staff', { userId, role })
  ElMessage.success('营销权限已更新')
}

const activeTab = ref<'staff' | 'resident'>('staff')

// --- Tab 1: PC 员工账号与权限矩阵 ---
const staffLoading = ref(false)
const staffList = ref<SysUserVo[]>([])
const staffTotal = ref(0)
const staffPage = ref(1)
const staffPageSize = ref(8)
const roleList = ref<SysRoleVo[]>([])

const staffQuery = reactive({
  keyword: '',
  roleCode: '' as RoleType | '',
})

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

const ROLE_LABELS: Record<RoleType, string> = {
  manager: '物业经理',
  operator: '社区运营',
  service: '社区客服',
  finance: '财务结算',
  repair: '工程主管',
}

const addVisible = ref(false)
const matrixVisible = ref(false)
const form = reactive({
  username: '',
  realName: '',
  phone: '',
  password: '',
  roleCode: 'service' as RoleType,
})

async function loadStaffList() {
  staffLoading.value = true
  try {
    const res = await sysApi.pageSysUsers({
      communityId: 1,
      current: staffPage.value,
      size: staffPageSize.value,
      keyword: staffQuery.keyword.trim() || undefined,
      roleCode: staffQuery.roleCode || undefined,
    })
    staffList.value = res.records || []
    staffTotal.value = res.total || 0
  } finally {
    staffLoading.value = false
  }
}

async function loadRoles() {
  roleList.value = await sysApi.listRoles(1)
}

function openMatrix() {
  loadRoles()
  matrixVisible.value = true
}

async function toggleRolePerm(raw: unknown, key: string, checked: boolean) {
  const roleRow = raw as SysRoleVo
  const nextKeys = PERM_COLS.map((c) => c.key).filter((k) =>
    k === key ? checked : Boolean(roleRow.perms[k]),
  )
  await sysApi.updateRolePerm({
    communityId: 1,
    roleCode: roleRow.roleCode,
    permKeys: nextKeys.join(','),
  })
  roleRow.perms[key] = checked
  roleRow.permKeys = nextKeys.join(',')
  ElMessage.success(`已更新「${roleRow.roleLabel}」权限`)
}

async function submitAddStaff() {
  if (!form.username.trim() || !form.realName.trim()) {
    ElMessage.warning('请填写登录账号与姓名')
    return
  }
  await sysApi.createSysUser({
    username: form.username.trim(),
    realName: form.realName.trim(),
    phone: form.phone.trim() || undefined,
    roleCode: form.roleCode,
    password: form.password.trim() || undefined,
  })
  addVisible.value = false
  form.username = ''
  form.realName = ''
  form.phone = ''
  form.password = ''
  ElMessage.success('已新增工作人员账号（默认密码 123456）')
  loadStaffList()
}

async function toggleStaffStatus(raw: unknown) {
  const row = raw as SysUserVo
  const nextStatus = row.enabled ? 'disabled' : 'enabled'
  await sysApi.updateSysUserStatus(row.id, nextStatus)
  ElMessage.success(nextStatus === 'enabled' ? '已启用账号' : '已停用账号')
  loadStaffList()
}

function handleStaffSearch() {
  if (staffPage.value !== 1) {
    staffPage.value = 1
  } else {
    loadStaffList()
  }
}

function resetStaffSearch() {
  staffQuery.keyword = ''
  staffQuery.roleCode = ''
  handleStaffSearch()
}

watch([staffPage, staffPageSize], () => {
  loadStaffList()
})

// --- Tab 2: 小程序居民用户与角色授权 ---
const mpLoading = ref(false)
const mpList = ref<MpUserVo[]>([])
const mpTotal = ref(0)
const mpPage = ref(1)
const mpPageSize = ref(8)

const mpQuery = reactive({
  keyword: '',
  role: '' as MpRoleType | '',
  status: '' as 'enabled' | 'disabled' | '',
})

const MP_ROLE_OPTIONS: Array<{ value: MpRoleType; label: string; tag: 'info' | 'success' | 'warning' | 'primary' }> = [
  { value: 'guest', label: '未认证用户', tag: 'info' },
  { value: 'owner', label: '认证业主', tag: 'success' },
  { value: 'merchant', label: '入驻商家', tag: 'warning' },
  { value: 'property', label: '物业人员', tag: 'primary' },
]

function mpRoleMeta(role: MpRoleType) {
  return MP_ROLE_OPTIONS.find((item) => item.value === role) || MP_ROLE_OPTIONS[0]
}

async function loadMpList() {
  mpLoading.value = true
  try {
    const res = await sysApi.pageMpUsers({
      communityId: 1,
      current: mpPage.value,
      size: mpPageSize.value,
      keyword: mpQuery.keyword.trim() || undefined,
      role: mpQuery.role || undefined,
      status: mpQuery.status || undefined,
    })
    mpList.value = res.records || []
    mpTotal.value = res.total || 0
  } finally {
    mpLoading.value = false
  }
}

function handleMpSearch() {
  if (mpPage.value !== 1) {
    mpPage.value = 1
  } else {
    loadMpList()
  }
}

function resetMpSearch() {
  mpQuery.keyword = ''
  mpQuery.role = ''
  mpQuery.status = ''
  handleMpSearch()
}

async function changeMpRole(raw: unknown, role: MpRoleType) {
  const row = raw as MpUserVo
  await sysApi.updateMpUserRole(row.id, role)
  ElMessage.success(`已将用户「${row.realName || row.nickname}」角色调整为 ${mpRoleMeta(role).label}`)
  loadMpList()
}

async function toggleMpStatus(raw: unknown) {
  const row = raw as MpUserVo
  const nextStatus = row.status === 'enabled' ? 'disabled' : 'enabled'
  await sysApi.updateMpUserStatus(row.id, nextStatus)
  ElMessage.success(nextStatus === 'enabled' ? '已恢复小程序账号' : '已禁用小程序账号')
  loadMpList()
}

watch([mpPage, mpPageSize], () => {
  loadMpList()
})

watch(activeTab, (tab) => {
  if (tab === 'resident' && mpList.value.length === 0) {
    loadMpList()
  }
})

onMounted(() => {
  loadStaffList()
})

function formatDateTime(val?: string) {
  return val ? val.replace('T', ' ').slice(0, 16) : '—'
}
</script>

<template>
  <div class="flex h-full flex-col gap-3 overflow-hidden">
    <NoticeBanner
      type="warning"
      title="分权与合规原则"
      text="PC后台实行员工账号与五岗位权限矩阵分离；小程序居民注册后统一走认证审核或在此处由物业经理直接变更其小程序角色（owner/merchant/property）。"
    />

    <div class="flex shrink-0 items-center justify-between rounded-lg border border-[#e5e7eb] bg-white px-4 py-2">
      <el-radio-group v-model="activeTab" size="small">
        <el-radio-button value="staff">PC 物业员工账号</el-radio-button>
        <el-radio-button value="resident">小程序居民与角色授权</el-radio-button>
      </el-radio-group>
      <span class="text-xs text-[#6b7280]">当前小区：荷香东苑（communityId = 1）</span>
    </div>

    <template v-if="activeTab === 'staff'">
      <PageSearchCard title="工作人员检索" @search="handleStaffSearch" @reset="resetStaffSearch">
        <el-form :inline="true" :model="staffQuery" class="flex flex-wrap items-center">
          <el-form-item label="姓名/账号">
            <el-input v-model="staffQuery.keyword" placeholder="登录账号 / 姓名" clearable style="width: 190px" />
          </el-form-item>
          <el-form-item label="所属角色">
            <el-select v-model="staffQuery.roleCode" placeholder="全部角色" clearable style="width: 130px">
              <el-option v-for="(label, val) in ROLE_LABELS" :key="val" :label="label" :value="val" />
            </el-select>
          </el-form-item>
        </el-form>
      </PageSearchCard>

      <PageTableCard
        v-model:page="staffPage"
        v-model:page-size="staffPageSize"
        title="物业员工账号管理列表"
        :total="staffTotal"
      >
        <template #actions>
          <el-button @click="openMatrix">角色权限矩阵</el-button>
          <el-button type="primary" @click="addVisible = true">新增员工账号</el-button>
        </template>

        <el-table v-loading="staffLoading" :data="staffList" height="100%" border>
          <el-table-column prop="username" label="登录账号" width="125" />
          <el-table-column prop="realName" label="姓名" width="110" />
          <el-table-column label="手机号" width="126">
            <template #default="{ row }"><span class="tabular">{{ row.phone || '—' }}</span></template>
          </el-table-column>
          <el-table-column prop="roleLabel" label="岗位角色" width="110" align="center" />
          <el-table-column label="最近登录时间" min-width="150">
            <template #default="{ row }"><span class="tabular">{{ formatDateTime(row.lastLoginAt) }}</span></template>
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
                @click="toggleStaffStatus(row)"
              >
                {{ row.enabled ? '停用' : '启用' }}
              </el-button>
            </template>
          </el-table-column>
        </el-table>
      </PageTableCard>
    </template>

    <template v-else>
      <PageSearchCard title="小程序居民检索" @search="handleMpSearch" @reset="resetMpSearch">
        <el-form :inline="true" :model="mpQuery" class="flex flex-wrap items-center">
          <el-form-item label="关键词">
            <el-input v-model="mpQuery.keyword" placeholder="实名 / 昵称 / 手机号" clearable style="width: 195px" />
          </el-form-item>
          <el-form-item label="小程序角色">
            <el-select v-model="mpQuery.role" placeholder="全部角色" clearable style="width: 135px">
              <el-option v-for="opt in MP_ROLE_OPTIONS" :key="opt.value" :label="opt.label" :value="opt.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="mpQuery.status" placeholder="全部状态" clearable style="width: 120px">
              <el-option label="正常" value="enabled" />
              <el-option label="已禁用" value="disabled" />
            </el-select>
          </el-form-item>
        </el-form>
      </PageSearchCard>

      <PageTableCard
        v-model:page="mpPage"
        v-model:page-size="mpPageSize"
        title="小程序居民与角色授权列表"
        :total="mpTotal"
      >
        <template #actions>
          <el-button @click="loadMpList">刷新用户</el-button>
        </template>

        <el-table v-loading="mpLoading" :data="mpList" height="100%" border>
          <el-table-column label="姓名 / 昵称" min-width="135">
            <template #default="{ row }">{{ row.realName || row.nickname }}</template>
          </el-table-column>
          <el-table-column label="手机号" width="122">
            <template #default="{ row }"><span class="tabular">{{ row.phone || '未填写' }}</span></template>
          </el-table-column>
          <el-table-column label="身份证" width="150">
            <template #default="{ row }"><span class="tabular">{{ row.idCardMasked || '未实名' }}</span></template>
          </el-table-column>
          <el-table-column prop="address" label="默认地址" min-width="165" show-overflow-tooltip>
            <template #default="{ row }">{{ row.address || '未填写' }}</template>
          </el-table-column>
          <el-table-column label="资料完整" width="90" align="center">
            <template #default="{ row }">
              <el-tag :type="row.profileCompleted ? 'success' : 'warning'" size="small">
                {{ row.profileCompleted ? '已完善' : '待补全' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="当前角色" width="102" align="center">
            <template #default="{ row }">
              <el-tag :type="mpRoleMeta(row.role).tag" size="small">{{ mpRoleMeta(row.role).label }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="84" align="center">
            <template #default="{ row }">
              <el-tag :type="row.status === 'enabled' ? 'success' : 'danger'" size="small">
                {{ row.status === 'enabled' ? '正常' : '禁用' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="角色授权与操作" width="300" fixed="right" align="center">
            <template #default="{ row }">
              <div class="flex items-center justify-center gap-2">
                <el-select
                  :model-value="row.role"
                  size="small"
                  style="width: 112px"
                  @change="(val: MpRoleType) => changeMpRole(row, val)"
                >
                  <el-option v-for="opt in MP_ROLE_OPTIONS" :key="opt.value" :label="opt.label" :value="opt.value" />
                </el-select>
                <el-dropdown v-if="row.role === 'property'" @command="(role: string) => grantMarketing(row.id, role)">
                  <el-button size="small">营销岗位</el-button>
                  <template #dropdown>
                    <el-dropdown-menu>
                      <el-dropdown-item command="manager">物业经理</el-dropdown-item>
                      <el-dropdown-item command="operator">运营专员</el-dropdown-item>
                      <el-dropdown-item command="service">客服专员</el-dropdown-item>
                    </el-dropdown-menu>
                  </template>
                </el-dropdown>
                <el-button
                  link
                  :type="row.status === 'enabled' ? 'warning' : 'primary'"
                  @click="toggleMpStatus(row)"
                >
                  {{ row.status === 'enabled' ? '禁用' : '启用' }}
                </el-button>
              </div>
            </template>
          </el-table-column>
        </el-table>
      </PageTableCard>
    </template>

    <el-dialog v-model="matrixVisible" title="角色权限矩阵设置" width="760px">
      <div class="space-y-4">
        <el-table :data="roleList" border size="small">
          <el-table-column prop="roleLabel" label="岗位角色" width="110" />
          <el-table-column v-for="col in PERM_COLS" :key="col.key" :label="col.label" align="center">
            <template #default="{ row }">
              <el-checkbox
                :model-value="Boolean(row.perms[col.key])"
                :disabled="row.roleCode === 'manager'"
                @change="(val: unknown) => toggleRolePerm(row, col.key, Boolean(val))"
              />
            </template>
          </el-table-column>
        </el-table>
        <div class="rounded-md border border-[#eef0f3] bg-[#fafafb] px-4 py-3 text-[13px] text-[#4b5563]">
          提示：物业经理默认保留全部系统权限且不可降权；权限调整后即刻作用于后端拦截器校验。
        </div>
      </div>
    </el-dialog>

    <el-dialog v-model="addVisible" title="新增工作人员账号" width="420px">
      <el-form :model="form" label-width="88px">
        <el-form-item label="登录账号"><el-input v-model="form.username" placeholder="如：service02" /></el-form-item>
        <el-form-item label="员工姓名"><el-input v-model="form.realName" /></el-form-item>
        <el-form-item label="手机号"><el-input v-model="form.phone" /></el-form-item>
        <el-form-item label="初始密码"><el-input v-model="form.password" placeholder="不填默认为 123456" show-password /></el-form-item>
        <el-form-item label="所属角色">
          <el-select v-model="form.roleCode" class="w-full">
            <el-option v-for="(label, val) in ROLE_LABELS" :key="val" :label="label" :value="val" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="addVisible = false">取消</el-button>
        <el-button type="primary" @click="submitAddStaff">确认创建</el-button>
      </template>
    </el-dialog>
  </div>
</template>
