<script setup lang="ts">
import { changeDemo, demoEnabled, exitDemo } from '@/api/modules/demo'
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Expand, Fold, ArrowDown } from '@element-plus/icons-vue'
import AppIcon from '@/components/common/AppIcon.vue'
import { useMerchantTodos } from '@/store/modules/merchantTodos'
import { useAdminDataStore } from '@/store/modules/adminData'
import { useAppStore } from '@/store/modules/app'
import { useUserStore } from '@/store/modules/user'

const route = useRoute()
const router = useRouter()
const appStore = useAppStore()
const userStore = useUserStore()
const adminData = useAdminDataStore()

const communities = ['荷香东苑', '绥城锦园', '翠微华庭']

const merchantTodos = useMerchantTodos()
const totalTodos = computed(() => {
  const b = adminData.badges
  return b.verify + b.repairs + merchantTodos.count + b.orders + b.elderHealth
})

function onCommand(cmd: string) {
  if (cmd === 'settings') {
    router.push('/system/settings')
  } else if (cmd === 'reset') {
    ElMessageBox.confirm('重置后所有审核、催缴、工单与配置将恢复到初始演示数据，是否继续？', '重置演示数据', {
      type: 'warning',
    })
      .then(() => {
        adminData.resetDemoData()
        ElMessage.success('已恢复初始演示数据')
      })
      .catch(() => {})
  } else if (cmd === 'logout') {
    if (demoEnabled) { void exitDemo(); return }
    userStore.logout()
    ElMessage.success('已退出登录')
    router.replace('/login')
  }
}
</script>

<template>
  <header class="flex h-[56px] shrink-0 items-center justify-between border-b border-[#eaecf0] bg-white px-5">
    <!-- 左侧：折叠 + 面包屑 -->
    <div class="flex items-center gap-3">
      <button
        type="button"
        class="flex h-8 w-8 cursor-pointer items-center justify-center rounded-md border border-[#eef0f3] text-[#4b5563] hover:bg-[#f7f8fa] hover:text-[#111827]"
        @click="appStore.toggleSidebar()"
      >
        <el-icon :size="16">
          <Expand v-if="appStore.sidebarCollapsed" />
          <Fold v-else />
        </el-icon>
      </button>

      <div class="flex items-center gap-1.5 text-[13px]">
        <span v-if="route.meta.group" class="text-[#8c959f]">{{ route.meta.group }}</span>
        <span v-if="route.meta.group" class="text-[#d1d5db]">/</span>
        <span class="font-semibold text-[#111827]">{{ route.meta.title || '运营总览' }}</span>
      </div>
    </div>

    <!-- 右侧：小区切换 + 待办快捷 + 当前用户 -->
    <div class="flex items-center gap-3">
      <template v-if="demoEnabled && userStore.demo">
        <span class="text-xs text-emerald-800">{{ userStore.demo.label }} · {{ userStore.demo.batch }} · {{ appStore.communityName }} · 模拟支付</span>
        <el-select class="demo-switch" style="width:124px" :model-value="userStore.demo.role" @change="changeDemo">
          <el-option v-for="choice in userStore.demo.choices" :key="choice.key" :value="choice.key" :label="choice.label" />
        </el-select>
      </template>
      <el-select
        v-else
        :model-value="appStore.communityName"
        size="small"
        style="width: 132px"
        @change="(val: string) => appStore.setCommunityName(val)"
      >
        <el-option v-for="c in communities" :key="c" :label="c" :value="c" />
      </el-select>

      <button
        type="button"
        class="flex cursor-pointer items-center gap-1.5 rounded-md border border-[#e5e7eb] bg-[#fafafb] px-2.5 py-1 text-xs text-[#374151] hover:border-[#0e8a5f] hover:text-[#0e8a5f]"
        @click="router.push('/house/verify')"
      >
        <AppIcon name="bell" :size="13" />
        <span>待办 {{ totalTodos }}</span>
      </button>

      <el-dropdown trigger="click" @command="onCommand">
        <div class="flex cursor-pointer items-center gap-2 rounded-md border border-transparent px-2 py-1 hover:bg-[#f7f8fa]">
          <div class="flex h-7 w-7 items-center justify-center rounded-full bg-[#eef8f4] text-xs font-semibold text-[#0e8a5f]">
            {{ (userStore.userInfo?.name || '管').slice(0, 1) }}
          </div>
          <div class="hidden leading-tight sm:block">
            <div class="text-[12.5px] font-medium text-[#111827]">{{ userStore.userInfo?.name || '陈经理' }}</div>
            <div class="text-[10.5px] text-[#8c959f]">{{ userStore.userInfo?.roleLabel || '物业经理' }}</div>
          </div>
          <el-icon :size="12" class="text-[#8c959f]"><ArrowDown /></el-icon>
        </div>
        <template #dropdown>
          <el-dropdown-menu>
            <el-dropdown-item command="settings">账号与权限管理</el-dropdown-item>
            <el-dropdown-item v-if="demoEnabled" @click="exitDemo(true)">退出并管理测试账号</el-dropdown-item>
            <el-dropdown-item v-else command="reset">重置本地演示数据</el-dropdown-item>
            <el-dropdown-item divided command="logout">退出登录</el-dropdown-item>
          </el-dropdown-menu>
        </template>
      </el-dropdown>
    </div>
  </header>
</template>
