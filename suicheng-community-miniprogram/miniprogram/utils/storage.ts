interface StorageEnvelope<T> {
  value: T
  expireAt: number | null
}

export const storage = {
  set<T>(key: string, value: T, ttlSeconds?: number): void {
    const payload: StorageEnvelope<T> = {
      value,
      expireAt: ttlSeconds ? Date.now() + ttlSeconds * 1000 : null,
    }
    wx.setStorageSync(key, JSON.stringify(payload))
  },

  get<T>(key: string, fallback: T | null = null): T | null {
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
    wx.removeStorageSync(key)
  },
}
