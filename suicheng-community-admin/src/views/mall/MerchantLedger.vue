<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { http } from '@/utils/http'
import { exportCsv } from '@/utils/exportCsv'
import KpiStrip from '@/components/business/KpiStrip.vue'
import PageSearchCard from '@/components/business/PageSearchCard.vue'
import PageTableCard from '@/components/business/PageTableCard.vue'
import { useFilteredTable } from '@/composables/web/useFilteredTable'
import ShopApplications from './ShopApplications.vue'

defineProps<{management?: boolean}>()
interface Shop {
  id:string; shop:string; status:string; paused:boolean; category:string
  orders:number; products:number; score:number|null; overdue:number; rateBps:number|null
}
const shops=ref<Shop[]>([])
const loading=ref(false)
const states: Record<string,string>={approved:'营业中',paused:'已停业',pending:'待审核',rejected:'已驳回'}
const state=(s:Shop)=>s.paused?'paused':s.status
const rate=(s:Shop)=>s.rateBps==null?'未签约':s.rateBps/100+'%'
const score=(s:Shop)=>s.score==null?'暂无评价':Number(s.score).toFixed(2)
const {query,filtered,applyFilters,resetFilters,page,pageSize,list,total}=useFilteredTable(
  {keyword:'',status:'',overdue:false},f=>shops.value.filter(s=>
    (!f.status||state(s)===f.status) && (!f.overdue||s.overdue>0) &&
    [s.shop,s.category].some(v=>(v||'').includes(f.keyword.trim()))))
const metrics=computed(()=>[
  {label:'营业中',value:filtered.value.filter(s=>state(s)==='approved').length,sub:'按当前筛选统计'},
  {label:'已上架商品',value:filtered.value.reduce((n,s)=>n+Number(s.products),0)},
  {label:'已支付子单',value:filtered.value.reduce((n,s)=>n+Number(s.orders),0),sub:'含售后订单'},
  {label:'低分超时未处理',value:filtered.value.reduce((n,s)=>n+Number(s.overdue),0),sub:'3 星及以下超过 24 小时'}
])
async function load(){
  loading.value=true
  try {shops.value=await http.get<Shop[]>('/operations/performance')}
  catch {shops.value=[]}
  finally {loading.value=false}
}
onMounted(load)
async function toggle(s:Shop){
  if(!await ElMessageBox.confirm(s.paused?'恢复该店的新订单？':'暂停后不再接受新订单，已付款订单仍须履约。',s.shop).catch(()=>false))return
  await http.put('/operations/shops/'+s.id+'/pause?paused='+!s.paused)
  ElMessage.success('经营状态已更新')
  await load()
}
function download(){
  exportCsv('商家台账',[['编号','门店','分类','经营状态','上架商品','已支付子单','服务分','逾期差评','合同费率'],
    ...filtered.value.map(s=>[s.id,s.shop,s.category,states[state(s)],s.products,s.orders,score(s),s.overdue,rate(s)])])
}
async function copy(){
  const path='subpackages/merchant_pkg/apply/apply'
  try { await navigator.clipboard.writeText(path); ElMessage.success('已复制小程序入驻页面路径') }
  catch { await ElMessageBox.alert(path,'请复制小程序入驻页面路径') }
}
</script>
<template>
  <div class="flex h-full flex-col gap-4 overflow-auto">
    <KpiStrip :items="metrics" />
    <PageSearchCard title="商家检索" @search="applyFilters" @reset="resetFilters">
      <el-form inline @submit.prevent="applyFilters">
        <el-form-item label="门店"><el-input v-model="query.keyword" placeholder="名称或分类" clearable /></el-form-item>
        <el-form-item label="状态"><el-select v-model="query.status" clearable style="width:150px">
          <el-option v-for="(v,k) in states" :key="k" :value="k" :label="v"/>
        </el-select></el-form-item>
        <el-checkbox v-model="query.overdue">仅看逾期差评</el-checkbox>
      </el-form>
    </PageSearchCard>
    <PageTableCard v-model:page="page" v-model:page-size="pageSize" :total="total"
      :title="management?'商家入驻与考核':'商家经营统计'" subtitle="服务分取订单评价均分，费率由结算中心的合同统一管理">
      <template #actions>
        <el-button @click="load">刷新</el-button>
        <el-button :disabled="!total" @click="download">导出台账</el-button>
        <template v-if="management"><el-button @click="copy">复制入驻路径</el-button><ShopApplications @changed="load" /></template>
      </template>
      <el-table v-loading="loading" :data="list" border height="100%">
        <el-table-column prop="shop" label="商家" min-width="150" />
        <el-table-column prop="category" label="分类" />
        <el-table-column label="状态"><template #default="{row}">{{states[state(row as Shop)]}}</template></el-table-column>
        <el-table-column label="上架商品" prop="products" sortable/>
        <el-table-column label="已支付子单" prop="orders" sortable width="125"/>
        <el-table-column label="服务分" prop="score" sortable><template #default="{row}">{{score(row as Shop)}}</template></el-table-column>
        <el-table-column label="逾期差评" prop="overdue" sortable/>
        <el-table-column label="合同费率"><template #default="{row}">{{rate(row as Shop)}}</template></el-table-column>
        <el-table-column v-if="management" label="经营管理" fixed="right" width="102"><template #default="{row}">
          <el-button v-if="row.status==='approved'" link :type="row.paused?'primary':'danger'" @click="toggle(row as Shop)">
            {{row.paused?'恢复营业':'暂停营业'}}
          </el-button>
        </template></el-table-column>
      </el-table>
    </PageTableCard>
  </div>
</template>
