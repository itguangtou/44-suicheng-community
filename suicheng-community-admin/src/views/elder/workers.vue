<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import PageSearchCard from '@/components/business/PageSearchCard.vue'
import PageTableCard from '@/components/business/PageTableCard.vue'
import WechatUserBindDialog from '@/components/business/WechatUserBindDialog.vue'
import { http } from '@/utils/http'
import { categories } from './care'
import { useCarePage } from './useCarePage'

interface Worker {
  shopId?:string
  shopName?:string
  workDays:string
  startHour:number
  endHour:number
  id?: string
  name: string
  gender: string
  phone?: string
  serviceScope: 'NORMAL' | 'ELDER' | 'BOTH'
  skills: string
  qualification: string
  workload: number
  enabled?: boolean
  userId?: string
  wechatLabel?: string
}

const SCOPE_LABELS: Record<string, string> = {
  NORMAL: '便民上门',
  ELDER: '居家养老',
  BOTH: '便民 + 养老',
}

const ELDER_SKILLS = categories.filter((c) => c !== '上门服务')

const defaults = {
  keyword: '',
  gender: '',
  serviceScope: '',
  skill: '',
  bound: '',
  enabled: '',
}
const query = reactive({ ...defaults })
const { page, pageSize, total, rows, loading, search, load } = useCarePage<Worker>(
  '/care/workers/page',
  () => ({
    keyword: query.keyword,
    gender: query.gender,
    serviceScope: query.serviceScope,
    skill: query.skill,
    bound: query.bound ? query.bound === 'true' : undefined,
    enabled: query.enabled ? query.enabled === 'true' : undefined,
  }),
)

const worker = ref<Worker>()
const skills = ref<string[]>([])
const saving = ref(false)
const bindDialog = ref<InstanceType<typeof WechatUserBindDialog>>()

const availableSkills = computed(() => {
  const scope = worker.value?.serviceScope || 'BOTH'
  if (scope === 'NORMAL') return ['上门服务']
  if (scope === 'ELDER') return ELDER_SKILLS
  return categories
})

function onScopeChange(scope: 'NORMAL' | 'ELDER' | 'BOTH') {
  if (scope === 'NORMAL') {
    skills.value = ['上门服务']
  } else if (scope === 'ELDER') {
    skills.value = skills.value.filter((s) => s !== '上门服务')
  }
}

function reset() {
  Object.assign(query, defaults)
  search()
}

const agencies=ref<{id:string; name:string}[]>([])
const days=ref<string[]>([])
const week=['周一','周二','周三','周四','周五','周六','周日']
async function edit(row?: Worker) {
  agencies.value=await http.get('/care/agencies')
  days.value=(row?.workDays ?? '1234567').split('')
  skills.value = row ? row.skills.split(',').filter(Boolean) : []
  worker.value = row
    ? { ...row, phone: row.phone || '', serviceScope: row.serviceScope || 'BOTH' }
    : { workDays:'1234567', startHour:8, endHour:21, name: '', gender: '', phone: '', serviceScope: 'BOTH', skills: '', qualification: '', workload: 0, enabled: true }
}

async function save() {
  const draft = worker.value
  if (!draft || saving.value) return
  if (!draft.name.trim() || !draft.gender || !draft.qualification.trim() || !skills.value.length) {
    ElMessage.warning('请填写姓名、性别、备案资质并选择可派项目')
    return
  }
  if (draft.phone?.trim() && !/^1[3-9]\d{9}$/.test(draft.phone.trim())) {
    ElMessage.warning('请输入正确的 11 位手机号')
    return
  }
  saving.value = true
  try {
    await http.post('/care/workers', {
      ...draft,
      shopId:draft.shopId || null, workDays:days.value.slice().sort().join(''),
      phone: draft.phone?.trim() || '',
      serviceScope: draft.serviceScope || 'BOTH',
      skills: skills.value.join(','),
    })
    worker.value = undefined
    ElMessage.success('备案已保存')
    await load()
  } finally {
    saving.value = false
  }
}

