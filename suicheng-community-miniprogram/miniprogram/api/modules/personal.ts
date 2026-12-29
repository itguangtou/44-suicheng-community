import { request } from '../request'

export interface Address {
  id?: string | number
  recipient: string
  phone: string
  detail: string
  tag: string
  primary: boolean
}

export interface Application {
  id?: string | number
  category?: string
  bank?: string
  tail?: string
  shop: string
  contact: string
  phone: string
  location: string
  license: string
  agreed: boolean
  status?: 'pending' | 'approved' | 'rejected'
  reason?: string
}

export interface Onboarding {
  communityId: string
  communityName: string
  application: Application | null
}

export const personalApi = {
  addresses: () => request<Address[]>({ url: '/address', method: 'GET' }),
  save: (data: Address) => request<void>({ url: '/address', method: 'POST', data }),
  remove: (id: string | number) => request<void>({ url: '/address/' + id, method: 'DELETE' }),
  onboarding: () => request<Onboarding[]>({ url: '/merchant/onboarding' }),
  submit: (communityId: string, data: Application) => request<void>({
    url: '/merchant/onboarding/' + encodeURIComponent(communityId), method: 'POST', data,
  }),
}
