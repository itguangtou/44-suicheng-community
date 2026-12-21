import { catalog } from './catalog'

export const mallApi = {
  listGoods(cat: string, keyword: string) {
    const kw = keyword.trim()
    return catalog.rows.filter((g) => {
      if (g.status !== 'on') return false
      if (cat !== '全部' && g.cat !== cat) return false
      if (kw && !g.name.includes(kw)) return false
      return true
    })
  },
  getGoodsDetail(id: string) {
    return catalog.rows.find(g => g.id === id)
  },
}
