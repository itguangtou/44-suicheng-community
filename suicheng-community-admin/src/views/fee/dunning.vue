<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import NoticeBanner from '@/components/business/NoticeBanner.vue'
import PageSearchCard from '@/components/business/PageSearchCard.vue'
import PageTableCard from '@/components/business/PageTableCard.vue'
import { useTablePagination } from '@/composables/web/useTablePagination'
import { fenToYuan, useAdminDataStore } from '@/store/modules/adminData'
import type { DunningTask } from '@/types/admin'

const store = useAdminDataStore()

const query = reactive({
  keyword: '',
  level: '' as '' | '1' | '2' | '3',
})

const filtered = computed(() =>
  store.dunningTasks.filter((d) => {
    if (query.level && String(d.level) !== query.level) return false
    if (query.keyword.trim()) {
      const kw = query.keyword.trim()
      if (!d.room.includes(kw) && !d.ownerName.includes(kw) && !d.steward.includes(kw)) return false
    }
    return true
  }),
)

const { page, pageSize, total, list, resetPage } = useTablePagination(filtered, 8)

const selectedIds = ref<string[]>([])
const logVisible = ref(false)
const stewardVisible = ref(false)
const activeTask = ref<DunningTask | null>(null)
const logForm = reactive({
  channel: '电话沟通',
  note: '',
})

const LEVEL_TEXT: Record<1 | 2 | 3, string> = {
  1: '一级 · 温和提醒',
  2: '二级 · 管家上门',
  3: '三级 · 书面函告',
}

function onSelectChange(rows: DunningTask[]) {
  selectedIds.value = rows.map((r) => r.id)
}

function batchRemind() {
  if (!selectedIds.value.length) {
    ElMessage.warning('请先勾选需要催缴的住户')
    return
  }
  selectedIds.value.forEach((id) => store.addDunningLog(id, '微信+短信', '批量推送当期欠费缴费通知'))
  ElMessage.success(`已向 ${selectedIds.value.length} 户发送规范催缴提醒`)
}

function openLogs(raw: unknown) {
  const row = raw as DunningTask
  activeTask.value = row
  logForm.note = ''
  logVisible.value = true
}

function addLog() {
  if (!activeTask.value || !logForm.note.trim()) {
    ElMessage.warning('请输入本次跟进结果说明')
    return
  }
  store.addDunningLog(activeTask.value.id, logForm.channel, logForm.note.trim())
  logForm.note = ''
  ElMessage.success('已记录催缴跟进台账')
}

function resetSearch() {
  query.keyword = ''
  query.level = ''
  resetPage()
}
</script>

