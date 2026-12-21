import { request } from '../request'

export interface Fee {
  id: string
  room: string
  owner: string
  cycleText: string
  item: string
  amount: number
  status: 'unpaid' | 'paid'
  receiptNo: string
  payTime: string
  method: string
  urged: boolean
}

export interface Follow { room: string; item: string; note: string; time: string }

export const fees = {
  mine: (silent = false) => request<Fee[]>({ url: '/fees/mine', silent }),
  ledger: () => request<Fee[]>({ url: '/fees/ledger' }),
  history: () => request<Follow[]>({ url: '/fees/follow' }),
  follow: (ids: string[], note: string) => request<void>({ url: '/fees/follow', method: 'POST', data: { ids, note } }),
}
