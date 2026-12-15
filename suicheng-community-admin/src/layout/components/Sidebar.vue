<script setup lang="ts">
import { useAppStore } from '@/store/modules/app'

const appStore = useAppStore()
</script>

<template>
  <aside class="w-[216px] shrink-0 border-r border-slate-200 bg-white">
    <div class="flex h-16 items-center border-b border-slate-200 px-5 font-semibold">
      {{ appStore.communityName }} · 管理后台
    </div>
    <nav class="p-3 text-sm text-slate-600">
      导航骨架（待业务页面接入）
    </nav>
  </aside>
</template>
