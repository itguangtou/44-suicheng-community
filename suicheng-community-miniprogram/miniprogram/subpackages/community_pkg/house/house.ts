import { demoImage } from '../../../utils/demoImage'
import { resolveMediaUrl } from '../../../api/request'
import { authApi } from '../../../api/modules/auth'
import { houseApi, type HouseMemberVo, type HouseTreeBuilding } from '../../../api/modules/house'
import { userStore } from '../../../store/userStore'

const RELATIONS = ['本人', '配偶', '子女', '租户', '监护家属'] as const

interface HouseMemberView extends HouseMemberVo {
  expired: boolean
  statusText: string
  statusClass: string
}

const toFullUrl = resolveMediaUrl

Page({
  data: {
    isDemo:false,
    communityName: '荷香东苑',
    loading: false,
    submitting: false,
    houses: [] as HouseMemberView[],
    approvedHouses: [] as HouseMemberView[],
    applyRecords: [] as HouseMemberView[],
    editingMemberId: '' as string | number,
    communities: [] as Array<{ id: number | string; name: string }>,
    communityIndex: 0,
    selectedCommunityId: '' as string | number,
    selectedCommunityName: '',
    houseTree: [] as HouseTreeBuilding[],
    multiRange: [[], [], []] as string[][],
    multiIndex: [0, 0, 0],
    selectedHouseId: '' as string | number,
    selectedHouseLabel: '',
    showForm: false,
    applicantName: '',
    phone: '',
    types: [...RELATIONS],
    typeIndex: 0,
    certInfo: '',
    certUrls: [] as string[],
    certPreviewUrls: [] as string[],
  },

  onShow() {
    this.setData({isDemo:!!userStore.demo})
    this.setData({ communityName: userStore.communityName || '荷香东苑' })
    this.refresh()
  },

  async refresh() {
    if (!userStore.isLoggedIn) {
      this.setData({ houses: [], approvedHouses: [], applyRecords: [] })
      return
    }
    this.setData({ loading: true })
    try {
      const records = await houseApi.listMyMembers()
      const houses: HouseMemberView[] = (records || []).map((item) => {
        const expired = !!item.validUntil && item.validUntil < new Date(Date.now()+28800000).toISOString().slice(0,10)
        const statusText = expired ? '已过期' :
          item.authStatus === 'approved' ? '已认证' : item.authStatus === 'rejected' ? '已驳回' : '审核中'
        const statusClass = expired ? 'tag-warn' :
          item.authStatus === 'approved' ? 'tag-owner' : item.authStatus === 'rejected' ? 'tag-danger' : 'tag-warn'
        return {
          ...item,
          fullRoom: item.fullRoom || `房屋 #${item.houseId}`,
          area: item.area || 0,
          expired, statusText,
          statusClass,
        }
      })
      const approvedHouses = houses.filter((h) => h.authStatus === 'approved')
      const applyRecords = houses.filter((h) => h.authStatus !== 'approved')
      this.setData({ houses, approvedHouses, applyRecords })
    } catch {
      // request 层已提示
    } finally {
      this.setData({ loading: false })
    }
  },

  buildMultiRange(tree: HouseTreeBuilding[], bIdx: number, uIdx: number): string[][] {
    const buildings = tree.map((b) => b.building)
    const units = tree[bIdx]?.units.map((u) => u.unit) || []
    const rooms = tree[bIdx]?.units[uIdx]?.rooms.map((r) => `${r.roomNo} (${r.area}㎡)`) || []
    return [buildings, units, rooms]
  },

  syncSelectedRoom(tree: HouseTreeBuilding[], indices: number[]) {
    const [bIdx, uIdx, rIdx] = indices
    const room = tree[bIdx]?.units[uIdx]?.rooms[rIdx]
    if (!room) {
      this.setData({ selectedHouseId: '', selectedHouseLabel: '' })
      return
    }
    this.setData({
      selectedHouseId: room.id,
      selectedHouseLabel: `${room.fullRoom}（${room.area}㎡）`,
    })
  },

  async loadHouseTree(communityId: number | string) {
    try {
      const tree = await houseApi.getHouseTree(communityId)
      if (!tree || tree.length === 0) {
        this.setData({
          houseTree: [],
          multiRange: [[], [], []],
          multiIndex: [0, 0, 0],
          selectedHouseId: '',
          selectedHouseLabel: '',
        })
        return
      }
      const multiIndex = [0, 0, 0]
      const multiRange = this.buildMultiRange(tree, 0, 0)
      this.setData({ houseTree: tree, multiRange, multiIndex })
      this.syncSelectedRoom(tree, multiIndex)
    } catch {
      this.setData({
        houseTree: [],
        multiRange: [[], [], []],
        multiIndex: [0, 0, 0],
        selectedHouseId: '',
        selectedHouseLabel: '',
      })
    }
  },

  async openForm() {
    if (!userStore.isLoggedIn) {
      wx.showToast({ title: '请先登录后再绑定房屋', icon: 'none' })
      return
    }
    const info = userStore.userInfo
    const defaultCommunityId = userStore.communityId || 1
    const defaultCommunityName = userStore.communityName || '荷香东苑'
    this.setData({
      showForm: true,
      editingMemberId: '',
      applicantName: info?.realName || info?.name || '',
      phone: info?.phone || '',
      typeIndex: 0,
      certInfo: '',
      certUrls: [],
      certPreviewUrls: [],
      selectedCommunityId: defaultCommunityId,
      selectedCommunityName: defaultCommunityName,
    })

    let list: Array<{ id: number | string; name: string }> = []
    try {
      list = (await houseApi.listCommunities()) || []
    } catch {
      list = []
    }
    if (list.length === 0) {
      list = [{ id: defaultCommunityId, name: defaultCommunityName }]
    }
    const idx = Math.max(
      0,
      list.findIndex((c) => String(c.id) === String(defaultCommunityId)),
    )
    const active = list[idx]
    this.setData({
      communities: list,
      communityIndex: idx,
      selectedCommunityId: active.id,
      selectedCommunityName: active.name,
    })
    await this.loadHouseTree(active.id)
  },

  async openResubmit(e: WechatMiniprogram.BaseEvent) {
    const id = String(e.currentTarget.dataset.id || '')
    const target = this.data.applyRecords.find((item) => String(item.id) === id)
    if (!target) return
    const typeIdx = Math.max(0, RELATIONS.indexOf(target.relation))
    const certUrls = target.certUrls
      ? target.certUrls.split(',').map((s) => s.trim()).filter(Boolean)
      : []
    const certPreviewUrls = certUrls.map(toFullUrl)
    const commId = target.communityId || userStore.communityId || 1
    this.setData({
      showForm: true,
      editingMemberId: target.id,
      applicantName: target.name || '',
      phone: target.phone || '',
      typeIndex: typeIdx,
      certInfo: target.certInfo || '',
      certUrls,
      certPreviewUrls,
      selectedCommunityId: commId,
      selectedHouseId: target.houseId,
      selectedHouseLabel: target.fullRoom || '',
    })

    let list: Array<{ id: number | string; name: string }> = []
    try {
      list = (await houseApi.listCommunities()) || []
    } catch {
      list = []
    }
    if (list.length === 0) {
      list = [{ id: commId, name: userStore.communityName || '荷香东苑' }]
    }
    const idx = Math.max(0, list.findIndex((c) => String(c.id) === String(commId)))
    const active = list[idx]
    this.setData({
      communities: list,
      communityIndex: idx,
      selectedCommunityId: active.id,
      selectedCommunityName: active.name,
    })
    await this.loadHouseTree(active.id)
    // 尝试匹配原房号索引
    const tree = this.data.houseTree
    for (let b = 0; b < tree.length; b++) {
      const units = tree[b].units || []
      for (let u = 0; u < units.length; u++) {
        const rooms = units[u].rooms || []
        const r = rooms.findIndex((rm) => String(rm.id) === String(target.houseId))
        if (r >= 0) {
          const multiIndex = [b, u, r]
          const multiRange = this.buildMultiRange(tree, b, u)
          this.setData({ multiRange, multiIndex })
          this.syncSelectedRoom(tree, multiIndex)
          return
        }
      }
    }
  },

  removeRecord(e: WechatMiniprogram.BaseEvent) {
    const id = String(e.currentTarget.dataset.id || '')
    const status = String(e.currentTarget.dataset.status || '')
    const isPending = status === 'pending'
    wx.showModal({
      title: isPending ? '撤回申请' : '删除记录',
      content: isPending
        ? '确定撤回该条房屋认证申请吗？'
        : '确定删除该条已驳回记录吗？审核流水仍将保留在物业端备查。',
      confirmColor: '#dc2626',
      success: async (res) => {
        if (!res.confirm) return
        try {
          await houseApi.removeHouseMember(id)
          await this.refresh()
          wx.showToast({ title: isPending ? '已撤回申请' : '已删除记录', icon: 'success' })
        } catch {
          // request 层已提示
        }
      },
    })
  },

  async onCommunityChange(e: WechatMiniprogram.PickerChange) {
    const idx = Number(e.detail.value) || 0
    const target = this.data.communities[idx]
    if (!target) return
    this.setData({
      communityIndex: idx,
      selectedCommunityId: target.id,
      selectedCommunityName: target.name,
    })
    await this.loadHouseTree(target.id)
  },

  onMultiColumnChange(e: WechatMiniprogram.CustomEvent<{ column: number; value: number }>) {
    const { column, value } = e.detail
    const nextIndex = [...this.data.multiIndex]
    nextIndex[column] = value
    if (column === 0) {
      nextIndex[1] = 0
      nextIndex[2] = 0
    } else if (column === 1) {
      nextIndex[2] = 0
    }
    const multiRange = this.buildMultiRange(this.data.houseTree, nextIndex[0], nextIndex[1])
    this.setData({ multiRange, multiIndex: nextIndex })
  },

  onMultiChange(e: WechatMiniprogram.PickerChange) {
    const indices = (e.detail.value as number[]).map((n) => Number(n) || 0)
    this.setData({ multiIndex: indices })
    this.syncSelectedRoom(this.data.houseTree, indices)
  },

  closeForm() {
    this.setData({ showForm: false })
  },

  onNameInput(e: WechatMiniprogram.Input) {
    this.setData({ applicantName: e.detail.value })
  },

  onPhoneInput(e: WechatMiniprogram.Input) {
    this.setData({ phone: e.detail.value })
  },

  onCertInfoInput(e: WechatMiniprogram.Input) {
    this.setData({ certInfo: e.detail.value })
  },

  async onGetPhone(e: WechatMiniprogram.ButtonGetPhoneNumber) {
    if (!e.detail.code) return
    try {
      const user = await authApi.bindWxPhone(e.detail.code)
      this.setData({ phone: user.phone || '' })
      wx.showToast({ title: '手机号已授权', icon: 'success' })
    } catch {
      // request 层已提示
    }
  },

  onType(e: WechatMiniprogram.BaseEvent) {
    this.setData({ typeIndex: Number(e.currentTarget.dataset.index) })
  },

  async chooseCertImage() {
    const remain = 3 - this.data.certUrls.length
    if (remain <= 0) return
    if (userStore.demo) {
      const path = await demoImage()
      if (!path) return
      const {url} = await houseApi.uploadImage(path)
      this.setData({certUrls:[...this.data.certUrls,url], certPreviewUrls:[...this.data.certPreviewUrls,toFullUrl(url)]})
      return
    }
    const decision = await wx.showModal({
      title: '上传房屋证明',
      content: '选中后将立即上传，提交申请后由本社区物业核验居住资格。材料可能暴露身份、住址和财产信息，请先遮挡无关信息。取消将不上传，可能无法完成认证。',
      confirmText: '同意上传',
    })
    if (!decision.confirm) return
    wx.chooseMedia({
      count: remain,
      mediaType: ['image'],
      sourceType: ['album', 'camera'],
      success: async (res) => {
        wx.showLoading({ title: '上传中', mask: true })
        try {
          const uploadedUrls: string[] = [...this.data.certUrls]
          const previewUrls: string[] = [...this.data.certPreviewUrls]
          for (const file of res.tempFiles) {
            const uploaded = await houseApi.uploadImage(file.tempFilePath)
            uploadedUrls.push(uploaded.url)
            previewUrls.push(toFullUrl(uploaded.url))
          }
          this.setData({ certUrls: uploadedUrls, certPreviewUrls: previewUrls })
          wx.showToast({ title: '上传成功', icon: 'success' })
        } catch (err) {
          const msg = err instanceof Error ? err.message : '上传失败'
          wx.showToast({ title: msg, icon: 'none' })
        } finally {
          wx.hideLoading()
        }
      },
    })
  },

  previewCert(e: WechatMiniprogram.BaseEvent) {
    const current = String(e.currentTarget.dataset.url || '')
    wx.previewImage({
      current,
      urls: this.data.certPreviewUrls,
    })
  },

  removeCert(e: WechatMiniprogram.BaseEvent) {
    const idx = Number(e.currentTarget.dataset.index)
    const certUrls = this.data.certUrls.filter((_, i) => i !== idx)
    const certPreviewUrls = this.data.certPreviewUrls.filter((_, i) => i !== idx)
    this.setData({ certUrls, certPreviewUrls })
  },

  async submit() {
    const name = this.data.applicantName.trim()
    const phone = this.data.phone.trim()
    if (!name || !/^1[3-9]\d{9}$/.test(phone)) {
      wx.showToast({ title: '请填写申请人姓名与11位手机号', icon: 'none' })
      return
    }
    const relation = RELATIONS[this.data.typeIndex]
    if (!this.data.selectedHouseId) {
      wx.showToast({ title: '请选择需要绑定的房屋', icon: 'none' })
      return
    }
    const payload = {
      communityId: this.data.selectedCommunityId || userStore.communityId || 1,
      houseId: this.data.selectedHouseId,
      name,
      phone,
      relation,
      certInfo: this.data.certInfo.trim() || `${relation}身份材料已提交`,
      certUrls: this.data.certUrls.join(','),
      isMain: false,
    }

    const isResubmit = Boolean(this.data.editingMemberId)
    this.setData({ submitting: true })
    try {
      if (isResubmit) {
        await houseApi.resubmitHouseMember(this.data.editingMemberId, payload)
      } else {
        await houseApi.applyHouseMember(payload)
      }
      this.setData({ showForm: false, editingMemberId: '' })
      await this.refresh()
      wx.showModal({
        title: isResubmit ? '已重新提交审核' : '已提交物业审核',
        content: '物业核验通过后，您可在绑定有效期内查看并缴纳该房屋的物业费。',
        showCancel: false,
      })
    } catch {
      // request 层已提示
    } finally {
      this.setData({ submitting: false })
    }
  },

  async setMain(e: WechatMiniprogram.BaseEvent) {
    const id = String(e.currentTarget.dataset.id)
    try {
      await houseApi.setMainHouse(id)
      await authApi.getMe(true).catch(() => {})
      await this.refresh()
      wx.showToast({ title: '已设为默认房屋', icon: 'success' })
    } catch {
      // request 层已提示
    }
  },
})
