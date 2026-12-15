export const listPageBehavior = Behavior({
  data: {
    pageCurrent: 1,
    pageSize: 10,
    hasMore: true,
    loadingList: false,
  },
  methods: {
    resetPagination() {
      this.setData({
        pageCurrent: 1,
        hasMore: true,
      })
    },
  },
})
