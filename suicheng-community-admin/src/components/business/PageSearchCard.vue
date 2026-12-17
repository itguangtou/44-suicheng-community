<script setup lang="ts">
import AppIcon from '@/components/common/AppIcon.vue'

withDefaults(
  defineProps<{
    title?: string
    icon?: string
    showActions?: boolean
  }>(),
  {
    title: '条件检索',
    icon: 'search',
    showActions: true,
  },
)

const emit = defineEmits<{
  search: []
  reset: []
}>()
</script>

<template>
  <section class="rounded-lg border border-[#e5e7eb] bg-white">
    <!-- 搜索区域 Head：放置标题 -->
    <div class="flex items-center justify-between border-b border-[#eef0f3] px-5 py-3">
      <div class="flex items-center gap-2 text-[14px] font-semibold text-[#111827]">
        <AppIcon :name="icon" :size="15" class="text-[#0e8a5f]" />
        <span>{{ title }}</span>
      </div>
      <div class="flex items-center gap-2 text-xs text-[#6b7280]">
        <slot name="head-extra" />
      </div>
    </div>

    <!-- 搜索区域 Body：条件表单 + 查询/重置 -->
    <div class="px-5 pt-4 pb-1">
      <div class="flex flex-wrap items-start justify-between gap-x-4 gap-y-1">
        <div class="min-w-0 flex-1">
          <slot />
        </div>
        <div v-if="showActions" class="mb-3 flex shrink-0 items-center gap-2">
          <el-button type="primary" @click="emit('search')">查询</el-button>
          <el-button @click="emit('reset')">重置</el-button>
        </div>
      </div>
    </div>
  </section>
</template>
