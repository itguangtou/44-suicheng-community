import { houseApi } from '../api/modules/house'
import { userStore } from '../store/userStore'

export async function myResidence() {
  const token = userStore.token
  if (!token) return
  const rows = await houseApi.listMyHouses()
  if (token !== userStore.token) return
  const main = rows.find(h => h.isMain) || rows[0]
  const local = rows.filter(h => String(h.communityId) === String(userStore.communityId))
  return { main, localMain: local.find(h => h.isMain) || local[0], count: rows.length, houses: rows }
}
