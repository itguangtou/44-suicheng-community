<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import KpiStrip, { type KpiItem } from '@/components/business/KpiStrip.vue'
import NoticeBanner from '@/components/business/NoticeBanner.vue'
import PageSearchCard from '@/components/business/PageSearchCard.vue'
import PageTableCard from '@/components/business/PageTableCard.vue'
import { useTablePagination } from '@/composables/web/useTablePagination'
import { fenToYuan, useAdminDataStore } from '@/store/modules/adminData'
import type { ElderArchiveRow } from '@/types/admin'

const store = useAdminDataStore()

const query = reactive({
  keyword: '',
  level: '',
})

const filtered = computed(() =>
  store.elderArchives.filter((e) => {
    if (query.level && e.level !== query.level) return false
    if (query.keyword.trim()) {
      const kw = query.keyword.trim()
      if (!e.name.includes(kw) && !e.room.includes(kw) && !e.careNo.includes(kw)) return false
    }
    return true
  }),
)

const { page, pageSize, total, list, resetPage } = useTablePagination(filtered, 8)

const kpis = computed<KpiItem[]>(() => [
  { label: '在册长者档案', value: `${store.elderArchives.length} 人`, sub: '已建立能力评估与联系人', icon: 'elder' },
  { label: 'C级重点照护长者', value: `${store.elderArchives.filter((e) => e.level === 'C').length} 人`, sub: '高风险项目强双确认', icon: 'warn', tone: 'danger' },
  { label: '政府补贴月度总额', value: `¥${fenToYuan(store.elderArchives.reduce((s, e) => s + e.monthlySubsidy, 0))}`, sub: '财政按人定额拨付', icon: 'wallet', tone: 'primary' },
  { label: '本月已核销补贴', value: `¥${fenToYuan(store.elderArchives.reduce((s, e) => s + e.usedSubsidy, 0))}`, sub: '可用于助餐/助洁/助浴', icon: 'check', tone: 'info' },
])

const detailVisible = ref(false)
const addVisible = ref(false)
const ruleVisible = ref(false)
const activeElder = ref<ElderArchiveRow | null>(null)

function openDetail(raw: unknown) {
  activeElder.value = raw as ElderArchiveRow
  detailVisible.value = true
}
const form = reactive({
  name: '',
  age: 75,
  gender: '男' as '男' | '女',
  room: '',
  level: 'B' as 'A' | 'B' | 'C',
  emergencyContact: '',
  emergencyPhone: '',
  monthlySubsidyYuan: 600,
})

function submitAdd() {
  if (!form.name.trim() || !form.room.trim()) {
    ElMessage.warning('请填写长者姓名与居住房号')
    return
  }
  const labelMap = {
    A: '自理关怀 · 能力评估A级',
    B: '中度照护 · 能力评估B级',
    C: '重点照护 · 能力评估C级',
  }
  store.addElderArchive({
    name: form.name.trim(),
    age: form.age,
    gender: form.gender,
    room: form.room.includes('荷香东苑') ? form.room.trim() : `荷香东苑 ${form.room.trim()}`,
    level: form.level,
    levelLabel: labelMap[form.level],
    healthTags: ['定期随访'],
    emergencyContact: form.emergencyContact.trim() || '家属联系人',
    emergencyPhone: form.emergencyPhone.trim() || '138****0000',
    monthlySubsidy: form.monthlySubsidyYuan * 100,
    authScope: ['助餐预约', '健康简报查看'],
  })
  addVisible.value = false
  form.name = ''
  form.room = ''
  ElMessage.success('已新建居家养老长者档案')
}

function resetSearch() {
  query.keyword = ''
  query.level = ''
  resetPage()
}
</script>

