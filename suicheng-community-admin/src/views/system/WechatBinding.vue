<script setup lang="ts">
import { ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { http } from '@/utils/http'
import type { SysUserVo } from '@/api/modules/auth'
import AppIcon from '@/components/common/AppIcon.vue'

interface Candidate { id: string; nickname: string; name: string; phone: string; bound: boolean }
const emit = defineEmits(['changed'])
const visible = ref(false)
const busy = ref(false)
const staff = ref<SysUserVo>()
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

function open(raw: unknown) {
  if (busy.value) return
  reset()
  staff.value = raw as SysUserVo
  keyword.value = ''
  visible.value = true
}

async function search(current = 1) {
  if (!keyword.value.trim() || busy.value) return
  reset()
  const request = sequence
  busy.value = true
  try {
    const data = await http.get<{ records: Candidate[]; total: number }>('/sys/user/wechat/search', {
      keyword: keyword.value.trim(), page: current,
    })
    if (request !== sequence) return
    searched.value = true
    page.value = current
    rows.value = data.records
    total.value = Number(data.total)
  } finally { busy.value = false }
}

async function bind() {
  const employee = staff.value
  const user = selected.value
  if (!employee || !user || user.bound || busy.value) return
  busy.value = true
  try {
    await http.post('/sys/user/' + employee.id + '/wechat/' + user.id)
    ElMessage.success('已绑定微信，员工可在小程序「我的」切换身份')
    visible.value = false
    emit('changed')
  } finally { busy.value = false }
}

async function unbind(raw: unknown) {
  const row = raw as SysUserVo
  if (!await ElMessageBox.confirm('解除「' + row.realName + '」与「' + row.wechatLabel +
    '」的绑定？该微信将失去本小区物业权限，个人服务不受影响。', '解绑微信',
    { type: 'warning', confirmButtonText: '确认解绑' }).catch(() => false)) return
  await http.post('/sys/user/' + row.id + '/unbind/' + row.bindingId)
  ElMessage.success('已解绑微信')
  emit('changed')
}
function selectRow(raw: unknown) {
  const row = raw as Candidate
  if (!row || row.bound || busy.value) return
  selected.value = row
}

defineExpose({ open, unbind })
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
    <!-- 顶部：员工账号 ⇄ 待绑定微信 关系预览 -->
    <div class="mb-5 grid grid-cols-[1fr_auto_1fr] items-center gap-3">
      <div class="min-w-0 rounded-lg border border-[#e5e7eb] bg-[#f8fafb] px-4 py-3">
        <div class="text-[11px] font-medium text-[#6b7280]">员工账号</div>
        <div class="mt-1 truncate text-[14px] font-semibold text-[#111827]">
          {{ staff?.realName || '—' }}
        </div>
        <div class="mt-0.5 truncate text-xs text-[#6b7280]">
          {{ staff?.username }} · {{ staff?.roleLabel }}
        </div>
      </div>

      <div
        class="flex h-7 w-7 shrink-0 items-center justify-center rounded-full border text-xs transition-colors"
        :class="selected ? 'border-[#80c7ae] bg-[#eef8f4] text-[#0e8a5f]' : 'border-[#e5e7eb] bg-white text-[#9ca3af]'"
      >
        ⇄
      </div>

      <div
        v-if="selected"
        class="min-w-0 rounded-lg border border-[#80c7ae] bg-[#eef8f4] px-4 py-3"
      >
        <div class="text-[11px] font-medium text-[#0e8a5f]">待绑定微信</div>
        <div class="mt-1 truncate text-[14px] font-semibold text-[#111827]">
          {{ selected.nickname || '未设置昵称' }}<span v-if="selected.name" class="ml-1 text-xs font-normal text-[#4b5563]">({{ selected.name }})</span>
        </div>
        <div class="tabular mt-0.5 truncate text-xs text-[#4b5563]">
          {{ selected.phone || '未绑定手机号' }}
        </div>
      </div>
      <div
        v-else
        class="flex min-h-[78px] flex-col items-center justify-center rounded-lg border border-dashed border-[#d1d5db] bg-[#fafafb] px-3 py-3 text-center"
      >
        <div class="text-[11px] font-medium text-[#9ca3af]">待绑定微信</div>
        <div class="mt-1 text-xs text-[#6b7280]">请在下方选择微信用户</div>
      </div>
    </div>

    <!-- 中部：搜索栏 -->
    <div class="mb-3 flex items-center gap-2.5">
      <el-input
        v-model="keyword"
        clearable
        maxlength="64"
        placeholder="输入手机号、姓名或微信昵称搜索"
        @input="reset"
        @keyup.enter="search()"
      >
        <template #prefix>
          <AppIcon name="search" :size="14" class="text-[#9ca3af]" />
        </template>
      </el-input>
      <el-button type="primary" :disabled="!keyword.trim() || busy" @click="search()">搜索</el-button>
    </div>

    <!-- 候选列表头 -->
    <div class="mb-2 flex items-center justify-between text-xs text-[#6b7280]">
      <span>搜索结果<span v-if="searched" class="ml-1 text-[#9ca3af]">(共 {{ total }} 人)</span></span>
    </div>

    <!-- 简洁候选卡片列表 -->
    <div v-loading="busy" class="max-h-[260px] min-h-[120px] overflow-y-auto rounded-lg border border-[#e5e7eb] bg-white">
      <template v-if="rows.length > 0">
        <div
          v-for="row in rows"
          :key="row.id"
          class="flex items-center justify-between gap-4 border-b border-[#eef0f3] px-4 py-3 transition-colors last:border-b-0"
          :class="
            row.bound
              ? 'cursor-not-allowed bg-[#fafafb] opacity-60'
              : selected?.id === row.id
                ? 'cursor-pointer bg-[#eef8f4]'
                : 'cursor-pointer hover:bg-[#f8fafb]'
          "
          @click="selectRow(row)"
        >
          <div class="flex min-w-0 flex-1 items-center gap-3">
            <span
              class="flex h-4 w-4 shrink-0 items-center justify-center rounded-full border transition-colors"
              :class="
                selected?.id === row.id
                  ? 'border-[#0e8a5f] bg-[#0e8a5f]'
                  : 'border-[#d1d5db] bg-white'
              "
            >
              <span v-if="selected?.id === row.id" class="h-1.5 w-1.5 rounded-full bg-white" />
            </span>
            <div class="min-w-0 truncate text-[13px]">
              <span class="font-medium text-[#111827]">{{ row.nickname || '未设置昵称' }}</span>
              <span v-if="row.name" class="ml-1.5 text-[#6b7280]">({{ row.name }})</span>
            </div>
          </div>

          <span class="tabular w-[112px] shrink-0 text-center text-[13px] text-[#374151]">
            {{ row.phone || '—' }}
          </span>

          <el-tag :type="row.bound ? 'info' : 'success'" size="small" effect="light" class="shrink-0">
            {{ row.bound ? '已绑定' : '可绑定' }}
          </el-tag>
        </div>
      </template>

      <div v-else class="flex h-[120px] items-center justify-center px-4 text-center text-[13px] text-[#9ca3af]">
        {{ searched ? '未找到匹配用户，请确认员工已登录本小区小程序' : '输入手机号、姓名或微信昵称后点击搜索' }}
      </div>
    </div>

    <div v-if="total > 8" class="mt-3 flex justify-end">
      <el-pagination
        :current-page="page"
        :page-size="8"
        :total="total"
        background
        layout="total, prev, pager, next"
        @current-change="search"
      />
    </div>

    <template #footer>
      <el-button :disabled="busy" @click="visible = false">取消</el-button>
      <el-button type="primary" :disabled="!selected || busy" @click="bind">确认绑定</el-button>
    </template>
  </el-dialog>
</template>
