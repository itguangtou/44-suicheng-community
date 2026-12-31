<script setup lang="ts">
import PageSearchCard from '@/components/business/PageSearchCard.vue'
import PageTableCard from '@/components/business/PageTableCard.vue'
import { useFilteredTable } from '@/composables/web/useFilteredTable'
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { http } from '@/utils/http'

interface WorkOrder {
  providerShopId?:string; providerName?:string
  id:string; serviceType:string; category:string; name:string; room:string; person:string; phone:string
  contact:string; scheduled:string; minutes:number; staff:string; state:string; remark:string; complaint:string
  preferredGender?:string; pairRequired:boolean; followed:boolean; risky:boolean; reviewDue:boolean; price:number; benefit:number; discount:number
  events:Array<{time:string; note:string; photo:string}>
}
interface Worker {shopId?:string; userId?:string; gender:string; id:string; name:string; serviceScope?:string; skills:string; workload:number; qualification:string}
const orders=ref<WorkOrder[]>([]), workers=ref<Worker[]>([])
const busy = ref(false)
const partnerId=ref('')
const current=ref<WorkOrder>(), workerId=ref('')
const states:Record<string,string>={unpaid:'待付款',pending:'待派单',assigned:'待上门',serving:'服务中',delivered:'待确认',completed:'已完成',cancelled:'已取消',closed:'已关闭',aborted:'已中止',refunding:'退款申请中',arbitrating:'物业仲裁中',refunded:'已退款'}
const { query, applyFilters, resetFilters, page, pageSize, total, list } = useFilteredTable(
  { keyword: '', type: '', state: '' },
  ({ keyword, type, state }) => orders.value.filter(order => {
    if (type && order.serviceType !== type) return false
    if (state && !(state === 'review' ? order.reviewDue : order.state === state)) return false
    return [order.name, order.room, order.person, order.contact, order.phone, order.staff]
      .some(value => value?.includes(keyword.trim()))
  }),
)
const candidates=computed(()=>workers.value.filter(w=>{
  const row=current.value
  if(row?.providerShopId && (row.providerShopId!==w.shopId || !w.userId ||
    (row.preferredGender && row.preferredGender!=='不限' && row.preferredGender!==w.gender))) return false
  const scope = w.serviceScope || 'BOTH'
  const type = current.value?.serviceType || ''
  if (type && scope !== 'BOTH' && scope !== type) return false
  return w.skills.split(',').includes(current.value?.category||'')
}).sort((a,b)=>Number(b.gender===current.value?.preferredGender)-Number(a.gender===current.value?.preferredGender)))
async function load(){
  busy.value=true
  try {
    const [list,staff]=await Promise.all([http.get<WorkOrder[]>('/care/desk'),http.get<Worker[]>('/care/workers')])
    orders.value=list
    workers.value=staff
  } finally { busy.value=false }
}
function open(row:WorkOrder){
  current.value=row
  workerId.value=''
  partnerId.value=''
}
async function update(action:'assign'|'inspect'|'follow'){
  const row=current.value
  if(!row || busy.value) return
  let note=''
  if(action!=='assign'){
    const result=await ElMessageBox.prompt(action==='inspect'?'请填写复核结果。复核不会代替用户确认。':'请填写处理结果和回访情况',action==='inspect'?'登记人工复核':'投诉回访',{inputPattern:/\S/,inputErrorMessage:'请填写处理结果'}).catch(()=>null)
    if(!result)return
    note=result.value.trim()
  }
  busy.value=true
  try {
    await http.put('/care/desk/'+row.id,{action,note,partnerId:action==='assign'&&partnerId.value?partnerId.value:null,workerId:action==='assign'?workerId.value:null})
    current.value=undefined
    ElMessage.success(action==='assign'?'派单成功':action==='follow'?'已登记回访':'已记录复核结果')
    await load()
  } finally { busy.value=false }
}
onMounted(load)
</script>
<template>
  <div class="flex h-full flex-col gap-4 overflow-auto">
    <PageSearchCard title="预约订单检索" @search="applyFilters" @reset="resetFilters">
      <el-form inline :model="query" @submit.prevent="applyFilters">
        <el-form-item label="关键词">
          <el-input v-model="query.keyword" clearable placeholder="项目、地址、姓名或电话" style="width: 230px" />
        </el-form-item>
        <el-form-item label="服务类型">
          <el-select v-model="query.type" clearable placeholder="全部" style="width: 160px">
            <el-option label="便民服务" value="NORMAL" />
            <el-option label="居家养老" value="ELDER" />
          </el-select>
        </el-form-item>
        <el-form-item label="订单状态">
          <el-select v-model="query.state" clearable placeholder="全部" style="width: 160px">
            <el-option label="养老逾期待复核" value="review" />
            <el-option v-for="(label, key) in states" :key="key" :value="key" :label="label" />
          </el-select>
        </el-form-item>
      </el-form>
    </PageSearchCard>

    <PageTableCard
      v-model:page="page"
      v-model:page-size="pageSize"
      :page-sizes="[10, 20, 50, 100]"
      title="预约订单与派单"
      :total="total"
    >
      <template #actions>
        <el-button :loading="busy" @click="load">刷新列表</el-button>
      </template>
      <el-table v-loading="busy" :data="list" height="100%" border>
        <el-table-column label="项目" min-width="155"><template #default="{row}">{{row.name}} <el-tag v-if="row.risky" type="warning">双确认</el-tag></template></el-table-column>
        <el-table-column prop="scheduled" label="预约时间" width="200"/>
        <el-table-column prop="room" label="地址" min-width="150"/>
        <el-table-column label="服务对象"><template #default="{row}">{{row.person||row.contact||'—'}}</template></el-table-column>
        <el-table-column prop="providerName" label="服务机构" min-width="145" />
        <el-table-column prop="staff" label="服务人员"/>
        <el-table-column label="状态"><template #default="{row}">{{row.reviewDue?'待复核':states[row.state]}}</template></el-table-column>
        <el-table-column fixed="right" width="100" label="操作"><template #default="{row}"><el-button link type="primary" @click="open(row as WorkOrder)">{{row.state==='pending'?'派单':'查看'}}</el-button></template></el-table-column>
      </el-table>
    </PageTableCard>
    <el-drawer :model-value="!!current" title="预约详情" size="480px" @close="current=undefined">
      <template v-if="current">
        <h3>{{current.name}} · {{states[current.state]}}</h3>
        <p v-if="current.providerName">{{current.providerName}} · {{current.staff}}</p>
        <p>{{current.scheduled}}　{{current.minutes}} 分钟</p>
        <p>{{current.room}}　{{current.person||current.contact}}　{{current.phone}}</p>
        <p>应付 ¥{{((current.price-current.benefit-current.discount)/100).toFixed(2)}}</p>
        <p v-if="current.preferredGender">助浴人员偏好　{{current.preferredGender}} · {{current.pairRequired?'须双人上门':'单人上门'}}</p>
        <p v-if="current.remark">备注　{{current.remark}}</p>
        <p v-if="current.complaint">投诉　{{current.complaint}}</p>
        <el-alert v-if="current.risky" title="高风险项目需双确认或授权家属代确认" type="warning" :closable="false"/>
        <el-space wrap v-if="['pending','assigned'].includes(current.state)" style="margin:20px 0">
          <el-select v-model="workerId" placeholder="选择符合资质的人员" style="width:292px">
            <el-option v-for="w in candidates" :key="w.id" :value="w.id" :label="w.name+' · '+w.gender+' · 在办 '+w.workload+' · '+w.qualification"/>
          </el-select>
          <el-select v-model="partnerId" clearable placeholder="协同人员（双人上门必选）" style="width:292px">
            <el-option v-for="w in candidates" :key="w.id" :value="w.id" :disabled="w.id===workerId" :label="w.name+' · '+w.gender+' · 在办 '+w.workload+' · '+w.qualification"/>
          </el-select>
          <el-button type="primary" :loading="busy" :disabled="!workerId || workerId===partnerId || (current.pairRequired && !partnerId)" @click="update('assign')">{{current.staff?'改派':'派单'}}</el-button>
        </el-space>
        <el-button v-if="current.reviewDue" :loading="busy" @click="update('inspect')">登记复核结果</el-button>
        <el-button v-if="current.complaint && !current.followed" :loading="busy" @click="update('follow')">投诉回访</el-button>
        <el-divider>服务记录</el-divider>
        <el-timeline><el-timeline-item v-for="(ev,i) in current.events" :key="i" :timestamp="ev.time">{{ev.note}}
          <el-image v-if="ev.photo" :src="ev.photo" :preview-src-list="[ev.photo]" style="width:100px"/>
        </el-timeline-item></el-timeline>
      </template>
    </el-drawer>
  </div>
</template>
