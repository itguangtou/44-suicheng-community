import { forShop } from './branch'
import { browse, request } from '../request'

export interface Settlement { id: string; created: string; state: string; amount: number; commission: number }
export interface Review { orderId: string; stars: number; content: string; reply: string; time: string; tags: string }

export const operations = {
  visitRefunds: () => request<LedgerEntry[]>({url:forShop('/operations/shop/visit-refunds')}),
  refundVisit: (id:string) => request<void>({url:forShop('/operations/shop/visit-refunds/'+id), method:'PUT'}),
  storefront: (id:string) => browse<Omit<Review,'orderId'>[]>('/operations/storefront/'+id),
  statements: () => request<Settlement[]>({ url: forShop('/operations/shop/settlements') }),
  reviews: () => request<Review[]>({ url: forShop('/operations/shop/reviews') }),
  reply: (id: string, note: string) => request<void>({ url: forShop('/operations/shop/reviews/' + id), method: 'PUT', data: { note } }),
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

export interface ShopStats {
  id:string|number;shop:string;category:string;bank:string;tail:string;submitted:string;reviewed:string
  rateBps:number|null;thresholdFen:number|null;feeIncluded:boolean;products:number;orders:number;score:number|null;overdue:number
}
export interface Branch { payState?:string; id:string;shop:string;location:string;current:boolean }
export interface Batch extends Omit<Settlement,'commission'> {
  shopId:string;shop:string;blocked:boolean;commission:number|null;rateBps:number|null
  lines:{id:string;date:string;amount:number;commission:number|null;due:boolean}[]
}
export interface Center { stores:ShopStats[];batches:Batch[] }
export const settlement = {
  branches:(silent=false)=>request<Branch[]>({url:'/operations/shop/branches',silent}),
  profiles:()=>request<ShopStats[]>({url:desk+'profiles'}),
  center:(property=false)=>request<Center>({url:property?desk+'center':forShop('/operations/shop/center')}),
  profile:(data:{category:string;bank:string;tail:string})=>request<void>({url:forShop('/operations/shop/profile'),method:'PUT',data}),
  generate:(property:boolean,id:string)=>request<void>({url:(property?desk+'settle/':'/operations/shop/generate/')+id,method:'POST',showLoading:true}),
  approve:(id:string)=>request<void>({url:desk+'settle/'+id,method:'PUT',showLoading:true}),
}
