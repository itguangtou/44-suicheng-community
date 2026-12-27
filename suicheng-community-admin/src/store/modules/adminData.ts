import { defineStore } from 'pinia'
import type {
  BillRow,
  DunningTask,
  ElderAlertRow,
  ElderArchiveRow,
  ElderCaregiverRow,
  ElderServiceItemRow,
  GoodsAuditRow,
  HouseRow,
  MerchantRow,
  NoticeRow,
  OrderAuditRow,
  RepairRow,
  ReviewRow,
  RolePermissionMatrix,
  SettlementRow,
  StaffAccountRow,
  VerifyRow,
  WorkerPerf,
} from '@/types/admin'

export function fenToYuan(fen: number): string {
  return (fen / 100).toFixed(2)
}

function nowTime(): string {
  const d = new Date()
  const p = (n: number) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}`
}

function createInitialAdminData() {
  const houses: HouseRow[] = [
    {
      id: 'h1',
      room: '荷香东苑 3栋2单元501室',
      building: '3栋',
      area: 112,
      type: '业主',
      ownerName: '张先生',
      phone: '138****5102',
      authStatus: 'approved',
      arrears: 28600,
      members: [
        { name: '张先生', relation: '本人', phone: '138****5102', accessCard: 'MJ-0302501-A' },
        { name: '李女士', relation: '配偶', phone: '139****2266', accessCard: 'MJ-0302501-B' },
      ],
    },
    {
      id: 'h2',
      room: '荷香东苑 5栋1单元702室',
      building: '5栋',
      area: 89,
      type: '业主',
      ownerName: '李女士',
      phone: '137****8891',
      authStatus: 'approved',
      arrears: 0,
      members: [{ name: '李女士', relation: '本人', phone: '137****8891', accessCard: 'MJ-0501702-A' }],
    },
    {
      id: 'h3',
      room: '荷香东苑 6栋1单元301室',
      building: '6栋',
      area: 100,
      type: '家属',
      ownerName: '吴女士',
      phone: '136****4418',
      authStatus: 'pending',
      arrears: 0,
      members: [{ name: '吴女士', relation: '业主', phone: '136****4418', accessCard: 'MJ-0601301-A' }],
    },
    {
      id: 'h4',
      room: '荷香东苑 1栋1单元202室',
      building: '1栋',
      area: 128,
      type: '业主',
      ownerName: '陈先生',
      phone: '135****7730',
      authStatus: 'approved',
      arrears: 0,
      members: [{ name: '陈先生', relation: '本人', phone: '135****7730', accessCard: 'MJ-0101202-A' }],
    },
    {
      id: 'h5',
      room: '荷香东苑 4栋1单元1802室',
      building: '4栋',
      area: 142,
      type: '业主',
      ownerName: '曾先生',
      phone: '158****1092',
      authStatus: 'approved',
      arrears: 56800,
      members: [{ name: '曾先生', relation: '本人', phone: '158****1092', accessCard: 'MJ-04011802-A' }],
    },
    {
      id: 'h6',
      room: '荷香东苑 2栋2单元403室',
      building: '2栋',
      area: 96,
      type: '租户',
      ownerName: '罗女士',
      phone: '150****6214',
      authStatus: 'approved',
      arrears: 19200,
      members: [{ name: '罗女士', relation: '租户', phone: '150****6214', accessCard: 'MJ-0202403-T' }],
    },
    {
      id: 'h7',
      room: '荷香东苑 3栋1单元1503室',
      building: '3栋',
      area: 105,
      type: '业主',
      ownerName: '郑先生',
      phone: '139****3087',
      authStatus: 'approved',
      arrears: 0,
      members: [{ name: '郑先生', relation: '本人', phone: '139****3087', accessCard: 'MJ-03011503-A' }],
    },
    {
      id: 'h8',
      room: '荷香东苑 北门商铺 S03',
      building: '商铺',
      area: 120,
      type: '业主',
      ownerName: '万家便利超市',
      phone: '189****9001',
      authStatus: 'approved',
      arrears: 0,
      members: [{ name: '王经理', relation: '承租负责人', phone: '189****9001', accessCard: 'MJ-S03-A' }],
    },
    {
      id: 'h9',
      room: '荷香东苑 2栋1单元801室',
      building: '2栋',
      area: 96,
      type: '业主',
      ownerName: '刘先生',
      phone: '133****7195',
      authStatus: 'unverified',
      arrears: 38400,
      members: [],
    },
  ]

  const verifies: VerifyRow[] = [
    {
      id: 'v1',
      room: '荷香东苑 6栋1单元301室',
      applicant: '张女士',
      phone: '139****2266',
      relation: '配偶',
      area: 100,
      certInfo: '购房合同、结婚证照片已上传',
      applyTime: '2026-12-16 09:20',
      status: 'pending',
    },
    {
      id: 'v2',
      room: '荷香东苑 2栋1单元904室',
      applicant: '林先生',
      phone: '137****6632',
      relation: '租户',
      area: 89,
      certInfo: '房屋租赁合同（1年期）、身份证正面已上传',
      applyTime: '2026-12-16 10:15',
      status: 'pending',
    },
    {
      id: 'v3',
      room: '荷香东苑 5栋2单元1102室',
      applicant: '周先生',
      phone: '186****0412',
      relation: '子女',
      area: 112,
      certInfo: '户口本亲属关系页、业主授权书',
      applyTime: '2026-12-15 16:40',
      status: 'pending',
    },
    {
      id: 'v4',
      room: '荷香东苑 1栋2单元1101室',
      applicant: '林先生',
      phone: '138****1245',
      relation: '本人',
      area: 112,
      certInfo: '不动产权证编号 闽(2024)002819 号',
      applyTime: '2026-12-14 14:10',
      status: 'approved',
      auditTime: '2026-12-14 15:02',
      auditor: '陈经理',
    },
    {
      id: 'v5',
      room: '荷香东苑 4栋1单元602室',
      applicant: '赵某',
      phone: '135****8821',
      relation: '租户',
      area: 89,
      certInfo: '仅上传单页手写收条，缺房东授权',
      applyTime: '2026-12-13 11:08',
      status: 'rejected',
      rejectReason: '租赁协议缺失房东身份证核验或授权确认，请补齐后重交',
      auditTime: '2026-12-13 14:22',
      auditor: '陈经理',
    },
  ]

  const bills: BillRow[] = [
    { id: 'b1', cycle: '2026-10', room: '3栋2单元501室', ownerName: '张先生', item: '住宅日常物业管理费', formula: '112㎡ × 2.00元/㎡', amount: 22400, status: 'unpaid', dunCount: 1, lastDunTime: '2026-12-14 10:00' },
    { id: 'b2', cycle: '2026-10', room: '3栋2单元501室', ownerName: '张先生', item: '地下车库车位管理费', formula: 'B区 088 号车位', amount: 5000, status: 'unpaid', dunCount: 0 },
    { id: 'b3', cycle: '2026-10', room: '3栋2单元501室', ownerName: '张先生', item: '电梯运行公摊电费', formula: '按户分摊 · 12层以下', amount: 1200, status: 'unpaid', dunCount: 0 },
    { id: 'b4', cycle: '2026-10', room: '4栋1单元1802室', ownerName: '曾先生', item: '住宅日常物业管理费', formula: '142㎡ × 2.00元/㎡', amount: 28400, status: 'unpaid', dunCount: 2, lastDunTime: '2026-12-15 09:30' },
    { id: 'b5', cycle: '2026-10', room: '2栋2单元403室', ownerName: '罗女士', item: '住宅日常物业管理费', formula: '96㎡ × 2.00元/㎡', amount: 19200, status: 'unpaid', dunCount: 1, lastDunTime: '2026-12-12 14:20' },
    { id: 'b6', cycle: '2026-10', room: '2栋1单元801室', ownerName: '刘先生', item: '住宅日常物业管理费', formula: '96㎡ × 2.00元/㎡', amount: 19200, status: 'unpaid', dunCount: 3, lastDunTime: '2026-12-15 17:10' },
    { id: 'b7', cycle: '2026-10', room: '5栋1单元702室', ownerName: '李女士', item: '住宅日常物业管理费', formula: '89㎡ × 2.00元/㎡', amount: 17800, status: 'paid', paidTime: '2026-12-16 09:12', payChannel: '微信小程序微信支付', receiptNo: 'SC20261216001', dunCount: 0 },
    { id: 'b8', cycle: '2026-10', room: '1栋1单元202室', ownerName: '陈先生', item: '住宅日常物业管理费', formula: '128㎡ × 2.00元/㎡', amount: 25600, status: 'paid', paidTime: '2026-12-16 10:45', payChannel: '微信小程序微信支付', receiptNo: 'SC20261216002', dunCount: 0 },
    { id: 'b9', cycle: '2026-10', room: '北门商铺 S03', ownerName: '万家便利超市', item: '商铺物业管理费', formula: '120㎡ × 4.50元/㎡', amount: 54000, status: 'paid', paidTime: '2026-12-15 15:20', payChannel: '对公转账核销', receiptNo: 'SC20261215018', dunCount: 0 },
    { id: 'b10', cycle: '2026-10', room: '3栋1单元1503室', ownerName: '郑先生', item: '住宅日常物业管理费', formula: '105㎡ × 2.00元/㎡', amount: 21000, status: 'paid', paidTime: '2026-12-14 11:02', payChannel: '微信小程序微信支付', receiptNo: 'SC20261214009', dunCount: 0 },
    { id: 'b11', cycle: '2026-10', room: '1栋2单元1101室', ownerName: '林先生', item: '住宅日常物业管理费', formula: '112㎡ × 2.00元/㎡', amount: 22400, status: 'paid', paidTime: '2026-12-13 18:10', payChannel: '微信小程序微信支付', receiptNo: 'SC20261213011', dunCount: 0 },
  ]

  const dunningTasks: DunningTask[] = [
    {
      id: 'd1',
      room: '2栋1单元801室',
      ownerName: '刘先生',
      phone: '133****7195',
      amount: 38400,
      overdueDays: 72,
      level: 3,
      steward: '张管家',
      lastAction: '2026-12-15 发送书面欠费告知函',
      logs: [
        { time: '2026-12-15 17:10', channel: '短信+函件', note: '连续两期未缴，已张贴/寄送书面催缴通知', operator: '张管家' },
        { time: '2026-12-01 10:20', channel: '电话沟通', note: '业主表示月底结算工程款后统一补缴', operator: '张管家' },
      ],
    },
    {
      id: 'd2',
      room: '4栋1单元1802室',
      ownerName: '曾先生',
      phone: '158****1092',
      amount: 56800,
      overdueDays: 42,
      level: 2,
      steward: '王管家',
      lastAction: '2026-12-15 预约上门核对账单',
      logs: [{ time: '2026-12-15 09:30', channel: '上门拜访', note: '核对车位与公摊面积计算方式，业主已认可', operator: '王管家' }],
    },
    {
      id: 'd3',
      room: '3栋2单元501室',
      ownerName: '张先生',
      phone: '138****5102',
      amount: 28600,
      overdueDays: 18,
      level: 1,
      steward: '李管家',
      lastAction: '2026-12-14 微信消息温和提醒',
      logs: [{ time: '2026-12-14 10:00', channel: '微信+短信', note: '推送小程序直缴链接提醒', operator: '系统自动' }],
    },
    {
      id: 'd4',
      room: '2栋2单元403室',
      ownerName: '罗女士',
      phone: '150****6214',
      amount: 19200,
      overdueDays: 14,
      level: 1,
      steward: '李管家',
      lastAction: '2026-12-12 推送当期账单提醒',
      logs: [{ time: '2026-12-12 14:20', channel: '微信通知', note: '租户表示转告房东或周末自缴', operator: '李管家' }],
    },
  ]

  const repairs: RepairRow[] = [
    {
      id: 'rp1',
      no: 'BX20261216001',
      areaType: '室内',
      category: '水电',
      room: '3栋2单元501室',
      reporter: '张先生',
      phone: '138****5102',
      desc: '厨房水槽下角阀轻微渗水，需更换垫片或角阀。',
      expectTime: '2小时内上门',
      status: 'pending',
      createTime: '2026-12-16 09:40',
      timeline: [{ time: '2026-12-16 09:40', text: '业主提交报修工单，等待调度派单' }],
    },
    {
      id: 'rp2',
      no: 'BX20261216002',
      areaType: '公共区域',
      category: '公共照明',
      room: '5栋1单元地下车库入口',
      reporter: '巡检员小陈',
      phone: '139****0098',
      desc: '车库坡道顶部感应灯闪烁不亮，影响夜间行车视线。',
      expectTime: '今天下午 14:00—18:00',
      status: 'pending',
      createTime: '2026-12-16 10:15',
      timeline: [{ time: '2026-12-16 10:15', text: '公共巡检上报，待工程主管派单' }],
    },
    {
      id: 'rp3',
      no: 'BX20261215014',
      areaType: '公共区域',
      category: '电梯',
      room: '2栋1单元客梯',
      reporter: '刘女士',
      phone: '137****6610',
      desc: '6楼层显灯偶发黑屏，电梯运行声音正常。',
      expectTime: '2小时内上门',
      status: 'processing',
      workerName: '外委水电班',
      createTime: '2026-12-15 16:20',
      timeline: [
        { time: '2026-12-15 16:25', text: '已派单给【外委水电班】检修' },
        { time: '2026-12-15 17:10', text: '维保人员现场检测排线接口，待更换面板模块' },
      ],
    },
    {
      id: 'rp4',
      no: 'BX20261215009',
      areaType: '室内',
      category: '门窗',
      room: '1栋1单元202室',
      reporter: '陈先生',
      phone: '135****7730',
      desc: '阳台推拉门滑轮卡顿，推拉异响。',
      expectTime: '明天上午 09:00—12:00',
      status: 'done',
      workerName: '王师傅',
      createTime: '2026-12-15 11:05',
      timeline: [
        { time: '2026-12-15 11:15', text: '派单给【王师傅】' },
        { time: '2026-12-15 15:30', text: '已清理轨道并加注润滑脂，推拉顺畅，标记完工' },
      ],
    },
    {
      id: 'rp5',
      no: 'BX20261214006',
      areaType: '公共区域',
      category: '管道疏通',
      room: '北门垃圾分类亭旁雨水井',
      reporter: '保洁队长',
      phone: '136****3301',
      desc: '落叶堵塞排水口导致轻微积水。',
      expectTime: '2小时内上门',
      status: 'closed',
      workerName: '李师傅',
      createTime: '2026-12-14 08:30',
      timeline: [
        { time: '2026-12-14 08:38', text: '派单给【李师傅】' },
        { time: '2026-12-14 09:45', text: '清掏疏通完成，已结单归档' },
      ],
    },
  ]

  const workers: WorkerPerf[] = [
    { name: '王师傅', skill: '水电 / 门窗', phone: '139****6688', activeCount: 2, monthDone: 46, avgHours: 1.8, satisfaction: 98.5 },
    { name: '李师傅', skill: '公共设施 / 照明', phone: '138****3321', activeCount: 1, monthDone: 52, avgHours: 1.5, satisfaction: 99.1 },
    { name: '陈师傅', skill: '土建 / 渗漏', phone: '137****9012', activeCount: 1, monthDone: 31, avgHours: 3.2, satisfaction: 96.8 },
    { name: '外委水电班', skill: '电梯 / 消防', phone: '0598-3980119', activeCount: 2, monthDone: 19, avgHours: 2.4, satisfaction: 97.4 },
  ]

  const notices: NoticeRow[] = [
    {
      id: 'n1',
      title: '关于本周五3栋二次供水水箱清洗停水的通知',
      type: '停水停电',
      top: true,
      publishTime: '2026-12-16 09:12',
      publisher: '陈经理',
      readCount: 386,
      totalCount: 420,
      content: '为保障二次供水水质安全，物业将于周五09:00—17:00对3栋地下室水箱进行清洗消毒，期间3栋2、3单元将暂停供水，请提前储水。',
    },
    {
      id: 'n2',
      title: '荷香东苑2026年10月物业费缴费提醒',
      type: '缴费提醒',
      top: false,
      publishTime: '2026-12-14 10:30',
      publisher: '李会计',
      readCount: 512,
      totalCount: 620,
      content: '10月物业费账单已出账，请通过「绥城生活」小程序线上缴纳，支持生成电子收据。',
    },
    {
      id: 'n3',
      title: '小区消防通道专项整治通知',
      type: '安全检查',
      top: false,
      publishTime: '2026-12-12 16:40',
      publisher: '工程安保部',
      readCount: 298,
      totalCount: 420,
      content: '请各位业主及时清理楼道堆放杂物及禁止电动车违规入户充电，共同维护消防安全通道畅通。',
    },
    {
      id: 'n4',
      title: '长者免费体检活动开始报名',
      type: '社区活动',
      top: false,
      publishTime: '2026-12-08 08:50',
      publisher: '居家养老专员',
      readCount: 176,
      totalCount: 420,
      content: '联合社区卫生服务中心开展长者免费健康体检，65周岁以上业主可直接在「居家养老」模块报名。',
    },
  ]

  const merchants: MerchantRow[] = [
    { id: 'm1', name: '绥城邻里食坊', shortName: '邻里食坊', category: '社区食堂', contact: '林厨师长', phone: '139****1122', license: '食品经营许可证 JY13504...', rate: 3.0, score: 4.9, monthGmv: 468000, status: 'approved', joinAt: '2025-08-12', bank: '建行三明分行 6217****8812' },
    { id: 'm2', name: '闽中农家鲜蔬铺', shortName: '农家鲜蔬', category: '生鲜果蔬', contact: '黄老板', phone: '138****3344', license: '营业执照 92350427MA...', rate: 3.5, score: 4.8, monthGmv: 312500, status: 'approved', joinAt: '2025-09-20', bank: '农行建宁支行 6228****4019' },
    { id: 'm3', name: '荷香物业便民服务部', shortName: '物业自营服务', category: '上门服务', contact: '陈主管', phone: '0598-3980119', license: '物业企业内部直营结算', rate: 0.0, score: 4.9, monthGmv: 289000, status: 'approved', joinAt: '2025-06-01', bank: '中行建宁支行 4563****0011' },
    { id: 'm4', name: '万家便利超市', shortName: '万家便利', category: '日用百货', contact: '王经理', phone: '189****9001', license: '食品/百货营业执照', rate: 4.0, score: 4.7, monthGmv: 224800, status: 'approved', joinAt: '2025-10-05', bank: '工行建宁支行 6222****7721' },
    { id: 'm5', name: '康乐理疗推拿馆', shortName: '康乐理疗', category: '健康理疗', contact: '胡医师', phone: '159****7782', license: '卫生许可证及执业证已交', rate: 4.5, score: 4.6, monthGmv: 0, status: 'pending', joinAt: '2026-12-16', bank: '农信社 6214****3302' },
    { id: 'm6', name: '源味手工烘焙坊', shortName: '源味烘焙', category: '社区食堂', contact: '吴女士', phone: '135****9910', license: '小作坊登记证待补传健康证', rate: 3.5, score: 4.5, monthGmv: 0, status: 'pending', joinAt: '2026-12-15', bank: '建行 6217****1290' },
  ]

  const goods: GoodsAuditRow[] = [
    { id: 'g101', name: '青椒炒魔芋', merchantId: 'm1', merchantName: '绥城邻里食坊', category: '社区食堂', price: 1800, stock: 45, compliance: 'pass', lastChecked: '2026-12-15', onShelf: true },
    { id: 'g102', name: '红烧排骨套餐', merchantId: 'm1', merchantName: '绥城邻里食坊', category: '社区食堂', price: 2800, stock: 30, compliance: 'pass', lastChecked: '2026-12-15', onShelf: true },
    { id: 'g201', name: '建宁生态散养土鸡蛋（30枚）', merchantId: 'm2', merchantName: '闽中农家鲜蔬铺', category: '生鲜果蔬', price: 3600, stock: 68, compliance: 'pass', lastChecked: '2026-12-14', onShelf: true },
    { id: 'g202', name: '本地鲜摘牛奶草莓（500g）', merchantId: 'm2', merchantName: '闽中农家鲜蔬铺', category: '生鲜果蔬', price: 2990, stock: 22, compliance: 'pass', lastChecked: '2026-12-16', onShelf: true },
    { id: 'g301', name: '进口无标签散装干果礼袋', merchantId: 'm4', merchantName: '万家便利超市', category: '日用百货', price: 5800, stock: 12, compliance: 'warning', reason: '缺中文标签及保质期标识，需补齐后上架', lastChecked: '2026-12-16', onShelf: true },
    { id: 'g302', name: '农夫山泉天然饮用水（12瓶）', merchantId: 'm4', merchantName: '万家便利超市', category: '日用百货', price: 2200, stock: 120, compliance: 'pass', lastChecked: '2026-12-14', onShelf: true },
    { id: 'g303', name: '金龙鱼压榨一级菜籽油 5L', merchantId: 'm4', merchantName: '万家便利超市', category: '日用百货', price: 6990, stock: 40, compliance: 'pass', lastChecked: '2026-12-13', onShelf: true },
  ]

  const orders: OrderAuditRow[] = [
    { id: 'o1', no: 'SC20261216001', type: 'goods', merchantName: '绥城邻里食坊', buyer: '张先生', room: '3栋2单元501室', summary: '红烧排骨套餐 ×1，青椒炒魔芋 ×1', payAmount: 4600, feeAmount: 138, merchantNet: 4462, status: 'delivered', createTime: '2026-12-16 11:20' },
    { id: 'o2', no: 'SC20261216002', type: 'service', merchantName: '荷香物业便民服务部', buyer: '李女士', room: '5栋1单元702室', summary: '居家日常保洁（3小时）', payAmount: 12800, feeAmount: 0, merchantNet: 12800, status: 'serving', createTime: '2026-12-16 09:30' },
    { id: 'o3', no: 'SC20261215019', type: 'goods', merchantName: '闽中农家鲜蔬铺', buyer: '陈先生', room: '1栋1单元202室', summary: '本地鲜摘牛奶草莓 ×2', payAmount: 5980, feeAmount: 209, merchantNet: 5771, status: 'refunding', createTime: '2026-12-15 17:40', afterSaleReason: '部分草莓配送压伤，申请半额退款 ¥29.90' },
    { id: 'o4', no: 'SC20261215011', type: 'goods', merchantName: '万家便利超市', buyer: '郑先生', room: '3栋1单元1503室', summary: '金龙鱼压榨菜籽油 5L ×1', payAmount: 6990, feeAmount: 280, merchantNet: 6710, status: 'completed', createTime: '2026-12-15 10:15' },
    { id: 'o5', no: 'SC20261214023', type: 'service', merchantName: '荷香物业便民服务部', buyer: '张先生', room: '3栋2单元501室', summary: '入户水电安全体检', payAmount: 0, feeAmount: 0, merchantNet: 0, status: 'completed', createTime: '2026-12-14 14:00' },
  ]

  const settlements: SettlementRow[] = [
    { id: 'st1', cycle: '2026-12-W2', merchantId: 'm1', merchantName: '绥城邻里食坊', orderCount: 84, grossAmount: 234000, feeAmount: 7020, netAmount: 226980, status: 'wait_gen', bankAccount: '建行三明分行 6217****8812' },
    { id: 'st2', cycle: '2026-12-W2', merchantId: 'm2', merchantName: '闽中农家鲜蔬铺', orderCount: 62, grossAmount: 186500, feeAmount: 6528, netAmount: 179972, status: 'wait_pay', bankAccount: '农行建宁支行 6228****4019', genTime: '2026-12-16 09:00' },
    { id: 'st3', cycle: '2026-12-W1', merchantId: 'm4', merchantName: '万家便利超市', orderCount: 51, grossAmount: 158200, feeAmount: 6328, netAmount: 151872, status: 'paid', bankAccount: '工行建宁支行 6222****7721', genTime: '2026-12-09 09:00', payTime: '2026-12-09 16:30' },
    { id: 'st4', cycle: '2026-12-W1', merchantId: 'm1', merchantName: '绥城邻里食坊', orderCount: 79, grossAmount: 218000, feeAmount: 6540, netAmount: 211460, status: 'paid', bankAccount: '建行三明分行 6217****8812', genTime: '2026-12-09 09:00', payTime: '2026-12-09 16:32' },
  ]

  const reviews: ReviewRow[] = [
    { id: 'rv1', orderNo: 'SC20261215011', merchantName: '万家便利超市', targetName: '金龙鱼菜籽油 5L', ownerName: '郑先生', score: 5, tags: ['送货快', '日期新鲜'], content: '物业小哥半小时送到门口，日期很新。', createTime: '2026-12-15 11:40', reply: '感谢邻里支持，祝生活愉快！', handledStatus: 'normal' },
    { id: 'rv2', orderNo: 'SC20261214018', merchantName: '闽中农家鲜蔬铺', targetName: '有机西红柿/草莓组合', ownerName: '林女士', score: 2, tags: ['包装受损'], content: '底下一盒草莓有点挤压出水，希望换硬盒包装。', createTime: '2026-12-14 19:12', handledStatus: 'pending_fix' },
    { id: 'rv3', orderNo: 'SC20261214023', merchantName: '荷香物业便民服务部', targetName: '入户水电安全体检', ownerName: '张先生', score: 5, tags: ['专业细心', '免费便民'], content: '师傅还顺便帮忙拧紧了浴室松动开关，点赞！', createTime: '2026-12-14 16:15', handledStatus: 'normal' },
  ]

  const elderArchives: ElderArchiveRow[] = [
    { id: 'e1', careNo: 'YL-HX-0038', name: '张大爷', age: 78, gender: '男', room: '荷香东苑 3栋2单元501室', level: 'B', levelLabel: '中度照护 · 能力评估B级', healthTags: ['高血压随访', '助餐补贴'], emergencyContact: '张先生（子）', emergencyPhone: '138****5102', monthlySubsidy: 60000, usedSubsidy: 18500, authScope: ['助餐预约', '体检报告查看', '应急接警通知'] },
    { id: 'e2', careNo: 'YL-HX-0042', name: '陈奶奶', age: 82, gender: '女', room: '荷香东苑 1栋2单元302室', level: 'C', levelLabel: '重点照护 · 能力评估C级', healthTags: ['独居', '行动辅助', '高风险双确认'], emergencyContact: '陈女士（女）', emergencyPhone: '139****6011', monthlySubsidy: 90000, usedSubsidy: 42000, authScope: ['全项目代办', '健康实时告警', 'SOS联动'] },
    { id: 'e3', careNo: 'YL-HX-0051', name: '林爷爷', age: 71, gender: '男', room: '荷香东苑 5栋1单元702室', level: 'A', levelLabel: '自理关怀 · 能力评估A级', healthTags: ['血糖定期监测'], emergencyContact: '李女士（女）', emergencyPhone: '137****8891', monthlySubsidy: 30000, usedSubsidy: 8000, authScope: ['健康简报推送'] },
  ]

  const elderServices: ElderServiceItemRow[] = [
    { id: 'es1', category: '老年助餐', name: '营养午间配送餐（一荤两素）', unit: '份', priceMin: 1400, priceMax: 1800, subsidyEligible: true, riskLevel: 'normal', dur: '每日11:30前送达', status: 'active' },
    { id: 'es2', category: '上门助洁', name: '长者居家适老清扫', unit: '次', priceMin: 6000, priceMax: 8000, subsidyEligible: true, riskLevel: 'normal', dur: '约2小时', status: 'active' },
    { id: 'es3', category: '专业助浴', name: '防滑安全助浴陪护（高风险双确认）', unit: '次', priceMin: 12000, priceMax: 15000, subsidyEligible: true, riskLevel: 'high', dur: '约60分钟', status: 'active' },
    { id: 'es4', category: '陪同助医', name: '社区医院陪同挂号取药', unit: '次', priceMin: 9800, priceMax: 14800, subsidyEligible: true, riskLevel: 'high', dur: '约3小时', status: 'active' },
    { id: 'es5', category: '体征监测', name: '上门血压血糖测量建档', unit: '次', priceMin: 0, priceMax: 2000, subsidyEligible: false, riskLevel: 'normal', dur: '约30分钟', status: 'active' },
  ]

  const elderAlerts: ElderAlertRow[] = [
    { id: 'ea1', elderId: 'e2', elderName: '陈奶奶', room: '1栋2单元302室', alertType: '体征超阈', level: '紧急', detail: '清晨自测收缩压 164 mmHg（超阈值 150 mmHg）', targetNotify: '紧急联系人 + 物业值班室 + 社区家庭医生', createTime: '2026-12-16 08:18', status: 'pending' },
    { id: 'ea2', elderId: 'e1', elderName: '张大爷', room: '3栋2单元501室', alertType: '一键SOS', level: '紧急', detail: '客厅拉绳按钮触发测试/误触待核实', targetNotify: '紧急联系人张先生 + 值班班长', createTime: '2026-12-15 20:05', status: 'resolved', handleNote: '电话核实为老人误触，已回访确认安好' },
  ]

  const elderCaregivers: ElderCaregiverRow[] = [
    { id: 'cg1', name: '刘桂芳', cert: '高级养老护理员证', years: 7, score: 4.95, monthOrders: 38, todayOrders: 2, status: '服务中' },
    { id: 'cg2', name: '吴秀兰', cert: '养老护理员(中级)+急救证', years: 5, score: 4.91, monthOrders: 34, todayOrders: 1, status: '在岗' },
    { id: 'cg3', name: '郑建华', cert: '康复照护陪诊员', years: 4, score: 4.86, monthOrders: 26, todayOrders: 2, status: '在岗' },
  ]

  const staffs: StaffAccountRow[] = [
    { id: 'u1', username: 'admin', name: '陈经理', phone: '139****0001', role: 'manager', roleLabel: '物业经理', enabled: true, lastLogin: '2026-12-16 08:45' },
    { id: 'u2', username: 'finance01', name: '李会计', phone: '138****0023', role: 'finance', roleLabel: '财务结算', enabled: true, lastLogin: '2026-12-16 09:02' },
    { id: 'u3', username: 'kefu01', name: '张管家', phone: '137****0055', role: 'service', roleLabel: '社区客服', enabled: true, lastLogin: '2026-12-16 09:18' },
    { id: 'u4', username: 'repair01', name: '王主管', phone: '139****6688', role: 'repair', roleLabel: '工程主管', enabled: true, lastLogin: '2026-12-15 18:30' },
  ]

  const roleMatrix: RolePermissionMatrix[] = [
    { role: 'manager', roleLabel: '物业经理', perms: { bill: true, dun: true, repair: true, verify: true, mall: true, settle: true, elder: true, sys: true } },
    { role: 'finance', roleLabel: '财务结算', perms: { bill: true, dun: true, repair: false, verify: false, mall: false, settle: true, elder: false, sys: false } },
    { role: 'service', roleLabel: '社区客服', perms: { bill: false, dun: true, repair: true, verify: true, mall: true, settle: false, elder: true, sys: false } },
    { role: 'repair', roleLabel: '工程主管', perms: { bill: false, dun: false, repair: true, verify: false, mall: false, settle: false, elder: false, sys: false } },
  ]

  return {
    houses,
    verifies,
    bills,
    dunningTasks,
    repairs,
    workers,
    notices,
    merchants,
    goods,
    orders,
    settlements,
    reviews,
    elderArchives,
    elderServices,
    elderAlerts,
    elderCaregivers,
    staffs,
    roleMatrix,
  }
}

export const useAdminDataStore = defineStore('adminData', {
  state: () => createInitialAdminData(),

  getters: {
    badges(state) {
      return {
        verify: state.verifies.filter((v) => v.status === 'pending').length,
        repairs: state.repairs.filter((r) => r.status === 'pending').length,
        merchants: state.merchants.filter((m) => m.status === 'pending').length,
        goods: state.goods.filter((g) => g.compliance !== 'pass').length,
        orders: state.orders.filter((o) => o.status === 'refunding').length,
        settlement: state.settlements.filter((s) => s.status !== 'paid').length,
        elderHealth: state.elderAlerts.filter((a) => a.status === 'pending').length,
      }
    },
  },

  actions: {
    resetDemoData() {
      Object.assign(this, createInitialAdminData())
    },

    addHouse(payload: Omit<HouseRow, 'id' | 'members'>) {
      this.houses.unshift({
        ...payload,
        id: `h_${Date.now()}`,
        members: [{ name: payload.ownerName, relation: payload.type, phone: payload.phone, accessCard: `MJ-${Date.now().toString().slice(-6)}` }],
      })
    },

    approveVerify(id: string, validUntil?: string) {
      const row = this.verifies.find((v) => v.id === id)
      if (!row) return
      row.status = 'approved'
      row.validUntil = validUntil
      row.auditTime = nowTime()
      row.auditor = '当前管理员'
    },

    rejectVerify(id: string, reason: string) {
      const row = this.verifies.find((v) => v.id === id)
      if (!row) return
      row.status = 'rejected'
      row.rejectReason = reason
      row.auditTime = nowTime()
      row.auditor = '当前管理员'
    },

    generateMonthlyBills(cycle: string) {
      const exists = this.bills.some((b) => b.cycle === cycle)
      if (exists) return 0
      const created: BillRow[] = this.houses.slice(0, 5).map((h, i) => ({
        id: `b_${Date.now()}_${i}`,
        cycle,
        room: h.room.replace('荷香东苑 ', ''),
        ownerName: h.ownerName,
        item: '住宅日常物业管理费',
        formula: `${h.area}㎡ × 2.00元/㎡`,
        amount: h.area * 200,
        status: 'unpaid',
        dunCount: 0,
      }))
      this.bills.unshift(...created)
      return created.length
    },

    markBillPaid(id: string) {
      const b = this.bills.find((x) => x.id === id)
      if (!b || b.status === 'paid') return
      b.status = 'paid'
      b.paidTime = nowTime()
      b.payChannel = '线下核销/扫码补充'
      b.receiptNo = `SC${Date.now().toString().slice(-8)}`
    },

    dunBill(ids: string[]) {
      const t = nowTime()
      ids.forEach((id) => {
        const b = this.bills.find((x) => x.id === id)
        if (b && b.status === 'unpaid') {
          b.dunCount += 1
          b.lastDunTime = t
        }
      })
    },

    addDunningLog(id: string, channel: string, note: string, operator = '当前操作员') {
      const d = this.dunningTasks.find((x) => x.id === id)
      if (!d) return
      const t = nowTime()
      d.lastAction = `${t.slice(0, 10)} ${note}`
      d.logs.unshift({ time: t, channel, note, operator })
    },

    dispatchRepair(id: string, workerName: string) {
      const r = this.repairs.find((x) => x.id === id)
      if (!r) return
      r.status = 'processing'
      r.workerName = workerName
      r.timeline.push({ time: nowTime(), text: `已指派给【${workerName}】上门处理` })
    },

    advanceRepair(id: string, status: RepairRow['status'], note: string) {
      const r = this.repairs.find((x) => x.id === id)
      if (!r) return
      r.status = status
      r.timeline.push({ time: nowTime(), text: note })
    },

    publishNotice(payload: { title: string; type: NoticeRow['type']; top: boolean; content: string; publisher: string }) {
      this.notices.unshift({
        id: `n_${Date.now()}`,
        title: payload.title,
        type: payload.type,
        top: payload.top,
        content: payload.content,
        publisher: payload.publisher,
        publishTime: nowTime(),
        readCount: 1,
        totalCount: 420,
      })
    },

    auditMerchant(id: string, status: MerchantRow['status']) {
      const m = this.merchants.find((x) => x.id === id)
      if (m) m.status = status
    },

    updateMerchantRate(id: string, rate: number) {
      const m = this.merchants.find((x) => x.id === id)
      if (m) m.rate = rate
    },

    toggleGoodsShelf(id: string, onShelf: boolean, reason?: string) {
      const g = this.goods.find((x) => x.id === id)
      if (!g) return
      g.onShelf = onShelf
      g.compliance = onShelf ? 'pass' : 'blocked'
      g.reason = onShelf ? undefined : reason || '管理员合规下架整改'
      g.lastChecked = nowTime().slice(0, 10)
    },

    arbitrateOrder(id: string, result: string, nextStatus: OrderAuditRow['status']) {
      const o = this.orders.find((x) => x.id === id)
      if (!o) return
      o.arbitrationResult = result
      o.status = nextStatus
    },

    advanceSettlement(id: string, status: SettlementRow['status']) {
      const s = this.settlements.find((x) => x.id === id)
      if (!s) return
      s.status = status
      if (status === 'wait_pay') s.genTime = nowTime()
      if (status === 'paid') s.payTime = nowTime()
    },

    replyReview(id: string, reply: string) {
      const r = this.reviews.find((x) => x.id === id)
      if (r) r.reply = reply
    },

    handleReviewFix(id: string, note: string) {
      const r = this.reviews.find((x) => x.id === id)
      if (!r) return
      r.handledStatus = 'resolved'
      r.handleNote = note
    },

    addElderArchive(payload: Omit<ElderArchiveRow, 'id' | 'careNo' | 'usedSubsidy'>) {
      this.elderArchives.unshift({
        ...payload,
        id: `e_${Date.now()}`,
        careNo: `YL-HX-${String(this.elderArchives.length + 55).padStart(4, '0')}`,
        usedSubsidy: 0,
      })
    },

    updateElderService(id: string, patch: Partial<ElderServiceItemRow>) {
      const s = this.elderServices.find((x) => x.id === id)
      if (s) Object.assign(s, patch)
    },

    handleElderAlert(id: string, note: string) {
      const a = this.elderAlerts.find((x) => x.id === id)
      if (!a) return
      a.status = 'resolved'
      a.handleNote = note
    },

    simulateAlert() {
      this.elderAlerts.unshift({
        id: `ea_${Date.now()}`,
        elderId: 'e1',
        elderName: '张大爷',
        room: '3栋2单元501室',
        alertType: '体征超阈',
        level: '关注',
        detail: '晚间测量空腹血糖 8.4 mmol/L（略高于目标上限）',
        targetNotify: '紧急联系人张先生 + 居家养老专员',
        createTime: nowTime(),
        status: 'pending',
      })
    },

    addStaff(payload: Omit<StaffAccountRow, 'id' | 'lastLogin'>) {
      this.staffs.unshift({
        ...payload,
        id: `u_${Date.now()}`,
        lastLogin: '暂未登录',
      })
    },

    toggleStaff(id: string) {
      const u = this.staffs.find((x) => x.id === id)
      if (u) u.enabled = !u.enabled
    },

    toggleRolePerm(role: RolePermissionMatrix['role'], key: string, val: boolean) {
      const item = this.roleMatrix.find((r) => r.role === role)
      if (item) item.perms[key] = val
    },
  },

  persist: import.meta.env.VITE_DEMO === 'true' ? false : {
    key: 'sc_admin_demo_data_v1',
    storage: import.meta.env.VITE_DEMO === 'true' ? sessionStorage : localStorage,
  },
})
