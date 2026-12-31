<script setup lang="ts">
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import { http } from '@/utils/http'
import AppIcon from '@/components/common/AppIcon.vue'

interface Candidate {
  id: string
  nickname: string
  name: string
  phone: string
  bound: boolean
}

export interface BindTarget {
  targetLabel: string
  targetTitle: string
  targetSubtitle: string
  searchUrl: string
  bindUrl: string
  successText: string
}

const emit = defineEmits(['changed'])
const visible = ref(false)
const busy = ref(false)
const target = ref<BindTarget>()
const keyword = ref('')
const rows = ref<Candidate[]>([])
const page = ref(1)
const total = ref(0)
const selected = ref<Candidate>()
const searched = ref(false)
let sequence = 0

function reset() {
  sequence++
  selected.value = undefined
  rows.value = []
  total.value = 0
  searched.value = false
}

function open(cfg: BindTarget) {
  if (busy.value) return
  reset()
  target.value = cfg
  keyword.value = ''
  visible.value = true
}

async function search(current = 1) {
  if (!keyword.value.trim() || busy.value || !target.value) return
  reset()
  const request = sequence
  busy.value = true
  try {
    const data = await http.get<{ records: Candidate[]; total: number }>(target.value.searchUrl, {
      keyword: keyword.value.trim(),
      page: current,
    })
    if (request !== sequence) return
    searched.value = true
    page.value = current
    rows.value = data.records || []
    total.value = Number(data.total || 0)
  } finally {
    busy.value = false
  }
}

async function bind() {
  const cfg = target.value
  const user = selected.value
  if (!cfg || !user || user.bound || busy.value) return
  busy.value = true
  try {
    await http.put(`${cfg.bindUrl}/${user.id}`)
    ElMessage.success(cfg.successText)
    visible.value = false
    emit('changed')
  } finally {
    busy.value = false
  }
}

function selectRow(row: Candidate) {
  if (!row || row.bound || busy.value) return
  selected.value = row
}

defineExpose({ open })
</script>

