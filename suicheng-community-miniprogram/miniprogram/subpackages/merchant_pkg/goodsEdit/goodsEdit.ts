import { demoImage } from '../../../utils/demoImage'
import { userStore } from '../../../store/userStore'
import { catalog } from '../../../api/modules/catalog'
import { uploadFile, resolveMediaUrl } from '../../../api/request'
import { yuan } from '../../../store/communityStore'
import { navigateBack } from '../../../utils/router'

const CATS = ['熟食热菜','生鲜蔬果','时令水果','粮油调味','日用百货']
const CAT_ICONS = ['rice', 'watermelon', 'shop']
const COVERS = [
  { label: '家常菜', path: '/api/uploads/goods/goods_ribs.jpg' },
  { label: '时令蔬', path: '/api/uploads/goods/goods_lettuce.jpg' },
  { label: '鲜水果', path: '/api/uploads/goods/goods_strawberry.jpg' },
  { label: '水产河鲜', path: '/api/uploads/goods/goods_fish.jpg' },
  { label: '粮油鸡蛋', path: '/api/uploads/goods/goods_eggs.jpg' },
  { label: '日用饮水', path: '/api/uploads/goods/goods_water.jpg' },
].map(item => ({ ...item, url: resolveMediaUrl(item.path) }))

Page({
  data: {
    isEdit: false,
    cats: CATS,
    catIndex: 0,
    covers: COVERS,
    cover: COVERS[0].url,
    preview: '0.00',
    form: {
      name: '',
      desc: '',
      price: '',
      stock: '',
      spec: '',
      unit: '份',
    },
  },

  editId: '',
  currentIcon: 'rice',

  async onLoad(query: Record<string, string | undefined>) {
    if (query.id) {
      this.editId = query.id
      const g = (await catalog.mine().catch(() => [])).find(row => row.id === this.editId)
      if (!g) { navigateBack(); return }
      this.savedCover = g.cover || ''
      if (g) {
        const cIdx = Math.max(0, CATS.indexOf(g.cat))
        this.currentIcon = g.icon || CAT_ICONS[cIdx]
        this.setData({
          isEdit: true,
          catIndex: cIdx,
          cover: resolveMediaUrl(g.cover),
          preview: yuan(g.price),
          form: {
            name: g.name,
            desc: g.desc,
            price: yuan(g.price),
            stock: String(g.stock),
            spec: g.spec,
            unit: g.unit,
          },
        })
      }
    }
  },

  onField(e: WechatMiniprogram.Input) {
    const key = String(e.currentTarget.dataset.key)
    const val = e.detail.value
    const form = { ...this.data.form, [key]: val }
    const priceNum = Number(form.price)
    this.setData({
      form,
      preview: !Number.isNaN(priceNum) && priceNum > 0 ? priceNum.toFixed(2) : '0.00',
    })
  },

  onCat(e: WechatMiniprogram.BaseEvent) {
    const idx = Number(e.currentTarget.dataset.index)
    this.currentIcon = CAT_ICONS[idx] || 'shop'
    const updates: Record<string, unknown> = { catIndex: idx }
    if (!this.data.isEdit && COVERS.some((c) => c.url === this.data.cover)) {
      updates.cover = idx === 1 ? COVERS[1].url : idx === 2 ? COVERS[5].url : COVERS[0].url
    }
    this.setData(updates)
  },

  onCover(e: WechatMiniprogram.BaseEvent) {
    this.setData({ cover: String(e.currentTarget.dataset.url) })
  },

  async chooseCover() {
    if (userStore.demo) {
      const path = await demoImage()
      if (path) this.setData({cover:path})
      return
    }
    wx.chooseMedia({
      count: 1,
      mediaType: ['image'],
      sourceType: ['album', 'camera'],
      success: (res) => {
        const tempPath = res.tempFiles[0]?.tempFilePath
        if (tempPath) {
          this.setData({ cover: tempPath })
        }
      },
    })
  },

  saving: false,
  savedCover: '',
  async save() {
    if (this.saving) return
    const f = this.data.form
    const price = Math.round(Number(f.price) * 100)
    const stock = Math.max(0, Math.round(Number(f.stock) || 0))
    if (!f.name.trim()) {
      wx.showToast({ title: '请填写商品名称', icon: 'none' })
      return
    }
    if (!price || price <= 0) {
      wx.showToast({ title: '请填写有效售价', icon: 'none' })
      return
    }
    this.saving = true
    try {
      let cover = this.data.cover
      const preset = COVERS.find(item => item.url === cover)
      if (preset) cover = preset.path
      else if (cover === resolveMediaUrl(this.savedCover)) cover = this.savedCover
      else cover = (await uploadFile('/common/upload',cover)).url
      await catalog.save({
        id: this.editId || undefined, cat: CATS[this.data.catIndex], name: f.name.trim(),
        desc: f.desc.trim(), price, unit: f.unit.trim() || '份', spec: f.spec.trim() || '标准份',
        stock, cover,
      })
    } catch { this.saving = false; return }
    wx.showToast({ title: '已提交审核', icon: 'success' })
    setTimeout(() => navigateBack(1), 600)
  },

  remove() {
    if (!this.editId) return
    wx.showModal({
      title: '删除商品',
      content: '确认删除该商品？删除后将不再展示于市集中。',
      confirmColor: '#dc2626',
      success: async (res) => {
        if (!res.confirm) return
        try { await catalog.change(this.editId,'deleted') } catch { return }
        wx.showToast({ title: '已删除', icon: 'success' })
        setTimeout(() => navigateBack(1), 500)
      },
    })
  },
})
