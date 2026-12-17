<script setup lang="ts">
import AppMain from './components/AppMain.vue'
import Footer from './components/Footer.vue'
import Header from './components/Header.vue'
import Sidebar from './components/Sidebar.vue'
</script>

<template>
  <div class="flex h-screen w-full overflow-hidden bg-[#f7f8fa]">
    <!-- 左侧：顶部Logo名称 + 下部菜单栏 -->
    <Sidebar />

    <!-- 右侧：Head + Body + Foot 三段式 -->
    <div class="flex min-w-0 flex-1 flex-col overflow-hidden">
      <Header />
      <AppMain />
      <Footer />
    </div>
  </div>
</template>
