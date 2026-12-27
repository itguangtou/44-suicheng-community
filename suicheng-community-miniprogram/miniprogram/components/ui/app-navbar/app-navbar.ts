const THEME_ICON_COLOR: Record<string, string> = {
  light: '#181c20',
  owner: '#ffffff',
  admin: '#182230',
  merchant: '#1d2939',
  storefront: '#422814',
  elder: '#ffffff',
}

Component({
  options: {
    multipleSlots: true,
  },
  properties: {
    title: {
      type: String,
      value: '绥城智慧社区',
    },
    back: {
      type: Boolean,
      value: true,
    },
    inlineActions: {
      type: Boolean,
      value: false,
    },
    placeholder: {
      type: Boolean,
      value: true,
    },
    theme: {
      type: String,
      value: 'light',
    },
    fallbackUrl: {
      type: String,
      value: '/pages/profile/profile',
    },
  },
  data: {
    statusBarHeight: 20,
    capsuleInset: 104,
    iconColor: '#181c20',
  },
  lifetimes: {
    attached() {
      let statusBarHeight = 20
      try {
        const win = wx.getWindowInfo()
        statusBarHeight = win.statusBarHeight || 20
      } catch {
        statusBarHeight = 20
      }
      let capsuleInset = 104
      if (this.properties.inlineActions) {
        try {
          const { windowWidth } = wx.getWindowInfo()
          const { left } = wx.getMenuButtonBoundingClientRect()
          if (left > 0 && left < windowWidth) capsuleInset = windowWidth - left + 6
        } catch { /* 保留微信菜单的默认间距 */ }
      }
      this.setData({
        capsuleInset,
        statusBarHeight,
        iconColor: THEME_ICON_COLOR[this.properties.theme] || '#181c20',
      })
    },
  },
  observers: {
    theme(val: string) {
      this.setData({
        iconColor: THEME_ICON_COLOR[val] || '#181c20',
      })
    },
  },
  methods: {
    onBack() {
      const pages = getCurrentPages()
      if (pages.length > 1) {
        wx.navigateBack({ delta: 1 })
        return
      }
      const url = this.properties.fallbackUrl || '/pages/index/index'
      if (url.startsWith('/pages/')) {
        wx.switchTab({ url })
      } else {
        wx.reLaunch({ url: '/pages/index/index' })
      }
    },
  },
})
