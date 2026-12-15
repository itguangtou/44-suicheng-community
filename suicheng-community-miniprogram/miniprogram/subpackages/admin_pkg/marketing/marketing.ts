import { communityStore, yuan, yuanShort } from '../../../store/communityStore'
import type { CouponGrantRecord, CouponItem, OwnerRecord, PromoItem } from '../../../types/entity'

const PERM_MATRIX = [
  { name: '新建优惠券', m: '支持', o: '支持', s: '无' },
  { name: '提交审核', m: '支持', o: '支持', s: '无' },
  { name: '审批优惠券', m: '支持', o: '无', s: '无' },
  { name: '规则内发放', m: '支持', o: '支持', s: '无' },
  { name: '超限发放', m: '支持', o: '无', s: '无' },
  { name: '修改规则', m: '支持', o: '无', s: '无' },
  { name: '查看记录', m: '支持', o: '支持', s: '支持' },
]

const CREATE_TYPES = [
  { key: 'mall', name: '社区商城' },
  { key: 'fee', name: '物业缴费' },
  { key: 'service', name: '家政服务' },
] as const

const PER_OPTIONS = [1, 2, 3, 5]
const AMOUNT_LIMITS = [1000, 2000, 3000, 5000]
const GRANT_LIMITS = [100, 200, 500]
const PROMO_TYPES = ['满减', '限时折扣', '满赠', '新客专享']

const COUPON_STATUS: Record<CouponItem['status'], string> = {
  draft: '草稿',
  pending: '待审核',
  on: '发放中',
  paused: '已暂停',
  rejected: '已驳回',
  ended: '已结束',
}

interface CouponView extends CouponItem {
  amountText: string
  thresholdText: string
  left: number
  useRate: number
  budgetText: string
  statusText: string
  canReview: boolean
  canSubmit: boolean
  canGrant: boolean
}

interface PromoView extends PromoItem {
  period: string
  statusText: string
  budgetText: string
  gmvText: string
}

