export type Fields = Record<string,string>
export interface Issue { field:string; message:string }
export interface Group { title: string; keys: string[]; ready: boolean }
export const termStarts = { expiry:'licenseFrom', valid:'validFrom' } as const
export const labels: Fields = {
  license:'营业执照', business:'主体全称', credit:'统一社会信用代码', address:'注册地址', licenseFrom:'营业起始日期', expiry:'营业期限',
  front:'身份证人像面', back:'身份证国徽面', owner:'证件姓名', document:'证件号码', validFrom:'证件起始日期', valid:'证件有效期',
  bank:'开户银行', account:'银行账号', branch:'开户支行',
  admin:'管理员姓名', mobile:'联系手机', email:'联系邮箱', permit:'食品经营资质', same:'同经营者',
}
export const placeholders: Fields = {
  business:'请输入营业执照上的主体全称', credit:'请输入18位统一社会信用代码',
  address:'请输入营业执照上的注册地址', owner:'请输入证件上的姓名',
  document:'请输入18位证件号码', bank:'请输入开户银行名称',
  account:'请输入银行账号', branch:'请输入开户支行全称',
  admin:'请输入管理员姓名', mobile:'请输入11位手机号', email:'请输入联系邮箱',
}
export function groups(fields: Fields, company: boolean, required: boolean, hasLicense: boolean): Group[] {
  const specs: [string,string[]][] = [
    ['营业执照信息',[...(hasLicense && !fields.license ? [] : ['license']),'business','credit','address',termStarts.expiry,'expiry']],
    [company ? '法定代表人身份信息' : '经营者身份信息',['front','back','owner','document',termStarts.valid,'valid']],
    ['银行结算账户',['bank','account','branch']],
    ['超级管理员信息',fields.same === 'yes' ? ['same','mobile','email'] : ['same','admin','mobile','email']],
  ]
  if (required) specs.push(['补充经营资质',['permit']])
  return specs.map(([title,keys]) => ({title,keys,ready:!invalid(keys,fields,company)}))
}
// 居民身份证的出生日期和末位校验码仅用于格式检查。
function validDocument(value:string) {
  if (!/^[1-9]\d{16}[0-9X]$/i.test(value)) return false
  const year = Number(value.slice(6,10)), month = Number(value.slice(10,12)), day = Number(value.slice(12,14))
  const date = new Date(year,month-1,day)
  if (year<1800 || date.getMonth()!==month-1 || date.getDate()!==day || date>new Date()) return false
  const weights = [7,9,10,5,8,4,2,1,6,3,7,9,10,5,8,4,2]
  const sum = weights.reduce((total,n,i)=>total+n*Number(value[i]),0)
  return '10X98765432'[sum%11]===value[17].toUpperCase()
}
export function todayString() {
  const date = new Date()
  return [date.getFullYear(),String(date.getMonth()+1).padStart(2,'0'),String(date.getDate()).padStart(2,'0')].join('-')
}
function calendarDate(value:string) {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(value)) return false
  const [year,month,day] = value.split('-').map(Number)
  const d = new Date(year,month-1,day)
  return d.getFullYear()===year && d.getMonth()===month-1 && d.getDate()===day
}
export function dateError(key:string,fields:Fields) {
  const value = fields[key]
  if (key===termStarts.valid || key===termStarts.expiry) {
    const name = key===termStarts.expiry ? '营业执照' : '身份证'
    if (!calendarDate(value)) return '请选择'+name+'起始日期'
    if (value>todayString()) return name+'尚未生效'
  }
  if ((key==='valid' || key==='expiry') && value!=='长期') {
    if (!calendarDate(value)) return '请选择到期日期或长期有效'
    if (value<=fields[termStarts[key]]) return '到期日期须晚于起始日期'
    if (value<todayString()) return (key==='expiry'?'营业执照':'身份证')+'已于'+value+'到期，请更新资料'
  }
  return ''
}
const images = ['license','front','back','permit']
const maxLengths: Record<string,number> = {business:80,address:100,bank:40,branch:60}
export function fieldError(key:string, fields:Fields, company:boolean) {
  const value = fields[key]?.trim() || ''
  if (images.includes(key)) {
    if (!value) return '请上传'+labels[key]
    return /^(small-)?[a-f0-9]{32}\.(jpg|png)$/.test(value) ? '' : '请重新上传'+labels[key]
  }
  const date = dateError(key,fields)
  if (date) return date
  if (!value) return '请填写'+labels[key]
  if (maxLengths[key] && (value.length>maxLengths[key] || /[\r\n\u0085\u2028\u2029]/.test(value)))
    return labels[key]+'限'+maxLengths[key]+'个字符，不能换行'
  if (key==='document' && !validDocument(value)) return '请检查18位身份证号码、出生日期和末位校验码'
  if (key==='credit' && !/^[A-Z0-9]{18}$/i.test(value)) return '统一社会信用代码应为18位字母或数字'
  if (key==='account' && !(company?/^(?!0+$)\d{8,32}$/:/^(?!0+$)\d{16,19}$/).test(value))
    return (company?'对公银行账号应为8至32':'个人银行账号应为16至19')+'位数字，不能全为0'
  if ((key==='owner' || key==='admin') && !/^[一-龥A-Za-z· ]{1,30}$/.test(value))
    return labels[key]+'限30个字，仅支持中文、字母、空格和间隔号'
  if (key==='same' && !['yes','no'].includes(value)) return '请选择管理员是否为本人'
  if (key==='mobile' && !/^(contact|1[3-9]\d{9})$/.test(value)) return '请输入正确的11位联系手机号'
  if (key==='email' && (value.length>254 || !/^[a-zA-Z0-9_%+.-]{1,64}@[a-zA-Z0-9-]+(?:\.[a-zA-Z0-9-]+)*\.[a-zA-Z]{2,63}$/.test(value)))
    return '请输入正确的联系邮箱'
  return ''
}
export function invalid(keys:string[], fields:Fields, company:boolean): Issue | undefined {
  for (const field of keys) {
    const message = fieldError(field,fields,company)
    if (message) return {field,message}
  }
  return undefined
}
// 仅提交当前主体、经营类目和页面实际使用的字段，避免把旧表单的附加属性带入进件。
export function submissionFields(sections:Group[], fields:Fields) {
  const data:Fields = {}
  for (const section of sections) {
    for (const key of section.keys) if (fields[key]?.trim()) data[key] = fields[key].trim()
  }
  return data
}
