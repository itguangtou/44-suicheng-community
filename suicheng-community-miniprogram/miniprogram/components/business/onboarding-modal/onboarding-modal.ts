import { readAgreement } from '../../../utils/agreements'
import { authApi } from '../../../api/modules/auth'
import { userStore } from '../../../store/userStore'

const AUTO_NICKNAME_RE = /^绥城用户[a-zA-Z0-9]{4,}$/
const PHONE_RE = /^1[3-9]\d{9}$/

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
    phone: '',
    avatarUrl: '',
    avatarTempPath: '',
    agreedTerms: false,
    loggingIn: false,
    demo: false,
    bindingPhone: false,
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
      const rawPhone = info?.phone || ''
      this.setData({
        nickname: nick,
        phone: PHONE_RE.test(rawPhone) ? rawPhone : '',
        avatarUrl: info?.avatarUrl || '',
        avatarTempPath: '',
        loggingIn: !userStore.isLoggedIn,
        demo: Boolean(userStore.demo),
        bindingPhone: false,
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

    onPhoneInput(e: WechatMiniprogram.Input) {
      const digits = (e.detail.value || '').replace(/\D/g, '').slice(0, 11)
      this.setData({ phone: digits })
    },

    async onGetWxPhone(e: WechatMiniprogram.ButtonGetPhoneNumber) {
      if (this.data.bindingPhone || this.data.submitting || this.data.demo) return
      const code = e.detail?.code
      if (!code) {
        const msg = String(e.detail?.errMsg || '')
        if (msg && !msg.includes('cancel') && !msg.includes('deny')) {
          wx.showToast({ title: '请手动输入手机号', icon: 'none' })
        }
        return
      }
      this.setData({ bindingPhone: true })
      try {
        const resolved = this.data.loggingIn
          ? await authApi.resolveWxPhone(code)
          : (await authApi.bindWxPhone(code)).phone
        if (resolved) {
          this.setData({ phone: resolved })
          wx.showToast({ title: '已填入手机号', icon: 'success' })
        }
      } catch {
        wx.showToast({ title: '请手动输入手机号', icon: 'none' })
      } finally {
        this.setData({ bindingPhone: false })
      }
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

    async submit() {
      if (this.data.submitting || this.data.bindingPhone) return
      const { nickname, phone, avatarTempPath, agreedTerms } = this.data
      if (!agreedTerms) {
        wx.showToast({ title: '请先阅读并勾选同意协议与隐私政策', icon: 'none' })
        return
      }
      const cleanName = nickname.trim()
      if (!cleanName) {
        wx.showToast({ title: '请填写昵称', icon: 'none' })
        return
      }
      const cleanPhone = phone.trim()
      if (cleanPhone && !PHONE_RE.test(cleanPhone)) {
        wx.showToast({ title: '请输入 11 位手机号，不填可留空', icon: 'none' })
        return
      }

      if (this.data.loggingIn && !avatarTempPath) {
        wx.showToast({ title: '请选择头像', icon: 'none' })
        return
      }
      this.setData({ submitting: true })
      try {
        const updated = this.data.loggingIn
          ? await authApi.finishOnboarding(cleanName, avatarTempPath, agreedTerms, cleanPhone || undefined)
          : await authApi.updateProfile({
              nickname: cleanName,
              avatarUrl: avatarTempPath ? await authApi.uploadAvatar(avatarTempPath) : undefined,
              phone: cleanPhone || undefined,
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
