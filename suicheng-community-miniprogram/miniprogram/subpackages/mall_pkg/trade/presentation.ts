import { labels, type trade } from '../../../api/modules/trade'

type Row = Awaited<ReturnType<typeof trade.list>>[number]
const money = (value: number) => (value / 100).toFixed(2)
const pad = (value: number) => String(value).padStart(2, '0')
export function countdown(seconds: number) {
  return pad(Math.floor(seconds / 60)) + ':' + pad(seconds % 60)
}

function statusOf(row: Row) {
  const pickup = row.delivery === 'pickup'
  switch (row.state) {
    case 'unpaid': return ['等待付款', '请在付款截止前完成支付']
    case 'pending': return ['等待商家接单', pickup ? '已付款，请等商家备好商品后再到店' : '已付款，请等待商家确认订单']
    case 'accepted': return ['商家已接单', '商家已确认订单，请等待配送']
    case 'preparing': return ['备货中', '商家已接单，备好后可在这里查看取货码']
    case 'ready': return ['待自提', '商品已备好，请前往门店取货']
    case 'delivering': return ['配送中', '商家正在为您配送商品']
    case 'delivered': return ['待确认收货', '商家已标记交付，请收到商品后再确认']
    case 'completed': return [pickup ? '已提货' : '交易完成', row.reviewed ? '感谢您的评价' : '感谢购买，欢迎评价本次购物体验']
    case 'closed': return ['订单已关闭', '订单已超过付款期限']
    case 'refunding': return ['售后处理中', '已提交售后申请，请等待商家处理']
    case 'arbitrating': return ['物业仲裁中', '物业正在处理售后申请']
    case 'refund_pending': return ['退款处理中', '等待原路退款']
    case 'refunded': return ['已退款', '退款已完成']
    default: return [labels[row.state] || '订单详情', '点击查看订单进度']
  }
}

export function shopView(row: Row) {
  const goods = row.lines.reduce((sum, line) => sum + line.price * line.qty, 0)
  const discount = goods + row.fee - row.amount
  const pickup = row.delivery === 'pickup'
  const [title, subtitle] = statusOf(row)
  const actions = row.actions || []
  const refund = actions.includes('refund')
  const confirm = actions.includes('confirm')
  const review = actions.includes('review')
  const viewed = actions.includes('viewReview')
  const progressLink = actions.includes('progress')
  return {
    ...row, pickup, title, subtitle, goods, goodsText: money(goods), discount, discountText: money(discount),
    contact: row.phone.replace(/^(\d{3})\d{4}(\d{4})$/, '$1****$2'),
    refund, confirm, review, viewed, progressLink, actionable: refund || confirm || review || viewed || progressLink,
  }
}

export function summaryOf(rows: ReturnType<typeof shopView>[]) {
  const first = rows[0]
  const multi = rows.length > 1
  const sameStatus = rows.every(row => row.title === first.title)
  const finished = rows.every(row => ['completed', 'refunded', 'closed'].includes(row.state))
  const title = sameStatus ? first.title : finished ? '订单已结束' : '订单进行中'
  const goods = rows.reduce((sum, row) => sum + row.goods, 0)
  const fees = rows.reduce((sum, row) => sum + row.fee, 0)
  const discount = goods + fees - first.total
  const unpaid = first.tradeState === 'unpaid'
  const verifying = first.tradeState === 'paying'
  const number = first.tradeId
  return {
    multi, unpaid, verifying,
    title: verifying ? '支付确认中' : title,
    subtitle: verifying ? '请勿重复付款' : multi ? '共 ' + rows.length + ' 家商家，点击查看各店进度' : first.subtitle,
    paidAt: first.events.find(event => event.action === 'paid')?.time || '',
    shortNumber: number.length > 18 ? number.slice(0, 8) + '…' + number.slice(-6) : number,
    goodsText: money(goods), feeText: money(fees), shipping: rows.some(row => !row.pickup) || fees > 0,
    discount, discountText: money(discount), totalText: first.totalText,
    amountLabel: unpaid || verifying ? '应付款' : first.tradeState === 'closed' ? '订单金额' : '实付款',
    showBar: unpaid || verifying || (!multi && first.actionable),
  }
}
