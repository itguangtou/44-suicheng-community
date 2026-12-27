<script setup lang="ts">
import PageSearchCard from '@/components/business/PageSearchCard.vue'
import PageTableCard from '@/components/business/PageTableCard.vue'
import { useFilteredTable } from '@/composables/web/useFilteredTable'
import { ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { http } from '@/utils/http'

const emit=defineEmits<{ changed: [] }>()
interface Application {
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

interface Delivery {shopId:string; fee:number}
const delivery=ref<Delivery>({shopId:'',fee:0})
async function configure() {
  await http.put('/operations/delivery',delivery.value)
  ElMessage.success('配送配置已保存，仅对新提交的订单生效')
  await load()
}

async function load() {
  visible.value = true
  busy.value = true
  rows.value = []
  try {
    rows.value = await http.get<Application[]>(url)
    delivery.value = await http.get<Delivery|null>('/operations/delivery') || {shopId:'',fee:0}
  } finally {
    busy.value = false
  }
}

async function review(row: Application, approve: boolean) {
  let reason = ''
  try {
    if (approve) await ElMessageBox.confirm('确认已核对经营资质并通过申请？', row.shop)
    else {
      const result = await ElMessageBox.prompt('填写驳回原因，申请人可修改后重提', row.shop, {
        inputValidator: (value: string) => !!value?.trim() && value.length <= 255 || '请输入 1 至 255 字的原因',
      })
      reason = result.value.trim()
    }
  } catch { return }
  busy.value = true
  try {
    await http.put(url + '/' + row.id, { approve, reason })
    emit('changed')
    ElMessage.success('审核已保存')
    await load()
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <el-button type="primary" @click="load">小程序入驻申请</el-button>
  <el-drawer v-model="visible" title="小程序入驻申请" size="85%" append-to-body>
    <div class="flex h-full flex-col gap-4 overflow-auto">
      <PageSearchCard title="入驻申请检索" @search="applyFilters" @reset="resetFilters">
        <el-form inline :model="query" @submit.prevent="applyFilters">
          <el-form-item label="关键词">
            <el-input v-model="query.keyword" clearable placeholder="店铺、联系人、电话或地址" style="width: 230px" />
          </el-form-item>
          <el-form-item label="审核状态">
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
        title="入驻申请列表"
        :total="total"
      >
        <template #actions>
          <el-button :loading="busy" @click="load">刷新申请</el-button>
        </template>
        <template #toolbar>
              <el-space wrap class="mb-2">
                <el-select v-model="delivery.shopId" clearable placeholder="仅自提" style="width:210px">
                  <el-option v-for="s in rows.filter(r=>r.status==='approved')" :key="s.id" :value="String(s.id)" :label="s.shop"/>
                </el-select>
                合付配送费/分 <el-input-number v-model="delivery.fee" :min="0" :precision="0" :disabled="!delivery.shopId"/>
                <el-button :disabled="busy || (!!delivery.shopId && delivery.fee==null)" @click="configure">保存配送规则</el-button>
              </el-space>
              <p class="text-xs text-gray-500">选择承运商家后，含该商家商品的订单可配送。业主统一支付一次配送费，承运商家自行支付骑手。清空选择并保存可关闭配送。</p>

        </template>
        <el-table v-loading="busy" :data="list" height="100%" border>
          <el-table-column prop="shop" label="店铺" min-width="130" />
          <el-table-column prop="contact" label="联系人" width="100" />
          <el-table-column prop="phone" label="电话" width="140" />
          <el-table-column prop="location" label="经营地址" min-width="160" />
          <el-table-column label="营业执照" width="104">
            <template #default="{ row }">
              <el-image :src="row.license" :preview-src-list="[row.license]" preview-teleported fit="contain" style="width:70px;height:60px" />
            </template>
          </el-table-column>
          <el-table-column label="状态" width="92">
            <template #default="{ row }">{{ status[row.status as Application['status']] }}</template>
          </el-table-column>
          <el-table-column label="操作 / 驳回原因" min-width="150">
            <template #default="{ row }">
              <template v-if="row.status === 'pending'">
                <el-button link type="primary" @click="review(row as Application,true)">通过</el-button>
                <el-button link type="danger" @click="review(row as Application,false)">驳回</el-button>
              </template>
              <span v-else>{{ row.reason }}</span>
            </template>
          </el-table-column>
        </el-table>
      </PageTableCard>
    </div>
  </el-drawer>
</template>
