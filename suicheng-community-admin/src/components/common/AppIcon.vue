<script setup lang="ts">
import { computed, type Component } from 'vue'
import Activity from '~icons/lucide/activity'
import AlertTriangle from '~icons/lucide/alert-triangle'
import BarChart3 from '~icons/lucide/bar-chart-3'
import Bell from '~icons/lucide/bell'
import Building2 from '~icons/lucide/building-2'
import CheckCircle2 from '~icons/lucide/check-circle-2'
import ClipboardCheck from '~icons/lucide/clipboard-check'
import Coins from '~icons/lucide/coins'
import FileSpreadsheet from '~icons/lucide/file-spreadsheet'
import HeartHandshake from '~icons/lucide/heart-handshake'
import HeartPulse from '~icons/lucide/heart-pulse'
import Home from '~icons/lucide/home'
import Info from '~icons/lucide/info'
import LayoutDashboard from '~icons/lucide/layout-dashboard'
import ListFilter from '~icons/lucide/list-filter'
import ListOrdered from '~icons/lucide/list-ordered'
import Megaphone from '~icons/lucide/megaphone'
import MessageSquareMore from '~icons/lucide/message-square-more'
import PackageCheck from '~icons/lucide/package-check'
import Plus from '~icons/lucide/plus'
import ReceiptText from '~icons/lucide/receipt-text'
import Search from '~icons/lucide/search'
import Settings from '~icons/lucide/settings'
import ShieldCheck from '~icons/lucide/shield-check'
import ShoppingBag from '~icons/lucide/shopping-bag'
import Store from '~icons/lucide/store'
import Users from '~icons/lucide/users'
import Wallet from '~icons/lucide/wallet'
import Wrench from '~icons/lucide/wrench'

const ICON_MAP: Record<string, Component> = {
  dashboard: LayoutDashboard,
  building: Building2,
  home: Home,
  verify: ShieldCheck,
  receipt: ReceiptText,
  bell: Bell,
  wrench: Wrench,
  megaphone: Megaphone,
  store: Store,
  package: PackageCheck,
  bag: ShoppingBag,
  wallet: Wallet,
  coins: Coins,
  review: MessageSquareMore,
  elder: HeartHandshake,
  clipboard: ClipboardCheck,
  pulse: HeartPulse,
  chart: BarChart3,
  report: FileSpreadsheet,
  settings: Settings,
  users: Users,
  search: Search,
  filter: ListFilter,
  list: ListOrdered,
  info: Info,
  warn: AlertTriangle,
  check: CheckCircle2,
  activity: Activity,
  plus: Plus,
}

const props = withDefaults(
  defineProps<{
    name?: string
    size?: number
  }>(),
  {
    name: 'dashboard',
    size: 16,
  },
)

const comp = computed(() => ICON_MAP[props.name] || LayoutDashboard)
</script>

<template>
  <component :is="comp" :style="{ width: `${size}px`, height: `${size}px` }" class="shrink-0" />
</template>
