export type UserRole = 'guest' | 'owner' | 'merchant' | 'property' | 'admin'

export interface UserProfile {
  id: string
  ownerId?: string
  communityId: number | string
  communityName: string
  name: string
  realName?: string
  idCardMasked?: string
  phone: string
  address?: string
  avatarText: string
  avatarUrl?: string
  agreedTerms?: boolean
  profileCompleted?: boolean
  verified: boolean
  role: UserRole
  roleLabel?: string
  staffRole?: string
  staffLabel?: string
  staffPermissions?: string[]
  repairWorker?: { id: string; name: string; skill: string }
  careStaff?: { shopName?: string; id: string; name: string; serviceScope: 'NORMAL' | 'ELDER' | 'BOTH'; skills: string }
  currentHouseId?: number | string
  points: number
}

export interface MerchantItem {
  id: string
  name: string
  shortName: string
  category: string
  contact: string
  rate: number
  score: number
  scoreCount: number
  license: string
  status: 'approved' | 'pending' | 'rejected'
  joinAt: string
  bank: string
  rejectReason?: string
}

export interface GoodsItem {
  id: string
  merchantId: string
  cat: string
  name: string
  desc: string
  price: number
  unit: string
  stock: number
  sales: number
  status: 'on' | 'off'
  icon: string
  cover?: string
  spec: string
}

export interface ServiceItem {
  id: string
  providerId: string
  name: string
  desc: string
  price: number
  unit: string
  sold: number
  tag: string
  icon: string
  cover?: string
  dur: string
}

export interface BillItem {
  id: string
  cycle: string
  cycleText: string
  item: string
  note: string
  amount: number
  status: 'unpaid' | 'paid'
  mine: boolean
  room: string
  owner: string
  urged?: boolean
}

export interface NoticeItem {
  id: string
  title: string
  type: string
  top: boolean
  time: string
  read?: number
  total?: number
  content: string
  servicePhone?: string
  remindCount?: number
  lastRemindTime?: string | null
}

export interface HouseItem {
  id: string
  name: string
  area: number
  type: string
  status: 'approved' | 'pending' | 'rejected'
  main: boolean
  applyName?: string
  applyPhone?: string
  relation?: string
  cert?: string
  applyTime?: string
  rejectReason?: string
}

export type OrderStatus =
  | 'pending'
  | 'accepted'
  | 'delivering'
  | 'delivered'
  | 'completed'
  | 'refunding'
  | 'refunded'
  | 'closed'

export interface OrderGoodsLine {
  goodsId: string
  name: string
  price: number
  qty: number
  cat?: string
  cover?: string
}

export interface TimelineItem {
  text: string
  time: string
}

export interface OrderItem {
  id: string
  no: string
  type: 'goods' | 'service'
  merchantId: string
  items: OrderGoodsLine[]
  goodsAmount: number
  deliveryFee: number
  discount: number
  payAmount: number
  status: OrderStatus
  reviewed: boolean
  settled?: boolean
  reviewId?: string
  refundReason?: string
  createTime: string
  delivery: string
  address: string
  recipient?: string
  phone?: string
  remark: string
  timeline: TimelineItem[]
}

export interface RepairItem {
  id: string
  area: 'indoor' | 'public'
  areaText: string
  type: string
  desc: string
  expect: string
  status: 'pending' | 'serving' | 'completed'
  statusText: string
  worker: string
  phone?: string
  photos: number
  photoUrls?: string[]
  urgent?: boolean
  createTime: string
  timeline: TimelineItem[]
}

export interface ReviewItem {
  id: string
  orderId: string
  merchantId: string
  user: string
  score: number
  tags: string[]
  content: string
  anonymous: boolean
  time: string
  reply?: string
  handled?: boolean
  handleNote?: string
}

export interface FeeRecordItem {
  id: string
  cycleText: string
  items: string
  amount: number
  payTime: string
  method: string
  receiptNo: string
}

export interface SettlementItem {
  id: string
  merchantId: string
  period: string
  orderCount: number
  gross: number
  commission: number
  refund?: number
  net: number
  status: 'generated' | 'paid'
  createTime: string
  paidTime: string
  bank: string
}

export interface OwnerRecord {
  id: string
  name: string
  building: string
  unit?: string
  room: string
  label: string
  phone: string
  tags: string[]
  mine: boolean
}

export interface MarketingRole {
  key: 'manager' | 'operator' | 'service'
  name: string
  desc: string
}

export interface MarketingPerm {
  role: 'manager' | 'operator' | 'service'
  approveCreate: boolean
  allowIndividual: boolean
  approveAmount: number
  grantLimit: number
  monthBudget: number
  monthUsed: number
}

