// 路由二次封装：避免超过微信小程序 10 层页面栈限制
const MAX_STACK_DEPTH = 9

export function navigateTo(url: string): void {
  const pages = getCurrentPages()
  if (pages.length >= MAX_STACK_DEPTH) {
    wx.redirectTo({ url })
    return
  }
  wx.navigateTo({ url })
}

export function redirectTo(url: string): void {
  wx.redirectTo({ url })
}

export function switchTab(url: string): void {
  wx.switchTab({ url })
}

export function navigateBack(delta = 1): void {
  wx.navigateBack({ delta })
}
