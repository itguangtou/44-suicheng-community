import { request } from '../request'
import { envConfig } from '../../config/env'
import { userStore } from '../../store/userStore'

export const simulation = envConfig.env === 'DEV'
export async function pay(kind: 'mall' | 'visit' | 'pack', id: string, amount: number, description: string) {
  if ((!simulation && !userStore.demo) || !id || !Number.isSafeInteger(amount) || amount < 0) return false
  const session = userStore.sessionVersion
  const payee = kind==='mall' ? null : await request<{id:string;shop:string}>({
    url:'/simulation/payee/'+encodeURIComponent(id),
  })
  if (userStore.sessionVersion !== session) return false
  const account = payee ? '收款方为「'+payee.shop+'」#'+payee.id+'。' : ''
  const { confirm } = await wx.showModal({
    title: '模拟支付 ¥' + (amount / 100).toFixed(2),
    content: account + description + '。仅更新测试账户，不扣除真实资金。',
    confirmText: '确认付款',
  })
  if (!confirm || userStore.sessionVersion !== session) return false
  await request<void>({ url: '/simulation/' + kind, method: 'POST', data: { id, amount, ...(payee ? {expectedShop:payee.id} : {}) } })
  if (kind !== 'mall' && userStore.sessionVersion === session) wx.showToast({ title: '模拟支付成功' })
  return true
}