<template>
  <div class="flex h-full flex-col gap-4 overflow-hidden">
    <KpiStrip :items="kpis" :cols="4" />

    <NoticeBanner
      type="info"
      title="隐私与代办授权合规提示"
      text="长者健康体征与补贴使用明细仅对本人及授权范围内的紧急联系人开放；家属可在小程序端实时查看授权边界并撤回委托。"
    />

    <PageSearchCard title="养老档案检索" @search="resetPage" @reset="resetSearch">
      <el-form :inline="true" :model="query" class="flex flex-wrap items-center">
        <el-form-item label="关键词">
          <el-input v-model="query.keyword" placeholder="姓名 / 房号 / 服务编号" clearable style="width: 190px" />
        </el-form-item>
        <el-form-item label="评估等级">
          <el-select v-model="query.level" placeholder="全部等级" clearable style="width: 130px">
            <el-option label="A级自理关怀" value="A" />
            <el-option label="B级中度照护" value="B" />
            <el-option label="C级重点照护" value="C" />
          </el-select>
        </el-form-item>
      </el-form>
    </PageSearchCard>

    <PageTableCard
      v-model:page="page"
      v-model:page-size="pageSize"
      title="居家养老长者档案台账"
      :total="total"
    >
      <template #actions>
        <el-button @click="ruleVisible = true">分级与补贴口径</el-button>
        <el-button @click="ElMessage.success('已导入街道民政月度政府购买补贴名单')">导入补贴名单</el-button>
        <el-button type="primary" @click="addVisible = true">新建档案</el-button>
      </template>

      <el-table :data="list" height="100%" border>
        <el-table-column prop="careNo" label="服务档案号" width="120">
          <template #default="{ row }"><span class="tabular font-medium">{{ row.careNo }}</span></template>
        </el-table-column>
        <el-table-column label="长者信息" width="130">
          <template #default="{ row }">
            <span class="font-medium text-[#111827]">{{ row.name }}</span>
            <span class="tabular ml-1.5 text-xs text-[#6b7280]">{{ row.age }}岁·{{ row.gender }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="room" label="居住房号" min-width="175" />
        <el-table-column label="能力等级" width="175">
          <template #default="{ row }">
            <el-tag :type="row.level === 'C' ? 'danger' : row.level === 'B' ? 'warning' : 'success'" size="small">
              {{ row.levelLabel }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="紧急联系人" min-width="150">
          <template #default="{ row }">{{ row.emergencyContact }} · {{ row.emergencyPhone }}</template>
        </el-table-column>
        <el-table-column label="月度补贴进度" width="165">
          <template #default="{ row }">
            <div class="tabular text-xs">
              已用 ¥{{ fenToYuan(row.usedSubsidy) }} / ¥{{ fenToYuan(row.monthlySubsidy) }}
            </div>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="110" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">档案详情</el-button>
          </template>
        </el-table-column>
      </el-table>
    </PageTableCard>

    <el-dialog v-model="ruleVisible" title="照护分级标准与补贴结算口径" width="600px">
      <div class="space-y-4 text-[13px] text-[#4b5563]">
        <div class="space-y-1.5 rounded-md border border-[#eef0f3] bg-[#fafafb] p-3.5">
          <div class="font-semibold text-[#111827]">A / B / C 照护能力分级标准</div>
          <div>• <strong class="text-[#111827]">A级自理关怀</strong>：日常行动自如，侧重助餐补贴与定期血压血糖监测。</div>
          <div>• <strong class="text-[#111827]">B级中度照护</strong>：高龄/慢性病需定期助洁、陪诊与慢病异常随访。</div>
          <div>• <strong class="text-[#111827]">C级重点照护</strong>：失能/高龄独居，助浴等高风险服务须同性持证派单并双确认。</div>
        </div>
        <div class="rounded-md border border-[#eef0f3] bg-[#fafafb] p-3.5">
          <div class="mb-1 font-semibold text-[#111827]">政府养老补贴抵扣与结算口径</div>
          <div>每月 1 日自动重置当月政府补贴额度，当月结余不跨月结转；单笔服务最高抵扣 50 元，须在老人或紧急联系人确认服务完成后方可核销拨付。</div>
        </div>
      </div>
    </el-dialog>

    <el-dialog v-model="detailVisible" title="长者评估档案与家属授权范围" width="480px">
      <div v-if="activeElder" class="space-y-3 text-[13px]">
        <div class="rounded bg-[#fafafb] p-3.5">
          <div class="font-semibold text-[#111827]">{{ activeElder.name }}（{{ activeElder.careNo }}）</div>
          <div class="mt-1 text-xs text-[#6b7280]">{{ activeElder.room }} · {{ activeElder.levelLabel }}</div>
        </div>
        <div>
          <div class="mb-1.5 text-xs font-semibold text-[#4b5563]">健康标签</div>
          <div class="flex flex-wrap gap-1.5">
            <el-tag v-for="t in activeElder.healthTags" :key="t" size="small">{{ t }}</el-tag>
          </div>
        </div>
        <div>
          <div class="mb-1.5 text-xs font-semibold text-[#4b5563]">已授权代办范围</div>
          <div class="flex flex-wrap gap-1.5">
            <el-tag v-for="a in activeElder.authScope" :key="a" type="success" size="small">{{ a }}</el-tag>
          </div>
        </div>
      </div>
    </el-dialog>

    <el-dialog v-model="addVisible" title="新建居家养老档案" width="480px">
      <el-form :model="form" label-width="96px">
        <el-form-item label="长者姓名"><el-input v-model="form.name" /></el-form-item>
        <el-form-item label="年龄 / 性别">
          <div class="flex items-center gap-3">
            <el-input-number v-model="form.age" :min="55" :max="110" />
            <el-radio-group v-model="form.gender"><el-radio value="男">男</el-radio><el-radio value="女">女</el-radio></el-radio-group>
          </div>
        </el-form-item>
        <el-form-item label="居住房号"><el-input v-model="form.room" placeholder="如：3栋2单元501室" /></el-form-item>
        <el-form-item label="能力等级">
          <el-select v-model="form.level" class="w-full">
            <el-option label="A级 自理关怀" value="A" />
            <el-option label="B级 中度照护" value="B" />
            <el-option label="C级 重点照护" value="C" />
          </el-select>
        </el-form-item>
        <el-form-item label="月补贴(元)"><el-input-number v-model="form.monthlySubsidyYuan" :min="0" :step="100" /></el-form-item>
        <el-form-item label="紧急联系人"><el-input v-model="form.emergencyContact" placeholder="姓名（关系）" /></el-form-item>
        <el-form-item label="联系电话"><el-input v-model="form.emergencyPhone" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="addVisible = false">取消</el-button>
        <el-button type="primary" @click="submitAdd">确认建档</el-button>
      </template>
    </el-dialog>
  </div>
</template>
