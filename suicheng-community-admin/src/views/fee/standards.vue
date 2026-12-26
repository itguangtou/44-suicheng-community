<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { http } from '@/utils/http'
import { fenToYuan } from '@/store/modules/adminData'
import PageSearchCard from '@/components/business/PageSearchCard.vue'
import PageTableCard from '@/components/business/PageTableCard.vue'
import { useFilteredTable } from '@/composables/web/useFilteredTable'
import PricingFields from './PricingFields.vue'
import { emptyStandard, loadPricing, scopeText, type Standard, useScopeHomes } from './ledger'

const rows = ref<Standard[]>([])
const busy = ref(false)
const draft = ref<Standard>()
const { homes, loadingHomes } = useScopeHomes(() => draft.value?.scope)
const { query, applyFilters, resetFilters, page, pageSize, total, list } = useFilteredTable(
  { keyword: '', state: '' },
  ({ keyword, state }) => rows.value.filter(r => r.item.includes(keyword.trim()) &&
    (!state || r.enabled === (state === 'on'))),
)
async function reload() {
  busy.value = true
  try {
    rows.value = await loadPricing()
  } finally { busy.value = false }
}
onMounted(reload)

async function save() {
  const rule = draft.value
  if (!rule?.item.trim() || !rule.amount || !rule.startMonth) return ElMessage.warning('请填写收费项目、单价和生效账期')
  if (rule.endMonth && rule.startMonth > rule.endMonth) return ElMessage.warning('截止月份不能早于生效月份')
  busy.value = true
  try {
    await http.post('/fees/standards', { ...rule, endMonth: rule.endMonth || null })
    draft.value = undefined
    ElMessage.success('已保存，历史账单不受影响')
    await reload()
  } finally { busy.value = false }
}
</script>
<template>
  <div class="flex h-full flex-col gap-4 overflow-auto">
    <PageSearchCard title="收费标准检索" @search="applyFilters" @reset="resetFilters">
      <el-form inline :model="query" @submit.prevent="applyFilters">
        <el-form-item label="收费项目"><el-input v-model="query.keyword" clearable placeholder="输入项目名称" /></el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.state" clearable placeholder="全部" style="width: 150px">
            <el-option label="启用" value="on" /><el-option label="停用" value="off" />
          </el-select>
        </el-form-item>
      </el-form>
    </PageSearchCard>
    <PageTableCard v-model:page="page" v-model:page-size="pageSize" :page-sizes="[10,20,50,100]"
      title="月度收费标准" :total="total" subtitle="预览并确认出账后，住户才能看到账单">
      <template #actions>
        <el-button :loading="busy" @click="reload">刷新</el-button>
        <el-button type="primary" :disabled="busy" @click="draft = emptyStandard()">新增标准</el-button>
      </template>
      <el-table :data="list" height="100%" border v-loading="busy">
        <el-table-column prop="item" label="收费项目" align="center" min-width="140" />
        <el-table-column label="计费标准" align="center" min-width="130">
          <template #default="{row}">{{ fenToYuan(row.amount) }} 元/{{ row.byArea ? '㎡' : '户' }}</template>
        </el-table-column>
        <el-table-column label="出账范围" align="center" min-width="110">
          <template #default="{row}">{{ scopeText(row as Standard) }}</template>
        </el-table-column>
        <el-table-column label="生效账期" align="center" min-width="180">
          <template #default="{row}">{{ row.startMonth }} 至 {{ row.endMonth || '长期' }}</template>
        </el-table-column>
        <el-table-column label="状态" align="center">
          <template #default="{row}"><el-tag :type="row.enabled ? 'success' : 'info'">{{ row.enabled ? '启用' : '停用' }}</el-tag></template>
        </el-table-column>
        <el-table-column label="操作" align="center" fixed="right" width="160">
          <template #default="{row}">
            <el-button link type="primary" @click="draft = { ...row as Standard, houseIds: [...row.houseIds] }">编辑</el-button>
            <el-button link type="primary" :disabled="!row.enabled"
              @click="$router.push({name:'FeeBills', query:{ standard:row.id }})">生成账单</el-button>
          </template>
        </el-table-column>
      </el-table>
    </PageTableCard>
    <el-dialog :model-value="!!draft" :title="draft?.id ? '编辑收费标准' : '新增收费标准'" width="560px" @close="draft = undefined">
      <el-form v-if="draft" label-width="115px" :disabled="busy || loadingHomes">
        <PricingFields v-model="draft" :homes="homes" />
        <el-form-item label="生效月份"><el-date-picker type="month" v-model="draft.startMonth" value-format="YYYY-MM" /></el-form-item>
        <el-form-item label="截止月份"><el-date-picker type="month" v-model="draft.endMonth" value-format="YYYY-MM" placeholder="留空则长期有效" /></el-form-item>
        <el-form-item label="启用"><el-switch v-model="draft.enabled" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="draft = undefined">取消</el-button>
        <el-button type="primary" :loading="busy" :disabled="loadingHomes" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>
