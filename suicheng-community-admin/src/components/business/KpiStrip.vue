<script setup lang="ts">
import AppIcon from '@/components/common/AppIcon.vue'

export interface KpiItem {
  label: string
  value: string | number
  sub?: string
  icon?: string
  tone?: 'default' | 'primary' | 'warning' | 'danger' | 'info'
}

withDefaults(
  defineProps<{
    items: KpiItem[]
    cols?: 3 | 4 | 5
  }>(),
  {
    cols: 4,
  },
)

const toneClass: Record<NonNullable<KpiItem['tone']>, string> = {
  default: 'text-[#111827]',
  primary: 'text-[#0e8a5f]',
  warning: 'text-[#d97706]',
  danger: 'text-[#dc2626]',
  info: 'text-[#1d4ed8]',
}

const iconBgClass: Record<NonNullable<KpiItem['tone']>, string> = {
  default: 'bg-[#f3f4f6] text-[#4b5563]',
  primary: 'bg-[#eef8f4] text-[#0e8a5f]',
  warning: 'bg-[#fef3c7] text-[#d97706]',
  danger: 'bg-[#fee2e2] text-[#dc2626]',
  info: 'bg-[#eff6ff] text-[#1d4ed8]',
}
</script>

<template>
  <div
    class="grid gap-3.5"
    :class="{
      'grid-cols-1 sm:grid-cols-3': cols === 3,
      'grid-cols-1 sm:grid-cols-2 lg:grid-cols-4': cols === 4,
      'grid-cols-2 sm:grid-cols-3 lg:grid-cols-5': cols === 5,
    }"
  >
    <div
      v-for="(item, idx) in items"
      :key="idx"
      class="rounded-lg border border-[#e5e7eb] bg-white px-4 py-3.5"
    >
      <div class="flex items-center justify-between">
        <span class="text-xs font-medium text-[#6b7280]">{{ item.label }}</span>
        <span
          v-if="item.icon"
          class="flex h-7 w-7 items-center justify-center rounded-md"
          :class="iconBgClass[item.tone || 'default']"
        >
          <AppIcon :name="item.icon" :size="14" />
        </span>
      </div>
      <div class="tabular mt-1.5 text-[22px] leading-tight font-semibold" :class="toneClass[item.tone || 'default']">
        {{ item.value }}
      </div>
      <div v-if="item.sub" class="mt-1 truncate text-[12px] text-[#8c959f]">
        {{ item.sub }}
      </div>
    </div>
  </div>
</template>
