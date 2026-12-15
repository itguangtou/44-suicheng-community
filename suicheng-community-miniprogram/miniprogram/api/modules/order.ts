import { communityStore } from '../../store/communityStore'

export const orderApi = {
  createOrder: communityStore.createOrder.bind(communityStore),
  confirmOrder: communityStore.confirmOrder.bind(communityStore),
  deliverOrder: communityStore.deliverOrder.bind(communityStore),
  updateStatus: communityStore.updateOrderStatus.bind(communityStore),
  addReview: communityStore.addReview.bind(communityStore),
}
