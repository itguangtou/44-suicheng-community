import { marketing } from '../../../api/modules/marketing'
import { userStore } from '../../../store/userStore'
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
  public: '开放自领',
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
  active: boolean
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
      start: '',
      end: '',
      scope: '报名参加的商家',
      budgetYuan: '2000',
    },
  },

  onShow() {
    this.refresh()
  },

  owners: [] as OwnerRecord[],
  batchKey: '',
  async refresh() {
    const snapshot = await marketing.dashboard().catch(() => null)
    if (!snapshot) return
    this.owners = snapshot.owners
    const { role, policy, used } = snapshot
    const monthLeft = Math.max(0, policy.monthBudget - used)
    const manager = role === 'manager'
    const roles = this.data.perm.roles.map(r => ({ ...r, on: r.key === role }))
    const perm = {
      ...this.data.perm, ...policy, role, roles, roleName: roles.find(r => r.on)?.name || '',
      approveCreate: true, monthUsed: used, monthLeft, monthLeftText: yuan(monthLeft),
      monthUsedText: yuan(used), monthBudgetText: yuan(policy.monthBudget), approveAmountText: yuan(policy.approveAmount),
      budgetRate: policy.monthBudget ? Math.round(used * 100 / policy.monthBudget) : 0,
      canCreate: role !== 'service', canGrant: role !== 'service', canApprove: manager, canConfig: manager,
    }
    const summarize = (values: string[]) => [...new Set(values)].map(key => ({
      key, name: key, count: values.filter(v => v === key).length,
    }))
    const targets = { total: this.owners.length, buildings: summarize(this.owners.map(o => o.building)),
      tags: summarize(this.owners.reduce<string[]>((all,o) => all.concat(o.tags),[])) }
    const coupons: CouponView[] = snapshot.coupons.map((c) => {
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
        active: c.status === 'on' || c.status === 'public',
        canGrant: (c.status === 'on' || c.status === 'public') && left > 0 && perm.canGrant,
      }
    })

    const promos: PromoView[] = snapshot.promos.map((p) => ({
      ...p, orders: Number(p.orders||0), gmv: Number(p.gmv||0), couponUsed: 0, savingText:yuan(Number(p.saving||0)),
      period: `${p.start} 至 ${p.end}`,
      statusText: p.status === 'on' ? '进行中' : p.status === 'pending' ? '待启动' : '已结束',
      budgetText: yuan(p.budget),
      gmvText: yuan(p.gmv || 0),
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
      ownerCount: snapshot.owners.length, community: userStore.communityName,
      coupons,
      promos,
      records: snapshot.records,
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
      wx.showToast({ title: c.active ? '当前库存或权限不足' : `当前状态：${c.statusText}`, icon: 'none' })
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
    this.batchKey = ''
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
    const rows = this.owners.filter(o =>
      (!this.data.ownerBuildingFilter || o.building === this.data.ownerBuildingFilter) &&
      (o.name+o.phone+o.label).includes(this.data.ownerKeyword.trim())).map((o) => ({
      ...o, tagNames: o.tags,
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

  async confirmGrant() {
    if (!this.data.grantCoupon.id || this.data.grantCount <= 0) return
    const mode = this.data.grantMode
    const targetValue = mode === 'building' ? this.data.grantBuilding : mode === 'tag' ? this.data.grantTag : ''
    if (!this.batchKey) this.batchKey = Date.now() + '-' + Math.random().toString(36).slice(2)
    const count = await marketing.save('grant', {
      key: this.batchKey,
      couponId: this.data.grantCoupon.id,
      targetType: mode,
      targetValue,
      targetText: this.data.grantLabel,
      ownerIds: this.data.selectedIds,
      perUser: this.data.grantPer,
      note: this.data.grantNote.trim(),
    })
    this.batchKey = ''
    this.batchKey = ''
    this.setData({ showGrant: false })
    this.refresh()
    wx.showToast({ title: `成功发放 ${count} 张`, icon: 'success' })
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

  async saveCreate() {
    const f = this.data.form
    await marketing.save('vouchers', {
      name: f.name.trim(), type: f.type, amount: Math.round(Number(f.amountYuan)*100),
      threshold: Math.round(Number(f.thresholdYuan)*100), total: Number(f.total),
      validDays: Number(f.validDays), perUser: f.perUser, desc: f.desc, status: 'pending',
    })
    this.setData({ showCreate: false })
    await this.refresh()
    wx.showToast({ title: '已提交审批', icon: 'success' })
  },

  async change(id: string, action: string, note = '') {
    await marketing.save('vouchers/' + id, { action, note }, 'PUT')
    await this.refresh()
  },
  submitCoupon(e: WechatMiniprogram.BaseEvent) { this.change(e.currentTarget.dataset.id, 'submit') },
  removeCoupon(e: WechatMiniprogram.BaseEvent) { this.change(e.currentTarget.dataset.id, 'delete') },
  async togglePublic(e: WechatMiniprogram.BaseEvent) {
    const voucher = this.data.coupons.find(c => c.id === e.currentTarget.dataset.id)
    if (!voucher || !voucher.active || !this.data.perm.canApprove) return
    const publish = voucher.status === 'on'
    const result = await wx.showModal({
      title: publish ? '开放住户自领？' : '停止住户自领？',
      content: publish ? '本小区所有已认证住户均可领取该券，与定向发放共用库存、个人限额和月度预算。' : '该券将从领券中心下架，已领取的券仍然有效。',
      confirmText: publish ? '开放自领' : '停止自领',
    })
    if (result.confirm) await this.change(voucher.id, publish ? 'publish' : 'unpublish')
  },
  toggleCoupon(e: WechatMiniprogram.BaseEvent) { this.change(e.currentTarget.dataset.id, 'toggle') },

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

  async confirmReview() {
    const id = this.data.reviewTarget.id
    if (!id) return
    await this.change(id, this.data.reviewPass ? 'approve' : 'reject', this.data.reviewNote.trim())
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
            start: '',
            end: '',
            scope: '报名参加的商家',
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

  async savePromo() {
    const f = this.data.promoForm
    await marketing.save('promos', { ...f, id: this.data.promoEditing, budget: Math.round(Number(f.budgetYuan)*100), status: 'pending' })
    this.setData({ showPromo: false })
    this.refresh()
  },

  async updatePromo(id: string, remove: boolean) {
    const promo = this.data.promos.find(p => p.id === id)
    if (!promo) return
    if (remove && !(await wx.showModal({ title: '确定删除活动？' })).confirm) return
    await marketing.save('promos', { ...promo, status: remove ? 'deleted' : promo.status === 'on' ? 'ended' : 'on' })
    this.refresh()
  },
  togglePromo(e: WechatMiniprogram.BaseEvent) { this.updatePromo(e.currentTarget.dataset.id,false) },
  deletePromo(e: WechatMiniprogram.BaseEvent) { this.updatePromo(e.currentTarget.dataset.id,true) },
  async configure(key: string,value: boolean | number) {
    if (!this.data.perm.canConfig) return
    const { allowIndividual, grantLimit, approveAmount, monthBudget } = this.data.perm
    await marketing.save('policy', { allowIndividual, grantLimit, approveAmount, monthBudget, [key]: value },'PUT')
    await this.refresh()
  },
  toggleSwitch(e: WechatMiniprogram.SwitchChange) { this.configure('allowIndividual',e.detail.value) },
  chooseAmountLimit(e: WechatMiniprogram.BaseEvent) { this.configure('approveAmount',Number(e.currentTarget.dataset.v)) },
  chooseGrantLimit(e: WechatMiniprogram.BaseEvent) { this.configure('grantLimit',Number(e.currentTarget.dataset.v)) },
  async budget() {
    if (!this.data.perm.canConfig) return
    const result = await wx.showModal({ title: '本月预算（元）', editable: true })
    if (result.confirm && result.content?.trim()) this.configure('monthBudget',Math.round(Number(result.content)*100))
  },
})
