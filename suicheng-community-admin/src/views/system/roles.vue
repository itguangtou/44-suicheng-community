<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { sysApi, type SysRoleVo } from '@/api/modules/sys'
import PageSearchCard from '@/components/business/PageSearchCard.vue'
import PageTableCard from '@/components/business/PageTableCard.vue'

const PERM_COLS = [
  { key: 'bill', label: '账单核销' },
  { key: 'dun', label: '欠费催缴' },
  { key: 'repair', label: '工单调度' },
  { key: 'verify', label: '房屋审核' },
  { key: 'mall', label: '商城治理' },
  { key: 'settle', label: '分账打款' },
  { key: 'elder', label: '养老调度' },
  { key: 'notice', label: '公告管理' },
  { key: 'sys', label: '账号权限' },
]

const loading = ref(false)
const roleList = ref<SysRoleVo[]>([])
const appliedKeyword = ref('')
const query = reactive({
  keyword: '',
})

const filteredRoles = computed(() => {
  const kw = appliedKeyword.value.trim().toLowerCase()
  if (!kw) return roleList.value
  return roleList.value.filter(
    (r) =>
      (r.roleLabel || '').toLowerCase().includes(kw) ||
      (r.roleCode || '').toLowerCase().includes(kw),
  )
})

async function loadRoles() {
  loading.value = true
  try {
    roleList.value = (await sysApi.listRoles(1)) || []
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  appliedKeyword.value = query.keyword
}

function resetSearch() {
  query.keyword = ''
  appliedKeyword.value = ''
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

onMounted(() => {
  loadRoles()
})
</script>

<template>
  <div class="flex h-full flex-col gap-4 overflow-hidden">
    <PageSearchCard title="角色检索" @search="handleSearch" @reset="resetSearch">
      <el-form :inline="true" :model="query" class="flex flex-wrap items-center">
        <el-form-item label="岗位角色">
          <el-input
            v-model="query.keyword"
            placeholder="角色名称 / 编码"
            clearable
            style="width: 210px"
            @keyup.enter="handleSearch"
          />
        </el-form-item>
      </el-form>
    </PageSearchCard>

    <PageTableCard
      title="角色权限矩阵列表"
      :subtitle="`共 ${filteredRoles.length} 个岗位角色`"
      :show-pagination="false"
    >
      <template #actions>
        <el-button @click="loadRoles">刷新权限</el-button>
      </template>

      <el-table v-loading="loading" :data="filteredRoles" height="100%" border>
        <el-table-column prop="roleLabel" label="岗位角色" width="130" fixed="left" />
        <el-table-column v-for="col in PERM_COLS" :key="col.key" :label="col.label" min-width="96" align="center">
          <template #default="{ row }">
            <el-checkbox
              :model-value="Boolean(row.perms[col.key])"
              :disabled="row.roleCode === 'manager'"
              @change="(val: unknown) => toggleRolePerm(row, col.key, Boolean(val))"
            />
          </template>
        </el-table-column>
      </el-table>
    </PageTableCard>
  </div>
</template>
