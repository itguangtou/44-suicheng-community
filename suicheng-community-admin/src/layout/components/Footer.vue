<script setup lang="ts">
import { useAppStore } from '@/store/modules/app'

const appStore = useAppStore()
</script>

<template>
  <footer class="flex h-[40px] shrink-0 items-center justify-between border-t border-[#eaecf0] bg-white px-5 text-[12px] text-[#8c959f]">
    <div>建宁城投物业服务中心 · {{ appStore.communityName }} 运营工作台</div>
    <div class="tabular hidden sm:block">当前账期 2026-10 · 澄白企业版工作台</div>
  </footer>
</template>
