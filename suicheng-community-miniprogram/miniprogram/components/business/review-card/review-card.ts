import { API_CONFIG } from '../../../api/config'
import { resolveMediaUrl } from '../../../api/request'
import { operations, type Review, type StoreReview } from '../../../api/modules/operations'
import { userStore } from '../../../store/userStore'

function downloadPhoto(path: string) {
  const { token, sessionVersion, demo } = userStore
  return new Promise<string>((resolve) => {
    wx.downloadFile({
      url: (demo ? API_CONFIG.demoBaseUrl : API_CONFIG.baseUrl) + path,
      header: { [API_CONFIG.tokenHeader]: API_CONFIG.tokenPrefix + token },
      success: (r) => resolve(r.statusCode === 200 && sessionVersion === userStore.sessionVersion ? r.tempFilePath : ''),
      fail: () => resolve(''),
    })
  })
}

type PhotoLayout = 'compact' | 'one' | 'two' | 'grid'

function computePhotoView(photos: string[], compact: boolean) {
  if (compact) {
    return {
      visiblePhotos: photos.slice(0, 3),
      moreCount: Math.max(0, photos.length - 3),
      photoLayout: 'compact' as PhotoLayout,
    }
  }
  const len = photos.length
  const photoLayout: PhotoLayout = len === 1 ? 'one' : len === 2 || len === 4 ? 'two' : 'grid'
  return { visiblePhotos: photos, moreCount: 0, photoLayout }
}

Component({
  properties: {
    entry: Object,
    mine: Boolean,
    merchant: Boolean,
    detail: Boolean,
    compact: Boolean,
  },
  data: {
    date: '',
    goods: '',
    tags: [] as string[],
    photos: [] as string[],
    visiblePhotos: [] as string[],
    moreCount: 0,
    photoLayout: 'grid' as PhotoLayout,
    version: 0,
    failed: false,
    expanded: false,
    canExpand: false,
  },
  observers: {
    'entry, mine, compact'(entry: Review | StoreReview, mine: boolean, compact: boolean) {
      if (!entry) return
      const goods = (entry.products || []).map((p) => (typeof p === 'string' ? p : p.name)).join('、')
      const tags = (entry.tags || '').split(/[,，、]/).map((t) => t.trim()).filter(Boolean)
      const photos = (entry.images || []).map((url) => resolveMediaUrl(url))
      const version = this.data.version + 1
      this.setData(
        {
          date: (entry.time || '').slice(0, 10),
          goods,
          tags,
          failed: false,
          photos,
          ...computePhotoView(photos, compact),
          version,
          expanded: false,
          canExpand: false,
        },
        () => {
          if (entry.content) this.checkOverflow(version)
        },
      )
      if ((mine && 'photoCount' in entry && entry.photoCount && !entry.images?.length) || (userStore.demo && entry.images?.length)) {
        void this.fetchPhotos()
      }
    },
  },
  methods: {
    checkOverflow(version: number) {
      wx.nextTick(() => {
        const query = wx.createSelectorQuery().in(this)
        query.select('.body-clamped').boundingClientRect()
        query.select('.body-measure').boundingClientRect()
        query.exec((res) => {
          if (version !== this.data.version) return
          const clamped = res && res[0]
          const full = res && res[1]
          if (clamped && full && full.height - clamped.height > 2) {
            this.setData({ canExpand: true })
          }
        })
      })
    },

    toggleExpand() {
      this.setData({ expanded: !this.data.expanded })
    },

    async openActions() {
      try {
        const { tapIndex } = await wx.showActionSheet({ itemList: ['举报该评价'] })
        if (tapIndex === 0) await this.report()
      } catch {
        /* 用户取消 */
      }
    },

    async report() {
      if (!userStore.isLoggedIn) {
        wx.showToast({ title: '请登录后举报', icon: 'none' })
        return
      }
      const { reviewId } = this.data.entry as StoreReview
      const version = userStore.sessionVersion
      const itemList = ['广告引流', '泄露隐私', '辱骂骚扰', '违法违规', '其他不当内容']
      try {
        const { tapIndex } = await wx.showActionSheet({ itemList, alertText: '请选择举报原因' })
        if (!reviewId || version !== userStore.sessionVersion || !itemList[tapIndex]) return
        await operations.report(reviewId, itemList[tapIndex])
        wx.showToast({ title: '举报已提交物业处理', icon: 'none' })
      } catch {
        /* 用户取消或请求层已提示 */
      }
    },

    async fetchPhotos() {
      const version = this.data.version
      const { orderId, photoCount, images } = this.data.entry as Review
      this.setData({ failed: false })
      const paths = images?.length
        ? images.map((src) => src.replace(/^\/api\//, '/'))
        : Array.from({ length: photoCount }, (_, i) => '/operations/reviews/mine/' + orderId + '/photos/' + i)
      const fetched = await Promise.all(paths.map(downloadPhoto))
      const photos = fetched.filter(Boolean)
      if (version === this.data.version) {
        this.setData({
          photos,
          ...computePhotoView(photos, this.properties.compact),
          failed: fetched.some((p) => !p),
        })
      }
    },

    preview(e: WechatMiniprogram.TouchEvent) {
      wx.previewImage({ current: e.currentTarget.dataset.src, urls: this.data.photos })
    },
  },
})
