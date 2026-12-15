Component({
  properties: {
    icon: {
      type: String,
      value: 'root-list',
    },
    text: {
      type: String,
      value: '暂无记录',
    },
    subText: {
      type: String,
      value: '',
    },
    btnText: {
      type: String,
      value: '',
    },
  },
  methods: {
    onAction() {
      this.triggerEvent('action')
    },
  },
})
