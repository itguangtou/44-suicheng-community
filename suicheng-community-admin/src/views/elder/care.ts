import { http } from '@/utils/http'
export const levels = ['自理','半失能','失能']
export const categories = ['上门服务','助餐','助洁','助浴','助医','健康监测','助行代办','助急慰藉']
export interface Profile {
  id?: string; userId:string; houseId:string; name:string; room:string; birth:string; ability:string
  emergencyName:string; emergencyPhone:string; visitLimit:number; monthLimit:number
  benefitUntil:string|null; share?:boolean; collect?:boolean
}
export const profiles = () => http.get<Profile[]>('/care/profiles')
