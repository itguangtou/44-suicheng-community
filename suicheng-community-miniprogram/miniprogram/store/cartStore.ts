import { action, observable } from 'mobx-miniprogram'
import { storage } from '../utils/storage'

const CART_KEY = 'sc_mp_cart'

export interface CartItem {
  goodsId: string
  qty: number
  checked: boolean
}

export const cartStore = observable({
  items: storage.get<CartItem[]>(CART_KEY) || ([] as CartItem[]),

  get totalCount(): number {
    return this.items.reduce((sum, item) => sum + item.qty, 0)
  },

  setItems: action(function (this: { items: CartItem[] }, items: CartItem[]) {
    this.items = items
    storage.set(CART_KEY, items)
  }),

  clear: action(function (this: { items: CartItem[] }) {
    this.items = []
    storage.remove(CART_KEY)
  }),
})
