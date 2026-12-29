import { settlement } from '../../../api/modules/operations'
import { redirectTo } from '../../../utils/router'
Page({
  data:{failed:false},
  async onShow() {
    this.setData({failed:false})
    try {
      const branches=await settlement.branches()
      redirectTo(branches.length?'/subpackages/merchant_pkg/home/home':'/subpackages/merchant_pkg/apply/apply')
    } catch { this.setData({failed:true}) }
  },
})
