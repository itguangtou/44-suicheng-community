<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import KpiStrip, { type KpiItem } from '@/components/business/KpiStrip.vue'
import NoticeBanner from '@/components/business/NoticeBanner.vue'
import PageSearchCard from '@/components/business/PageSearchCard.vue'
import PageTableCard from '@/components/business/PageTableCard.vue'
import { useTablePagination } from '@/composables/web/useTablePagination'
import { fenToYuan, useAdminDataStore } from '@/store/modules/adminData'
import type { ElderServiceItemRow } from '@/types/admin'

const store = useAdminDataStore()

const query = reactive({
  keyword: '',
  riskLevel: '',
  subsidyOnly: false,
})

const filtered = computed(() =>
  store.elderServices.filter((s) => {
    if (query.riskLevel && s.riskLevel !== query.riskLevel) return false
    if (query.subsidyOnly && !s.subsidyEligible) return false
    if (query.keyword.trim() && !s.name.includes(query.keyword.trim()) && !s.category.includes(query.keyword.trim())) return false
    return true
  }),
)

const { page, pageSize, total, list, resetPage } = useTablePagination(filtered, 8)

const kpis = computed<KpiItem[]>(() => [
  { label: '在营养老服务项目', value: `${store.elderServices.length} 项`, sub: '覆盖助餐/助洁/助浴/助医/监测', icon: 'elder' },
  { label: '支持政府补贴项目', value: `${store.elderServices.filter((s) => s.subsidyEligible).length} 项`, sub: '自动试算抵扣额度', icon: 'check', tone: 'primary' },
  { label: '高风险双确认项目', value: `${store.elderServices.filter((s) => s.riskLevel === 'high').length} 项`, sub: '禁止7天自动收货确认', icon: 'warn', tone: 'danger' },
  { label: '单笔最高补贴上限', value: '¥50.00', sub: '超额部分由本人或家属自付', icon: 'wallet', tone: 'info' },
])

const editVisible = ref(false)
const ruleVisible = ref(false)
const activeItem = ref<ElderServiceItemRow | null>(null)
const editForm = reactive({
  priceMinYuan: 0,
  priceMaxYuan: 0,
  subsidyEligible: true,
  riskLevel: 'normal' as 'normal' | 'high',
})

function openEdit(raw: unknown) {
  const row = raw as ElderServiceItemRow
  activeItem.value = row
  editForm.priceMinYuan = row.priceMin / 100
  editForm.priceMaxYuan = row.priceMax / 100
  editForm.subsidyEligible = row.subsidyEligible
  editForm.riskLevel = row.riskLevel
  editVisible.value = true
}

function saveEdit() {
  if (!activeItem.value) return
  store.updateElderService(activeItem.value.id, {
    priceMin: Math.round(editForm.priceMinYuan * 100),
    priceMax: Math.round(editForm.priceMaxYuan * 100),
    subsidyEligible: editForm.subsidyEligible,
    riskLevel: editForm.riskLevel,
  })
  editVisible.value = false
  ElMessage.success('已保存服务定价与风控配置')
}

function resetSearch() {
  query.keyword = ''
  query.riskLevel = ''
  query.subsidyOnly = false
  resetPage()
}
</script>

