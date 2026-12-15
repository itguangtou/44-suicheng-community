import { communityStore } from '../../store/communityStore'

export const communityApi = {
  getHomeSnapshot() {
    return communityStore.data
  },
  payBills(ids: string[]) {
    return communityStore.payBills(ids)
  },
  submitRepair(payload: { area: 'indoor' | 'public'; type: string; desc: string; expect: string; photoUrls?: string[] }) {
    return communityStore.addRepair(payload)
  },
  applyHouse(payload: { name: string; area: number; type: string }) {
    return communityStore.addHouse(payload)
  },
  setMainHouse(id: string) {
    communityStore.setMainHouse(id)
  },
}
