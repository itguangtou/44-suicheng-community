<script setup lang="ts">
import { computed, reactive, ref, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import PageSearchCard from '@/components/business/PageSearchCard.vue'
import PageTableCard from '@/components/business/PageTableCard.vue'
import { useTablePagination } from '@/composables/web/useTablePagination'
import { http } from '@/utils/http'

interface Ticket {
  id: string
  areaText: string
  room: string
  desc: string
  type: string
  expect?: string
  worker?: string
  phone?: string
  status: string
  statusText: string
  score?: number
  createTime: string
  finishedAt?: string
  photoUrls: string[]
  finishPhotos?: string[]
  timeline: { text: string; time: string }[]
}

function statusTagType(status: string): 'warning' | 'primary' | 'success' | 'info' {
  if (status === 'pending') return 'warning'
  if (status === 'completed') return 'success'
  if (status === 'serving' || status === 'assigned') return 'primary'
  return 'info'
}
interface Worker { id: string; name: string; phone: string; skill: string; load: number }
const workers = ref<Worker[]>([])
const tickets = ref<Ticket[]>([])
const active = ref<Ticket>()
const adding = ref(false)
const assigning = ref(false)
const draft = reactive({ name: '', phone: '', skill: '' })
const workerId = ref('')
const tracing = ref(false)

async function reload() {
  const [all, team] = await Promise.all([http.get<Ticket[]>('/repairs/desk'),http.get<Worker[]>('/repairs/workers')])
  tickets.value = all
  workers.value = team
}
onMounted(reload)

async function addWorker() {
  await http.post('/repairs/workers', { ...draft })
  adding.value = false
  Object.assign(draft, { name: '', phone: '', skill: '' })
  await reload()
}

async function act(id: string, action: 'assign' | 'urge' | 'finish', label: string) {
  if (action === 'finish') {
    const confirmed = await ElMessageBox.confirm('确认将该工单标记为已完工？', '标记完工')
      .then(() => true).catch(() => false)
    if (!confirmed) return
  }
  await http.post('/repairs/desk/' + id, { action, workerId: action === 'assign' ? workerId.value : null })
  assigning.value = false
  ElMessage.success(label + '已记录')
  await reload()
}

const route = useRoute()
const query = reactive({
  keyword: typeof route.query.keyword === 'string' ? route.query.keyword : '',
  areaType: typeof route.query.areaType === 'string' ? route.query.areaType : '',
  status: typeof route.query.status === 'string' ? route.query.status : '',
})

const filtered = computed(() =>
  tickets.value.filter((r) => {
    if (query.status && r.status !== query.status) return false
    if (query.areaType && r.areaText !== query.areaType) return false
    if (query.keyword.trim()) {
      const kw = query.keyword.trim()
      if (!r.id.includes(kw) && !r.room.includes(kw) && !r.type.includes(kw) && !r.desc.includes(kw)) return false
    }
    return true
  }),
)

const { page, pageSize, total, list, resetPage } = useTablePagination(filtered, 8)

function resetSearch() {
  query.keyword = ''
  query.areaType = ''
  query.status = ''
  resetPage()
}
</script>

<template>
  <div class="flex h-full flex-col gap-4 overflow-hidden">
    <PageSearchCard title="报修工单查询" @search="resetPage" @reset="resetSearch">
      <el-form :inline="true" :model="query" class="flex flex-wrap items-center">
        <el-form-item label="关键词">
          <el-input v-model="query.keyword" placeholder="工单号 / 房号 / 故障描述" clearable style="width: 200px" />
        </el-form-item>
        <el-form-item label="报修区域">
          <el-select v-model="query.areaType" placeholder="全部区域" clearable style="width: 120px">
            <el-option label="室内" value="户内" />
            <el-option label="公共区域" value="公共区域" />
          </el-select>
        </el-form-item>
        <el-form-item label="工单状态">
          <el-radio-group v-model="query.status" @change="resetPage">
            <el-radio-button value="">全部</el-radio-button>
            <el-radio-button value="pending">待派单</el-radio-button>
            <el-radio-button value="serving">处理中</el-radio-button>
            <el-radio-button value="completed">已完工</el-radio-button>

          </el-radio-group>
        </el-form-item>
      </el-form>
    </PageSearchCard>

    <PageTableCard
      v-model:page="page"
      v-model:page-size="pageSize"
      title="工程报修调度台账"
      :total="total"
    >
      <template #actions>
        <el-button @click="reload">刷新</el-button>
        <el-button type="primary" @click="adding = true">登记维修人员</el-button>
      </template>

      <el-table :data="list" height="100%" border>
        <el-table-column prop="id" label="工单编号" width="120" show-overflow-tooltip>
          <template #default="{ row }"><span class="tabular font-medium">{{ row.id }}</span></template>
        </el-table-column>
        <el-table-column label="状态" width="84" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="statusTagType(row.status)">{{ row.statusText }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="areaText" label="区域" width="82" align="center" />
        <el-table-column prop="type" label="故障类目" width="92" align="center" />
        <el-table-column prop="room" label="位置 / 房号" min-width="145" show-overflow-tooltip />
        <el-table-column prop="desc" label="故障描述" min-width="165" show-overflow-tooltip />
        <el-table-column prop="expect" label="期望时段" min-width="140" show-overflow-tooltip />
        <el-table-column label="维修师傅" width="96" align="center" show-overflow-tooltip>
          <template #default="{ row }">
            <span>{{ row.worker || '待指派' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="175" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link @click="active = row as Ticket; tracing = true">详情</el-button>
            <el-button v-if="row.status === 'pending'" link type="primary" @click="active = row as Ticket; workerId = ''; assigning = true">派单</el-button>
            <template v-else-if="row.status === 'serving'">
              <el-button link @click="act(row.id,'urge','催办')">催办</el-button>
              <el-button link type="primary" @click="act(row.id,'finish','完工')">标记完工</el-button>
            </template>
          </template>
        </el-table-column>
      </el-table>
    </PageTableCard>
    <el-dialog v-model="adding" title="登记维修人员" width="450px">
      <el-form label-width="80px">
        <el-form-item label="姓名"><el-input v-model="draft.name" maxlength="40" /></el-form-item>
        <el-form-item label="手机号"><el-input v-model="draft.phone" maxlength="11" /></el-form-item>
        <el-form-item label="班组技能"><el-input v-model="draft.skill" maxlength="40" /></el-form-item>
      </el-form>
      <template #footer><el-button type="primary" @click="addWorker">保存</el-button></template>
    </el-dialog>
    <el-dialog v-model="assigning" title="按在办负载选择维修人员" width="460px">
      <el-select v-model="workerId" placeholder="选择维修人员">
        <el-option v-for="w in workers" :key="w.id" :label="w.name+' · '+w.skill+' · 在办 '+w.load+' 单'" :value="w.id" />
      </el-select>
      <template #footer><el-button v-if="active" :disabled="!workerId" type="primary" @click="act(active.id,'assign','派单')">确认派单</el-button></template>
    </el-dialog>
    <el-dialog v-model="tracing" title="报修工单详情" width="660px" align-center destroy-on-close>
      <div v-if="active" class="flex flex-col gap-5">
        <!-- 基本信息 -->
        <div>
          <div class="mb-2.5 text-[13.5px] font-semibold text-[#111827]">工单基本信息</div>
          <el-descriptions :column="2" border size="small">
            <el-descriptions-item label="工单编号">
              <span class="tabular font-medium">{{ active.id }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="当前状态">
              <el-tag size="small" :type="statusTagType(active.status)">{{ active.statusText }}</el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="报修区域">{{ active.areaText || '—' }}</el-descriptions-item>
            <el-descriptions-item label="故障类目">{{ active.type || '—' }}</el-descriptions-item>
            <el-descriptions-item label="位置 / 房号" :span="2">{{ active.room || '—' }}</el-descriptions-item>
            <el-descriptions-item label="提交时间">
              <span class="tabular">{{ active.createTime || '—' }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="期望上门时段">{{ active.expect || '—' }}</el-descriptions-item>
            <el-descriptions-item label="维修师傅">
              {{ active.worker ? (active.phone ? `${active.worker}（${active.phone}）` : active.worker) : '待指派' }}
            </el-descriptions-item>
            <el-descriptions-item label="完工时间">
              <span class="tabular">{{ active.finishedAt || '—' }}</span>
            </el-descriptions-item>
            <el-descriptions-item v-if="active.status === 'completed'" label="业主评分" :span="2">
              {{ active.score ? `${active.score} 星` : '暂未评价' }}
            </el-descriptions-item>
          </el-descriptions>
        </div>

        <!-- 故障描述 -->
        <div>
          <div class="mb-2 text-[13.5px] font-semibold text-[#111827]">故障描述</div>
          <div class="whitespace-pre-wrap break-all rounded-lg border border-[#eef0f3] bg-[#f8fafc] px-3.5 py-2.5 text-[13px] leading-relaxed text-[#374151]">
            {{ active.desc || '无文字描述' }}
          </div>
        </div>

        <!-- 现场照片 -->
        <div>
          <div class="mb-2 flex items-center justify-between">
            <span class="text-[13.5px] font-semibold text-[#111827]">现场照片</span>
            <span class="text-[12px] text-[#8c959f]">共 {{ active.photoUrls?.length || 0 }} 张</span>
          </div>
          <div v-if="active.photoUrls && active.photoUrls.length" class="flex flex-wrap gap-2.5">
            <el-image
              v-for="(url, idx) in active.photoUrls"
              :key="`${url}-${idx}`"
              :src="url"
              :preview-src-list="active.photoUrls"
              :initial-index="idx"
              fit="cover"
              preview-teleported
              class="h-[96px] w-[96px] rounded-lg border border-[#e5e7eb]"
            />
          </div>
          <div v-else class="rounded-lg border border-dashed border-[#e5e7eb] py-4 text-center text-[12.5px] text-[#9ca3af]">
            业主未上传现场照片
          </div>
        </div>

        <!-- 完工照片 -->
        <div v-if="active.finishPhotos && active.finishPhotos.length">
          <div class="mb-2 flex items-center justify-between">
            <span class="text-[13.5px] font-semibold text-[#111827]">维修完工照片</span>
            <span class="text-[12px] text-[#8c959f]">共 {{ active.finishPhotos.length }} 张</span>
          </div>
          <div class="flex flex-wrap gap-2.5">
            <el-image
              v-for="(url, idx) in active.finishPhotos"
              :key="`finish-${url}-${idx}`"
              :src="url"
              :preview-src-list="active.finishPhotos"
              :initial-index="idx"
              fit="cover"
              preview-teleported
              class="h-[96px] w-[96px] rounded-lg border border-[#e5e7eb]"
            />
          </div>
        </div>

        <!-- 处理进度 -->
        <div>
          <div class="mb-3 flex items-center justify-between">
            <span class="text-[13.5px] font-semibold text-[#111827]">处理进度</span>
            <span class="text-[12px] text-[#8c959f]">共 {{ active.timeline?.length || 0 }} 条记录</span>
          </div>
          <el-timeline v-if="active.timeline && active.timeline.length" class="!pl-1">
            <el-timeline-item
              v-for="(event, i) in [...active.timeline].reverse()"
              :key="i"
              :type="i === 0 ? 'primary' : undefined"
              :timestamp="event.time"
              placement="top"
            >
              <span :class="i === 0 ? 'font-medium text-[#111827]' : 'text-[#4b5563]'">{{ event.text }}</span>
            </el-timeline-item>
          </el-timeline>
          <div v-else class="text-[12.5px] text-[#9ca3af]">暂无处理记录</div>
        </div>
      </div>
      <template #footer>
        <el-button @click="tracing = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>