Page({
  data: {
    community: '荷香东苑',
    ownerCount: 0,
    tab: 'coupon' as 'coupon' | 'promo' | 'record' | 'perm',
    coupons: [] as CouponView[],
    promos: [] as PromoView[],
    records: [] as CouponGrantRecord[],
    sum: { issued: 0, pending: 0 },
    promoSum: { on: 0, orders: 0, gmvText: '0.00', budgetText: '0.00' },
    perm: communityStore.marketingPermView(),
    matrix: PERM_MATRIX,
    amountLimits: AMOUNT_LIMITS,
    grantLimits: GRANT_LIMITS,

    showGrant: false,
    grantCoupon: {} as Partial<CouponView>,
    grantMode: 'all' as 'all' | 'building' | 'tag' | 'custom',
    grantBuilding: '',
    grantTag: '',
    grantPer: 1,
    grantNote: '',
    grantCount: 0,
    grantPeople: 0,
    grantLabel: '全体业主',
    grantCapped: false,
    perOptions: PER_OPTIONS,
    targets: communityStore.ownerTargets(),

    ownerKeyword: '',
    ownerBuildingFilter: '',
    buildingFilters: [] as Array<{ key: string; name: string }>,
    ownerRows: [] as Array<OwnerRecord & { checked: boolean }>,
    selectedIds: [] as string[],
    selectedCount: 0,

    showCreate: false,
    createTypes: CREATE_TYPES,
    form: {
      name: '',
      type: 'mall' as 'mall' | 'fee' | 'service',
      amountYuan: '',
      thresholdYuan: '',
      total: '',
      validDays: '15',
      perUser: 1,
      desc: '',
    },
    formCost: '0.00',
    formNeedApprove: false,

    showReview: false,
    reviewTarget: {} as Partial<CouponView>,
    reviewNote: '',
    reviewPass: true,

    showPromo: false,
    promoEditing: '',
    promoTypes: PROMO_TYPES,
    promoForm: {
      name: '',
      type: '满减',
      rule: '',
      start: '2026-12-01',
      end: '2026-12-15',
      scope: '社区商城全部商家',
      budgetYuan: '2000',
    },
  },

  onShow() {
    this.refresh()
  },

  refresh() {
    const perm = communityStore.marketingPermView()
    const targets = communityStore.ownerTargets()
    const coupons: CouponView[] = communityStore.data.coupons.map((c) => {
      const left = Math.max(0, c.total - c.issued)
      return {
        ...c,
        amountText: yuanShort(c.amount),
        thresholdText: yuanShort(c.threshold),
        left,
        useRate: c.issued ? Math.round((c.used / c.issued) * 100) : 0,
        budgetText: yuan(c.amount * c.total),
        statusText: COUPON_STATUS[c.status] || c.status,
        canReview: c.status === 'pending' && perm.canApprove,
        canSubmit: (c.status === 'draft' || c.status === 'rejected') && perm.canCreate,
        canGrant: c.status === 'on' && left > 0 && perm.canGrant,
      }
    })

    const promos: PromoView[] = communityStore.data.promos.map((p) => ({
      ...p,
      period: `${p.start} 至 ${p.end}`,
      statusText: p.status === 'on' ? '进行中' : p.status === 'pending' ? '待启动' : '已结束',
      budgetText: yuan(p.budget),
      gmvText: yuan(p.gmv),
    }))

    const onPromos = promos.filter((p) => p.status === 'on')
    const promoSum = {
      on: onPromos.length,
      orders: promos.reduce((a, p) => a + p.orders, 0),
      gmvText: yuan(promos.reduce((a, p) => a + p.gmv, 0)),
      budgetText: yuan(promos.reduce((a, p) => a + p.budget, 0)),
    }

    const buildingFilters = [{ key: '', name: '全部楼栋' }].concat(
      targets.buildings.map((b) => ({ key: b.name, name: b.name })),
    )

    this.setData({
      ownerCount: communityStore.data.owners.length,
      coupons,
      promos,
      records: communityStore.data.grants,
      sum: {
        issued: coupons.reduce((a, c) => a + c.issued, 0),
        pending: coupons.filter((c) => c.status === 'pending').length,
      },
      promoSum,
      perm,
      targets,
      buildingFilters,
      grantBuilding: this.data.grantBuilding || (targets.buildings[0]?.name || ''),
      grantTag: this.data.grantTag || (targets.tags[0]?.key || ''),
    })
  },

  switchTab(e: WechatMiniprogram.BaseEvent) {
    this.setData({ tab: e.currentTarget.dataset.tab as 'coupon' | 'promo' | 'record' | 'perm' })
  },

  showRule() {
    wx.showModal({
      title: '营销发放规范',
      content: '新建高面额券或超预算发券需由物业经理审批；所有发券操作与接收业主均保留完整发放台账。',
      showCancel: false,
      confirmText: '知道了',
    })
  },

  /* -------- 发券弹层 -------- */
  openGrant(e: WechatMiniprogram.BaseEvent) {
    const id = String(e.currentTarget.dataset.id)
    const c = this.data.coupons.find((x) => x.id === id)
    if (!c) return
    if (!c.canGrant) {
      wx.showToast({ title: c.status === 'on' ? '当前库存或权限不足' : `当前状态：${c.statusText}`, icon: 'none' })
      return
    }
    this.setData(
      {
        showGrant: true,
        grantCoupon: c,
        grantMode: 'all',
        grantPer: 1,
        grantNote: '',
        selectedIds: [],
      },
      () => {
        this.refreshOwnerList()
        this.recalcGrant()
      },
    )
  },

  closeGrant() {
    this.setData({ showGrant: false })
  },

  chooseGrantMode(e: WechatMiniprogram.BaseEvent) {
    const mode = e.currentTarget.dataset.mode as 'all' | 'building' | 'tag' | 'custom'
    if (mode === 'custom' && !this.data.perm.allowIndividual) {
      wx.showToast({ title: '规则已关闭定向到单个业主', icon: 'none' })
      return
    }
    this.setData({ grantMode: mode }, () => this.recalcGrant())
  },

  chooseBuilding(e: WechatMiniprogram.BaseEvent) {
    this.setData({ grantBuilding: String(e.currentTarget.dataset.key) }, () => this.recalcGrant())
  },

  chooseTag(e: WechatMiniprogram.BaseEvent) {
    this.setData({ grantTag: String(e.currentTarget.dataset.key) }, () => this.recalcGrant())
  },

  chooseGrantPer(e: WechatMiniprogram.BaseEvent) {
    this.setData({ grantPer: Number(e.currentTarget.dataset.per) }, () => this.recalcGrant())
  },

  onGrantNote(e: WechatMiniprogram.Input) {
    this.setData({ grantNote: e.detail.value })
  },

  onOwnerSearch(e: WechatMiniprogram.Input) {
    this.setData({ ownerKeyword: e.detail.value }, () => this.refreshOwnerList())
  },

  chooseOwnerBuilding(e: WechatMiniprogram.BaseEvent) {
    this.setData({ ownerBuildingFilter: String(e.currentTarget.dataset.key) }, () => this.refreshOwnerList())
  },

  refreshOwnerList() {
    const rows = communityStore.ownerList(this.data.ownerKeyword, this.data.ownerBuildingFilter).map((o) => ({
      ...o,
      checked: this.data.selectedIds.indexOf(o.id) > -1,
    }))
    this.setData({ ownerRows: rows, selectedCount: this.data.selectedIds.length })
  },

  toggleOwner(e: WechatMiniprogram.BaseEvent) {
    const id = String(e.currentTarget.dataset.id)
    const next = this.data.selectedIds.slice()
    const idx = next.indexOf(id)
    if (idx > -1) next.splice(idx, 1)
    else next.push(id)
    this.setData({ selectedIds: next }, () => {
      this.refreshOwnerList()
      this.recalcGrant()
    })
  },

  selectAllVisible() {
    const next = this.data.selectedIds.slice()
    this.data.ownerRows.forEach((o) => {
      if (next.indexOf(o.id) === -1) next.push(o.id)
    })
    this.setData({ selectedIds: next }, () => {
      this.refreshOwnerList()
      this.recalcGrant()
    })
  },

  clearSelected() {
    this.setData({ selectedIds: [] }, () => {
      this.refreshOwnerList()
      this.recalcGrant()
    })
  },

  recalcGrant() {
    const mode = this.data.grantMode
    const t = this.data.targets
    let people = 0
    let label = '全体业主'
    if (mode === 'all') {
      people = t.total
      label = '全体业主'
    } else if (mode === 'building') {
      const b = t.buildings.find((x) => x.key === this.data.grantBuilding)
      people = b ? b.count : 0
      label = this.data.grantBuilding
    } else if (mode === 'tag') {
      const tg = t.tags.find((x) => x.key === this.data.grantTag)
      people = tg ? tg.count : 0
      label = tg ? tg.name : ''
    } else {
      people = this.data.selectedIds.length
      label = `已选 ${people} 位业主`
    }
    const req = people * this.data.grantPer
    const left = this.data.grantCoupon.left || 0
    this.setData({
      grantPeople: people,
      grantCount: Math.min(req, left),
      grantLabel: label,
      grantCapped: req > left,
    })
  },

  confirmGrant() {
    if (!this.data.grantCoupon.id || this.data.grantCount <= 0) return
    const mode = this.data.grantMode
    const targetValue = mode === 'building' ? this.data.grantBuilding : mode === 'tag' ? this.data.grantTag : ''
    const res = communityStore.grantCoupon({
      couponId: this.data.grantCoupon.id,
      targetType: mode,
      targetValue,
      targetText: this.data.grantLabel,
      ownerIds: this.data.selectedIds,
      perUser: this.data.grantPer,
      note: this.data.grantNote.trim(),
    })
    if (!res.ok) {
      wx.showToast({ title: res.msg || '发放失败', icon: 'none' })
      return
    }
    this.setData({ showGrant: false })
    this.refresh()
    wx.showToast({ title: `成功发放 ${res.count} 张`, icon: 'success' })
  },

  /* -------- 新建优惠券 -------- */
  openCreate() {
    if (!this.data.perm.canCreate) {
      wx.showToast({ title: '当前身份无新建权限', icon: 'none' })
      return
    }
    this.setData({
      showCreate: true,
      form: { name: '', type: 'mall', amountYuan: '', thresholdYuan: '', total: '', validDays: '15', perUser: 1, desc: '' },
      formCost: '0.00',
      formNeedApprove: this.data.perm.approveCreate,
    })
  },

  closeCreate() {
    this.setData({ showCreate: false })
  },

  chooseCreateType(e: WechatMiniprogram.BaseEvent) {
    this.setData({ 'form.type': e.currentTarget.dataset.key as 'mall' | 'fee' | 'service' })
  },

  chooseFormPer(e: WechatMiniprogram.BaseEvent) {
    this.setData({ 'form.perUser': Number(e.currentTarget.dataset.per) })
  },

  onCreateField(e: WechatMiniprogram.Input) {
    const key = String(e.currentTarget.dataset.key)
    const form = { ...this.data.form, [key]: e.detail.value }
    const amtFen = Math.round((Number(form.amountYuan) || 0) * 100)
    const cnt = Math.round(Number(form.total) || 0)
    const cost = amtFen * cnt
    const p = this.data.perm
    const needApprove = p.approveCreate || amtFen >= p.approveAmount || cost > p.monthLeft
    this.setData({ form, formCost: yuan(cost), formNeedApprove: needApprove })
  },

  saveCreate() {
    const res = communityStore.createCoupon(this.data.form)
    if (!res.ok) {
      wx.showToast({ title: res.msg || '创建失败', icon: 'none' })
      return
    }
    this.setData({ showCreate: false })
    this.refresh()
    wx.showToast({ title: res.needApprove ? '已提交审批' : '已发布生效', icon: 'success' })
  },

  submitCoupon(e: WechatMiniprogram.BaseEvent) {
    communityStore.submitCoupon(String(e.currentTarget.dataset.id))
    this.refresh()
    wx.showToast({ title: '已重提审核', icon: 'success' })
  },

  removeCoupon(e: WechatMiniprogram.BaseEvent) {
    communityStore.deleteCoupon(String(e.currentTarget.dataset.id))
    this.refresh()
    wx.showToast({ title: '已删除', icon: 'none' })
  },

  toggleCoupon(e: WechatMiniprogram.BaseEvent) {
    communityStore.toggleCoupon(String(e.currentTarget.dataset.id))
    this.refresh()
  },

  /* -------- 审批 -------- */
  openReview(e: WechatMiniprogram.BaseEvent) {
    const id = String(e.currentTarget.dataset.id)
    const pass = String(e.currentTarget.dataset.pass) === '1'
    const target = this.data.coupons.find((x) => x.id === id)
    if (!target) return
    this.setData({ showReview: true, reviewTarget: target, reviewPass: pass, reviewNote: '' })
  },

  closeReview() {
    this.setData({ showReview: false })
  },

  onReviewNote(e: WechatMiniprogram.Input) {
    this.setData({ reviewNote: e.detail.value })
  },

  confirmReview() {
    if (!this.data.reviewTarget.id) return
    const res = communityStore.reviewCoupon(this.data.reviewTarget.id, this.data.reviewPass, this.data.reviewNote.trim())
    if (!res.ok) {
      wx.showToast({ title: res.msg || '操作失败', icon: 'none' })
      return
    }
    this.setData({ showReview: false })
    this.refresh()
    wx.showToast({ title: this.data.reviewPass ? '已审批通过' : '已驳回', icon: 'success' })
  },

  /* -------- 活动管理 -------- */
  openPromo(e: WechatMiniprogram.BaseEvent) {
    if (!this.data.perm.canCreate) {
      wx.showToast({ title: '当前身份无编辑权限', icon: 'none' })
      return
    }
    const id = e.currentTarget.dataset.id ? String(e.currentTarget.dataset.id) : ''
    const existing = id ? this.data.promos.find((x) => x.id === id) : undefined
    this.setData({
      showPromo: true,
      promoEditing: id,
      promoForm: existing
        ? {
            name: existing.name,
            type: existing.type,
            rule: existing.rule,
            start: existing.start,
            end: existing.end,
            scope: existing.scope,
            budgetYuan: yuanShort(existing.budget),
          }
        : {
            name: '',
            type: '满减',
            rule: '',
            start: '2026-12-01',
            end: '2026-12-15',
            scope: '社区商城全部商家',
            budgetYuan: '2000',
          },
    })
  },

  closePromo() {
    this.setData({ showPromo: false })
  },

  onPromoField(e: WechatMiniprogram.Input) {
    const key = String(e.currentTarget.dataset.key)
    this.setData({ [`promoForm.${key}`]: e.detail.value })
  },

  choosePromoType(e: WechatMiniprogram.BaseEvent) {
    this.setData({ 'promoForm.type': String(e.currentTarget.dataset.type) })
  },

  savePromo() {
    const f = this.data.promoForm
    if (!f.name.trim() || !f.rule.trim()) {
      wx.showToast({ title: '请填写活动名称与规则', icon: 'none' })
      return
    }
    communityStore.upsertPromo(this.data.promoEditing, f)
    this.setData({ showPromo: false })
    this.refresh()
    wx.showToast({ title: '活动已保存', icon: 'success' })
  },

  togglePromo(e: WechatMiniprogram.BaseEvent) {
    communityStore.togglePromo(String(e.currentTarget.dataset.id))
    this.refresh()
  },

  deletePromo(e: WechatMiniprogram.BaseEvent) {
    const ok = communityStore.deletePromo(String(e.currentTarget.dataset.id))
    if (!ok) {
      wx.showToast({ title: '进行中活动不可直接删除', icon: 'none' })
      return
    }
    this.refresh()
    wx.showToast({ title: '已删除活动', icon: 'none' })
  },

  /* -------- 角色权限设置 -------- */
  chooseRole(e: WechatMiniprogram.BaseEvent) {
    communityStore.setMarketingRole(e.currentTarget.dataset.key as 'manager' | 'operator' | 'service')
    this.refresh()
    wx.showToast({ title: '已切换操作身份', icon: 'none' })
  },

  toggleSwitch(e: WechatMiniprogram.SwitchChange) {
    if (!this.data.perm.canConfig) {
      wx.showToast({ title: '仅物业经理可调整规则', icon: 'none' })
      this.refresh()
      return
    }
    const key = e.currentTarget.dataset.key as 'approveCreate' | 'allowIndividual'
    communityStore.updateMarketingPerm(key, e.detail.value)
    this.refresh()
  },

  chooseAmountLimit(e: WechatMiniprogram.BaseEvent) {
    if (!this.data.perm.canConfig) {
      wx.showToast({ title: '仅物业经理可调整规则', icon: 'none' })
      return
    }
    communityStore.updateMarketingPerm('approveAmount', Number(e.currentTarget.dataset.v))
    this.refresh()
  },

  chooseGrantLimit(e: WechatMiniprogram.BaseEvent) {
    if (!this.data.perm.canConfig) {
      wx.showToast({ title: '仅物业经理可调整规则', icon: 'none' })
      return
    }
    communityStore.updateMarketingPerm('grantLimit', Number(e.currentTarget.dataset.v))
    this.refresh()
  },
})
