import { userStore } from '../store/userStore'
import type { ApiResult } from '../types/api'
import { API_CONFIG } from './config'

interface RequestOptions {
  url: string
  method?: 'GET' | 'POST' | 'PUT' | 'DELETE'
  data?: Record<string, unknown> | object
  header?: Record<string, string>
  showLoading?: boolean
  silent?: boolean
  onFieldError?: (field: string, message: string) => void
  onboardingToken?: string
}

export { resolveMediaUrl } from '../utils/media'

let recoverSession: () => Promise<boolean> = async () => false
let expireDemo = () => userStore.useDemo(null)
export function setDemoExpiry(handler: () => void) { expireDemo = handler }

export function setSessionRecovery(recover: () => Promise<boolean>) {
  recoverSession = recover
}

// 仅处理明确的 401，网络超时不重发。退出或切换账号后丢弃旧请求。
async function onUnauthorized<T>(token: string, version: number, retry?: () => Promise<T>, silent = false): Promise<T> {
  const current = () => version === userStore.sessionVersion && !!userStore.token
  if (token && current()) {
    if (userStore.demo) {
      if (token === userStore.token) expireDemo()
      throw new Error('演示会话已失效')
    }
    if (retry) {
      const restored = token !== userStore.token || await recoverSession().catch(() => false)
      if (restored && current()) return retry()
    }
    if (current() && token === userStore.token) userStore.logout(false)
  }
  if (!silent) wx.showToast({ title: '请重新登录', icon: 'none' })
  throw new Error('登录已失效')
}

export function uploadFile(url: string, filePath: string, onboardingToken?: string, retried = false): Promise<{ url: string; filename: string }> {
  const headers: Record<string, string> = {}
  const { sessionVersion } = userStore
  const token = onboardingToken || userStore.token
  if (token) {
    headers[API_CONFIG.tokenHeader] = `${API_CONFIG.tokenPrefix}${token}`
  }

  const unauthorized = () => onUnauthorized<{ url: string; filename: string }>(
    onboardingToken ? '' : token, sessionVersion, retried ? undefined : () => uploadFile(url, filePath, undefined, true),
  )
  wx.showLoading({ title: '上传中', mask: true })
  return new Promise((resolve, reject) => {
    wx.uploadFile({
      url: `${userStore.demo ? API_CONFIG.demoBaseUrl : API_CONFIG.baseUrl}${url}`,
      filePath,
      name: 'file',
      header: headers,
      timeout: API_CONFIG.timeout,
      success(res) {
        if (userStore.sessionVersion !== sessionVersion) return reject(new Error('身份已切换'))
        if (res.statusCode === 401) return resolve(unauthorized())
        if (res.statusCode >= 200 && res.statusCode < 300) {
          try {
            const body = JSON.parse(res.data) as ApiResult<{ url: string; filename: string }>
            if (body?.code === 401) return resolve(unauthorized())
            if (body && body.code === 200 && body.data) {
              resolve(body.data)
              return
            }
            wx.showToast({ title: body?.msg || '上传失败', icon: 'none' })
            reject(new Error(body?.msg || 'Upload failed'))
          } catch {
            wx.showToast({ title: '上传响应解析失败', icon: 'none' })
            reject(new Error('Invalid upload response'))
          }
          return
        }
        wx.showToast({ title: `上传异常 (${res.statusCode})`, icon: 'none' })
        reject(new Error(`HTTP ${res.statusCode}`))
      },
      fail(err) {
        wx.showToast({ title: '网络连接异常', icon: 'none' })
        reject(err)
      },
      complete() {
        wx.hideLoading()
      },
    })
  })
}

export function request<T = unknown>(options: RequestOptions, retried = false): Promise<T> {
  const { url, method = 'GET', data, header = {}, onboardingToken, showLoading = false, silent = false } = options

  if (showLoading) {
    wx.showLoading({ title: '加载中', mask: true })
  }

  const headers: Record<string, string> = {
    'Content-Type': 'application/json',
    ...header,
  }
  const { sessionVersion } = userStore
  const token = onboardingToken || userStore.token
  if (token && url !== '/auth/wx-login') {
    headers[API_CONFIG.tokenHeader] = `${API_CONFIG.tokenPrefix}${token}`
  }

  return new Promise<T>((resolve, reject) => {
    wx.request({
      url: `${userStore.demo ? API_CONFIG.demoBaseUrl : API_CONFIG.baseUrl}${url}`,
      method,
      data,
      header: headers,
      timeout: API_CONFIG.timeout,
      success(res) {
        if (userStore.sessionVersion !== sessionVersion) return reject(new Error('身份已切换'))
        const result = res.data as ApiResult<T>
        if (url !== '/auth/wx-login' && (res.statusCode === 401 || result?.code === 401)) {
          resolve(onUnauthorized<T>(onboardingToken ? '' : token, sessionVersion, retried ? undefined : () => request<T>(options, true), silent))
          return
        }
        if (res.statusCode >= 200 && res.statusCode < 300) {
          const body = res.data as ApiResult<T>
          if (body && typeof body.code === 'number') {
            if (body.code === 200) {
              resolve(body.data)
              return
            }
            const field = (body.data as {field?:unknown} | null)?.field
            if (body.code === 400 && typeof field === 'string' && options.onFieldError) {
              options.onFieldError(field, body.msg)
            } else if (!silent) {
              wx.showToast({ title: body.msg || '请求失败', icon: 'none' })
            }
            reject(new Error(body.msg || 'Request failed'))
            return
          }
          resolve(res.data as T)
          return
        }
        if (!silent) {
          wx.showToast({ title: `网络异常 (${res.statusCode})`, icon: 'none' })
        }
        reject(new Error(`HTTP ${res.statusCode}`))
      },
      fail(err) {
        if (!silent) {
          wx.showToast({ title: '网络连接异常', icon: 'none' })
        }
        reject(err)
      },
      complete() {
        if (showLoading) {
          wx.hideLoading()
        }
      },
    })
  })
}

// 游客只访问独立的公开读接口，登录后仍由服务端根据会话确定小区。
export function browse<T>(url: string, data?: Record<string, unknown>): Promise<T> {
  const clean: Record<string, unknown> = {}
  if (data) {
    Object.keys(data).forEach((k) => {
      const v = data[k]
      if (v !== undefined && v !== null && v !== '') clean[k] = v
    })
  }
  const hasParams = Object.keys(clean).length > 0
  return userStore.token
    ? request<T>({ url, data: hasParams ? clean : undefined })
    : request<T>({ url: '/public' + url, data: { communityId: userStore.communityId, ...clean } })
}
