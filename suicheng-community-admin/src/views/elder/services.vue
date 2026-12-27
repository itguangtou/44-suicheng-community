<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import PageSearchCard from '@/components/business/PageSearchCard.vue'
import PageTableCard from '@/components/business/PageTableCard.vue'
import { http } from '@/utils/http'
import { categories, levels } from './care'
import { useCarePage } from './useCarePage'

interface Item {
  id?: string
  name: string
  serviceType: string
  category: string
  coverUrl: string
  recommendUrl: string
  description: string
  detail: string
  unit: string
  sortOrder: number
  recommended: boolean
  levels: string
  extras?: Array<{name:string;price:number}>
  price: number
  minutes: number
  capacity: number
  enabled: boolean
  risky: boolean
}

const defaults = { keyword: '', serviceType: '', category: '', enabled: '', recommended: '' }
const query = reactive({ ...defaults })
const availableCategories = computed(() => {
  if (query.serviceType === 'NORMAL') return categories.slice(0, 1)
  if (query.serviceType === 'ELDER') return categories.slice(1)
  return categories
})
const { page, pageSize, total, rows, loading, search, load } = useCarePage<Item>(
  '/care/items/page', () => ({ ...query }),
)
const item = ref<Item>()
const selected = ref<string[]>([])
const priceYuan = ref<number>()
const extras = ref<Array<{ name: string; yuan?: number }>>([])
const uploading = ref(false)
const saving = ref(false)
const changing = reactive(new Set<string>())
const doubleCheck = computed(() => !!item.value && item.value.serviceType === 'ELDER' &&
  (['助医', '助浴'].includes(item.value.category) || item.value.name.includes('协助进食')))

function reset() {
  Object.assign(query, defaults)
  search()
}

function edit(row?: Item) {
  const elder = query.serviceType === 'ELDER' || (!!query.category && query.category !== '上门服务')
  selected.value = row ? row.levels.split(',') : [...levels]
  extras.value = (row?.extras || []).map(e => ({ name: e.name, yuan: e.price / 100 }))
  priceYuan.value = row ? row.price / 100 : 0
  item.value = row ? { ...row } : {
    serviceType: elder ? 'ELDER' : 'NORMAL', category: query.category || (elder ? '助餐' : '上门服务'),
    name: '', unit: '次', sortOrder: 0, coverUrl: '', recommendUrl: '', description: '', detail: '',
    recommended: false, levels: '', price: 0, minutes: 60, capacity: 1, enabled: false, risky: false,
  }
}

async function upload(event: Event, field: 'coverUrl' | 'recommendUrl') {
  const target = event.target as HTMLInputElement
  const file = target.files?.[0]
  const draft = item.value
  if (!file || !draft) return
  const form = new FormData()
  form.append('file', file)
  uploading.value = true
  try {
    const result = await http.post<{ url: string }>('/common/upload', form, { headers: { 'Content-Type': 'multipart/form-data' } })
    draft[field] = result.url
  } finally {
    uploading.value = false
    target.value = ''
  }
}

async function changeStatus(row: Item) {
  if (!row.id || changing.has(row.id)) return
  changing.add(row.id)
  try {
    await http.put('/care/items/' + row.id + '/enabled', undefined, { params: { enabled: !row.enabled } })
    ElMessage.success(row.enabled ? '已停用项目' : '已开放预约')
    await load()
  } finally {
    changing.delete(row.id)
  }
}

