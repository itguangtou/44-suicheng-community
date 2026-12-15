import { communityStore, yuan } from '../../../store/communityStore'
import { navigateBack } from '../../../utils/router'

const CATS = ['社区食堂', '生鲜果蔬', '日用百货']
const ICONS = ['rice', 'watermelon', 'shop', 'tools', 'service', 'cart', 'bill', 'heart']

Page({
  data: {
    isEdit: false,
    cats: CATS,
    catIndex: 0,
    icons: ICONS,
    iconIndex: 0,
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

  onLoad(query: Record<string, string | undefined>) {
    if (query.id) {
      this.editId = query.id
      const g = communityStore.goodsById(this.editId)
      if (g) {
        const cIdx = Math.max(0, CATS.indexOf(g.cat))
        const iIdx = Math.max(0, ICONS.indexOf(g.icon))
        this.setData({
          isEdit: true,
          catIndex: cIdx,
          iconIndex: iIdx,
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
    this.setData({ catIndex: Number(e.currentTarget.dataset.index) })
  },

  onIcon(e: WechatMiniprogram.BaseEvent) {
    this.setData({ iconIndex: Number(e.currentTarget.dataset.index) })
  },

  save() {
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
    communityStore.upsertGoods({
      id: this.editId || undefined,
      merchantId: communityStore.data.currentMerchantId,
      cat: CATS[this.data.catIndex],
      name: f.name.trim(),
      desc: f.desc.trim() || '社区精选供应',
      price,
      unit: f.unit.trim() || '份',
      spec: f.spec.trim() || '标准份',
      stock,
      icon: ICONS[this.data.iconIndex],
    })
    wx.showToast({ title: this.data.isEdit ? '已保存修改' : '已发布上架', icon: 'success' })
    setTimeout(() => navigateBack(1), 600)
  },

  remove() {
    if (!this.editId) return
    wx.showModal({
      title: '删除商品',
      content: '确认删除该商品？删除后将不再展示于市集中。',
      confirmColor: '#dc2626',
      success: (res) => {
        if (!res.confirm) return
        communityStore.deleteGoods(this.editId)
        wx.showToast({ title: '已删除', icon: 'success' })
        setTimeout(() => navigateBack(1), 500)
      },
    })
  },
})