async function toggleEnabled(row: Worker) {
  if (!row.id) return
  const next = !row.enabled
  const ok = await ElMessageBox.confirm(
    next
      ? `确认启用服务人员「${row.name}」？启用后可参与派单并进入小程序服务工作台。`
      : `确认停用服务人员「${row.name}」？停用后将暂停派单并立即收回其小程序服务工作台权限。`,
    next ? '启用服务人员' : '停用服务人员',
    { type: 'warning' },
  ).then(() => true).catch(() => false)
  if (!ok) return
  await http.put(`/care/workers/${row.id}/status?enabled=${next}`)
  ElMessage.success(next ? '已启用' : '已停用')
  await load()
}

function openBind(row: Worker) {
  if (!row.id) return
  if (row.enabled === false) {
    ElMessage.warning('请先启用该服务人员后再绑定微信')
    return
  }
  bindDialog.value?.open({
    targetLabel: `服务人员（${SCOPE_LABELS[row.serviceScope] || '上门服务'}）`,
    targetTitle: row.name,
    targetSubtitle: `${row.phone || '未留电话'} · ${row.skills}`,
    searchUrl: '/care/workers/wechat/search',
    bindUrl: `/care/workers/${row.id}/wechat`,
    successText: '已绑定微信，服务人员可在小程序「我的 → 切换身份」进入服务工作台',
  })
}

async function unbind(row: Worker) {
  if (!row.id) return
  const ok = await ElMessageBox.confirm(
    `确认解除「${row.name}」与微信「${row.wechatLabel || row.userId}」的绑定？解绑后该微信将立即退出服务工作台。`,
    '解绑微信',
    { type: 'warning', confirmButtonText: '确认解绑' },
  ).then(() => true).catch(() => false)
  if (!ok) return
  await http.delete(`/care/workers/${row.id}/wechat`)
  ElMessage.success('已解绑微信')
  await load()
}
</script>

