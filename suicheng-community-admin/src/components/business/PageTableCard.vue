<script setup lang="ts">
import AppIcon from '@/components/common/AppIcon.vue'

withDefaults(
  defineProps<{
    title: string
    icon?: string
    subtitle?: string
    total?: number
    page?: number
    pageSizes?: number[]
    pageSize?: number
    showPagination?: boolean
  }>(),
  {
    icon: 'list',
    subtitle: '',
    total: 0,
    page: 1,
    pageSize: 8,
    pageSizes: () => [8, 12, 20, 50],
    showPagination: true,
  },
)

const emit = defineEmits<{
  'update:page': [val: number]
  'update:pageSize': [val: number]
}>()

function onCurrentChange(val: number) {
  emit('update:page', val)
}

function onSizeChange(val: number) {
  emit('update:pageSize', val)
  emit('update:page', 1)
}
</script>

<template>
  <section class="flex min-h-[260px] flex-1 flex-col overflow-hidden rounded-lg border border-[#e5e7eb] bg-white">
    <!-- 列表区域 Head：放置标题和操作按钮 -->
    <div class="flex shrink-0 flex-wrap items-center justify-between gap-3 border-b border-[#eef0f3] px-5 py-2.5">
      <div class="flex items-center gap-2.5">
        <AppIcon :name="icon" :size="15" class="text-[#0e8a5f]" />
        <span class="text-[14px] font-semibold text-[#111827]">{{ title }}</span>
        <span
          v-if="showPagination"
          class="tabular rounded bg-[#f3f4f6] px-2 py-0.5 text-[11px] font-medium text-[#4b5563]"
        >
          共 {{ total }} 条
        </span>
        <span v-if="subtitle" class="text-xs text-[#6b7280]">{{ subtitle }}</span>
      </div>
      <div class="flex flex-wrap items-center gap-2">
        <slot name="actions" />
      </div>
    </div>

    <!-- 列表区域 Body：固定外框 + 仅内部表格滚动 + 底部固定分页 -->
    <div class="flex min-h-0 flex-1 flex-col px-5 pt-3.5 pb-3">
      <div v-if="$slots.toolbar" class="mb-3 shrink-0">
        <slot name="toolbar" />
      </div>

      <div class="relative min-h-0 flex-1 overflow-hidden">
        <div class="absolute inset-0">
          <slot />
        </div>
      </div>

      <div v-if="showPagination && total > 0" class="mt-3 flex shrink-0 items-center justify-end border-t border-[#f3f4f6] pt-2.5">
        <el-pagination
          :current-page="page"
          :page-size="pageSize"
          :page-sizes="pageSizes"
          :total="total"
          background
          layout="total, sizes, prev, pager, next, jumper"
          @current-change="onCurrentChange"
          @size-change="onSizeChange"
        />
      </div>
    </div>
  </section>
</template>
