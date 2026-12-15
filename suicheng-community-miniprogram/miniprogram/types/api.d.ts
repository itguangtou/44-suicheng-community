export interface ApiResult<T = unknown> {
  code: number
  msg: string
  data: T
}

export interface PageData<T = unknown> {
  total: number
  current: number
  size: number
  records: T[]
}