<template>
  <div class="flex h-full flex-col gap-4 overflow-hidden">
    <PageSearchCard title="服务人员检索" @search="search" @reset="reset">
      <el-form inline :model="query" @submit.prevent="search">
        <el-form-item label="姓名 / 手机">
          <el-input v-model="query.keyword" clearable placeholder="姓名或手机号" style="width: 150px" @keyup.enter="search" />
        </el-form-item>
        <el-form-item label="服务分类">
          <el-select v-model="query.serviceScope" clearable placeholder="全部分类" style="width: 130px">
            <el-option label="便民上门" value="NORMAL" />
            <el-option label="居家养老" value="ELDER" />
            <el-option label="便民 + 养老" value="BOTH" />
          </el-select>
        </el-form-item>
        <el-form-item label="服务技能">
          <el-select v-model="query.skill" clearable placeholder="全部技能" style="width: 130px">
            <el-option v-for="skill in categories" :key="skill" :value="skill" />
          </el-select>
        </el-form-item>
        <el-form-item label="微信绑定">
          <el-select v-model="query.bound" clearable placeholder="全部" style="width: 105px">
            <el-option label="已绑定" value="true" />
            <el-option label="未绑定" value="false" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.enabled" clearable placeholder="全部" style="width: 100px">
            <el-option label="启用中" value="true" />
            <el-option label="已停用" value="false" />
          </el-select>
        </el-form-item>
      </el-form>
    </PageSearchCard>

    <PageTableCard v-model:page="page" v-model:page-size="pageSize" :page-sizes="[10, 20, 50, 100]" title="备案人员列表" icon="users" :total="total">
      <template #actions>
        <el-button @click="load">刷新列表</el-button>
        <el-button type="primary" @click="edit()">新增备案</el-button>
      </template>
      <el-table v-loading="loading" :data="rows" row-key="id" height="100%" border empty-text="暂无符合条件的备案人员">
        <el-table-column prop="name" label="姓名" width="100" show-overflow-tooltip />
        <el-table-column label="所属机构 / 出勤" min-width="172">
          <template #default="{row}">
            <div>{{ row.shopName || '未关联机构' }}</div>
            <small class="text-gray-500">{{ row.workDays ? row.startHour+':00 – '+row.endHour+':00' : '休息中' }}</small>
          </template>
        </el-table-column>
        <el-table-column prop="gender" label="性别" width="66" align="center" />
        <el-table-column label="服务分类" width="112" align="center">
          <template #default="{ row }">
            <el-tag
              size="small"
              :type="row.serviceScope === 'ELDER' ? 'warning' : row.serviceScope === 'NORMAL' ? 'primary' : 'success'"
            >
              {{ SCOPE_LABELS[row.serviceScope] || '便民 + 养老' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="phone" label="联系电话" width="124" align="center">
          <template #default="{ row }"><span class="tabular">{{ row.phone || '—' }}</span></template>
        </el-table-column>
        <el-table-column label="服务技能" min-width="175">
          <template #default="{ row }">
            <div class="flex flex-wrap gap-1">
              <el-tag v-for="skill in row.skills.split(',').filter(Boolean)" :key="skill" size="small" effect="plain">{{ skill }}</el-tag>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="qualification" label="备案资质" min-width="140" show-overflow-tooltip />
        <el-table-column label="绑定微信" min-width="150" show-overflow-tooltip>
          <template #default="{ row }">
            <span v-if="row.userId" class="text-[#0e8a5f]">{{ row.wechatLabel || `ID ${row.userId}` }}</span>
            <span v-else class="text-[#9ca3af]">未绑定</span>
          </template>
        </el-table-column>
        <el-table-column prop="workload" label="在办" width="68" align="center" />
        <el-table-column label="状态" width="82" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="row.enabled !== false ? 'success' : 'info'">
              {{ row.enabled !== false ? '启用中' : '已停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" fixed="right" width="205" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="edit(row as Worker)">编辑</el-button>
            <el-button v-if="!row.userId" link type="primary" @click="openBind(row as Worker)">绑定微信</el-button>
            <el-button v-else link type="warning" @click="unbind(row as Worker)">解绑微信</el-button>
            <el-button link :type="row.enabled !== false ? 'danger' : 'success'" @click="toggleEnabled(row as Worker)">
              {{ row.enabled !== false ? '停用' : '启用' }}
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </PageTableCard>

    <el-dialog :model-value="!!worker" :title="worker?.id ? '编辑人员备案' : '新增人员备案'" width="640px" align-center :close-on-click-modal="false" @close="worker = undefined">
      <el-form v-if="worker" label-width="96px">
        <el-form-item label="姓名" required><el-input v-model="worker.name" maxlength="40" /></el-form-item>
        <el-form-item label="性别" required>
          <el-radio-group v-model="worker.gender"><el-radio value="男">男</el-radio><el-radio value="女">女</el-radio></el-radio-group>
        </el-form-item>
        <el-form-item label="联系电话">
          <el-input v-model="worker.phone" maxlength="11" placeholder="选填，11 位手机号" />
        </el-form-item>
        <el-form-item label="所属机构">
          <el-select v-model="worker.shopId" filterable clearable placeholder="请选择已入驻的机构">
            <el-option v-for="a in agencies" :key="a.id" :label="a.name" :value="a.id"/>
          </el-select>
        </el-form-item>
        <el-form-item label="出勤日">
          <el-checkbox-group v-model="days">
            <el-checkbox-button v-for="(label,i) in week" :key="label" :value="String(i+1)">{{label}}</el-checkbox-button>
          </el-checkbox-group>
        </el-form-item>
        <el-form-item label="工作时间">
          <el-input-number v-model="worker.startHour" :min="0" :max="23" :precision="0"/>　至　
          <el-input-number v-model="worker.endHour" :min="1" :max="24" :precision="0"/>　时
          <div class="text-xs text-gray-500 mt-2">不选出勤日即暂停预约。关联机构、绑定微信且项目获批后可供业主选择。</div>
        </el-form-item>
        <el-form-item label="服务分类" required>
          <el-radio-group v-model="worker.serviceScope" @change="(val: any) => onScopeChange(val)">
            <el-radio value="NORMAL">仅便民上门</el-radio>
            <el-radio value="ELDER">仅居家养老</el-radio>
            <el-radio value="BOTH">便民 + 养老兼任</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="备案资质" required><el-input v-model="worker.qualification" maxlength="80" placeholder="请输入备案资质或证书名称" /></el-form-item>
        <el-form-item label="可派项目" required>
          <el-checkbox-group v-model="skills" class="grid grid-cols-3">
            <el-checkbox v-for="skill in availableSkills" :key="skill" :value="skill">{{ skill }}</el-checkbox>
          </el-checkbox-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button :disabled="saving" @click="worker = undefined">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>

    <WechatUserBindDialog ref="bindDialog" @changed="load" />
  </div>
</template>
