import { request } from '../../../api/request'
import { care } from '../../../api/modules/care'
import { trade } from '../../../api/modules/trade'
import { userStore } from '../../../store/userStore'
import { navigateTo, redirectTo } from '../../../utils/router'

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
  if (kind==='inbox') {
    const entries=await request<Array<{kind:string;ref:string;title:string;stamp:string}>>({url:'/inbox'})
    const paths:Record<string,[string,string]>={
      fee:['缴费','community_pkg/feeRecord/feeRecord?bill='],repair:['报修','community_pkg/repair/repair?id='],
      mall:['订单','mall_pkg/trade/trade?id='],shop:['接单','merchant_pkg/home/home?branch='],
      health:['健康','elder_pkg/health/health?id='],visit:['预约','elder_pkg/records/records?id='],
      sos:['求助','elder_pkg/elder/elder?profile='],notice:['公告','community_pkg/noticeDetail/noticeDetail?id='],
    }
    return entries.filter(e=>paths[e.kind]).map((e,i)=>({id:String(i),title:e.title,detail:e.stamp,label:paths[e.kind][0],
      url:'/subpackages/'+paths[e.kind][1]+encodeURIComponent(e.ref)}))
  }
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
  },
  version: 0,

  onLoad(query) {
    const kind = query.kind==='inbox' || query.kind==='statement' || query.kind === 'reviews' || query.kind === 'records' ? query.kind : 'health'
    this.setData({ kind, title: titles[kind] })
  },

  onShow() { this.load() },
  onHide() { this.version++; this.setData({ rows:[] }) },
  onUnload() { this.version++ },

  async load() {
    const version = ++this.version
    const token = userStore.token
    const kind = this.data.kind
    this.setData({ loading: true, failed: false, rows: [] })
    try {
      const rows = await loadRows(kind)
      if (version !== this.version) return
      if (token !== userStore.token) {
        this.setData({ loading: false, failed: true })
        return
      }
      this.setData({ rows, loading: false })
      if (kind!=='inbox' && kind!=='statement' && kind !== 'reviews' && rows.length === 1) redirectTo(rows[0].url)
    } catch {
      if (version === this.version) this.setData({ failed: true, loading: false })
    }
  },

  openRow(e: WechatMiniprogram.BaseEvent) {
    const row = this.data.rows[Number(e.currentTarget.dataset.index)]
    if (row?.url) navigateTo(row.url)
  },
})
