<script setup lang="ts">
import { computed, nextTick, reactive, onMounted, ref } from 'vue'
import { ElMessage, type InputInstance } from 'element-plus'
import NoticeBanner from '@/components/business/NoticeBanner.vue'
import PageSearchCard from '@/components/business/PageSearchCard.vue'
import PageTableCard from '@/components/business/PageTableCard.vue'
import { useTablePagination } from '@/composables/web/useTablePagination'
import { fenToYuan } from '@/utils/format'

import { http } from '@/utils/http'
interface Product {
  id: string
  cover: string
  images?: string[]
  name: string
  shop: string
  cat: string
  price: number
  stock: number
  spec: string
  unit: string
  desc: string
  reason: string
  status: string
}
const labels: Record<string, string> = { on: '在售', off: '商家下架', rejected: '驳回', pending: '待复核' }
const products = ref<Product[]>([])
async function reload() {
  products.value = await http.get<Product[]>('/catalog/review')
}
onMounted(reload)
const selected = ref<Product>()
const visible = ref(false)
const pictureIndex = ref(0)
const rejecting = ref(false)
const reason = ref('')
const reasonInput = ref<InputInstance>()
const saving = ref(false)

function imagesOf(product: Product) {
  return product.images?.length ? product.images : product.cover ? [product.cover] : []
}
const pictures = computed(() => selected.value ? imagesOf(selected.value) : [])

function openProduct(product: Product) {
  selected.value = product
  pictureIndex.value = 0
  rejecting.value = false
  reason.value = ''
  visible.value = true
}

async function startRejection() {
  rejecting.value = true
  await nextTick()
  reasonInput.value?.focus()
}