<template>
  <div class="flex h-full flex-col gap-4 overflow-hidden">
    <KpiStrip :items="kpis" :cols="4" />

    <NoticeBanner
      type="warning"
      title="高风险照护风控提示"
      text="专业助浴、陪同就医等高风险服务必须勾选「高风险双确认」标记：系统将强制要求护理员同性持证匹配，并需老人本人+紧急联系人双步确认后方可进入结算。"
    />

    <PageSearchCard title="养老服务目录检索" @search="resetPage" @reset="resetSearch">
      <el-form :inline="true" :model="query" class="flex flex-wrap items-center">
        <el-form-item label="服务名称/类目">
          <el-input v-model="query.keyword" placeholder="如：助浴 / 助餐" clearable style="width: 190px" />
        </el-form-item>
        <el-form-item label="风险分级">
          <el-select v-model="query.riskLevel" placeholder="全部分级" clearable style="width: 130px">
            <el-option label="常规服务" value="normal" />
            <el-option label="高风险双确认" value="high" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-checkbox v-model="query.subsidyOnly">仅看补贴适用项目</el-checkbox>
        </el-form-item>
      </el-form>
    </PageSearchCard>

    <PageTableCard
      v-model:page="page"
      v-model:page-size="pageSize"
      title="养老服务项目与指导定价列表"
      :total="total"
    >
      <template #actions>
        <el-button @click="ruleVisible = true">计费与抵扣规则</el-button>
        <el-button @click="ElMessage.success('已导出最新社区养老指导价目表')">导出价目表</el-button>
      </template>

      <el-table :data="list" height="100%" border>
        <el-table-column prop="category" label="服务大类" width="104" align="center" />
        <el-table-column prop="name" label="服务项目名称" min-width="210" />
        <el-table-column label="政府指导价区间" width="145" align="right">
          <template #default="{ row }">
            <span class="tabular font-semibold text-[#111827]">
              ¥{{ fenToYuan(row.priceMin) }} ~ ¥{{ fenToYuan(row.priceMax) }}
            </span>
            <span class="text-xs text-[#8c959f]">/{{ row.unit }}</span>
          </template>
        </el-table-column>
        <el-table-column label="政府补贴" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="row.subsidyEligible ? 'success' : 'info'" size="small">
              {{ row.subsidyEligible ? '适用补贴' : '纯自费' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="风控等级" width="118" align="center">
          <template #default="{ row }">
            <el-tag :type="row.riskLevel === 'high' ? 'danger' : 'info'" size="small">
              {{ row.riskLevel === 'high' ? '高风险双确认' : '常规确认' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="dur" label="标准耗时/说明" width="145" />
        <el-table-column label="操作" width="110" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">定价/风控</el-button>
          </template>
        </el-table-column>
      </el-table>
    </PageTableCard>

    <el-dialog v-model="ruleVisible" title="养老服务计费退款与补贴抵扣规则" width="580px">
      <div class="space-y-3.5 text-[13px] text-[#4b5563]">
        <div class="rounded-md border border-[#eef0f3] bg-[#fafafb] p-3.5">
          <div class="mb-1 font-semibold text-[#111827]">服务计费与爽约退款规则</div>
          <div>上门服务前 2 小时取消订单全额退还自付金额与扣减补贴额度；因护理员评估身体禁忌症未能开展助浴的，仅收上门评估车马费 ¥15。</div>
        </div>
        <div class="rounded-md border border-[#eef0f3] bg-[#fafafb] p-3.5">
          <div class="mb-1 font-semibold text-[#111827]">补贴优先抵扣顺序说明</div>
          <div>结算时系统优先扣减政府养老补贴（单笔封顶 ¥50 且不超出当月余额），差额支持老人微信本人支付或家属代付。</div>
        </div>
      </div>
    </el-dialog>

    <el-dialog v-model="editVisible" title="编辑服务定价与风控配置" width="440px">
      <el-form :model="editForm" label-width="110px">
        <el-form-item label="服务名称"><span class="font-medium">{{ activeItem?.name }}</span></el-form-item>
        <el-form-item label="最低指导价(元)"><el-input-number v-model="editForm.priceMinYuan" :min="0" /></el-form-item>
        <el-form-item label="最高指导价(元)"><el-input-number v-model="editForm.priceMaxYuan" :min="0" /></el-form-item>
        <el-form-item label="适用政府补贴"><el-switch v-model="editForm.subsidyEligible" /></el-form-item>
        <el-form-item label="高风险双确认">
          <el-radio-group v-model="editForm.riskLevel">
            <el-radio value="normal">常规确认</el-radio>
            <el-radio value="high">高风险双确认</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" @click="saveEdit">保存修改</el-button>
      </template>
    </el-dialog>
  </div>
</template>
