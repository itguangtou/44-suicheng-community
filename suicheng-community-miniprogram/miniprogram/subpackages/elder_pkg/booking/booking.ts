import dayjs from 'dayjs'
import { care, type Profile, type Item } from '../../../api/modules/care'
import { redirectTo } from '../../../utils/router'

Page({
  data: {
    profile: null as Profile | null, item: null as Item | null,
    date: dayjs().add(1,'day').format('YYYY-MM-DD'), today: dayjs().format('YYYY-MM-DD'),
    hours: ['08','09','10','11','12','13','14','15','16','17','18'], index: 1,
    note: '', benefit: true, busy: false, price: '',
  },
  async onLoad(query: Record<string,string | undefined>) {
    const [profiles,items] = await Promise.all([care.profiles(),care.items()])
    const profile = profiles.find(p => p.id === query.profile)
    const item = items.find(i => i.id === query.id)
    if (profile && item) this.setData({ profile, item, price: (item.price/100).toFixed(2) })
  },
  dateChange(e: WechatMiniprogram.PickerChange) { this.setData({ date: String(e.detail.value) }) },
  hourChange(e: WechatMiniprogram.PickerChange) { this.setData({ index: Number(e.detail.value) }) },
  note(e: WechatMiniprogram.Input) { this.setData({ note: e.detail.value }) },
  benefit(e: WechatMiniprogram.SwitchChange) { this.setData({ benefit: e.detail.value }) },
  async submit() {
    const { item,profile,hours,index,date,benefit,note,busy } = this.data
    if (!item || !profile || busy) return
    this.setData({ busy: true })
    try {
      const slot = date + 'T' + hours[index] + ':00:00'
      if (!(await wx.showModal({ title: '确认预约', content: profile.name + ' · ' + item.name + '\n' + date + ' ' + hours[index] + ':00\n补贴按服务月剩余额度计算，未付费订单 30 分钟后关闭。' })).confirm) return
      await care.write('visits',{ itemId: item.id, profileId: profile.id, slot, benefit, remark: note },'POST')
      redirectTo('/subpackages/elder_pkg/records/records?profile='+profile.id)
    } finally { this.setData({ busy: false }) }
  },
})
