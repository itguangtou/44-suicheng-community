<template>
  <main class="min-w-0 flex-1 overflow-y-auto p-4">
    <router-view v-slot="{ Component }">
      <transition name="fade-transform" mode="out-in">
        <component :is="Component" />
      </transition>
    </router-view>
  </main>
</template>
