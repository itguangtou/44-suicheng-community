import { authApi } from '../../../api/modules/auth'
import { userStore } from '../../../store/userStore'

const AUTO_NICKNAME_RE = /^绥城用户[a-zA-Z0-9]{4,}$/

Component({
  properties: {
    visible: {
      type: Boolean,
      value: false,
    },
    communityName: {
      type: String,
      value: '荷香东苑',
    },
  },

  data: {
    nickname: '',
    avatarUrl: '',
    avatarTempPath: '',
    agreedTerms: false,
    submitting: false,
  },

  observers: {
    visible(val: boolean) {
      this.syncTabBar(Boolean(val))
      if (val) {
        this.syncFromStore()
      }
    },
  },

  lifetimes: {
    attached() {
      this.syncFromStore()
      if (this.properties.visible) {
        this.syncTabBar(true)
      }
    },
    detached() {
      this.syncTabBar(false)
    },
  },

  methods: {
    noop() {},

    syncTabBar(hidden: boolean) {
      const pages = getCurrentPages()
      const current = pages[pages.length - 1]
      const tabBar = current && typeof current.getTabBar === 'function' ? current.getTabBar() : null
      if (tabBar && typeof tabBar.setData === 'function') {
        tabBar.setData({ hidden })
      }
    },

    syncFromStore() {
      const info = userStore.userInfo
      if (!info) return
      const nick = info.name && !AUTO_NICKNAME_RE.test(info.name) ? info.name : ''
      this.setData({
        nickname: nick,
        avatarUrl: info.avatarUrl || '',
        avatarTempPath: '',
        agreedTerms: Boolean(info.agreedTerms),
      })
    },

    onChooseAvatar(e: WechatMiniprogram.CustomEvent<{ avatarUrl: string }>) {
      const avatarUrl = e.detail?.avatarUrl
      if (!avatarUrl) return
      this.setData({
        avatarUrl,
        avatarTempPath: avatarUrl,
      })
    },

    onNickInput(e: WechatMiniprogram.Input) {
      this.setData({ nickname: e.detail.value })
    },

    toggleAgree() {
      this.setData({ agreedTerms: !this.data.agreedTerms })
    },

    showTerms() {
      wx.showModal({
        title: '绥城智慧社区用户服务协议',
        content:
          '1. 绥城智慧社区为本小区业主及居民提供物业缴费、报修、商城、上门服务及居家养老等社区服务。\n2. 请确保您填报的房屋与服务信息真实有效，遵守社区管理规范。',
        showCancel: false,
        confirmText: '我已阅读',
      })
    },

    showPrivacy() {
      wx.showModal({
        title: '绥城智慧社区隐私政策',
        content:
          '1. 基础登录仅采集您自主选择或填写的微信头像与昵称，用于个人中心展示与订单标识。\n2. 联系电话、收货地址、实名及房屋信息仅在您使用下单、报修、物业缴费或房屋认证等对应服务时按需采集，严格加密存储，未经授权不向第三方共享。',
        showCancel: false,
        confirmText: '我已阅读',
      })
    },

    onClose() {
      if (this.data.submitting) return
      this.syncTabBar(false)
      this.triggerEvent('close')
    },

    async submit() {
      if (this.data.submitting) return
      const { nickname, avatarTempPath, agreedTerms } = this.data
      if (!agreedTerms) {
        wx.showToast({ title: '请先阅读并勾选同意协议与隐私政策', icon: 'none' })
        return
      }
      const cleanName = nickname.trim()
      if (!cleanName) {
        wx.showToast({ title: '请点击获取或输入微信昵称', icon: 'none' })
        return
      }

      this.setData({ submitting: true })
      try {
        let uploadedAvatar: string | undefined
        if (avatarTempPath) {
          uploadedAvatar = await authApi.uploadAvatar(avatarTempPath)
        }
        const updated = await authApi.updateProfile({
          nickname: cleanName,
          avatarUrl: uploadedAvatar,
          agreedTerms: true,
        })
        this.syncTabBar(false)
        wx.showToast({ title: '登录成功', icon: 'success' })
        this.triggerEvent('completed', updated)
      } catch {
        // request / upload 层已给出提示
      } finally {
        this.setData({ submitting: false })
      }
    },
  },
})
