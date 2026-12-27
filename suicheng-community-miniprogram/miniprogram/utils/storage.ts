interface StorageEnvelope<T> {
  value: T
  expireAt: number | null
}

// 演示数据仅在内存中有效。切换身份或退出时销毁，不覆盖原微信用户缓存。
let sandbox: Map<string, unknown> | null = null
export const storage = {
  isolate(enabled: boolean) {
    sandbox = enabled ? new Map() : null
  },
  set<T>(key: string, value: T, ttlSeconds?: number): void {
    if (sandbox) { sandbox.set(key,value); return }
    const payload: StorageEnvelope<T> = {
      value,
      expireAt: ttlSeconds ? Date.now() + ttlSeconds * 1000 : null,
    }
    wx.setStorageSync(key, JSON.stringify(payload))
  },

  get<T>(key: string, fallback: T | null = null): T | null {
    if (sandbox) return (sandbox.get(key) as T | undefined) ?? fallback
    try {
      const raw = wx.getStorageSync(key) as string
      if (!raw) return fallback
      const payload = JSON.parse(raw) as StorageEnvelope<T>
      if (payload.expireAt && Date.now() > payload.expireAt) {
        wx.removeStorageSync(key)
        return fallback
      }
      return payload.value
    } catch {
      return fallback
    }
  },

  remove(key: string): void {
    if (sandbox) { sandbox.delete(key); return }
    wx.removeStorageSync(key)
  },
}
