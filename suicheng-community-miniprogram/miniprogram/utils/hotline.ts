import { request } from '../api/request'
import { userStore } from '../store/userStore'

interface Community { id:string|number; name:string; managerPhone:string; serviceTime:string }
export async function serviceDesk() {
  if (!userStore.token) return
  const rows=await request<Community[]>({url:'/community/list',silent:true}).catch(()=>[])
  const row=rows.find(c=>String(c.id)===String(userStore.communityId))
  if (!row) return
  const phone=row.managerPhone?.replace(/[()（）\s-]/g,'')||''
  return {...row,phone:/^\+?\d{5,16}$/.test(phone)?phone:''}
}
export async function callService() {
  const desk=await serviceDesk()
    if (userStore.demo) { wx.showToast({title:'演示模式不拨打电话',icon:'none'}); return }
  if (desk?.phone) await wx.makePhoneCall({phoneNumber:desk.phone}).catch(()=>{})
  else wx.showToast({title:'暂未获取到本小区热线',icon:'none'})
}
