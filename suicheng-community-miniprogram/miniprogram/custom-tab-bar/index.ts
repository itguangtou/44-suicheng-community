Component({
  data: {
    selected: 0,
    hidden: false,
    list: [
      { pagePath: '/pages/index/index', text: '首页', icon: 'home', activeIcon: 'home-filled' },
      { pagePath: '/pages/mall/mall', text: '商城', icon: 'shop', activeIcon: 'shop-filled' },
      { pagePath: '/pages/service/service', text: '服务', icon: 'service', activeIcon: 'service-filled' },
      { pagePath: '/pages/profile/profile', text: '我的', icon: 'user', activeIcon: 'user-filled' },
    ],
  },
  methods: {
    onTap(e: WechatMiniprogram.TouchEvent) {
      const { path, index } = e.currentTarget.dataset as { path: string; index: number }
      this.setData({ selected: index })
      wx.switchTab({ url: path })
    },
  },
})
