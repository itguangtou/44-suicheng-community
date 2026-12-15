import { userStore } from '../store/userStore'
import type { ApiResult } from '../types/api'
import { API_CONFIG } from './config'

interface RequestOptions {
  url: string
  method?: 'GET' | 'POST' | 'PUT' | 'DELETE'
  data?: Record<string, unknown> | object
  header?: Record<string, string>
  showLoading?: boolean
}

export function request<T = unknown>(options: RequestOptions): Promise<T> {
  const { url, method = 'GET', data, header = {}, showLoading = false } = options

  if (showLoading) {
    wx.showLoading({ title: '加载中', mask: true })
  }

  const headers: Record<string, string> = {
    'Content-Type': 'application/json',
    ...header,
  }
  if (userStore.token) {
    headers[API_CONFIG.tokenHeader] = `${API_CONFIG.tokenPrefix}${userStore.token}`
  }

  return new Promise<T>((resolve, reject) => {
    wx.request({
      url: `${API_CONFIG.baseUrl}${url}`,
      method,
      data,
      header: headers,
      timeout: API_CONFIG.timeout,
      success(res) {
        if (res.statusCode >= 200 && res.statusCode < 300) {
          const body = res.data as ApiResult<T>
          if (body && typeof body.code === 'number') {
            if (body.code === 200) {
              resolve(body.data)
              return
            }
            if (body.code === 401) {
              userStore.logout()
            }
            wx.showToast({ title: body.msg || '请求失败', icon: 'none' })
            reject(new Error(body.msg || 'Request failed'))
            return
          }
          resolve(res.data as T)
          return
        }
        wx.showToast({ title: `网络异常 (${res.statusCode})`, icon: 'none' })
        reject(new Error(`HTTP ${res.statusCode}`))
      },
      fail(err) {
        wx.showToast({ title: '网络连接异常', icon: 'none' })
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