export interface CouponItem {
  id: string
  name: string
  type: 'mall' | 'fee' | 'service'
  amount: number
  threshold: number
  total: number
  issued: number
  used: number
  validDays: number
  perUser: number
  status: 'draft' | 'pending' | 'on' | 'public' | 'paused' | 'rejected' | 'ended'
  targetType: 'all' | 'building' | 'tag' | 'custom'
  targetValue?: string
  targetText: string
  creator: string
  createTime: string
  reviewer?: string
  reviewTime?: string
  reviewNote?: string
  desc: string
}

export interface CouponGrantRecord {
  id: string
  couponId: string
  couponName: string
  target: string
  count: number
  ownerCount: number
  perUser: number
  by: string
  approvedBy: string
  time: string
  note?: string
}

export interface MyCouponItem {
  id: string
  couponId: string
  name: string
  type: 'mall' | 'fee' | 'service'
  amount: number
  threshold: number
  status: 'usable' | 'used' | 'expired'
  expire: string
  note: string
}

export interface PromoItem {
  saving?:number
  savingText?:string
  id: string
  name: string
  type: string
  rule: string
  start: string
  end: string
  scope: string
  budget: number
  status: 'on' | 'pending' | 'ended'
  orders: number
  gmv: number
  couponUsed: number
  creator: string
}

export interface ChargingPlatform {
  key: string
  name: string
  short: string
  org: string
  color: string
  appId: string
  path: string
  tip: string
}

export interface ChargingStation {
  id: string
  name: string
  addr: string
  operator: string
  platform: string
  tag: string
  distance: string
  fast: number
  slow: number
  idle: number
  price: string
  open: string
  phone: string
  note: string
}

export interface ChargingProgress {
  title: string
  desc: string
  stats: Array<{ k: string; v: string; u: string }>
}

export interface ElderServiceSubItem {
  name: string
  price: number
  dur: string
  note: string
  risk?: 'high' | 'normal'
  riskText?: string
}

export interface ElderServiceCategory {
  id: string
  name: string
  desc: string
  tag: string
  icon: string
  color: string
  items: ElderServiceSubItem[]
}

export interface ElderProfileState {
  elder: {
    name: string
    age: number
    gender: string
    phone: string
    house: string
    careNo: string
    level: string
    levelText: string
    tags: string[]
    subsidy: {
      name: string
      org: string
      monthly: number
      used: number
      perOrder: number
      validTo: string
      rule: string
    }
  }
  authorized: boolean
  scope: string[]
  emergency: Array<{ name: string; relation: string; phone: string }>
  sos: { phone: string; note: string }
}

export interface ElderStaffItem {
  id: string
  name: string
  gender: string
  age: number
  cert: string
  years: number
  score: number
  serving: number
  todayCount: number
  status: string
  statusClass: string
  items: string[]
  itemNames: string[]
  loadText: string
}

export interface ElderOrderItem {
  id: string
  no: string
  serviceId: string
  serviceName: string
  itemName: string
  icon: string
  slot: string
  house: string
  elderName: string
  staffId: string
  staffName: string
  status: 'pending' | 'accepted' | 'serving' | 'delivered' | 'completed'
  statusText: string
  price: number
  subsidy: number
  pay: number
  hasSubsidy: boolean
  payer: string
  risk: 'high' | 'normal'
  riskText: string
  selfConfirmed: boolean
  familyConfirmed: boolean
  confirmBy: string
  confirmTime: string
  confirmText: string
  checkin: string
  checkout: string
  photoCount: number
  photos: string[]
  spotCheck: { result: string; by: string; time: string } | null
  remark: string
  reviewStars: number
  reviewTags: string[]
  reviewText: string
  timeline: TimelineItem[]
}

export interface ElderHealthIndicator {
  key: 'bp' | 'glu' | 'hr' | 'spo2' | 'temp'
  name: string
  latest: string
  unit: string
  target: string
  warn: boolean
  statusText: string
}

export interface ElderHealthState {
  measuredAt: string
  alertTodo: number
  indicators: ElderHealthIndicator[]
  bp: Array<{ d: string; sys: number; dia: number; sysH: number; diaH: number; warn: boolean }>
  plans: Array<{ name: string; plan: string; by: string }>
  meds: Array<{ name: string; dose: string; time: string; done: boolean }>
  alerts: Array<{
    id: string
    title: string
    desc: string
    time: string
    urgent: boolean
    handled: boolean
    handleText?: string
  }>
  weekly: {
    period: string
    measured: number
    abnormal: number
    visits: number
    text: string
  }
  authorize: {
    family: boolean
    property: boolean
    doctor: boolean
  }
}

export interface ElderAlertItem {
  id: string
  type: string
  elderName: string
  house: string
  time: string
  source: string
  urgent: boolean
  statusText: string
  handler: string
  handleText: string
}
