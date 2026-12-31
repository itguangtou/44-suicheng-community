import { pay, simulation } from '../../api/modules/simulation'
import { userStore } from '../../store/userStore'

export const detailUrl = (id: string) => '/subpackages/mall_pkg/trade/trade?id=' + encodeURIComponent(id)
export const resultUrl = (id: string) => '/subpackages/mall_pkg/paymentResult/paymentResult?id=' + encodeURIComponent(id)

// 返回 true 表示需要回查付款状态。网络中断时也先查单，不能直接判定失败或再次扣款。
export async function checkoutPayment(id: string, amount: number, shops: string[]) {
  if (!simulation && !userStore.demo) return false
  try {
    return await pay('mall', id, amount, shops.length > 1 ? '合付给' + shops.join('、') : '支付给' + shops[0])
  } catch {
    return true
  }
}