<template>
  <div class="flex h-full flex-col gap-4 overflow-hidden">
    <NoticeBanner
      type="warning"
      title="规范催缴警示"
      text="严禁以断水、断电、停用门禁梯控等违规手段变相催缴物业费；应严格按逾期天数执行「一级线上提醒 → 二级管家拜访 → 三级书面函告」分级跟进并全程留痕。"
    />

    <PageSearchCard title="欠费分级查询" @search="resetPage" @reset="resetSearch">
      <el-form :inline="true" :model="query" class="flex flex-wrap items-center">
        <el-form-item label="关键词">
          <el-input v-model="query.keyword" placeholder="房号 / 业主 / 责任管家" clearable style="width: 190px" />
        </el-form-item>
        <el-form-item label="逾期等级">
          <el-radio-group v-model="query.level" @change="resetPage">
            <el-radio-button value="">全部等级</el-radio-button>
            <el-radio-button value="1">一级提醒(&le;30天)</el-radio-button>
            <el-radio-button value="2">二级上门(31-60天)</el-radio-button>
            <el-radio-button value="3">三级函告(&gt;60天)</el-radio-button>
          </el-radio-group>
        </el-form-item>
      </el-form>
    </PageSearchCard>

    <PageTableCard
      v-model:page="page"
      v-model:page-size="pageSize"
      title="逾期欠费催缴与跟进列表"
      :total="total"
    >
      <template #actions>
        <el-button @click="stewardVisible = true">管家跟进分工</el-button>
        <el-button type="primary" @click="batchRemind">一键批量催缴</el-button>
      </template>

      <el-table :data="list" height="100%" border @selection-change="onSelectChange">
        <el-table-column type="selection" width="46" align="center" />
        <el-table-column prop="room" label="欠费房号" min-width="150" />
        <el-table-column prop="ownerName" label="业主" width="90" />
        <el-table-column label="欠费总额" width="104" align="right">
          <template #default="{ row }">
            <span class="tabular font-semibold text-[#dc2626]">¥{{ fenToYuan(row.amount) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="逾期天数" width="94" align="center">
          <template #default="{ row }">
            <span class="tabular font-medium">{{ row.overdueDays }} 天</span>
          </template>
        </el-table-column>
        <el-table-column label="自动分级" width="132" align="center">
          <template #default="{ row }">
            <el-tag v-if="row.level === 1" type="info" size="small">{{ LEVEL_TEXT[1] }}</el-tag>
            <el-tag v-else-if="row.level === 2" type="warning" size="small">{{ LEVEL_TEXT[2] }}</el-tag>
            <el-tag v-else type="danger" size="small">{{ LEVEL_TEXT[3] }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="steward" label="责任管家" width="96" align="center" />
        <el-table-column prop="lastAction" label="最近跟进动作" min-width="200" show-overflow-tooltip />
        <el-table-column label="操作" width="130" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="openLogs(row)">跟进记录</el-button>
          </template>
        </el-table-column>
      </el-table>
    </PageTableCard>

    <el-dialog v-model="stewardVisible" title="网格管家催缴跟进任务分工" width="560px">
      <div class="space-y-2.5 text-xs">
        <div class="rounded-md border border-[#eef0f3] bg-[#fafafb] p-3.5">
          <div class="font-semibold text-[#111827]">张管家（1-2栋网格）</div>
          <div class="mt-1 text-[#6b7280]">负责三级逾期 1 户跟进，本周需寄送/送达书面提示函</div>
        </div>
        <div class="rounded-md border border-[#eef0f3] bg-[#fafafb] p-3.5">
          <div class="font-semibold text-[#111827]">王管家（3-4栋网格）</div>
          <div class="mt-1 text-[#6b7280]">负责二级逾期 1 户上门对账，已约定周五复核</div>
        </div>
        <div class="rounded-md border border-[#eef0f3] bg-[#fafafb] p-3.5">
          <div class="font-semibold text-[#111827]">李管家（5-6栋网格）</div>
          <div class="mt-1 text-[#6b7280]">负责一级提醒 2 户，已微信推送电子账单链接</div>
        </div>
      </div>
    </el-dialog>

    <el-dialog v-model="logVisible" title="催缴跟进台账与新增记录" width="560px">
      <div v-if="activeTask" class="space-y-4">
        <div class="rounded-md border border-[#eef0f3] bg-[#fafafb] p-3 text-xs text-[#4b5563]">
          {{ activeTask.room }} · {{ activeTask.ownerName }}（{{ activeTask.phone }}）· 欠费
          <span class="tabular font-semibold text-[#dc2626]">¥{{ fenToYuan(activeTask.amount) }}</span>
        </div>

        <el-form :inline="true" class="flex items-center">
          <el-form-item label="方式">
            <el-select v-model="logForm.channel" style="width: 118px">
              <el-option label="电话沟通" value="电话沟通" />
              <el-option label="上门拜访" value="上门拜访" />
              <el-option label="微信+短信" value="微信+短信" />
              <el-option label="书面函告" value="书面函告" />
            </el-select>
          </el-form-item>
          <el-form-item class="flex-1">
            <el-input v-model="logForm.note" placeholder="记录沟通反馈或承诺缴费时间" />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" @click="addLog">记一笔</el-button>
          </el-form-item>
        </el-form>

        <el-table :data="activeTask.logs" size="small" border max-height="220">
          <el-table-column prop="time" label="时间" width="136" />
          <el-table-column prop="channel" label="渠道" width="90" />
          <el-table-column prop="note" label="跟进说明" />
          <el-table-column prop="operator" label="操作人" width="84" />
        </el-table>
      </div>
    </el-dialog>
  </div>
</template>
