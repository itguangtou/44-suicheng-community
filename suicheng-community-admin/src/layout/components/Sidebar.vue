<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter, type RouteRecordRaw } from 'vue-router'
import { ArrowDown } from '@element-plus/icons-vue'
import AppIcon from '@/components/common/AppIcon.vue'
import { useAppStore } from '@/store/modules/app'

interface MenuItem {
  path: string
  title: string
  icon: string
}

interface MenuGroup {
  group: string
  icon: string
  items: MenuItem[]
}

const GROUP_META: Array<{ group: string; icon: string }> = [
  { group: '运营', icon: 'dashboard' },
  { group: '房屋与业主', icon: 'home' },
  { group: '物业收费', icon: 'receipt' },
  { group: '工程服务', icon: 'wrench' },
  { group: '内容运营', icon: 'megaphone' },
  { group: '社区商城', icon: 'store' },
  { group: '服务管理', icon: 'clipboard' },
  { group: '居家养老', icon: 'elder' },
  { group: '数据与系统', icon: 'settings' },
]

const route = useRoute()
const router = useRouter()
const appStore = useAppStore()

const collapsed = computed(() => appStore.sidebarCollapsed)

// 默认仅展开当前所在分组（用户可自由展开/收起多个分组）
const openGroups = ref<Record<string, boolean>>({})

const menuGroups = computed<MenuGroup[]>(() => {
  const all = router.getRoutes()
  const map = new Map<string, Array<MenuItem & { order: number }>>()

  all.forEach((r: RouteRecordRaw) => {
    if (!r.meta?.title || r.meta.hidden || !r.meta.group) return
    const list = map.get(r.meta.group) || []
    list.push({
      path: r.path,
      title: r.meta.title,
      icon: r.meta.icon || 'dashboard',
      order: r.meta.order ?? 99,
    })
    map.set(r.meta.group, list)
  })

  return GROUP_META.filter((m) => map.has(m.group)).map((m) => ({
    group: m.group,
    icon: m.icon,
    items: (map.get(m.group) || []).sort((a, b) => a.order - b.order),
  }))
})

watch(
  () => route.path,
  () => {
    const activeGroup = route.meta.group as string | undefined
    if (activeGroup) {
      openGroups.value[activeGroup] = true
    }
  },
  { immediate: true },
)

function isGroupActive(grp: MenuGroup): boolean {
  return grp.items.some((it) => it.path === route.path)
}

function toggleGroup(group: string, firstPath: string) {
  if (collapsed.value) {
    appStore.toggleSidebar()
    openGroups.value[group] = true
    go(firstPath)
    return
  }
  openGroups.value[group] = !openGroups.value[group]
}

function go(path: string) {
  if (route.path !== path) {
    router.push(path)
  }
}
</script>

<template>
  <aside
    class="flex shrink-0 flex-col border-r border-[#eaecf0] bg-white transition-all duration-200"
    :class="collapsed ? 'w-[64px]' : 'w-[224px]'"
  >
    <!-- 顶部 Logo 与系统名称区 -->
    <div
      class="flex h-[56px] shrink-0 cursor-pointer items-center border-b border-[#eaecf0]"
      :class="collapsed ? 'justify-center px-2' : 'gap-2.5 px-4'"
      @click="go('/dashboard')"
    >
      <div class="flex h-8 w-8 shrink-0 items-center justify-center rounded-lg bg-[#0e8a5f] text-white">
        <AppIcon name="building" :size="17" />
      </div>
      <div v-if="!collapsed" class="min-w-0 leading-tight">
        <div class="truncate text-[14px] font-bold text-[#111827]">绥城生活</div>
        <div class="truncate text-[11px] text-[#8c959f]">物业管理后台</div>
      </div>
    </div>

    <!-- 下部可收缩折叠菜单栏 -->
    <nav class="flex-1 overflow-y-auto px-3 py-3.5">
      <div v-for="grp in menuGroups" :key="grp.group" class="mb-1.5">
        <!-- 单页模块：直接作为一级菜单入口 -->
        <button
          v-if="grp.items.length === 1"
          type="button"
          :title="collapsed ? grp.items[0].title : undefined"
          class="group relative flex min-h-[46px] w-full cursor-pointer items-center rounded-md text-[13.5px] transition-colors"
          :class="[
            collapsed ? 'justify-center py-3' : 'gap-2.5 px-3 py-3',
            route.path === grp.items[0].path
              ? 'bg-[#eef8f4] font-semibold text-[#0e8a5f]'
              : 'text-[#374151] hover:bg-[#f7f8fa] hover:text-[#111827]',
          ]"
          @click="go(grp.items[0].path)"
        >
          <span
            v-if="route.path === grp.items[0].path && !collapsed"
            class="absolute top-2 bottom-2 left-0 w-[3px] rounded-r bg-[#0e8a5f]"
          />
          <AppIcon
            :name="grp.items[0].icon"
            :size="16"
            :class="route.path === grp.items[0].path ? 'text-[#0e8a5f]' : 'text-[#64748b] group-hover:text-[#111827]'"
          />
          <span v-if="!collapsed" class="flex-1 truncate text-left">{{ grp.items[0].title }}</span>
        </button>

        <!-- 多页分组：可展开/收缩的手风琴父级菜单 -->
        <div v-else>
          <button
            type="button"
            :title="collapsed ? grp.group : undefined"
            class="group flex min-h-[46px] w-full cursor-pointer items-center rounded-md text-[13.5px] transition-colors"
            :class="[
              collapsed ? 'justify-center py-3' : 'gap-2.5 px-3 py-3',
              isGroupActive(grp)
                ? 'font-semibold text-[#0e8a5f]'
                : 'font-medium text-[#374151] hover:bg-[#f7f8fa] hover:text-[#111827]',
            ]"
            @click="toggleGroup(grp.group, grp.items[0].path)"
          >
            <AppIcon
              :name="grp.icon"
              :size="16"
              :class="isGroupActive(grp) ? 'text-[#0e8a5f]' : 'text-[#64748b] group-hover:text-[#111827]'"
            />
            <span v-if="!collapsed" class="flex-1 truncate text-left">{{ grp.group }}</span>
            <el-icon
              v-if="!collapsed"
              :size="12"
              class="text-[#9ca3af] transition-transform duration-200"
              :class="openGroups[grp.group] ? 'rotate-0' : '-rotate-90'"
            >
              <ArrowDown />
            </el-icon>
          </button>

          <!-- 展开后的子菜单项 -->
          <div v-if="!collapsed && openGroups[grp.group]" class="mt-1 space-y-1 pl-4">
            <button
              v-for="item in grp.items"
              :key="item.path"
              type="button"
              class="group relative flex min-h-[42px] w-full cursor-pointer items-center gap-2.5 rounded-md px-3 py-2.5 text-[13px] transition-colors"
              :class="
                route.path === item.path
                  ? 'bg-[#eef8f4] font-semibold text-[#0e8a5f]'
                  : 'text-[#4b5563] hover:bg-[#f7f8fa] hover:text-[#111827]'
              "
              @click="go(item.path)"
            >
              <span
                v-if="route.path === item.path"
                class="absolute top-2 bottom-2 left-0 w-[3px] rounded-r bg-[#0e8a5f]"
              />
              <AppIcon
                :name="item.icon"
                :size="14"
                :class="route.path === item.path ? 'text-[#0e8a5f]' : 'text-[#8c959f] group-hover:text-[#111827]'"
              />
              <span class="flex-1 truncate text-left">{{ item.title }}</span>
            </button>
          </div>
        </div>
      </div>
    </nav>
  </aside>
</template>
