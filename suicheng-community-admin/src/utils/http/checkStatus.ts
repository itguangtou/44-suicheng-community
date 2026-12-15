import { ElMessage } from 'element-plus'
import { HttpEnum } from '@/enums/httpEnum'

export function checkStatus(status: number, message?: string): void {
  let errMessage = message || ''
  switch (status) {
    case HttpEnum.BAD_REQUEST:
      errMessage = errMessage || '请求参数错误'
      break
    case HttpEnum.UNAUTHORIZED:
      errMessage = errMessage || '登录已过期，请重新登录'
      break
    case HttpEnum.FORBIDDEN:
      errMessage = errMessage || '暂无权限执行该操作'
      break
    case HttpEnum.NOT_FOUND:
      errMessage = errMessage || '请求的资源不存在'
      break
    case HttpEnum.SERVER_ERROR:
      errMessage = errMessage || '服务器开小差了，请稍后重试'
      break
    default:
      errMessage = errMessage || `网络异常 (${status})`
  }
  ElMessage.error(errMessage)
}
