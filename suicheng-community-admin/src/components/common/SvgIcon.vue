<script setup lang="ts">
import { computed } from 'vue'

const props = withDefaults(
  defineProps<{
    prefix?: string
    name: string
    size?: string | number
  }>(),
  {
    prefix: 'icon',
    size: 16,
  },
)

const symbolId = computed(() => `#${props.prefix}-${props.name}`)
const iconSize = computed(() => (typeof props.size === 'number' ? `${props.size}px` : props.size))
</script>

<template>
  <svg aria-hidden="true" :style="{ width: iconSize, height: iconSize }" class="inline-block fill-current">
    <use :href="symbolId" />
  </svg>
</template>
