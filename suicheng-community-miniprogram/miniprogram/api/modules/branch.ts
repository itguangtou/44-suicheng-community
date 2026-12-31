import { userStore } from '../../store/userStore'

let selected = ''
let name = ''
let service = false
export function serviceBranch(){ return Boolean(currentBranch()) && service }
let session = -1
export function chooseBranch(id:string, shopName='', serviceStore=false) {
  service = serviceStore
  selected = id
  name = shopName
  session = userStore.sessionVersion
}
export function currentBranch() {
  return session === userStore.sessionVersion ? selected : ''
}
export function currentShopName() {
  return currentBranch() ? name : ''
}
export function forShop(url:string) {
  return currentBranch() ? url+'?branch='+encodeURIComponent(currentBranch()) : url
}
