<script setup lang="ts">
import PageSearchCard from '@/components/business/PageSearchCard.vue'
import PageTableCard from '@/components/business/PageTableCard.vue'
import { useFilteredTable } from '@/composables/web/useFilteredTable'
import { onMounted, ref } from 'vue'
import { http } from '@/utils/http'
interface Visit { id:string; profileId:string; name:string; category:string; scheduled:string; staff:string; state:string; stars:number; complaint:string; price:number; benefit:number }
const data=ref<Visit[]>([])

async function load() { data.value=(await http.get<Visit[]>('/care/desk')).filter(v=>v.profileId) }
onMounted(load)
const { query, applied, filtered: summary, applyFilters, resetFilters, page, pageSize, total, list } = useFilteredTable(
  { month: '', dimension: 'category' as 'category' | 'staff' },
  ({ month, dimension }) => {
    const rows = data.value.filter(v => !month || v.scheduled.startsWith(month))
    return Array.from(new Set(rows.map(v => v[dimension]))).map(key => {
      const group = rows.filter(v => v[dimension] === key)
      const done=group.filter(v=>v.state==='completed')
      const rated=done.filter(v=>v.stars)
      return {key:key || '未分派',total:group.length,done:done.length,benefit:(done.reduce((s,v)=>s+v.benefit,0)/100).toFixed(2),
        amount:(done.reduce((s,v)=>s+v.price-v.benefit,0)/100).toFixed(2),
        complaints:(100*group.filter(v=>v.complaint).length/group.length).toFixed(1)+'%',
        stars:rated.length?(rated.reduce((s,v)=>s+v.stars,0)/rated.length).toFixed(1):'—'}
    })
  },
)
function download() {
  const lines=[['分组','预约','完成','补贴/元','应收/元','投诉率','评分'],...summary.value.map(r=>Object.values(r))]
  const csv=lines.map(row=>row.map(v=>'"'+String(v).replace(/^[=+@\-\s]/,"'$&").replace(/"/g,'""')+'"').join(',')).join('\r\n')
  const a=document.createElement('a')
  a.href=URL.createObjectURL(new Blob(['\ufeff',csv],{type:'text/csv;charset=utf-8'}))
  a.download='养老统计-'+(applied.value.month||'全部')+'.csv'
  a.click()
  setTimeout(()=>URL.revokeObjectURL(a.href),1000)
}
</script>
<template>
  <div class="flex h-full flex-col gap-4 overflow-auto">
    <PageSearchCard title="养老服务统计检索" @search="applyFilters" @reset="resetFilters">
      <el-form inline :model="query" @submit.prevent="applyFilters">
        <el-form-item label="预约月份">
          <el-date-picker v-model="query.month" type="month" value-format="YYYY-MM" placeholder="全部月份" />
        </el-form-item>
        <el-form-item label="分组方式">
          <el-radio-group v-model="query.dimension">
            <el-radio-button value="category">项目类别</el-radio-button>
            <el-radio-button value="staff">服务人员</el-radio-button>
          </el-radio-group>
        </el-form-item>
      </el-form>
    </PageSearchCard>

    <PageTableCard
      v-model:page="page"
      v-model:page-size="pageSize"
      :page-sizes="[10, 20, 50, 100]"
      title="养老服务统计"
      :total="total"
    >
      <template #actions>
        <el-button @click="load">刷新列表</el-button>
        <el-button type="primary" :disabled="!summary.length" @click="download">导出汇总</el-button>
      </template>
      <template #toolbar>
        <p class="text-xs text-gray-500">预约含关闭和中止订单。投诉率按有投诉的预约占比计算。补贴和应收只统计已确认完成的服务，评分只统计已评分记录。</p>
      </template>
      <el-table :data="list" height="100%" border>
        <el-table-column prop="key" label="分组"/><el-table-column prop="total" label="预约数"/><el-table-column prop="done" label="完成人次"/>
        <el-table-column prop="benefit" label="补贴/元"/><el-table-column prop="amount" label="应收/元"/>
        <el-table-column prop="complaints" label="投诉率"/><el-table-column prop="stars" label="平均评分"/>
      </el-table>
    </PageTableCard>
  </div>
</template>
