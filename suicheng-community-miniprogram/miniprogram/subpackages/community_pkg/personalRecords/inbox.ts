import { request } from '../../../api/request'
import { userStore } from '../../../store/userStore'
import { storage } from '../../../utils/storage'

const categories = {
  notice: '物业通知',
  fee: '缴费提醒',
  mall: '商城订单',
  repair: '报修进度',
  visit: '服务预约',
  care: '养老关怀',
  shop: '商家待办',
}
type Category = keyof typeof categories
const links: Record<string, [Category, string, string]> = {
  fee: ['fee', '查看账单', 'community_pkg/feeRecord/feeRecord?bill='],
  repair: ['repair', '查看工单', 'community_pkg/repair/repair?id='],
  mall: ['mall', '查看订单', 'mall_pkg/trade/trade?id='],
  shop: ['shop', '进入门店', 'merchant_pkg/home/home?branch='],
  health: ['care', '查看健康档案', 'elder_pkg/health/health?id='],
  visit: ['visit', '查看预约', 'elder_pkg/records/records?id='],
  sos: ['care', '查看求助进度', '/pages/service/service'],
  notice: ['notice', '查看公告', 'community_pkg/noticeDetail/noticeDetail?id='],
}
interface Entry { kind: string; ref: string; title: string; stamp: string }
export interface Message {
  profileId?: string; id: string; title: string; time: string; stamp: string; url: string; action: string; unread: boolean
}
export interface Group {
  key: Category; name: string; icon: string; messages: Message[]; unread: number
}
export function categoryTitle(category: string) {
  return Object.prototype.hasOwnProperty.call(categories, category) ? categories[category as Category] : ''
}
export function scopeKey() {
  return userStore.userInfo?.id ? 'inbox:read:' + userStore.userInfo.id + ':' + userStore.communityId : ''
}
function displayTime(stamp: string) {
  const now = new Date()
  const today = [now.getFullYear(), String(now.getMonth()+1).padStart(2,'0'), String(now.getDate()).padStart(2,'0')].join('-')
  if (stamp.startsWith(today)) return stamp.slice(11,16)
  return stamp.slice(stamp.startsWith(today.slice(0,4)) ? 5 : 0,10)
}
export async function loadInbox(scope: string) {
  const entries = await request<Entry[]>({ url: '/inbox' })
  const read = new Set(storage.get<string[]>(scope) || [])
  const groups = new Map<Category, Group>()
  const occurrences = new Map<string, number>()
  for (const entry of entries) {
    if (!Object.prototype.hasOwnProperty.call(links, entry.kind)) continue
    const [key, action, path] = links[entry.kind]
    const name = categories[key]
    const icon = '/subpackages/community_pkg/personalRecords/' + key + '.svg'
    if (!groups.has(key)) groups.set(key, { key, name, icon, messages: [], unread: 0 })
    const group = groups.get(key)!
    // 同一门店或合付订单可能在同一秒返回多条记录。仅保存标识，不缓存消息正文。
    const base = [entry.kind, entry.ref, entry.stamp].join('|')
    const count = (occurrences.get(base) || 0) + 1
    occurrences.set(base, count)
    const id = base + '|' + count
    if (!read.has(id)) group.unread++
    group.messages.push({
      id, title: entry.title, unread: !read.has(id), action,
      time: displayTime(entry.stamp), stamp: entry.stamp.replace('T',' ').slice(0,16),
      ...(entry.kind === 'sos' ? { url: path, profileId: entry.ref }
        : { url: '/subpackages/' + path + encodeURIComponent(entry.ref) }),
    })
  }
  // 接口已按时间倒序，保留每个类别首次出现的顺序。
  return Array.from(groups.values())
}
export function markRead(scope: string, ids: string[]) {
  if (!scope || scope !== scopeKey()) return false
  try {
    const read = new Set(storage.get<string[]>(scope) || [])
    for (const id of ids) read.add(id)
    storage.set(scope, Array.from(read).slice(-500))
    return true
  } catch {
    wx.showToast({ title: '未能保存已读状态', icon: 'none' })
    return false
  }
}
