export interface ApiResponse<T = unknown> {
  code: number
  msg: string
  data: T
}

export interface PageQuery {
  current?: number
  size?: number
}

export interface PageResult<T = unknown> {
  total: number
  current: number
  size: number
  records: T[]
}
