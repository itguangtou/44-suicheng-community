import { request } from '../request'

export interface FeeHome { id: string; room: string }

export interface Fee {
  houseId: string
  receiptAmount?: number
  basis?: string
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
  homes: () => request<FeeHome[]>({ url: '/fees/homes' }),
  mine: (silent = false) => request<Fee[]>({ url: '/fees/mine', silent }),
  review: (houseId: string, ids: string[]) =>
    request<Fee[]>({ url: '/fees/review', method: 'POST', data: { houseId, ids } }),
  simulate: (houseId: string, ids: string[], expectedAmount: number, voucherId?: string) =>
    request<string>({ url: '/fees/simulate', method: 'POST', data: { houseId, ids, expectedAmount, voucherId }, silent: true }),
  ledger: () => request<Fee[]>({ url: '/fees/ledger' }),
  history: () => request<Follow[]>({ url: '/fees/follow' }),
  follow: (ids: string[], note: string) => request<void>({ url: '/fees/follow', method: 'POST', data: { ids, note } }),
}
