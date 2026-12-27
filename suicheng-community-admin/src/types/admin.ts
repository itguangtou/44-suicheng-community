export interface HouseRow {
  id: string
  room: string
  building: string
  area: number
  type: '业主' | '家属' | '租户'
  ownerName: string
  phone: string
  authStatus: 'approved' | 'pending' | 'unverified'
  arrears: number // 分
  members: Array<{ name: string; relation: string; phone: string; accessCard: string }>
}

export interface VerifyRow {
  id: string
  room: string
  applicant: string
  phone: string
  relation: '本人' | '配偶' | '子女' | '租户'
  area: number
  certInfo: string
  applyTime: string
  status: 'pending' | 'approved' | 'rejected'
  validUntil?: string
  rejectReason?: string
  auditTime?: string
  auditor?: string
}

export interface BillRow {
  id: string
  cycle: string
  room: string
  ownerName: string
  item: string
  formula: string
  amount: number // 分
  status: 'unpaid' | 'paid'
  paidTime?: string
  payChannel?: string
  receiptNo?: string
  dunCount: number
  lastDunTime?: string
}

export interface DunningTask {
  id: string
  room: string
  ownerName: string
  phone: string
  amount: number
  overdueDays: number
  level: 1 | 2 | 3 // 1提醒 2上门 3法务函
  steward: string
  lastAction: string
  logs: Array<{ time: string; channel: string; note: string; operator: string }>
}

export interface RepairRow {
  id: string
  no: string
  areaType: '室内' | '公共区域'
  category: string
  room: string
  reporter: string
  phone: string
  desc: string
  expectTime: string
  status: 'pending' | 'processing' | 'done' | 'closed'
  workerName?: string
  createTime: string
  timeline: Array<{ time: string; text: string }>
}

export interface WorkerPerf {
  name: string
  skill: string
  phone: string
  activeCount: number
  monthDone: number
  avgHours: number
  satisfaction: number
}

export interface NoticeRow {
  id: string
  title: string
  type: '停水停电' | '缴费提醒' | '安全检查' | '社区活动' | '公开公告'
  top: boolean
  publishTime: string
  publisher: string
  readCount: number
  totalCount: number
  content: string
}

export interface MerchantRow {
  id: string
  name: string
  shortName: string
  category: string
  contact: string
  phone: string
  license: string
  rate: number // 千分比或百分比展示，如 3.5 表示 3.5%
  score: number
  monthGmv: number // 分
  status: 'approved' | 'pending' | 'paused' | 'rejected'
  joinAt: string
  bank: string
}

export interface GoodsAuditRow {
  id: string
  name: string
  merchantId: string
  merchantName: string
  category: string
  price: number // 分
  stock: number
  compliance: 'pass' | 'warning' | 'blocked'
  reason?: string
  lastChecked: string
  onShelf: boolean
}

export interface OrderAuditRow {
  id: string
  no: string
  type: 'goods' | 'service'
  merchantName: string
  buyer: string
  room: string
  summary: string
  payAmount: number // 分
  feeAmount: number // 分
  merchantNet: number // 分
  status: 'pending' | 'serving' | 'delivered' | 'completed' | 'refunding' | 'refunded'
  createTime: string
  afterSaleReason?: string
  arbitrationResult?: string
}

export interface SettlementRow {
  id: string
  cycle: string
  merchantId: string
  merchantName: string
  orderCount: number
  grossAmount: number // 分
  feeAmount: number // 分
  netAmount: number // 分
  status: 'wait_gen' | 'wait_pay' | 'paid'
  bankAccount: string
  genTime?: string
  payTime?: string
}

export interface ReviewRow {
  id: string
  orderNo: string
  merchantName: string
  targetName: string
  ownerName: string
  score: number
  tags: string[]
  content: string
  createTime: string
  reply?: string
  handledStatus: 'normal' | 'pending_fix' | 'resolved'
  handleNote?: string
}

export interface ElderArchiveRow {
  id: string
  careNo: string
  name: string
  age: number
  gender: '男' | '女'
  room: string
  level: 'A' | 'B' | 'C'
  levelLabel: string
  healthTags: string[]
  emergencyContact: string
  emergencyPhone: string
  monthlySubsidy: number // 分
  usedSubsidy: number // 分
  authScope: string[]
}

export interface ElderServiceItemRow {
  id: string
  category: string
  name: string
  unit: string
  priceMin: number // 分
  priceMax: number // 分
  subsidyEligible: boolean
  riskLevel: 'normal' | 'high'
  dur: string
  status: 'active' | 'paused'
}

export interface ElderAlertRow {
  id: string
  elderId: string
  elderName: string
  room: string
  alertType: '一键SOS' | '体征超阈'
  level: '紧急' | '关注'
  detail: string
  targetNotify: string
  createTime: string
  status: 'pending' | 'processing' | 'resolved'
  handleNote?: string
}

export interface ElderCaregiverRow {
  id: string
  name: string
  cert: string
  years: number
  score: number
  monthOrders: number
  todayOrders: number
  status: '在岗' | '服务中' | '休假'
}

export interface StaffAccountRow {
  id: string
  username: string
  name: string
  phone: string
  role: 'manager' | 'operator' | 'service' | 'finance' | 'repair'
  roleLabel: string
  enabled: boolean
  lastLogin: string
}

export interface RolePermissionMatrix {
  role: 'manager' | 'operator' | 'service' | 'finance' | 'repair'
  roleLabel: string
  perms: Record<string, boolean>
}
