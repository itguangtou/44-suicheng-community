<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { houseApi, type HouseAuditLogVo, type HouseMemberVo } from '@/api/modules/house'
import NoticeBanner from '@/components/business/NoticeBanner.vue'
import PageSearchCard from '@/components/business/PageSearchCard.vue'
import PageTableCard from '@/components/business/PageTableCard.vue'

const loading = ref(false)
const list = ref<HouseMemberVo[]>([])
const total = ref(0)
const pendingCount = ref(0)
const page = ref(1)
const pageSize = ref(8)

const query = reactive({
  keyword: '',
  relation: '',
  status: 'pending' as 'pending' | 'history' | 'all',
})

async function loadPendingBadge() {
  try {
    const res = await houseApi.pageVerify({ communityId: 1, authStatus: 'pending', current: 1, size: 1 })
    pendingCount.value = res.total || 0
  } catch {
    // 静默忽略角标统计异常
  }
}

async function loadList() {
  loading.value = true
  try {
    const params: Record<string, unknown> = {
      communityId: 1,
      current: page.value,
      size: pageSize.value,
      keyword: query.keyword.trim() || undefined,
      relation: query.relation || undefined,
    }
    if (query.status === 'pending') {
      params.authStatus = 'pending'
    } else if (query.status === 'history') {
      params.historyOnly = true
    }
    const res = await houseApi.pageVerify(params)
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
  query.relation = ''
  query.status = 'pending'
  handleSearch()
}

watch([page, pageSize], () => {
  loadList()
})

onMounted(() => {
  loadPendingBadge()
  loadList()
})

const dialogVisible = ref(false)
const submitting = ref(false)
const logsLoading = ref(false)
const auditLogs = ref<HouseAuditLogVo[]>([])
const activeRow = ref<HouseMemberVo | null>(null)
const validUntil = ref('2027-12-31')
const auditRemark = ref('')

const isPending = computed(() => activeRow.value?.authStatus === 'pending')
const isTenant = computed(() => activeRow.value?.relation === '租户')
const activeCertUrls = computed(() => parseUrls(activeRow.value?.certUrls))

function parseUrls(certUrls?: string): string[] {
  if (!certUrls) return []
  return certUrls
    .split(',')
    .map((s) => s.trim())
    .filter(Boolean)
}

async function openReview(raw: unknown) {
  const row = raw as HouseMemberVo
  activeRow.value = row
  validUntil.value = row.validUntil || '2027-12-31'
  auditRemark.value = row.auditRemark || row.rejectReason || ''
  auditLogs.value = []
  dialogVisible.value = true
  logsLoading.value = true
  try {
    const res = await houseApi.getAuditLogs(row.id)
    auditLogs.value = Array.isArray(res) ? res : []
  } catch {
    auditLogs.value = []
  } finally {
    logsLoading.value = false
  }
}

function logActionLabel(action: string) {
  const map: Record<string, string> = {
    SUBMIT: '提交房屋认证申请',
    RESUBMIT: '修改资料并重新提交',
    WITHDRAW: '撤回申请',
    DELETE: '删除已驳回记录',
    APPROVE: '审核通过',
    REJECT: '审核驳回',
  }
  return map[action] || action
}

function logActionType(action: string) {
  if (action === 'APPROVE') return 'success'
  if (action === 'REJECT') return 'danger'
  if (action === 'RESUBMIT') return 'warning'
  if (action === 'WITHDRAW' || action === 'DELETE') return 'info'
  return 'primary'
}

async function handleApprove() {
  if (!activeRow.value) return
  if (isTenant.value && !validUntil.value) {
    ElMessage.warning('租户认证必须设定权限截止日期')
    return
  }
  submitting.value = true
  try {
    await houseApi.approveVerify(activeRow.value.id, {
      validUntil: isTenant.value ? validUntil.value : undefined,
      auditRemark: auditRemark.value.trim() || undefined,
    })
    dialogVisible.value = false
    ElMessage.success(
      isTenant.value
        ? `已通过租户认证，有效期至 ${validUntil.value}`
        : `已通过 ${activeRow.value.fullRoom || ''}（${activeRow.value.name}）认证`,
    )
    loadPendingBadge()
    loadList()
  } finally {
    submitting.value = false
  }
}

async function handleReject() {
  if (!activeRow.value) return
  const reason = auditRemark.value.trim()
  if (!reason) {
    ElMessage.warning('驳回时请在「审批意见」中填写驳回原因，便于业主补充材料')
    return
  }
  submitting.value = true
  try {
    await houseApi.rejectVerify(activeRow.value.id, reason)
    dialogVisible.value = false
    ElMessage.success('已驳回并记录审核意见')
    loadPendingBadge()
    loadList()
  } finally {
    submitting.value = false
  }
}

function formatDateTime(val?: string) {
  return val ? val.replace('T', ' ').slice(0, 16) : '—'
}

function statusLabel(status?: string) {
  if (status === 'approved') return '已通过'
  if (status === 'rejected') return '已驳回'
  return '待审核'
}

function statusTagType(status?: string) {
  if (status === 'approved') return 'success'
  if (status === 'rejected') return 'danger'
  return 'warning'
}
</script>

<template>
  <div class="flex h-full flex-col gap-4 overflow-hidden">
    <NoticeBanner
      type="warning"
      title="审核合规提示"
      text="核验房屋绑定时请仔细比对产权证/购房合同或租户授权有效期；通过后对应小程序账号会自动升级为认证业主角色，租户认证必须设定租赁截止日期。"
    />

    <PageSearchCard title="认证申请查询" @search="handleSearch" @reset="resetSearch">
      <el-form :inline="true" :model="query" class="flex flex-wrap items-center">
        <el-form-item label="关键词">
          <el-input v-model="query.keyword" placeholder="申请人姓名 / 手机号" clearable style="width: 190px" />
        </el-form-item>
        <el-form-item label="申请关系">
          <el-select v-model="query.relation" placeholder="全部关系" clearable style="width: 130px">
            <el-option v-for="r in ['本人', '配偶', '子女', '租户', '监护家属']" :key="r" :label="r" :value="r" />
          </el-select>
        </el-form-item>
        <el-form-item label="记录范围">
          <el-radio-group v-model="query.status" @change="handleSearch">
            <el-radio-button value="pending">待审核（{{ pendingCount }}）</el-radio-button>
            <el-radio-button value="history">审核历史</el-radio-button>
            <el-radio-button value="all">全部记录</el-radio-button>
          </el-radio-group>
        </el-form-item>
      </el-form>
    </PageSearchCard>

    <PageTableCard
      v-model:page="page"
      v-model:page-size="pageSize"
      title="业主认证审核列表"
      :total="total"
    >
      <template #actions>
        <el-button @click="query.status = 'history'; handleSearch()">查看历史审核</el-button>
        <el-button @click="loadPendingBadge(); loadList()">刷新列表</el-button>
      </template>

      <el-table v-loading="loading" :data="list" height="100%" border>
        <el-table-column prop="fullRoom" label="申请房屋" min-width="180" show-overflow-tooltip />
        <el-table-column prop="name" label="申请人" width="100" show-overflow-tooltip />
        <el-table-column label="手机号" width="128">
          <template #default="{ row }">
            <span class="tabular">{{ row.phone || '—' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="关系" width="90" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="row.relation === '租户' ? 'warning' : 'info'">{{ row.relation }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="申请时间" width="150">
          <template #default="{ row }">
            <span class="tabular">{{ formatDateTime(row.submittedAt || row.createdAt) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="审核状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="statusTagType(row.authStatus)" size="small">{{ statusLabel(row.authStatus) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="审核人" width="100" align="center" show-overflow-tooltip>
          <template #default="{ row }">
            <span>{{ row.authStatus === 'pending' ? '—' : (row.auditorName || '—') }}</span>
          </template>
        </el-table-column>
        <el-table-column label="审核时间" width="150">
          <template #default="{ row }">
            <span class="tabular">{{ row.authStatus === 'pending' ? '—' : formatDateTime(row.auditTime) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="96" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="openReview(row)">
              {{ row.authStatus === 'pending' ? '审批' : '详情' }}
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </PageTableCard>

    <el-dialog
      v-model="dialogVisible"
      :title="isPending ? '房屋认证审批' : '房屋认证审核详情'"
      width="680px"
      destroy-on-close
    >
      <div v-if="activeRow" class="space-y-5">
        <div>
          <div class="mb-2 flex items-center justify-between">
            <span class="text-sm font-semibold text-[#111827]">申请信息</span>
            <el-tag :type="statusTagType(activeRow.authStatus)" size="small">
              {{ statusLabel(activeRow.authStatus) }}
            </el-tag>
          </div>
          <el-descriptions :column="2" border size="small">
            <el-descriptions-item label="申请单号">
              <span class="tabular">{{ activeRow.id }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="申请时间">
              <span class="tabular">{{ formatDateTime(activeRow.submittedAt || activeRow.createdAt) }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="申请房屋">
              {{ activeRow.fullRoom || '—' }}
            </el-descriptions-item>
            <el-descriptions-item label="房屋面积">
              {{ activeRow.area ? `${activeRow.area} ㎡` : '—' }}
            </el-descriptions-item>
            <el-descriptions-item label="申请人">
              {{ activeRow.name || '—' }}
            </el-descriptions-item>
            <el-descriptions-item label="联系电话">
              <span class="tabular">{{ activeRow.phone || '—' }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="房屋关系">
              <el-tag size="small" :type="activeRow.relation === '租户' ? 'warning' : 'info'">
                {{ activeRow.relation }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="设为主房屋">
              {{ activeRow.isMain ? '是' : '否' }}
            </el-descriptions-item>
            <el-descriptions-item label="佐证材料说明" :span="2">
              {{ activeRow.certInfo || '—' }}
            </el-descriptions-item>
            <el-descriptions-item label="证件照片" :span="2">
              <div v-if="activeCertUrls.length > 0" class="flex flex-wrap gap-3 py-1">
                <el-image
                  v-for="url in activeCertUrls"
                  :key="url"
                  :src="url"
                  :preview-src-list="activeCertUrls"
                  preview-teleported
                  fit="cover"
                  class="h-28 w-36 rounded border border-[#e5e7eb]"
                />
              </div>
              <span v-else class="text-xs text-[#9ca3af]">未上传证件照片</span>
            </el-descriptions-item>
          </el-descriptions>
        </div>

        <div>
          <div class="mb-2 text-sm font-semibold text-[#111827]">审批信息</div>

          <el-form v-if="isPending" label-width="108px" class="rounded-md border border-[#eef0f3] bg-[#fafafb] p-4">
            <el-form-item v-if="isTenant" label="权限截止日期" required>
              <el-date-picker
                v-model="validUntil"
                type="date"
                value-format="YYYY-MM-DD"
                placeholder="选择租户权限截止日期"
                style="width: 100%"
              />
            </el-form-item>
            <el-form-item label="审批意见" class="!mb-0">
              <el-input
                v-model="auditRemark"
                type="textarea"
                :rows="3"
                maxlength="500"
                show-word-limit
                placeholder="通过时可填写备注（选填）；驳回时必须填写驳回原因，便于业主补充材料"
              />
            </el-form-item>
          </el-form>

          <div v-else class="space-y-4">
            <el-descriptions :column="2" border size="small">
              <el-descriptions-item label="审核状态">
                <el-tag :type="statusTagType(activeRow.authStatus)" size="small">
                  {{ statusLabel(activeRow.authStatus) }}
                </el-tag>
              </el-descriptions-item>
              <el-descriptions-item label="审核人">
                {{ activeRow.auditorName || '—' }}
              </el-descriptions-item>
              <el-descriptions-item label="审核时间">
                <span class="tabular">{{ formatDateTime(activeRow.auditTime) }}</span>
              </el-descriptions-item>
              <el-descriptions-item label="权限有效期">
                <span class="tabular">{{ activeRow.validUntil || '长期有效' }}</span>
              </el-descriptions-item>
              <el-descriptions-item label="审批意见" :span="2">
                <span :class="activeRow.authStatus === 'rejected' ? 'text-[#dc2626]' : 'text-[#374151]'">
                  {{ activeRow.auditRemark || activeRow.rejectReason || '—' }}
                </span>
              </el-descriptions-item>
            </el-descriptions>
          </div>
        </div>

        <div v-loading="logsLoading">
          <div class="mb-2 text-sm font-semibold text-[#111827]">流程记录</div>
          <el-timeline v-if="auditLogs.length > 0" class="!pl-1">
            <el-timeline-item
              v-for="log in auditLogs"
              :key="log.id"
              :type="logActionType(log.action)"
              :timestamp="formatDateTime(log.createdAt)"
            >
              <span class="text-xs text-[#374151]">
                {{ log.operatorName || (log.operatorType === 'PC' ? '物业管理员' : '申请人') }}
                {{ logActionLabel(log.action) }}
                <template v-if="log.remark">：{{ log.remark }}</template>
              </span>
            </el-timeline-item>
          </el-timeline>
          <div v-else class="text-xs text-[#9ca3af]">暂无流程流转记录</div>
        </div>
      </div>

      <template #footer>
        <template v-if="isPending">
          <el-button :disabled="submitting" @click="dialogVisible = false">取消</el-button>
          <el-button type="danger" :loading="submitting" @click="handleReject">驳回</el-button>
          <el-button type="primary" :loading="submitting" @click="handleApprove">通过</el-button>
        </template>
        <el-button v-else @click="dialogVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>
