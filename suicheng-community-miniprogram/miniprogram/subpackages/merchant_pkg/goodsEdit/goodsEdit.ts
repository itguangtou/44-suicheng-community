import { currentBranch } from '../../../api/modules/branch'
import { catalog } from '../../../api/modules/catalog'
import { resolveMediaUrl, uploadFile } from '../../../api/request'
import { yuan } from '../../../store/communityStore'
import { userStore } from '../../../store/userStore'
import { demoImage } from '../../../utils/demoImage'
import { navigateBack } from '../../../utils/router'

const maxImages = 5
interface Photo {
  key: number
  src: string
  savedPath: string
}

const categories = ['熟食热菜', '生鲜蔬果', '时令水果', '粮油调味', '日用百货']
const units = ['份', '盒', '袋', '斤', '件', '瓶', '包', '个', '箱', '杯', '提', '千克']

function tip(title: string) {
  wx.showToast({ title, icon: 'none' })
}

Page({
  data: {
    isEdit: false, loading: false, busy: false, choosing: false,
    categories, units, sheet: 'cat' as 'cat' | 'unit', sheetVisible: false,
    photos: [] as Photo[], maxImages, form: { name: '', cat: '', desc: '', price: '', stock: '', spec: '', unit: '' },
  },

  editId: '',
  branch: '',
  session: -1,
  photoKey: 0,

  async onLoad(query: Record<string, string | undefined>) {
    this.session = userStore.sessionVersion
    this.branch = currentBranch()
    if (!query.id) return
    this.editId = query.id
    this.setData({ isEdit: true, loading: true })
    try {
      const goods = await catalog.mine()
      if (!this.sameShop()) return navigateBack()
      const item = goods.find(row => row.id === this.editId)
      if (!item) {
        tip('商品不存在或已删除')
        return navigateBack()
      }
      const paths = item.images?.length ? item.images : item.cover ? [item.cover] : []
      this.setData({
        loading: false, photos: paths.map(savedPath => ({ key: ++this.photoKey, src: resolveMediaUrl(savedPath), savedPath })),
        form: {
          name: item.name, cat: item.cat, desc: item.desc || '',
          price: yuan(item.price), stock: String(item.stock),
          spec: item.spec || '', unit: item.unit || '',
        },
      })
    } catch { navigateBack() }
  },

  sameShop() {
    if (this.session === userStore.sessionVersion && this.branch === currentBranch()) return true
    tip('门店或账号已切换，请重新进入')
    return false
  },

  onField(e: WechatMiniprogram.Input) {
    this.setData({ ['form.' + e.currentTarget.dataset.key]: e.detail.value })
  },

  showSheet(e: WechatMiniprogram.TouchEvent) {
    if (this.data.busy) return
    wx.hideKeyboard()
    this.setData({ sheet: e.currentTarget.dataset.key, sheetVisible: true })
  },

  closeSheet() { this.setData({ sheetVisible: false }) },

  selectOption(e: WechatMiniprogram.TouchEvent) {
    const { sheet, sheetVisible } = this.data
    if (!sheetVisible) return
    this.setData({ ['form.' + sheet]: e.currentTarget.dataset.value, sheetVisible: false })
  },

  async customUnit() {
    const unit = this.data.form.unit
    const result = await wx.showModal({
      title: '自定义计量单位', editable: true, placeholderText: '请输入计量单位，最多16个字',
      content: units.includes(unit) ? '' : unit, confirmColor: '#ce4b13',
    })
    if (!result.confirm) return
    const value = result.content?.trim() || ''
    if (!value || value.length > 16) return tip('计量单位需填写1至16个字')
    this.setData({ 'form.unit': value, sheetVisible: false })
  },

  addPhotos() { return this.pickPhotos() },

  async pickPhotos(replaceIndex?: number) {
    const { busy, choosing, photos } = this.data
    const count = replaceIndex === undefined ? maxImages - photos.length : 1
    if (busy || choosing || count <= 0 || !this.sameShop()) return
    this.setData({ choosing: true })
    try {
      let paths: string[]
      if (userStore.demo) paths = [await demoImage()].filter(Boolean)
      else {
        const { tempFiles } = await wx.chooseMedia({
          count, mediaType: ['image'], sourceType: ['album', 'camera'], sizeType: ['compressed'],
        })
        if (tempFiles.some(file => file.size > 10 * 1024 * 1024)) return tip('单张图片不能超过10 MB')
        paths = tempFiles.map(file => file.tempFilePath)
      }
      if (!paths.length || !this.sameShop()) return
      const next = photos.slice()
      const selected = paths.slice(0, count).map(src => ({ key: ++this.photoKey, src, savedPath: '' }))
      if (replaceIndex === undefined) next.push(...selected)
      else next.splice(replaceIndex, 1, selected[0])
      this.setData({ photos: next })
    } catch (err) {
      if (!(err as {errMsg?: string}).errMsg?.includes('cancel')) tip('选取图片失败，请重试')
    } finally { this.setData({ choosing: false }) }
  },

  previewPhoto(e: WechatMiniprogram.TouchEvent) {
    const urls = this.data.photos.map(photo => photo.src)
    wx.previewImage({ urls, current: urls[e.currentTarget.dataset.index] })
  },

  async editPhoto(e: WechatMiniprogram.TouchEvent) {
    if (this.data.busy || this.data.choosing || !this.sameShop()) return
    const index = Number(e.currentTarget.dataset.index)
    const itemList = index ? ['设为主图', '更换图片', '移除图片'] : ['更换主图', '移除图片']
    const action = await wx.showActionSheet({ itemList }).catch(() => null)
    if (!action || this.data.busy || this.data.choosing || !this.sameShop()) return
    const photos = this.data.photos.slice()
    const choice = itemList[action.tapIndex]
    if (choice === '设为主图') photos.unshift(...photos.splice(index, 1))
    else if (choice === '移除图片') photos.splice(index, 1)
    else return this.pickPhotos(index)
    this.setData({ photos })
  },

  async save() {
    const { form, busy, loading, choosing, photos } = this.data
    if (busy || loading || choosing || !this.sameShop()) return
    if (!photos.length) return tip('请上传商品主图')
    if (!form.name.trim()) return tip('请填写商品名称')
    if (!categories.includes(form.cat)) return tip('请选择商品分类')
    const price = Math.round(Number(form.price) * 100)
    if (!/^\d+(\.\d{1,2})?$/.test(form.price) || price < 1)
      return tip('请填写正数售价，最多两位小数')
    if (price > 100000000) return tip('商品售价不能超过100万元')
    if (!form.stock) return tip('请填写库存数量')
    if (!/^\d+$/.test(form.stock)) return tip('库存须为非负整数')
    if (Number(form.stock) > 2147483647) return tip('库存数量超出上限')
    if (!form.unit.trim()) return tip('请选择计量单位')

    this.setData({ busy: true })
    try {
      const images: string[] = []
      for (const [index, photo] of photos.entries()) {
        let path = photo.savedPath
        if (!path) {
          path = (await uploadFile('/common/upload', photo.src)).url
          if (!this.sameShop()) {
            this.setData({ busy: false })
            return
          }
          // 部分上传成功后重试，只上传剩余图片。
          this.setData({ ['photos[' + index + '].savedPath']: path })
        }
        images.push(path)
      }
      await catalog.save({
        id: this.editId || undefined, cat: form.cat, name: form.name.trim(), desc: form.desc.trim(),
        price, stock: Number(form.stock), unit: form.unit.trim(), spec: form.spec.trim(), cover: images[0], images,
      })
    } catch {
      this.setData({ busy: false })
      return
    }
    wx.showToast({ title: '已提交审核', icon: 'success' })
    setTimeout(() => navigateBack(), 600)
  },

  async remove() {
    if (!this.editId || this.data.busy || this.data.loading || this.data.choosing || !this.sameShop()) return
    const { confirm } = await wx.showModal({
      title: '删除商品', content: '删除后商品将不再展示，确认删除吗？',
      confirmText: '删除', confirmColor: '#dc2626',
    })
    if (!confirm || !this.sameShop()) return
    this.setData({ busy: true })
    try { await catalog.change(this.editId, 'deleted') }
    catch { this.setData({ busy: false }); return }
    wx.showToast({ title: '已删除', icon: 'success' })
    setTimeout(() => navigateBack(), 500)
  },
})
