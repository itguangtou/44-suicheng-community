<script setup lang="ts">
import PageSearchCard from '@/components/business/PageSearchCard.vue'
import PageTableCard from '@/components/business/PageTableCard.vue'
import { useTablePagination } from '@/composables/web/useTablePagination'
import { computed, onMounted, ref } from 'vue'
import { http } from '@/utils/http'
interface Month {
  month:string; sales?:number; refunds?:number; total?:number; paid?:number
  issued?:number; used?:number; finished?:number
}
const now=new Date()
const end=ref(now.getFullYear()+'-'+String(now.getMonth()+1).padStart(2,'0'))
const months=ref(3)
const defaultEnd = end.value
let period = { end: end.value, months: months.value }
function resetFilters() {
  if (busy.value) return
  end.value = defaultEnd
  months.value = 3
  return load()
}
const rows=ref<Month[]>([])
const { page, pageSize, total, list, resetPage } = useTablePagination(rows, 10)
const busy=ref(false)
const failed=ref(false)
const money=(n?:number)=>((n||0)/100).toFixed(2)
const rate=(part?:number,total?:number)=>total?((part||0)*100/total).toFixed(1)+'%':'—'
const columns=computed(()=>{
  const first=rows.value[0]
  const cols:Array<{label:string;format:(r:Month)=>string}>=[{label:'月份',format:r=>r.month}]
  if (first?.total!=null) cols.push(
    {label:'应收/元',format:r=>money(r.total)},{label:'实收/元',format:r=>money(r.paid)},
    {label:'收缴率',format:r=>rate(r.paid,r.total)})
  if (first?.sales!=null) cols.push(
    {label:'商城净成交/元',format:r=>money(r.sales)},{label:'已退款/元',format:r=>money(r.refunds)},
    {label:'发券数',format:r=>String(r.issued)},{label:'已核销',format:r=>String(r.used)},
    {label:'核销率',format:r=>rate(r.used,r.issued)})
  if (first?.finished!=null) cols.push({label:'报修完工数',format:r=>String(r.finished)})
  return cols
})
async function load() {
  if (busy.value) return
  period = { end: end.value, months: months.value }
  resetPage()
  busy.value=true
  rows.value=[]
  failed.value=false
  try { rows.value=await http.get<Month[]>('/overview/monthly', period) }
  catch { failed.value=true }
  finally {busy.value=false}
}
onMounted(load)
function download() {
  const csv=[columns.value.map(c=>c.label),...rows.value.map(r=>columns.value.map(c=>c.format(r)))].map(line=>line.join(',')).join('\r\n')
  const link=document.createElement('a')
  link.href=URL.createObjectURL(new Blob(['\ufeff',csv],{type:'text/csv;charset=utf-8'}))
  link.download='经营报表-'+period.end+'-'+period.months+'个月.csv'
  link.click()
  setTimeout(()=>URL.revokeObjectURL(link.href),1000)
}
</script>
<template>
  <div class="flex h-full flex-col gap-4 overflow-auto">
    <PageSearchCard title="经营报表检索" @search="load" @reset="resetFilters">
      <el-form inline @submit.prevent="load">
        <el-form-item label="截止月份">
          <el-date-picker v-model="end" type="month" value-format="YYYY-MM" :clearable="false" :disabled="busy" />
        </el-form-item>
        <el-form-item label="统计周期">
          <el-radio-group v-model="months" :disabled="busy">
            <el-radio-button :value="1">当月</el-radio-button>
            <el-radio-button :value="3">近三个月</el-radio-button>
            <el-radio-button :value="12">近十二个月</el-radio-button>
          </el-radio-group>
        </el-form-item>
      </el-form>
    </PageSearchCard>
    <PageTableCard v-model:page="page" v-model:page-size="pageSize" :page-sizes="[10, 20, 50, 100]"
      title="小区经营报表" :total="columns.length === 1 ? 0 : total">
      <template #actions>
        <el-button :loading="busy" @click="load">刷新列表</el-button>
        <el-button type="primary" :disabled="columns.length === 1" @click="download">导出 CSV</el-button>
      </template>
      <template #toolbar>
        <el-alert type="info" :closable="false" title="按当前状态回看各月数据" description="物业费按账期统计，收缴率为实收金额占应收金额的比例。商城按下单月汇总已支付子单，扣除已退款金额。核销率按发券月份统计已使用张数占发放张数的比例。报修按完工月份统计。分母为零时显示横线。"/>
      </template>
      <el-alert v-if="failed" title="读取失败，请刷新重试" type="error" :closable="false" />
      <el-empty v-else-if="!busy && columns.length === 1" description="当前角色未开通账单、商城或报修权限" />
      <el-table v-else v-loading="busy" :data="list" border height="100%">
        <el-table-column v-for="c in columns" :key="c.label" :label="c.label" min-width="118">
          <template #default="{row}">{{c.format(row as Month)}}</template>
        </el-table-column>
      </el-table>
    </PageTableCard>
  </div>
</template>
