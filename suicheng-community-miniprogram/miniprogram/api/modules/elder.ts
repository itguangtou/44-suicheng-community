import { communityStore } from '../../store/communityStore'

export const elderApi = {
  createOrder: communityStore.elderCreateOrder.bind(communityStore),
  confirmOrder: communityStore.elderConfirm.bind(communityStore),
  submitReview: communityStore.elderReview.bind(communityStore),
  triggerSos: communityStore.elderSos.bind(communityStore),
  addHealth: communityStore.elderAddHealth.bind(communityStore),
  handleHealthAlert: communityStore.elderHandleHealthAlert.bind(communityStore),
}
