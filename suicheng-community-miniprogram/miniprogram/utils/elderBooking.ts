import dayjs from 'dayjs'
import { care, type BookingOptions } from '../api/modules/care'
import { callService } from './hotline'
import { navigateTo } from './router'

const messages = {
  profile: ['暂无可用养老档案', '请联系本小区物业为长者建档并完成能力评估。家属代约需先绑定同一房屋，再由长者授予代预约权限。'],
  permission: ['尚未获得代预约权限', '请长者在养老档案中授予您代预约权限。您也可以联系物业咨询。'],
  ability: ['当前评估等级不适用', '该服务暂不适用于当前能力评估等级。如需复核，请联系物业。'],
  house: ['房屋认证已失效', '请先恢复长者的房屋认证，再预约上门服务。'],
}

export async function explainBooking(reason: BookingOptions['reason']) {
  const [title, content] = messages[reason || 'profile']
  const res = await wx.showModal({ title, content, cancelText: '暂不预约', confirmText: '联系物业' })
  if (res.confirm) await callService()
}

let checking = false
export async function openElderBooking(id: string, profile?: string) {
  if (checking) return
  const pages = getCurrentPages()
  const source = pages[pages.length - 1]
  checking = true
  try {
    const date = dayjs().add(1, 'day').format('YYYY-MM-DD')
    const options = await care.bookingOptions(id, date, profile)
    const stack = getCurrentPages()
    if (stack[stack.length - 1] !== source) return
    if (!options.recipients.length) {
      await explainBooking(options.reason)
      return
    }
    navigateTo('/subpackages/elder_pkg/booking/booking?id=' + id + (profile ? '&profile=' + profile : ''))
  } catch {
    // 接口错误由请求层提示，保留当前列表。
  } finally { checking = false }
}