async function review(approve: boolean) {
  const product = selected.value
  if (!product || product.status !== 'pending' || saving.value) return
  const comment = approve ? '' : reason.value.trim()
  if (!approve && (!comment || comment.length > 200)) {
    ElMessage.warning('请填写 1 至 200 字的驳回原因')
    reasonInput.value?.focus()
    return
  }
  saving.value = true
  try {
    await http.put('/catalog/review/' + product.id, { approve, reason: comment })
    visible.value = false
    products.value = products.value.map(row => row.id === product.id
      ? { ...row, status: approve ? 'on' : 'rejected', reason: comment }
      : row)
    ElMessage.success(approve ? '商品已通过审批' : '商品已驳回')
    await reload()
  } finally {
    saving.value = false
  }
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
        <el-table-column prop="desc" label="描述" min-width="150" show-overflow-tooltip />
        <el-table-column prop="stock" label="库存" width="80" />
        <el-table-column label="图片" width="102" align="center">
          <template #default="{row}">
            <div v-if="row.cover" class="flex flex-col items-center gap-1">
              <el-image :src="row.cover" :preview-src-list="imagesOf(row as Product)" preview-teleported fit="contain" class="h-[44px] w-[66px] rounded bg-gray-50" />
              <span v-if="row.images?.length > 1" class="text-xs">共 {{ row.images.length }} 张</span>
            </div>
            <span v-else>暂无图片</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{row}">{{ labels[row.status] }}</template>
        </el-table-column>
        <el-table-column label="操作" fixed="right" width="110" align="center">
          <template #default="{row}">
            <el-button link type="primary" @click="openProduct(row as Product)">
              {{ row.status === 'pending' ? '审批' : '查看详情' }}
            </el-button>
            <div v-if="row.status === 'rejected' && row.reason" class="text-xs text-red-600">{{ row.reason }}</div>
          </template>
        </el-table-column>
      </el-table>
    </PageTableCard>

    <el-dialog v-model="visible" :title="selected?.status === 'pending' ? '商品审批' : '商品详情'"
      width="820px" append-to-body destroy-on-close :show-close="!saving"
      :close-on-click-modal="false" :close-on-press-escape="!saving">
      <template v-if="selected">
        <div class="product-review">
          <section v-if="pictures.length" aria-label="商品图片">
            <el-image :key="pictureIndex" class="product-image" fit="contain"
              :src="pictures[pictureIndex]" :alt="selected.name" :preview-src-list="pictures"
              :initial-index="pictureIndex" preview-teleported>
              <template #error><div class="image-placeholder">图片加载失败</div></template>
            </el-image>
            <div v-if="pictures.length > 1" class="thumbnails">
              <button v-for="(src, index) in pictures" :key="index" type="button"
                :aria-pressed="pictureIndex === index" :aria-label="'查看第' + (index + 1) + '张图片'"
                @click="pictureIndex = index">
                <img :src="src" alt="" />
                <span v-if="index === 0">主图</span>
              </button>
            </div>
          </section>
          <div v-else class="image-placeholder">暂无商品图片</div>
          <section class="min-w-0">
            <div class="flex items-start justify-between gap-3">
              <h3 class="text-lg font-semibold text-gray-900">{{ selected.name }}</h3>
              <el-tag :type="selected.status === 'pending' ? 'warning' : selected.status === 'rejected' ? 'danger' : selected.status === 'on' ? 'success' : 'info'">
                {{ labels[selected.status] }}
              </el-tag>
            </div>
            <dl class="product-fields">
              <dt>所属商家</dt><dd>{{ selected.shop }}</dd>
              <dt>商品分类</dt><dd>{{ selected.cat }}</dd>
              <dt>商品售价</dt><dd class="tabular font-semibold">¥{{ fenToYuan(selected.price) }}</dd>
              <dt>库存数量</dt><dd>{{ selected.stock }}</dd>
              <dt>计量单位</dt><dd>{{ selected.unit || '—' }}</dd>
              <dt>规格说明</dt><dd>{{ selected.spec || '—' }}</dd>
              <dt>卖点描述</dt><dd>{{ selected.desc || '—' }}</dd>
              <template v-if="selected.status === 'rejected'">
                <dt>驳回原因</dt><dd class="text-red-600">{{ selected.reason || '—' }}</dd>
              </template>
            </dl>
          </section>
        </div>
        <div v-if="rejecting" class="mt-5">
          <label for="reject-reason" class="mb-2 block font-medium">驳回原因</label>
          <el-input id="reject-reason" ref="reasonInput" v-model="reason" type="textarea" :rows="3"
            maxlength="200" show-word-limit :disabled="saving" placeholder="请说明需要商家修改的内容" />
        </div>
      </template>
      <template #footer>
        <template v-if="selected?.status === 'pending'">
          <template v-if="rejecting">
            <el-button :disabled="saving" @click="rejecting = false">返回</el-button>
            <el-button type="danger" :loading="saving" @click="review(false)">确认驳回</el-button>
          </template>
          <template v-else>
            <el-button type="danger" plain :disabled="saving" @click="startRejection">驳回</el-button>
            <el-button type="primary" :loading="saving" @click="review(true)">通过</el-button>
          </template>
        </template>
        <el-button v-else @click="visible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.product-review {
  display: grid;
  grid-template-columns: 46% 1fr;
  gap: 24px;
  overflow-wrap: anywhere;
}
.product-image, .image-placeholder {
  display: block;
  width: 100%;
  aspect-ratio: 3 / 2;
  border-radius: 8px;
  background: #f6f8fa;
}
.image-placeholder { display: grid; place-items: center; color: #64748b; }
.thumbnails { display: grid; grid-template-columns: repeat(5, 1fr); gap: 8px; margin-top: 10px; }
.thumbnails button {
  position: relative;
  aspect-ratio: 3 / 2;
  border: 2px solid transparent;
  border-radius: 6px;
  overflow: hidden;
  background: #f6f8fa;
  cursor: pointer;
}
.thumbnails button[aria-pressed="true"] { border-color: var(--el-color-primary); }
.thumbnails img { position: absolute; inset: 0; width: 100%; height: 100%; object-fit: contain; }
.thumbnails span {
  position: absolute;
  left: 0;
  bottom: 0;
  padding: 1px 4px;
  background: rgb(0 0 0 / 65%);
  color: white;
  font-size: 11px;
}
.product-fields {
  display: grid;
  grid-template-columns: max-content 1fr;
  gap: 12px 20px;
  margin-top: 16px;
  line-height: 1.6;
  color: var(--el-text-color-primary);
}
.product-fields dt { color: var(--el-text-color-secondary); }
.product-fields dd { white-space: pre-wrap; }
@media (max-width: 700px) {
  .product-review { grid-template-columns: 1fr; gap: 16px; }
}
</style>
