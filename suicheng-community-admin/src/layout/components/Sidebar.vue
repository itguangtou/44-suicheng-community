<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter, type RouteRecordRaw } from 'vue-router'
import { ArrowDown } from '@element-plus/icons-vue'
import AppIcon from '@/components/common/AppIcon.vue'
import { useMerchantTodos } from '@/store/modules/merchantTodos'
import { useUserStore } from '@/store/modules/user'
import { useAppStore } from '@/store/modules/app'

interface MenuItem {
  badgeKey?: string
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

const todos = useMerchantTodos()
const user = useUserStore()
watch(() => user.token, token => {
  todos.setCount()
  if (token && route.name !== 'Dashboard' && route.name !== 'MallApplications') {
    void todos.refresh()
  }
}, { immediate: true })

const collapsed = computed(() => appStore.sidebarCollapsed)

// 手风琴模式：同一时间仅允许展开一个分组
const openGroup = ref<string | null>(null)

const menuGroups = computed<MenuGroup[]>(() => {
  const all = router.getRoutes()
  const map = new Map<string, Array<MenuItem & { order: number }>>()

  all.forEach((r: RouteRecordRaw) => {
    if (!r.meta?.title || r.meta.hidden || !r.meta.group) return
    const list = map.get(r.meta.group) || []
    list.push({
      path: r.path,
      badgeKey: r.meta.badgeKey,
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

// 路由切换时自动展开当前页面所属分组，并收起其他分组
watch(
  () => route.path,
  () => {
    const activeGroup = route.meta.group as string | undefined
    if (activeGroup) {
      openGroup.value = activeGroup
    }
  },
  { immediate: true },
)

function isGroupActive(grp: MenuGroup): boolean {
  return grp.items.some((it) => it.path === route.path)
}

function isGroupOpen(group: string): boolean {
  return openGroup.value === group
}

function toggleGroup(group: string) {
  if (collapsed.value) return
  openGroup.value = openGroup.value === group ? null : group
}

function go(path: string) {
  if (route.path !== path) {
    router.push(path)
  }
}
</script>

<template>
  <aside
    class="sidebar flex shrink-0 flex-col border-r border-[#eaecf0] bg-white"
    :class="collapsed ? 'w-[64px]' : 'w-[224px]'"
  >
    <!-- 顶部 Logo 与系统名称区 -->
    <div
      class="flex h-[56px] shrink-0 cursor-pointer items-center border-b border-[#eaecf0] overflow-hidden"
      :class="collapsed ? 'justify-center px-2' : 'gap-2.5 px-4'"
      @click="go('/dashboard')"
    >
      <div class="flex h-8 w-8 shrink-0 items-center justify-center rounded-lg bg-[#0e8a5f] text-white shadow-sm">
        <AppIcon name="building" :size="17" />
      </div>
      <div v-if="!collapsed" class="min-w-0 leading-tight whitespace-nowrap">
        <div class="truncate text-[14px] font-bold text-[#111827]">绥城生活</div>
        <div class="truncate text-[11px] text-[#8c959f]">物业管理后台</div>
      </div>
    </div>

    <!-- 导航菜单栏（手风琴 + 平滑折叠） -->
    <nav class="sidebar-nav flex-1 overflow-x-hidden overflow-y-auto px-2.5 py-3">
      <div v-for="grp in menuGroups" :key="grp.group" class="mb-1">
        <!-- 单页模块：直接作为一级菜单入口 -->
        <el-tooltip
          v-if="grp.items.length === 1"
          :content="grp.items[0].title"
          placement="right"
          :disabled="!collapsed"
          :show-after="80"
        >
          <button
            type="button"
            class="group relative flex h-[40px] w-full cursor-pointer items-center rounded-lg text-[13.5px] transition-all duration-150"
            :class="[
              collapsed ? 'justify-center px-0' : 'gap-2.5 px-3',
              route.path === grp.items[0].path
                ? 'bg-[#eef8f4] font-semibold text-[#0e8a5f]'
                : 'font-medium text-[#374151] hover:bg-[#f4f6f8] hover:text-[#111827]',
            ]"
            @click="go(grp.items[0].path)"
          >
            <AppIcon
              :name="grp.items[0].icon"
              :size="16"
              class="shrink-0 transition-colors duration-150"
              :class="route.path === grp.items[0].path ? 'text-[#0e8a5f]' : 'text-[#64748b] group-hover:text-[#111827]'"
            />
            <span v-if="!collapsed" class="flex-1 truncate text-left whitespace-nowrap">{{ grp.items[0].title }}</span>
          </button>
        </el-tooltip>

        <!-- 多页分组 -->
        <template v-else>
          <!-- 折叠态：悬浮弹出子菜单 -->
          <el-popover
            v-if="collapsed"
            placement="right-start"
            trigger="hover"
            :width="176"
            :show-after="60"
            :hide-after="120"
            popper-class="sidebar-popover"
            :offset="10"
          >
            <template #reference>
              <button
                type="button"
                class="group flex h-[40px] w-full cursor-pointer items-center justify-center rounded-lg transition-all duration-150"
                :class="
                  isGroupActive(grp)
                    ? 'bg-[#eef8f4] text-[#0e8a5f]'
                    : 'text-[#64748b] hover:bg-[#f4f6f8] hover:text-[#111827]'
                "
              >
                <AppIcon :name="grp.icon" :size="16" />
              </button>
            </template>

            <div class="py-1">
              <div class="px-3 pb-1.5 pt-1 text-[12px] font-semibold text-[#8c959f] border-b border-[#f0f2f5] mb-1">
                {{ grp.group }}
              </div>
              <button
                v-for="item in grp.items"
                :key="item.path"
                type="button"
                class="group flex h-[34px] w-full cursor-pointer items-center gap-2 rounded-md px-3 text-[13px] transition-colors"
                :class="
                  route.path === item.path
                    ? 'bg-[#eef8f4] font-semibold text-[#0e8a5f]'
                    : 'text-[#374151] hover:bg-[#f4f6f8] hover:text-[#111827]'
                "
                @click="go(item.path)"
              >
                <AppIcon
                  :name="item.icon"
                  :size="14"
                  class="shrink-0 transition-colors duration-150"
                  :class="route.path === item.path ? 'text-[#0e8a5f]' : 'text-[#8c959f] group-hover:text-[#111827]'"
                />
                <span class="truncate">{{ item.title }}</span>
                <span v-if="item.badgeKey === 'merchants' && todos.count" class="rounded-full bg-red-500 px-1.5 text-xs leading-5 text-white">{{ todos.count }}</span>
              </button>
            </div>
          </el-popover>

          <!-- 展开态：手风琴分组 + 平滑高度过渡 -->
          <div v-else>
            <button
              type="button"
              class="group flex h-[40px] w-full cursor-pointer items-center gap-2.5 rounded-lg px-3 text-[13.5px] transition-all duration-150"
              :class="[
                isGroupActive(grp)
                  ? 'font-semibold text-[#0e8a5f]'
                  : 'font-medium text-[#374151] hover:bg-[#f4f6f8] hover:text-[#111827]',
                isGroupOpen(grp.group) && !isGroupActive(grp) ? 'bg-[#f8fafc] text-[#111827]' : '',
              ]"
              @click="toggleGroup(grp.group)"
            >
              <AppIcon
                :name="grp.icon"
                :size="16"
                class="shrink-0 transition-colors duration-150"
                :class="isGroupActive(grp) ? 'text-[#0e8a5f]' : 'text-[#64748b] group-hover:text-[#111827]'"
              />
              <span class="flex-1 truncate text-left whitespace-nowrap">{{ grp.group }}</span>
              <el-icon
                :size="12"
                class="shrink-0 transition-transform duration-200"
                :class="[
                  isGroupOpen(grp.group) ? 'rotate-0' : '-rotate-90',
                  isGroupActive(grp) ? 'text-[#0e8a5f]' : 'text-[#9ca3af]',
                ]"
              >
                <ArrowDown />
              </el-icon>
            </button>

            <!-- 平滑展开/收起容器 -->
            <div class="submenu-wrapper" :class="{ open: isGroupOpen(grp.group) }">
              <div class="submenu-inner">
                <div class="mt-1 mb-1 space-y-0.5 pl-4">
                  <button
                    v-for="item in grp.items"
                    :key="item.path"
                    type="button"
                    class="group flex h-[36px] w-full cursor-pointer items-center gap-2.5 rounded-lg px-2.5 text-[13px] transition-all duration-150"
                    :class="
                      route.path === item.path
                        ? 'bg-[#eef8f4] font-semibold text-[#0e8a5f]'
                        : 'text-[#4b5563] hover:bg-[#f4f6f8] hover:text-[#111827]'
                    "
                    @click="go(item.path)"
                  >
                    <AppIcon
                      :name="item.icon"
                      :size="14"
                      class="shrink-0 transition-colors duration-150"
                      :class="route.path === item.path ? 'text-[#0e8a5f]' : 'text-[#8c959f] group-hover:text-[#111827]'"
                    />
                    <span class="flex-1 truncate text-left whitespace-nowrap">{{ item.title }}</span>
                    <span v-if="item.badgeKey === 'merchants' && todos.count" class="rounded-full bg-red-500 px-1.5 text-xs leading-5 text-white">{{ todos.count }}</span>
                  </button>
                </div>
              </div>
            </div>
          </div>
        </template>
      </div>
    </nav>
  </aside>
</template>

<style scoped lang="scss">
.sidebar {
  transition: width 220ms cubic-bezier(0.25, 0.8, 0.25, 1);
}

.sidebar-nav {
  scrollbar-width: thin;
  scrollbar-color: #e5e7eb transparent;

  &::-webkit-scrollbar {
    width: 4px;
  }

  &::-webkit-scrollbar-thumb {
    background-color: transparent;
    border-radius: 4px;
  }

  &:hover::-webkit-scrollbar-thumb {
    background-color: #e2e8f0;
  }
}

.submenu-wrapper {
  display: grid;
  grid-template-rows: 0fr;
  opacity: 0;
  transition:
    grid-template-rows 220ms cubic-bezier(0.25, 0.8, 0.25, 1),
    opacity 180ms ease;

  &.open {
    grid-template-rows: 1fr;
    opacity: 1;
  }
}

.submenu-inner {
  overflow: hidden;
  min-height: 0;
}
</style>

<style lang="scss">
.sidebar-popover.el-popover.el-popper {
  padding: 6px;
  border-radius: 10px;
  border: 1px solid #e5e7eb;
  box-shadow: 0 10px 28px rgba(17, 24, 39, 0.1);
}
</style>
