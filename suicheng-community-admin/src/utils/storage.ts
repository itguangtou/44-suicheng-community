interface StoragePayload<T> {
  value: T
  expireAt: number | null
}

export const storage = {
  set<T>(key: string, value: T, ttlSeconds?: number): void {
    const payload: StoragePayload<T> = {
      value,
      expireAt: ttlSeconds ? Date.now() + ttlSeconds * 1000 : null,
    }
    localStorage.setItem(key, JSON.stringify(payload))
  },

  get<T>(key: string, fallback: T | null = null): T | null {
    const raw = localStorage.getItem(key)
    if (!raw) return fallback
    try {
      const payload = JSON.parse(raw) as StoragePayload<T>
      if (payload.expireAt && Date.now() > payload.expireAt) {
        localStorage.removeItem(key)
        return fallback
      }
      return payload.value
    } catch {
      return fallback
    }
  },

  remove(key: string): void {
    localStorage.removeItem(key)
  },

  clear(): void {
    localStorage.clear()
  },
}
