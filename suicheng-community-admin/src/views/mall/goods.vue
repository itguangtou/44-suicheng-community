<script setup lang="ts">
import { computed, reactive, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import NoticeBanner from '@/components/business/NoticeBanner.vue'
import PageSearchCard from '@/components/business/PageSearchCard.vue'
import PageTableCard from '@/components/business/PageTableCard.vue'
import { useTablePagination } from '@/composables/web/useTablePagination'
import { fenToYuan } from '@/store/modules/adminData'

import { http } from '@/utils/http'
interface Product {
  id: string
  name: string
  shop: string
  cat: string
  status: string
}
const labels: Record<string, string> = { on: '在售', off: '商家下架', rejected: '驳回', pending: '待复核' }
const products = ref<Product[]>([])
async function reload() {
  products.value = await http.get<Product[]>('/catalog/review')
}
onMounted(reload)
async function review(id: string, approve: boolean) {
  let reason = ''
  if (!approve) {
    const answer = await ElMessageBox.prompt('请输入驳回原因', '驳回商品', {
      inputValidator: (s: string) => !!s?.trim() && s.length <= 200 || '请填写 1 至 200 字',
    }).catch(() => null)
    if (!answer) return
    reason = answer.value.trim()
  }
  await http.put('/catalog/review/' + id, { approve, reason })
  ElMessage.success('复核结果已保存')
  await reload()
}

const query = reactive({
  keyword: '',
  category: '',
  compliance: '',
})

const filtered = computed(() =>
  products.value.filter((g) => {
    if (query.category && g.cat !== query.category) return false
    if (query.compliance && g.status !== query.compliance) return false
    if (query.keyword.trim() && !g.name.includes(query.keyword.trim()) && !g.shop.includes(query.keyword.trim())) return false
    return true
  }),
)

const { page, pageSize, total, list, resetPage } = useTablePagination(filtered, 8)

function resetSearch() {
  query.keyword = ''
  query.category = ''
  query.compliance = ''
  resetPage()
}
</script>

<template>
  <div class="flex h-full flex-col gap-4 overflow-hidden">
    <NoticeBanner type="info" title="商品复核" text="商家新增和编辑的商品均须复核。通过后业主可在商城查看。" />
    <PageSearchCard title="商品合规检索" @search="resetPage" @reset="resetSearch">
      <el-form :inline="true" :model="query" class="flex flex-wrap items-center">
        <el-form-item label="商品/商家">
          <el-input v-model="query.keyword" placeholder="商品名称 / 商家名称" clearable style="width: 190px" />
        </el-form-item>
        <el-form-item label="所属分类">
          <el-select v-model="query.category" placeholder="全部分类" clearable style="width: 130px">
            <el-option v-for="c in ['熟食热菜','生鲜蔬果','时令水果','粮油调味','日用百货']" :key="c" :label="c" :value="c" />
          </el-select>
        </el-form-item>
        <el-form-item label="合规状态">
          <el-select v-model="query.compliance" placeholder="全部状态" clearable style="width: 130px">
            <el-option v-for="(text,key) in labels" :key="key" :label="text" :value="key" />
          </el-select>
        </el-form-item>
      </el-form>
    </PageSearchCard>

    <PageTableCard
      v-model:page="page"
      v-model:page-size="pageSize"
      title="商品审核台账"
      :total="total"
    >
      <template #actions>
        <el-button @click="reload">刷新</el-button>
      </template>

      <el-table :data="list" height="100%" border>
        <el-table-column prop="name" label="商品名称" min-width="180" />
        <el-table-column prop="shop" label="所属商家" min-width="140" />
        <el-table-column prop="cat" label="分类" width="96" align="center" />
        <el-table-column label="售价" width="96" align="right">
          <template #default="{ row }"><span class="tabular font-medium">¥{{ fenToYuan(row.price) }}</span></template>
        </el-table-column>
        <el-table-column prop="desc" label="描述" min-width="150" />
        <el-table-column prop="stock" label="库存" width="80" />
        <el-table-column label="图片" width="90">
          <template #default="{row}">
            <el-image v-if="row.cover.startsWith('/api/')" :src="row.cover" :preview-src-list="[row.cover]" preview-teleported style="width:56px;height:56px" />
            <span v-else>预设图</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{row}">{{ labels[row.status] }}</template>
        </el-table-column>
        <el-table-column label="复核" min-width="140">
          <template #default="{row}">
            <template v-if="row.status === 'pending'">
              <el-button link type="primary" @click="review(row.id,true)">通过</el-button>
              <el-button link type="danger" @click="review(row.id,false)">驳回</el-button>
            </template>
            <span v-else>{{ row.reason }}</span>
          </template>
        </el-table-column>
      </el-table>
    </PageTableCard>
  </div>
</template>
