<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { http } from '@/utils/http'
interface Visit { id:string; profileId:string; name:string; category:string; scheduled:string; staff:string; state:string; stars:number; complaint:string; price:number; benefit:number }
const data=ref<Visit[]>([])
const month=ref('')
async function load() { data.value=(await http.get<Visit[]>('/care/desk')).filter(v=>v.profileId) }
onMounted(load)
const rows=computed(()=>data.value.filter(v=>!month.value || v.scheduled.startsWith(month.value)))
const dimension=ref<'category'|'staff'>('category')
const summary=computed(()=>Array.from(new Set(rows.value.map(v=>v[dimension.value]))).map(key=>{
  const group=rows.value.filter(v=>v[dimension.value]===key)
  const done=group.filter(v=>v.state==='completed')
  const rated=done.filter(v=>v.stars)
  return {key:key || '未分派',total:group.length,done:done.length,benefit:(done.reduce((s,v)=>s+v.benefit,0)/100).toFixed(2),
    amount:(done.reduce((s,v)=>s+v.price-v.benefit,0)/100).toFixed(2),
    complaints:(100*group.filter(v=>v.complaint).length/group.length).toFixed(1)+'%',
    stars:rated.length?(rated.reduce((s,v)=>s+v.stars,0)/rated.length).toFixed(1):'—'}
}))
function download() {
  const lines=[['分组','预约','完成','补贴/元','应收/元','投诉率','评分'],...summary.value.map(r=>Object.values(r))]
  const csv=lines.map(row=>row.map(v=>'"'+String(v).replace(/^[=+@\-\s]/,"'$&").replace(/"/g,'""')+'"').join(',')).join('\r\n')
  const a=document.createElement('a')
  a.href=URL.createObjectURL(new Blob(['\ufeff',csv],{type:'text/csv;charset=utf-8'}))
  a.download='养老统计-'+(month.value||'全部')+'.csv'
  a.click()
  setTimeout(()=>URL.revokeObjectURL(a.href),1000)
}
</script>
<template>
  <el-card>
    <template #header>养老服务统计 · 按预约时间</template>
    <el-space wrap>
      <el-date-picker v-model="month" type="month" value-format="YYYY-MM" placeholder="全部月份"/>
      <el-radio-group v-model="dimension"><el-radio-button value="category">项目类别</el-radio-button><el-radio-button value="staff">服务人员</el-radio-button></el-radio-group>
      <el-button @click="load">刷新</el-button><el-button :disabled="!summary.length" @click="download">导出汇总</el-button>
    </el-space>
    <p>预约含关闭和中止订单。投诉率按有投诉的预约占比计算。补贴和应收只统计已确认完成的服务，评分只统计已评分记录。</p>
    <el-table :data="summary" stripe>
      <el-table-column prop="key" label="分组"/><el-table-column prop="total" label="预约数"/><el-table-column prop="done" label="完成人次"/>
      <el-table-column prop="benefit" label="补贴/元"/><el-table-column prop="amount" label="应收/元"/>
      <el-table-column prop="complaints" label="投诉率"/><el-table-column prop="stars" label="平均评分"/>
    </el-table>
  </el-card>
</template>
