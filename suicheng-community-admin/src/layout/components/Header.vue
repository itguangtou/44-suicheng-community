<script setup lang="ts">
import { useRoute } from 'vue-router'

const route = useRoute()
</script>

<template>
  <header class="flex h-16 items-center justify-between border-b border-slate-200 bg-white px-6">
    <div class="text-base font-semibold text-slate-900">
      {{ route.meta.title || '运营总览' }}
    </div>
    <div class="text-sm text-slate-500">管理端</div>
  </header>
</template>
