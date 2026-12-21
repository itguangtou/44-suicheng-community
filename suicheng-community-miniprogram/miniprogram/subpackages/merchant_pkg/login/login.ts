import { personalApi } from '../../../api/modules/personal'
import { redirectTo } from '../../../utils/router'
Page({
  data:{failed:false},
  async onShow() {
    this.setData({failed:false})
    try {
      const shop=await personalApi.application()
      redirectTo(shop?.status==='approved'?'/subpackages/merchant_pkg/home/home':'/subpackages/merchant_pkg/apply/apply')
    } catch { this.setData({failed:true}) }
  },
})
