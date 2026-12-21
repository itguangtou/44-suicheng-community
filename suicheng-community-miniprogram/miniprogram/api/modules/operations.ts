import { request } from '../request'

export interface Settlement { id: string; created: string; state: string; amount: number; commission: number }
export interface Review { orderId: string; stars: number; content: string; reply: string; time: string; tags: string }

export const operations = {
  storefront: (id:string) => request<Omit<Review,'orderId'>[]>({url:'/operations/storefront/'+id}),
  statements: () => request<Settlement[]>({ url: '/operations/shop/settlements' }),
  reviews: () => request<Review[]>({ url: '/operations/shop/reviews' }),
  reply: (id: string, note: string) => request<void>({ url: '/operations/shop/reviews/' + id, method: 'PUT', data: { note } }),
}

import type { Application } from './personal'
export interface LedgerEntry { id:string; tradeId:string; state:string; amount:number; fee:number; shop:string; reason:string; created:string }
const desk = '/property/shop/'
export const governance = {
  merchant: () => request<Array<Application & {id:string}>>({url:desk+'merchant'}),
  orders: () => request<LedgerEntry[]>({url:desk+'orders'}),
  settle: () => request<Array<Settlement & {shop:string}>>({url:desk+'settle'}),
  review: () => request<Array<Review & {shop:string;handling:string}>>({url:desk+'review'}),
  decide: (tab:string,id:string,approve:boolean,note:string) =>
    request<void>({url:desk+tab+'/'+id,method:'PUT',data:{approve,note},showLoading:true}),
}
