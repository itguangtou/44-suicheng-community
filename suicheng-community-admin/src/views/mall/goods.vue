<script setup lang="ts">
import { computed, reactive } from 'vue'
import { ElMessage } from 'element-plus'
import NoticeBanner from '@/components/business/NoticeBanner.vue'
import PageSearchCard from '@/components/business/PageSearchCard.vue'
import PageTableCard from '@/components/business/PageTableCard.vue'
import { useTablePagination } from '@/composables/web/useTablePagination'
import { fenToYuan, useAdminDataStore } from '@/store/modules/adminData'

const store = useAdminDataStore()

const query = reactive({
  keyword: '',
  category: '',
  compliance: '',
})

const warningItems = computed(() => store.goods.filter((g) => g.compliance !== 'pass'))

const filtered = computed(() =>
  store.goods.filter((g) => {
    if (query.category && g.category !== query.category) return false
    if (query.compliance && g.compliance !== query.compliance) return false
    if (query.keyword.trim() && !g.name.includes(query.keyword.trim()) && !g.merchantName.includes(query.keyword.trim())) return false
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
    <NoticeBanner
      type="info"
      title="商品监管职责边界"
      text="商品日常上新、价格与库存由入驻商家在商家端自主维护；物业仅保留合规抽检与违规商品强制下架权限，不代商家编辑商品。"
    />

    <NoticeBanner
      v-if="warningItems.length > 0"
      type="warning"
      title="待整改预警"
      :text="`当前发现 ${warningItems.length} 件存在标签/资质瑕疵或已强制下架的商品（如「${warningItems[0].name}」），请及时复查处置。`"
    />

    <PageSearchCard title="商品合规检索" @search="resetPage" @reset="resetSearch">
      <el-form :inline="true" :model="query" class="flex flex-wrap items-center">
        <el-form-item label="商品/商家">
          <el-input v-model="query.keyword" placeholder="商品名称 / 商家名称" clearable style="width: 190px" />
        </el-form-item>
        <el-form-item label="所属分类">
          <el-select v-model="query.category" placeholder="全部分类" clearable style="width: 130px">
            <el-option v-for="c in ['社区食堂', '生鲜果蔬', '日用百货']" :key="c" :label="c" :value="c" />
          </el-select>
        </el-form-item>
        <el-form-item label="合规状态">
          <el-select v-model="query.compliance" placeholder="全部状态" clearable style="width: 130px">
            <el-option label="合规通过" value="pass" />
            <el-option label="待整改预警" value="warning" />
            <el-option label="已强制下架" value="blocked" />
          </el-select>
        </el-form-item>
      </el-form>
    </PageSearchCard>

    <PageTableCard
      v-model:page="page"
      v-model:page-size="pageSize"
      title="在售商品合规抽检台账"
      :total="total"
    >
      <template #actions>
        <el-button type="primary" @click="ElMessage.success('已发起全量在售商品标签与保质期随机抽检')">发起抽检</el-button>
      </template>

      <el-table :data="list" height="100%" border>
        <el-table-column prop="name" label="商品名称" min-width="180" />
        <el-table-column prop="merchantName" label="所属商家" min-width="140" />
        <el-table-column prop="category" label="分类" width="96" align="center" />
        <el-table-column label="售价" width="96" align="right">
          <template #default="{ row }"><span class="tabular font-medium">¥{{ fenToYuan(row.price) }}</span></template>
        </el-table-column>
        <el-table-column label="在架状态" width="90" align="center">
          <template #default="{ row }">
            <el-tag :type="row.onShelf ? 'success' : 'info'" size="small">{{ row.onShelf ? '上架中' : '已下架' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="合规检查结论" min-width="200">
          <template #default="{ row }">
            <el-tag v-if="row.compliance === 'pass'" type="success" size="small">合规正常</el-tag>
            <div v-else class="flex items-center gap-1.5 text-xs">
              <el-tag :type="row.compliance === 'warning' ? 'warning' : 'danger'" size="small">
                {{ row.compliance === 'warning' ? '需整改' : '已下架' }}
              </el-tag>
              <span class="truncate text-[#6b7280]" :title="row.reason">{{ row.reason }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="最近抽检" width="106" align="center">
          <template #default="{ row }"><span class="tabular">{{ row.lastChecked }}</span></template>
        </el-table-column>
        <el-table-column label="操作" width="130" fixed="right" align="center">
          <template #default="{ row }">
            <el-button
              v-if="row.onShelf"
              link
              type="danger"
              @click="store.toggleGoodsShelf(row.id, false, '抽检不合格，强制下架'); ElMessage.warning(`已强制下架「${row.name}」`)"
            >
              强制下架
            </el-button>
            <el-button
              v-else
              link
              type="primary"
              @click="store.toggleGoodsShelf(row.id, true); ElMessage.success(`已恢复「${row.name}」上架`)"
            >
              复核恢复
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </PageTableCard>
  </div>
</template>
