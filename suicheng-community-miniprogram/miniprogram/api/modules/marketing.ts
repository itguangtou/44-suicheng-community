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

export interface Offer {
  id: string
  name: string
  type: MyCouponItem['type']
  amount: number
  threshold: number
  validDays: number
  perUser: number
  received: number
  note: string
  state: 'available' | 'claimed' | 'empty' | 'unavailable'
}

export const marketing = {
  center: () => request<{ eligible: boolean; offers: Offer[] }>({ url: '/marketing/center', silent: true }),
  claim: (id: string, received: number) => request<void>({
    url: '/marketing/vouchers/' + id + '/claim?received=' + received, method: 'POST',
  }),
  wallet: (silent = false) => request<MyCouponItem[]>({ url: '/marketing/wallet', silent }),
  dashboard: () => request<Dashboard>({ url: '/marketing/dashboard' }),
  save: (path: string, data: object, method: 'POST' | 'PUT' = 'POST') =>
    request<number>({ url: '/marketing/' + path, data, method, showLoading: true }),
}
