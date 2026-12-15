export function isPhone(value: string): boolean {
  return /^1[3-9]\d{9}$/.test(value.trim())
}

export function isNotEmpty(value: string): boolean {
  return value.trim().length > 0
}
