<script setup lang="ts">
import AppMain from './components/AppMain.vue'
import Header from './components/Header.vue'
import Sidebar from './components/Sidebar.vue'
</script>

<template>
  <div class="flex min-h-screen bg-slate-50">
    <Sidebar />
    <div class="flex min-w-0 flex-1 flex-col">
      <Header />
      <AppMain />
    </div>
  </div>
</template>
