import { readAgreement } from '../../../utils/agreements'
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
    nameText:'', addressText:'', mobile:'',
    nickname: '',
    avatarUrl: '',
    avatarTempPath: '',
    agreedTerms: false,
    loggingIn: false,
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
      const info = userStore.isLoggedIn ? userStore.userInfo : null
      const nick = info?.name && !AUTO_NICKNAME_RE.test(info.name) ? info.name : ''
      this.setData({
        nameText:info?.realName||'', addressText:info?.address||'', mobile:info?.phone||'',
        nickname: nick,
        avatarUrl: info?.avatarUrl || '',
        avatarTempPath: '',
        loggingIn: !userStore.isLoggedIn,
        agreedTerms: Boolean(info?.agreedTerms),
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

    showTerms() { readAgreement('terms') },

    showPrivacy() { readAgreement('privacy') },

    onClose() {
      if (this.data.submitting) return
      this.syncTabBar(false)
      this.triggerEvent('close')
    },

    async bindMobile(e:WechatMiniprogram.CustomEvent<{code?:string}>) {
      if(!e.detail.code||this.data.submitting)return
      this.setData({submitting:true})
      try {
        const profile=await authApi.bindWxPhone(e.detail.code)
        this.setData({mobile:profile.phone||''})
      } finally { this.setData({submitting:false}) }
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

      if (this.data.loggingIn && !avatarTempPath) {
        wx.showToast({ title: '请先选择头像', icon: 'none' })
        return
      }
      this.setData({ submitting: true })
      try {
        const updated = this.data.loggingIn
          ? await authApi.finishOnboarding(cleanName, avatarTempPath, agreedTerms)
          : await authApi.updateProfile({
              nickname: cleanName,
              realName:this.data.nameText.trim()||undefined,
              address:this.data.addressText.trim()||undefined,
              avatarUrl: avatarTempPath ? await authApi.uploadAvatar(avatarTempPath) : undefined,
              agreedTerms,
            })
        this.syncTabBar(false)
        wx.showToast({ title: this.data.loggingIn ? '登录成功' : '资料已保存', icon: 'success' })
        this.triggerEvent('completed', updated)
      } catch {
        wx.showToast({ title: this.data.loggingIn ? '登录未完成，请重试' : '保存失败，请重试', icon: 'none' })
      } finally {
        this.setData({ submitting: false })
      }
    },
  },
})
