<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import NoticeBanner from '@/components/business/NoticeBanner.vue'
import PageSearchCard from '@/components/business/PageSearchCard.vue'
import PageTableCard from '@/components/business/PageTableCard.vue'
import { useTablePagination } from '@/composables/web/useTablePagination'
import { useAdminDataStore } from '@/store/modules/adminData'
import type { VerifyRow } from '@/types/admin'

const store = useAdminDataStore()

const query = reactive({
  keyword: '',
  relation: '',
  status: 'pending',
})

const filtered = computed(() =>
  store.verifies.filter((v) => {
    if (query.keyword.trim()) {
      const kw = query.keyword.trim()
      if (!v.room.includes(kw) && !v.applicant.includes(kw)) return false
    }
    if (query.relation && v.relation !== query.relation) return false
    if (query.status === 'pending' && v.status !== 'pending') return false
    if (query.status === 'history' && v.status === 'pending') return false
    return true
  }),
)

const { page, pageSize, total, list, resetPage } = useTablePagination(filtered, 8)

const approveVisible = ref(false)
const rejectVisible = ref(false)
const activeRow = ref<VerifyRow | null>(null)
const validUntil = ref('2027-12-31')
const rejectReason = ref('')

function openApprove(raw: unknown) {
  const row = raw as VerifyRow
  activeRow.value = row
  if (row.relation === '租户') {
    validUntil.value = '2027-12-31'
    approveVisible.value = true
  } else {
    store.approveVerify(row.id)
    ElMessage.success(`已通过 ${row.room}（${row.applicant}）的认证申请`)
  }
}

function confirmTenantApprove() {
  if (!activeRow.value) return
  store.approveVerify(activeRow.value.id, validUntil.value)
  approveVisible.value = false
  ElMessage.success(`已开通租户权限，有效期至 ${validUntil.value}`)
}

function openReject(raw: unknown) {
  activeRow.value = raw as VerifyRow
  rejectReason.value = ''
  rejectVisible.value = true
}

function confirmReject() {
  if (!activeRow.value) return
  if (!rejectReason.value.trim()) {
    ElMessage.warning('请填写驳回原因，便于业主补充材料')
    return
  }
  store.rejectVerify(activeRow.value.id, rejectReason.value.trim())
  rejectVisible.value = false
  ElMessage.success('已驳回并通知申请人')
}

function resetSearch() {
  query.keyword = ''
  query.relation = ''
  query.status = 'pending'
  resetPage()
}
</script>

<template>
  <div class="flex h-full flex-col gap-4 overflow-hidden">
    <NoticeBanner
      type="warning"
      title="审核合规提示"
      text="核验房屋绑定时请仔细比对产权证/购房合同或租户授权有效期；租户认证必须设定租赁截止日期，到期自动收回业主议事及部分代办权限。"
    />

    <PageSearchCard title="认证申请查询" @search="resetPage" @reset="resetSearch">
      <el-form :inline="true" :model="query" class="flex flex-wrap items-center">
        <el-form-item label="关键词">
          <el-input v-model="query.keyword" placeholder="房号 / 申请人" clearable style="width: 190px" />
        </el-form-item>
        <el-form-item label="申请关系">
          <el-select v-model="query.relation" placeholder="全部关系" clearable style="width: 130px">
            <el-option v-for="r in ['本人', '配偶', '子女', '租户']" :key="r" :label="r" :value="r" />
          </el-select>
        </el-form-item>
        <el-form-item label="记录范围">
          <el-radio-group v-model="query.status" @change="resetPage">
            <el-radio-button value="pending">待审核（{{ store.badges.verify }}）</el-radio-button>
            <el-radio-button value="history">近7日审核历史</el-radio-button>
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
        <el-button @click="query.status = 'history'; resetPage()">查看历史审核</el-button>
      </template>

      <el-table :data="list" height="100%" border>
        <el-table-column prop="room" label="申请房屋" min-width="148" show-overflow-tooltip />
        <el-table-column prop="applicant" label="申请人" width="76" />
        <el-table-column label="手机号" width="108">
          <template #default="{ row }">
            <span class="tabular">{{ row.phone }}</span>
          </template>
        </el-table-column>
        <el-table-column label="关系" width="68" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="row.relation === '租户' ? 'warning' : 'info'">{{ row.relation }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="certInfo" label="提交佐证材料" min-width="140" show-overflow-tooltip />
        <el-table-column label="申请时间" width="132">
          <template #default="{ row }">
            <span class="tabular">{{ row.applyTime }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态 / 结论" min-width="105" show-overflow-tooltip>
          <template #default="{ row }">
            <el-tag v-if="row.status === 'pending'" type="warning" size="small">待审核</el-tag>
            <div v-else-if="row.status === 'approved'" class="text-xs">
              <el-tag type="success" size="small">已通过</el-tag>
              <div v-if="row.validUntil" class="tabular mt-0.5 text-[#6b7280]">有效期至 {{ row.validUntil }}</div>
            </div>
            <div v-else class="text-xs">
              <el-tag type="danger" size="small">已驳回</el-tag>
              <div class="mt-0.5 truncate text-[#dc2626]" :title="row.rejectReason">{{ row.rejectReason }}</div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="112" fixed="right" align="center">
          <template #default="{ row }">
            <template v-if="row.status === 'pending'">
              <el-button link type="primary" @click="openApprove(row)">通过</el-button>
              <el-button link type="danger" @click="openReject(row)">驳回</el-button>
            </template>
            <span v-else class="text-xs text-[#8c959f]">{{ row.auditor || '已归档' }}</span>
          </template>
        </el-table-column>
      </el-table>
    </PageTableCard>

    <!-- 租户有效期设置弹窗 -->
    <el-dialog v-model="approveVisible" title="设置租户认证有效期" width="420px">
      <div class="space-y-3 text-[13px]">
        <p class="text-[#4b5563]">
          房屋：<span class="font-medium text-[#111827]">{{ activeRow?.room }}</span>（租户：{{ activeRow?.applicant }}）
        </p>
        <el-form label-width="100px">
          <el-form-item label="权限截止日期">
            <el-date-picker
              v-model="validUntil"
              type="date"
              value-format="YYYY-MM-DD"
              placeholder="选择截止日期"
              style="width: 100%"
            />
          </el-form-item>
        </el-form>
      </div>
      <template #footer>
        <el-button @click="approveVisible = false">取消</el-button>
        <el-button type="primary" @click="confirmTenantApprove">确认通过</el-button>
      </template>
    </el-dialog>

    <!-- 驳回原因弹窗 -->
    <el-dialog v-model="rejectVisible" title="填写驳回原因" width="440px">
      <el-input
        v-model="rejectReason"
        type="textarea"
        :rows="3"
        placeholder="请明确指出缺少的证明材料或需更正的内容，业主端将同步收到消息提醒"
      />
      <template #footer>
        <el-button @click="rejectVisible = false">取消</el-button>
        <el-button type="danger" @click="confirmReject">确认驳回</el-button>
      </template>
    </el-dialog>
  </div>
</template>