async function save() {
  const draft = item.value
  if (!draft || saving.value || uploading.value) return
  if (!draft.name.trim() || !draft.unit.trim() || (draft.serviceType === 'ELDER' && !selected.value.length)) {
    ElMessage.warning('请填写项目名称、计价单位及适用等级')
    return
  }
  if (priceYuan.value == null || !draft.minutes || !draft.capacity || draft.sortOrder == null) {
    ElMessage.warning('请填写单价、时长、时段容量及排序')
    return
  }
  const options = draft.category === '助洁' ? extras.value : []
  if (options.some(e => !e.name.trim() || e.yuan == null)) {
    ElMessage.warning('请填写每项耗材或加价项的名称和价格')
    return
  }
  saving.value = true
  try {
    await http.post('/care/items', {
      ...draft, extras: options.map(e => ({ name:e.name.trim(), price:Math.round(e.yuan! * 100) })),
      price: Math.round(priceYuan.value * 100), risky: doubleCheck.value || draft.risky,
      levels: (draft.serviceType === 'NORMAL' ? levels : selected.value).join(','),
    })
    item.value = undefined
    ElMessage.success('项目已保存')
    await load()
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <div class="flex h-full flex-col gap-4 overflow-hidden">
    <PageSearchCard title="服务项目检索" @search="search" @reset="reset">
      <el-form inline class="filters" :model="query" @submit.prevent="search">
        <el-form-item label="项目名称"><el-input v-model="query.keyword" clearable placeholder="请输入项目名称" style="width: 146px" /></el-form-item>
        <el-form-item label="业务类型">
          <el-select v-model="query.serviceType" clearable placeholder="全部类型" style="width: 116px" @change="query.category = ''">
            <el-option label="便民服务" value="NORMAL" />
            <el-option label="居家养老" value="ELDER" />
          </el-select>
        </el-form-item>
        <el-form-item label="服务分类">
          <el-select v-model="query.category" clearable placeholder="全部分类" style="width: 116px">
            <el-option v-for="c in availableCategories" :key="c" :value="c" />
          </el-select>
        </el-form-item>
        <el-form-item label="开放状态">
          <el-select v-model="query.enabled" clearable placeholder="全部" style="width: 96px">
            <el-option label="开放" value="true" /><el-option label="停用" value="false" />
          </el-select>
        </el-form-item>
        <el-form-item label="首页推荐">
          <el-select v-model="query.recommended" clearable placeholder="全部" style="width: 96px">
            <el-option label="是" value="true" /><el-option label="否" value="false" />
          </el-select>
        </el-form-item>
      </el-form>
    </PageSearchCard>

    <PageTableCard v-model:page="page" v-model:page-size="pageSize" :page-sizes="[10, 20, 50, 100]" title="服务项目列表" :total="total">
      <template #actions>
        <el-button @click="load">刷新列表</el-button>
        <el-button type="primary" @click="edit()">新增项目</el-button>
      </template>
      <el-table v-loading="loading" :data="rows" height="100%" border row-key="id" empty-text="暂无符合条件的服务项目">
        <el-table-column label="服务项目" min-width="224">
          <template #default="{ row }">
            <div class="flex items-center gap-3">
              <img v-if="row.coverUrl" :src="row.coverUrl" alt="" class="h-10 w-14 shrink-0 rounded object-cover" />
              <div class="min-w-0">
                <div class="truncate font-medium" :title="row.name">{{ row.name }}</div>
                <el-tag v-if="row.risky" type="warning" size="small">双确认</el-tag>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="业务类型" width="102"><template #default="{ row }">{{ row.serviceType === 'NORMAL' ? '便民服务' : '居家养老' }}</template></el-table-column>
        <el-table-column prop="category" label="服务分类" width="102" />
        <el-table-column label="单价" min-width="124" show-overflow-tooltip>
          <template #default="{ row }">{{ row.price ? '¥' + (row.price / 100).toFixed(2) : '免费' }} / {{ row.unit }}</template>
        </el-table-column>
        <el-table-column label="时长" width="92" align="center"><template #default="{ row }">{{ row.minutes }} 分钟</template></el-table-column>
        <el-table-column prop="capacity" label="时段容量" width="96" align="center" />
        <el-table-column prop="sortOrder" label="排序" width="72" align="center" />
        <el-table-column label="首页推荐" width="96" align="center">
          <template #default="{ row }"><el-tag v-if="row.recommended" size="small" type="success">推荐</el-tag><span v-else>—</span></template>
        </el-table-column>
        <el-table-column label="开放预约" width="98" align="center">
          <template #default="{ row }">
            <el-switch :model-value="row.enabled" :loading="changing.has(row.id)" @change="changeStatus(row as Item)" />
          </template>
        </el-table-column>
        <el-table-column label="操作" fixed="right" width="80" align="center">
          <template #default="{ row }"><el-button link type="primary" :disabled="changing.has(row.id)" @click="edit(row as Item)">编辑</el-button></template>
        </el-table-column>
      </el-table>
    </PageTableCard>

    <el-dialog :model-value="!!item" :title="item?.id ? '编辑服务项目' : '新增服务项目'" width="740px" :close-on-click-modal="false" @close="item = undefined">
      <el-form v-if="item" class="editor" label-width="100px">
        <h3>基础信息</h3>
        <el-form-item label="业务类型">
          <el-radio-group v-model="item.serviceType" :disabled="!!item.id" @change="item.category = item.serviceType === 'NORMAL' ? '上门服务' : '助餐'; item.risky = false">
            <el-radio value="NORMAL">便民服务</el-radio><el-radio value="ELDER">居家养老</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="item.serviceType === 'ELDER'" label="服务分类">
          <el-select v-model="item.category" :disabled="!!item.id"><el-option v-for="c in categories.slice(1)" :key="c" :value="c" /></el-select>
        </el-form-item>
        <el-form-item label="项目名称" required><el-input v-model.trim="item.name" maxlength="64" /></el-form-item>
        <el-form-item label="服务简介"><el-input v-model="item.description" maxlength="500" /></el-form-item>
        <el-form-item label="服务详情"><el-input v-model="item.detail" type="textarea" :rows="3" maxlength="5000" /></el-form-item>
        <h3>图片与展示</h3>
        <el-form-item label="封面 4:3">
          <img v-if="item.coverUrl" :src="item.coverUrl" alt="封面" class="mr-3 h-[72px] w-24 rounded object-cover" />
          <input type="file" :disabled="uploading" accept="image/jpeg,image/png,image/webp" @change="upload($event, 'coverUrl')" />
        </el-form-item>
        <div class="pair">
          <el-form-item label="排序"><el-input-number v-model="item.sortOrder" :precision="0" /></el-form-item>
          <el-form-item label="首页推荐"><el-switch v-model="item.recommended" /></el-form-item>
        </div>
        <el-form-item v-if="item.recommended" label="推荐图 12:7">
          <img v-if="item.recommendUrl" :src="item.recommendUrl" alt="推荐图" class="mr-3 h-[70px] w-[120px] rounded object-cover" />
          <input type="file" :disabled="uploading" accept="image/jpeg,image/png,image/webp" @change="upload($event, 'recommendUrl')" />
          <el-button v-if="item.recommendUrl" link @click="item.recommendUrl = ''">改用封面</el-button>
        </el-form-item>
        <h3>服务定价</h3>
        <div class="pair">
          <el-form-item label="单价（元）" required><el-input-number v-model="priceYuan" :min="0" :max="21474836.47" :precision="2" /></el-form-item>
          <el-form-item label="计价单位" required><el-input v-model.trim="item.unit" maxlength="20" /></el-form-item>
        </div>
        <template v-if="item.category === '助洁'">
          <h3>耗材及加价项（每次，元）</h3>
          <el-form-item v-for="(extra,i) in extras" :key="i" :label="'可选项 ' + (i+1)">
            <el-space>
              <el-input v-model="extra.name" maxlength="32" placeholder="如服务方提供耗材" />
              <el-input-number v-model="extra.yuan" :min="0" :max="21474836.47" :precision="2" />
              <el-button link type="danger" @click="extras.splice(i,1)">移除</el-button>
            </el-space>
          </el-form-item>
          <el-form-item><el-button :disabled="extras.length>=12" @click="extras.push({name:'',yuan:0})">添加可选项</el-button>
            <span class="ml-3 text-xs text-gray-500">按次加收，补贴仅抵扣基础服务费</span>
          </el-form-item>
        </template>
        <h3>预约规则</h3>
        <div class="pair">
          <el-form-item label="时长（分）"><el-input-number v-model="item.minutes" :min="1" :max="720" :precision="0" /></el-form-item>
          <el-form-item label="时段容量"><el-input-number v-model="item.capacity" :min="1" :precision="0" /></el-form-item>
        </div>
        <template v-if="item.serviceType === 'ELDER'">
          <el-form-item label="适用等级" required>
            <el-checkbox-group v-model="selected"><el-checkbox v-for="l in levels" :key="l" :value="l">{{ l }}</el-checkbox></el-checkbox-group>
          </el-form-item>
          <el-form-item label="双确认">
            <el-switch :model-value="doubleCheck || item.risky" :disabled="doubleCheck" @change="item.risky = !!$event" />
            <span class="ml-3 text-xs text-gray-500">助医、助浴、协助进食自动开启双确认</span>
          </el-form-item>
        </template>
        <el-form-item label="开放预约"><el-switch v-model="item.enabled" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button :disabled="saving" @click="item = undefined">取消</el-button>
        <el-button type="primary" :loading="saving" :disabled="uploading" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.filters { display: flex; flex-wrap: wrap; column-gap: 16px; }
.filters :deep(.el-form-item) { margin-right: 0; }
.editor h3 { font-size: 14px; font-weight: 600; margin-bottom: 16px; padding: 8px 12px; background: #f5f7fa; border-radius: 6px; }
.pair { display: grid; grid-template-columns: 1fr 1fr; }
</style>
