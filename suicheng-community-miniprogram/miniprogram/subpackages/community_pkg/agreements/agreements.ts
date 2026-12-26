import { terms, privacy, notice } from './content'

Page({
  data: {
    tabs: ['用户服务协议', '隐私政策'],
    active: 0,
    notice,
    keyword: '',
    document: terms,
  },
  onLoad(query) {
    if (query.tab === 'privacy') this.showDocument(1)
  },
  select(e: WechatMiniprogram.TouchEvent) {
    this.showDocument(Number(e.currentTarget.dataset.index))
    wx.pageScrollTo({ scrollTop: 0, duration: 0 })
  },
  showDocument(active: number, keyword = '') {
    const doc = active === 1 ? privacy : terms
    const key = keyword.trim().toLowerCase()
    const sections = doc.sections.filter(s => (s.title + s.text).toLowerCase().includes(key))
    this.setData({ active, keyword, document: { title: doc.title, sections } })
  },
  search(e: WechatMiniprogram.Input) {
    this.showDocument(this.data.active, e.detail.value)
  },
  clearSearch() { this.showDocument(this.data.active) },
  openGuide() {
    const fail = () => wx.showToast({ title: '暂无法打开，请检查微信版本或稍后再试', icon: 'none' })
    if (typeof wx.openPrivacyContract !== 'function') { fail(); return }
    wx.openPrivacyContract({ fail })
  },
  exportText() {
    const doc = this.data.active === 1 ? privacy : terms
    const data = [doc.title, notice, ...doc.sections.map(s => s.title + '\n' + s.text)].join('\n\n')
    const fileName = doc.title + '.txt'
    const filePath = wx.env.USER_DATA_PATH + '/' + fileName
    const fallback = () => wx.showModal({
      title: '无法保存文件', content: '是否将全文复制到剪贴板？', confirmText: '复制全文',
      success: res => { if (res.confirm) wx.setClipboardData({ data }) },
    })
    wx.getFileSystemManager().writeFile({
      filePath, data, encoding: 'utf8', fail: fallback,
      success() {
        const fail = (err: {errMsg: string}) => { if (!/cancel/i.test(err.errMsg)) fallback() }
        if (wx.canIUse('saveFileToDisk') && typeof wx.getDeviceInfo === 'function' && ['mac', 'windows'].includes(wx.getDeviceInfo().platform)) {
          wx.saveFileToDisk({ filePath, fail })
        } else if (wx.canIUse('shareFileMessage')) {
          wx.shareFileMessage({ filePath, fileName, fail })
        } else fallback()
      },
    })
  },
})
