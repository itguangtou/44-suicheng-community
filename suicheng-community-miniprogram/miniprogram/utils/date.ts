import dayjs from 'dayjs'

export function formatDateTime(value?: string | number | Date, format = 'YYYY-MM-DD HH:mm:ss'): string {
  if (!value) return ''
  return dayjs(value).format(format)
}

export function formatDate(value?: string | number | Date): string {
  return formatDateTime(value, 'YYYY-MM-DD')
}
