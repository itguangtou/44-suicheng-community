import { forShop } from './branch'
import { browse, request } from '../request'

export interface Settlement { id: string; created: string; state: string; amount: number; commission: number }
export interface ReviewProduct { name:string; cover:string; category:string; qty:number }
export interface Review {
  orderId: string; tradeId: string; shop:string; delivery:string; stars: number; content: string; reply: string
  time: string; tags: string; anonymous:boolean; images:string[]; photoCount:number; products:ReviewProduct[]
  visibility:string; replyVisibility:string
}
export type StoreReview = Pick<Review,'shop'|'stars'|'content'|'reply'|'time'|'tags'|'anonymous'|'images'> & {products:string[]; reviewId:string}
export type ReviewFilter = 'all' | 'image' | 'good' | 'mid' | 'bad'
export interface ReviewSummary {
  shop: string
  total: number
  score: string
  shopScore: string
  goodRate: string
  withImages: number
  goodCount: number
  midCount: number
  badCount: number
}
export interface StorefrontReviews {
  summary: ReviewSummary
  rows: StoreReview[]
  hasMore: boolean
}
export interface StorefrontQuery {
  productId?: string
  filter?: ReviewFilter
  page?: number
  size?: number
}

export const operations = {
  visitRefunds: () => request<LedgerEntry[]>({url:forShop('/operations/shop/visit-refunds')}),
  refundVisit: (id:string) => request<void>({url:forShop('/operations/shop/visit-refunds/'+id), method:'PUT'}),
  storefront: (id:string, query?: StorefrontQuery) =>
    browse<StorefrontReviews>('/operations/storefront/'+id, query as Record<string, unknown> | undefined),
  report: (id:string,reason:string) => request<void>({url:'/operations/reviews/'+id+'/report',method:'POST',data:{reason}}),
  mine: (orderId?:string) => request<Review[]>({url:'/operations/reviews/mine',data:orderId?{orderId}:undefined}),
  statements: () => request<Settlement[]>({ url: forShop('/operations/shop/settlements') }),
  reviews: () => request<Review[]>({ url: forShop('/operations/shop/reviews') }),
  reply: (id: string, note: string) => request<string>({ url: forShop('/operations/shop/reviews/' + id), method: 'PUT', data: { note } }),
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
export interface Branch { serviceStore?:boolean; payState?:string; id:string;shop:string;location:string;current:boolean }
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
