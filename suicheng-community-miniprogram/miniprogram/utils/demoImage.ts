import { userStore } from '../store/userStore'
import { resolveMediaUrl } from './media'

// 演示时直接选择虚构样图，无需读取相册、证件或打开相机。
export async function demoImage(): Promise<string> {
  const version = userStore.sessionVersion
  if (!userStore.demo) return ''
  const {confirm} = await wx.showModal({title:'使用演示样图',content:'将添加一张社区样图，不访问相册或相机。'})
  if (!confirm || version !== userStore.sessionVersion) return ''
  const path = await new Promise<string>(resolve => {
    wx.downloadFile({
      url:resolveMediaUrl('/api/uploads/banners/banner_market.jpg'),
      success:res=>resolve(res.statusCode === 200 ? res.tempFilePath : ''),
      fail:()=>resolve(''),
    })
  })
  if (version !== userStore.sessionVersion) return ''
  if (path) return path
  wx.showToast({title:'演示样图加载失败',icon:'none'})
  return ''
}
