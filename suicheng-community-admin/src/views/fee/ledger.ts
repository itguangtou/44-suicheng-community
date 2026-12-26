import { ref, watch } from 'vue'
import { http } from '@/utils/http'

export interface BillRow {
  id: string
  room: string
  owner: string
  item: string
  amount: number
  cycleText: string
  status: 'paid' | 'unpaid'
  method: string | null
  receiptNo: string | null
  urged: boolean
}

export const fetchLedger = () => http.get<BillRow[]>('/fees/ledger')

export interface Home { id: string; room: string; building: string }
export interface Standard {
  id?: string
  revision: number
  item: string
  amount: number
  byArea: boolean
  scope: 'all' | 'building' | 'houses'
  building: string
  houseIds: string[]
  startMonth: string
  endMonth: string | null
  enabled: boolean
}
export const emptyStandard = (): Standard => ({
  item: '', amount: 0, byArea: false, scope: 'all', building: '', houseIds: [],
  startMonth: '', endMonth: null, enabled: true, revision: 0,
})
export const scopeText = (rule: Standard) => rule.scope === 'all' ? '整个小区'
  : rule.scope === 'building' ? rule.building : '指定 ' + rule.houseIds.length + ' 户'

export async function loadPricing() {
  const rules = await http.get<Standard[]>('/fees/standards')
  return rules.map(r => ({ ...r, houseIds: r.houseIds.map(String) }))
}

// 仅手动选择楼栋或房屋时加载备选项。
export function useScopeHomes(scope: () => Standard['scope'] | undefined) {
  const homes = ref<Home[]>([])
  const loadingHomes = ref(false)
  watch(scope, async value => {
    if (!value || value === 'all' || homes.value.length || loadingHomes.value) return
    loadingHomes.value = true
    try {
      homes.value = await http.get<Home[]>('/fees/scope')
    } finally {
      loadingHomes.value = false
    }
  })
  return { homes, loadingHomes }
}
