import { communityStore } from '../store/communityStore'
import { userStore } from '../store/userStore'

// 微信 tabBar 跳转不能带参数，只在当前登录会话内取用一次。
type BillTarget = string | { houseId: string; count: number; total: string }
let selection: { bill: BillTarget; token: string } | undefined
export function goToBill(bill: BillTarget = '') {
  const target = { bill, token: userStore.token }
  selection=target
  const previous=communityStore.serviceTab
  communityStore.setServiceTab('fee')
  wx.switchTab({url:'/pages/service/service',fail() {
    if (selection===target) {
      selection=undefined
      communityStore.setServiceTab(previous)
    }
    wx.showToast({title:'无法打开缴费页面',icon:'none'})
  }})
}
export function takeBill() {
  const target=selection
  selection=undefined
  return target && target.token===userStore.token ? target.bill : undefined
}
