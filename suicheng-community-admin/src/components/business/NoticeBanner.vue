<script setup lang="ts">
import AppIcon from '@/components/common/AppIcon.vue'

withDefaults(
  defineProps<{
    type?: 'info' | 'warning' | 'success'
    title?: string
    text: string
  }>(),
  {
    type: 'info',
    title: '',
  },
)

const styleMap = {
  info: {
    wrap: 'border-[#dbeafe] bg-[#f8fbff] text-[#1e3a8a]',
    icon: 'info',
    iconCls: 'text-[#1d4ed8]',
  },
  warning: {
    wrap: 'border-[#fde68a] bg-[#fffbeb] text-[#92400e]',
    icon: 'warn',
    iconCls: 'text-[#d97706]',
  },
  success: {
    wrap: 'border-[#ccebd9] bg-[#f3fbf7] text-[#065f46]',
    icon: 'check',
    iconCls: 'text-[#0e8a5f]',
  },
}
</script>

<template>
  <div class="flex items-start gap-2.5 rounded-lg border px-4 py-2.5 text-[12.5px] leading-relaxed" :class="styleMap[type].wrap">
    <AppIcon :name="styleMap[type].icon" :size="15" class="mt-0.5" :class="styleMap[type].iconCls" />
    <div class="min-w-0 flex-1">
      <span v-if="title" class="mr-1.5 font-semibold">{{ title }}：</span>
      <span>{{ text }}</span>
    </div>
    <slot name="right" />
  </div>
</template>
