import { communityStore } from '../../store/communityStore'

export const mallApi = {
  listGoods(cat: string, keyword: string) {
    const kw = keyword.trim()
    return communityStore.data.goods.filter((g) => {
      if (g.status !== 'on') return false
      if (cat !== '全部' && g.cat !== cat) return false
      if (kw && !g.name.includes(kw)) return false
      return true
    })
  },
  getGoodsDetail(id: string) {
    return communityStore.goodsById(id)
  },
}
