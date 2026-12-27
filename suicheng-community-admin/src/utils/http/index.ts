import axios, { type AxiosInstance, type AxiosRequestConfig } from 'axios'
import { ElMessage } from 'element-plus'
import { HttpEnum } from '@/enums/httpEnum'
import { useUserStore } from '@/store/modules/user'
import type { ApiResponse } from '@/types/api'
import { checkStatus } from './checkStatus'

const service: AxiosInstance = axios.create({
  baseURL: import.meta.env.VITE_DEMO === 'true' ? '/api' : import.meta.env.VITE_API_BASE_URL || '/api',
  timeout: HttpEnum.TIMEOUT,
})

service.interceptors.request.use(
  (config) => {
    const userStore = useUserStore()
    if (userStore.token) {
      config.headers.Authorization = `Bearer ${userStore.token}`
    }
    return config
  },
  (error) => Promise.reject(error),
)

service.interceptors.response.use(
  (response) => {
    const source = response.config.headers.Authorization
    if (import.meta.env.VITE_DEMO === 'true' && source && !String(source).startsWith('Bearer DA.') && source !== 'Bearer ' + useUserStore().token) {
      return Promise.reject(new Error('已切换身份'))
    }
    const res = response.data as ApiResponse<unknown>
    if (res && typeof res.code === 'number') {
      if (res.code === HttpEnum.SUCCESS) {
        return res.data as never
      }
      ElMessage.error(res.msg || '请求处理失败')
      if (res.code === HttpEnum.UNAUTHORIZED) {
        const userStore = useUserStore()
        userStore.logout()
        if (import.meta.env.VITE_DEMO === 'true' && location.pathname !== '/login') location.replace('/login')
      }
      return Promise.reject(new Error(res.msg || 'Error'))
    }
    return response.data
  },
  (error) => {
    const status = error.response?.status as number | undefined
    if (status) {
      checkStatus(status, error.response?.data?.msg)
    } else {
      ElMessage.error('网络连接异常，请检查网络')
    }
    return Promise.reject(error)
  },
)

export const http = {
  get<T = unknown>(url: string, params?: object, config?: AxiosRequestConfig): Promise<T> {
    return service.get(url, { params, ...config }) as unknown as Promise<T>
  },
  post<T = unknown>(url: string, data?: object, config?: AxiosRequestConfig): Promise<T> {
    return service.post(url, data, config) as unknown as Promise<T>
  },
  put<T = unknown>(url: string, data?: object, config?: AxiosRequestConfig): Promise<T> {
    return service.put(url, data, config) as unknown as Promise<T>
  },
  delete<T = unknown>(url: string, params?: object, config?: AxiosRequestConfig): Promise<T> {
    return service.delete(url, { params, ...config }) as unknown as Promise<T>
  },
}

export default service
