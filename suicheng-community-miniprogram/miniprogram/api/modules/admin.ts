import { communityStore } from '../../store/communityStore'

export const adminApi = {
  dispatchRepair: communityStore.dispatchRepair.bind(communityStore),
  urgeRepair: communityStore.urgeRepair.bind(communityStore),
  finishRepair: communityStore.finishRepair.bind(communityStore),
  urgeBills: communityStore.urgeBills.bind(communityStore),
  approveHouse: communityStore.approveHouse.bind(communityStore),
  rejectHouse: communityStore.rejectHouse.bind(communityStore),
  approveMerchant: communityStore.approveMerchant.bind(communityStore),
  rejectMerchant: communityStore.rejectMerchant.bind(communityStore),
  arbitrateOrder: communityStore.arbitrateOrder.bind(communityStore),
  paySettlement: communityStore.paySettlement.bind(communityStore),
  handleReview: communityStore.handleReview.bind(communityStore),
  addNotice: communityStore.addNotice.bind(communityStore),
}
