import { demoBaseUrl } from '../../config/env'
import { DemoInfo, userStore } from '../../store/userStore'
import { communityStore } from '../../store/communityStore'
import { mapServerUser, ServerUserVo } from './auth'

const entry = '/subpackages/community_pkg/demo/demo'
type Ticket = DemoInfo & {token:string}
export function closeDemo(expired = false) {
  userStore.useDemo(null)
  communityStore.reloadSession()
  wx.reLaunch({url:expired ? entry + '?expired=1' : '/pages/profile/profile'})
}

// 独立请求不触发微信续期，也不向演示服务携带普通登录令牌。
function send<T>(path:string, token:string, data?:object): Promise<T> {
  const version = userStore.sessionVersion
  return new Promise((resolve,reject) => {
    if (!demoBaseUrl) return reject(new Error('演示服务尚未配置，请联系负责人'))
    wx.request<{code:number;msg:string;data:T}>({
      url:demoBaseUrl + path, method:data ? 'POST' : 'GET', data,
      header:token ? {Authorization:'Bearer '+token} : {},
      timeout:30000,
      success({data:result}) {
        if (version !== userStore.sessionVersion) return reject(new Error('身份已切换'))
        if (result.code === 200) return resolve(result.data)
        if (result.code === 401 && token && userStore.demo && token === userStore.token) closeDemo(true)
        reject(new Error(result.msg || '演示请求失败'))
      },
      fail:() => reject(new Error('无法连接演示服务，请稍后重试')),
    })
  })
}
async function enter({token,...info}:Ticket) {
  // 切换后服务端已撤销旧票据，先隔离缓存，避免图片仍指向普通环境。
  userStore.useDemo(info,token)
  try {
    const {mpUser} = await send<{mpUser:ServerUserVo}>('/auth/me',token)
    userStore.useDemo(info,token,mapServerUser(mpUser))
    communityStore.reloadSession()
    wx.reLaunch({url:'/pages/index/index'})
  } catch (error) {
    if (token === userStore.token) closeDemo(true)
    throw error
  }
}
export async function demoLogin(name:string,password:string,agreed:boolean) {
  await enter(await send<Ticket>('/demo/login','',{name,password,agreed,type:'MP'}))
}
export async function switchDemo(role:string) {
  await enter(await send<Ticket>('/demo/switch',userStore.token,{role}))
}
export async function leaveDemo() {
  const token = userStore.token
  try { await send('/demo/logout', token, {}) }
  finally { if (token === userStore.token) closeDemo() }
}
export async function resetDemo() {
  const token = userStore.token
  const url = '/demo/batches/' + userStore.demo?.batch + '/reset'
  const info = await send<{version:number;records:number;accounts:number}>(url,token,{})
  const reply = await wx.showModal({title:'恢复初始演示数据？',
    content:'将替换约 '+info.records+' 条记录，涉及 '+info.accounts+' 个账号。所有设备需重新登录。',confirmText:'恢复初始'})
  if (!reply.confirm || userStore.token !== token) return
  await send(url, token, {version:info.version})
  closeDemo()
}
