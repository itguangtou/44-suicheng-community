import { categoryTitle, loadInbox, markRead, scopeKey, type Group, type Message } from './inbox'
import { request } from '../../../api/request'
import { care } from '../../../api/modules/care'
import { trade } from '../../../api/modules/trade'
import { userStore } from '../../../store/userStore'
import { communityStore } from '../../../store/communityStore'
import { navigateTo, redirectTo, switchTab } from '../../../utils/router'

const titles = { inbox:'消息与待办', statement:'模拟支付与退款记录', health: '养老档案', records: '养老记录', reviews: '我的评价' }
type Kind = keyof typeof titles
interface Row {
  id: string
  title: string
  detail: string
  label: string
  date?: string
  cover?: string
  url: string
}

async function loadRows(kind: Kind): Promise<Row[]> {
  if (kind==='statement') {
    const entries=await request<Array<{kind:string;reference:string;title:string;amount:number;state:string;created:string}>>({url:'/simulation/mine'})
    return entries.map((e,i)=>({
      id:String(i),title:e.title,detail:e.created+' · '+e.state+(e.kind==='reversal'?' · '+e.reference:''),label:'¥'+(e.amount/100).toFixed(2),
      url: e.kind==='reversal' ? '' : (e.kind==='mall'?'/subpackages/mall_pkg/trade/trade?id=':
        e.kind==='visit'?'/subpackages/elder_pkg/records/records?id=':'/subpackages/community_pkg/feeRecord/feeRecord?bill=')+encodeURIComponent(e.reference)
    }))
  }
  if (kind === 'reviews') {
    const orders = await trade.list('mine')
    return orders.filter(order => order.reviewed).map(order => ({
      id: order.id,
      title: order.shop,
      detail: order.lines.map(line => line.name).join('、'),
      label: '已评价',
      date: order.created.slice(0, 10),
      cover: order.lines[0]?.cover,
      url: '/subpackages/mall_pkg/trade/trade?id=' + encodeURIComponent(order.tradeId),
    }))
  }
  const profiles = await care.profiles()
  const path = kind === 'health' ? 'health/health?id=' : 'records/records?profile='
  return profiles.map(profile => ({
    id: profile.id,
    title: profile.name,
    detail: [profile.room, profile.ability].filter(Boolean).join(' · '),
    label: profile.userId ? '本人' : '家属授权',
    url: '/subpackages/elder_pkg/' + path + encodeURIComponent(profile.id),
  }))
}

Page({
  data: {
    kind: 'health' as Kind,
    title: titles.health,
    loading: true,
    failed: false,
    rows: [] as Row[],
    category: '', unread: 0,
    groups: [] as Group[], messages: [] as Message[],
  },
  version: 0,
  scope: '',

  onLoad(query) {
    const kind = query.kind==='inbox' || query.kind==='statement' || query.kind === 'reviews' || query.kind === 'records' ? query.kind : 'health'
    const category = kind === 'inbox' && categoryTitle(query.category || '') ? query.category || '' : ''
    this.setData({ kind, category, title: categoryTitle(category) || titles[kind] })
  },

  onShow() { this.load() },
  onHide() { this.version++; this.setData({ rows:[], groups:[], messages:[], unread:0 }) },
  onUnload() { this.version++ },

  async load() {
    const version = ++this.version
    const token = userStore.token
    const kind = this.data.kind
    this.setData({ loading: true, failed: false, rows: [] })
    try {
      if (kind === 'inbox') {
        const scope = scopeKey()
        const groups = await loadInbox(scope)
        if (version !== this.version) return
        if (!scope || scope !== scopeKey() || token !== userStore.token) throw Error('session changed')
        this.scope = scope
        const category = this.data.category
        const visible = category ? groups.filter(group => group.key === category) : groups
        this.setData({
          loading: false, groups: category ? [] : groups,
          messages: category ? visible[0]?.messages || [] : [],
          unread: visible.reduce((sum,group) => sum + group.unread, 0),
        })
        return
      }
      const rows = await loadRows(kind)
      if (version !== this.version) return
      if (token !== userStore.token) {
        this.setData({ loading: false, failed: true })
        return
      }
      this.setData({ rows, loading: false })
      if (kind!=='statement' && kind !== 'reviews' && rows.length === 1) redirectTo(rows[0].url)
    } catch {
      if (version === this.version) this.setData({ failed: true, loading: false })
    }
  },

  openGroup(e: WechatMiniprogram.BaseEvent) {
    const category = e.currentTarget.dataset.category
    if (categoryTitle(category)) navigateTo('/subpackages/community_pkg/personalRecords/personalRecords?kind=inbox&category=' + category)
  },
  openMessage(e: WechatMiniprogram.BaseEvent) {
    const message = this.data.messages[Number(e.currentTarget.dataset.index)]
    if (!message || this.scope !== scopeKey()) return
    if (message.unread) markRead(this.scope, [message.id])
    if (message.profileId !== undefined) {
      communityStore.setServiceTab('homeService', 1, message.profileId)
      switchTab(message.url)
      return
    }
    navigateTo(message.url)
  },
  readAll() {
    const { messages, groups, unread } = this.data
    if (!unread) return
    const ids = messages.filter(m => m.unread).map(m => m.id)
    for (const group of groups) {
      for (const m of group.messages) if (m.unread) ids.push(m.id)
    }
    if (!markRead(this.scope, ids)) return
    this.setData({
      unread: 0, groups: groups.map(group => ({ ...group, unread: 0 })),
      messages: messages.map(message => ({ ...message, unread: false })),
    })
  },

  openRow(e: WechatMiniprogram.BaseEvent) {
    const row = this.data.rows[Number(e.currentTarget.dataset.index)]
    if (row?.url) navigateTo(row.url)
  },
})
