import { communityStore } from '../../store/communityStore'

export const merchantApi = {
  login: communityStore.loginMerchant.bind(communityStore),
  logout: communityStore.logoutMerchant.bind(communityStore),
  toggleGoods: communityStore.toggleGoods.bind(communityStore),
  upsertGoods: communityStore.upsertGoods.bind(communityStore),
  deleteGoods: communityStore.deleteGoods.bind(communityStore),
  generateSettlement: communityStore.generateSettlement.bind(communityStore),
  withdraw: communityStore.withdraw.bind(communityStore),
  replyReview: communityStore.replyReview.bind(communityStore),
}
