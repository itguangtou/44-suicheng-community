import type { CouponGrantRecord, CouponItem, MarketingPerm, MyCouponItem, OwnerRecord, PromoItem } from '../../types/entity'
import { request } from '../request'

interface Dashboard {
  role: MarketingPerm['role']
  policy: Pick<MarketingPerm, 'grantLimit' | 'approveAmount' | 'monthBudget' | 'allowIndividual'>
  used: number
  coupons: CouponItem[]
  owners: OwnerRecord[]
  records: CouponGrantRecord[]
  promos: PromoItem[]
}

export const marketing = {
  wallet: (silent = false) => request<MyCouponItem[]>({ url: '/marketing/wallet', silent }),
  dashboard: () => request<Dashboard>({ url: '/marketing/dashboard' }),
  save: (path: string, data: object, method: 'POST' | 'PUT' = 'POST') =>
    request<number>({ url: '/marketing/' + path, data, method, showLoading: true }),
}