<template>
  <el-dialog
    v-model="visible"
    title="绑定微信"
    width="620px"
    align-center
    :close-on-click-modal="false"
    :show-close="!busy"
    :close-on-press-escape="!busy"
  >
    <div class="mb-5 grid grid-cols-[1fr_auto_1fr] items-center gap-3">
      <div class="min-w-0 rounded-lg border border-[#e5e7eb] bg-[#f8fafb] px-4 py-3">
        <div class="text-[11px] font-medium text-[#6b7280]">{{ target?.targetLabel || '绑定对象' }}</div>
        <div class="mt-1 truncate text-[14px] font-semibold text-[#111827]">
          {{ target?.targetTitle || '—' }}
        </div>
        <div class="mt-0.5 truncate text-xs text-[#6b7280]">
          {{ target?.targetSubtitle || '—' }}
        </div>
      </div>

      <div
        class="flex h-7 w-7 shrink-0 items-center justify-center rounded-full border text-xs transition-colors"
        :class="selected ? 'border-[#80c7ae] bg-[#eef8f4] text-[#0e8a5f]' : 'border-[#e5e7eb] bg-white text-[#9ca3af]'"
      >
        ⇄
      </div>

      <div v-if="selected" class="min-w-0 rounded-lg border border-[#80c7ae] bg-[#eef8f4] px-4 py-3">
        <div class="text-[11px] font-medium text-[#0e8a5f]">待绑定微信</div>
        <div class="mt-1 truncate text-[14px] font-semibold text-[#111827]">
          {{ selected.nickname || '未设置昵称' }}<span v-if="selected.name" class="ml-1 text-xs font-normal text-[#4b5563]">({{ selected.name }})</span>
        </div>
        <div class="mt-0.5 truncate text-xs text-[#4b5563]">
          {{ selected.phone || '未登记手机号' }} · ID {{ selected.id }}
        </div>
      </div>
      <div v-else class="flex min-h-[76px] flex-col items-center justify-center rounded-lg border border-dashed border-[#d1d5db] bg-[#fafbfc] px-4 py-3 text-center">
        <div class="text-xs font-medium text-[#6b7280]">待绑定微信</div>
        <div class="mt-0.5 text-[11px] text-[#9ca3af]">请在下方搜索并选中用户</div>
      </div>
    </div>

    <div class="mb-3 flex gap-2">
      <el-input
        v-model="keyword"
        clearable
        placeholder="输入微信昵称、实名姓名或手机号搜索"
        @keyup.enter="search(1)"
      />
      <el-button type="primary" :loading="busy" :disabled="!keyword.trim()" @click="search(1)">
        搜索
      </el-button>
    </div>

    <div class="min-h-[196px] rounded-lg border border-[#eaecf0] bg-[#fafbfc] p-3">
      <div v-if="!searched" class="flex h-[170px] flex-col items-center justify-center text-center text-xs text-[#9ca3af]">
        <AppIcon name="users" :size="26" class="mb-2 opacity-50" />
        <div>输入微信昵称、实名姓名或手机号，快速检索本小区已注册的小程序用户</div>
      </div>

      <div v-else-if="rows.length === 0" class="flex h-[170px] flex-col items-center justify-center text-center text-xs text-[#9ca3af]">
        <div>未找到匹配的微信用户，请核对昵称、姓名或确认对方已登录小程序</div>
      </div>

      <div v-else class="flex max-h-[260px] flex-col gap-2 overflow-y-auto pr-0.5">
        <div
          v-for="row in rows"
          :key="row.id"
          class="flex items-center justify-between gap-3 rounded-lg border px-3.5 py-2.5 transition-all"
          :class="
            row.bound
              ? 'cursor-not-allowed border-[#eaecf0] bg-[#f3f4f6] opacity-60'
              : selected?.id === row.id
                ? 'cursor-pointer border-[#0e8a5f] bg-[#eef8f4]'
                : 'cursor-pointer border-[#e5e7eb] bg-white hover:border-[#80c7ae]'
          "
          @click="selectRow(row)"
        >
          <div class="flex min-w-0 items-center gap-3">
            <div
              class="flex h-8 w-8 shrink-0 items-center justify-center rounded-full text-xs font-semibold"
              :class="selected?.id === row.id ? 'bg-[#0e8a5f] text-white' : 'bg-[#eef2f6] text-[#4b5563]'"
            >
              {{ (row.nickname || row.name || '微').slice(0, 1) }}
            </div>
            <div class="min-w-0">
              <div class="flex items-center gap-1.5">
                <span class="truncate text-[13.5px] font-semibold text-[#111827]">{{ row.nickname || '未设置昵称' }}</span>
                <span v-if="row.name" class="shrink-0 text-xs text-[#6b7280]">({{ row.name }})</span>
              </div>
              <div class="mt-0.5 flex items-center gap-2 text-xs text-[#6b7280]">
                <span>{{ row.phone || '未登记手机号' }}</span>
                <span class="text-[#d1d5db]">|</span>
                <span class="tabular">ID {{ row.id }}</span>
              </div>
            </div>
          </div>

          <div class="shrink-0">
            <el-tag v-if="row.bound" type="info" size="small" effect="plain">已绑定同类人员</el-tag>
            <el-tag v-else-if="selected?.id === row.id" type="success" size="small" effect="dark">已选中</el-tag>
            <el-tag v-else type="success" size="small" effect="plain">可绑定</el-tag>
          </div>
        </div>
      </div>

      <div v-if="total > 8" class="mt-3 flex justify-end border-t border-[#eaecf0] pt-2.5">
        <el-pagination
          background
          small
          layout="total, prev, pager, next"
          :total="total"
          :page-size="8"
          :current-page="page"
          @current-change="search"
        />
      </div>
    </div>

    <template #footer>
      <el-button :disabled="busy" @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="busy" :disabled="!selected" @click="bind">确认绑定</el-button>
    </template>
  </el-dialog>
</template>
