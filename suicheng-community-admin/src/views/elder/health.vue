<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { http } from '@/utils/http'
import { profiles, type Profile } from './care'

interface Alert { id:string; name:string; room:string; note:string; time:string; resolution:string }
interface Reading { metric:string; value:number; flagged:boolean; time:string }
const people=ref<Profile[]>([]), alerts=ref<Alert[]>([]), rows=ref<Reading[]>([])
const who=ref(''), days=ref(7)
const metric=ref('心率'), lo=ref<number>(), hi=ref<number>()
let version=0
function clear() { version++; rows.value=[] }
async function load() {
  clear()
  who.value=''
  alerts.value=[]
  people.value=[]
  alerts.value=await http.get<Alert[]>('/care/alerts')
  people.value=(await profiles()).filter(p=>p.collect&&p.share)
}
onMounted(load)
async function read() {
  clear()
  const request=version
  const list=await http.get<Reading[]>('/care/archive/'+who.value,{days:days.value})
  if (version===request) rows.value=list
}
async function handle(id:string) {
  const result=await ElMessageBox.prompt('填写处置结果','事件处置',{inputPattern:/\S/}).catch(()=>null)
  if (!result) return
  await http.put('/care/alerts/'+id,{note:result.value})
  await load()
}
async function save() {
  if (lo.value==null || hi.value==null || lo.value>=hi.value) return ElMessage.warning('请核对上下限')
  await http.put('/care/limit',{metric:metric.value,lo:lo.value,hi:hi.value})
  ElMessage.success('提醒范围已保存')
}
</script>
<template>
  <el-card>
    <template #header><el-space>事件处置<el-button @click="load">刷新授权与事件</el-button></el-space></template>
    <el-table :data="alerts" stripe>
      <el-table-column prop="time" label="发生时间" width="190"/><el-table-column prop="name" label="姓名"/>
      <el-table-column prop="room" label="房屋"/><el-table-column prop="note" label="事项" min-width="200"/>
      <el-table-column label="结果"><template #default="{row}"><span v-if="row.resolution">{{row.resolution}}</span><el-button v-else type="primary" link @click="handle(row.id)">登记处置</el-button></template></el-table-column>
    </el-table>
  </el-card>
  <el-card style="margin-top:16px">
    <template #header>经本人授权的健康记录 · 查询将留痕</template>
    <el-space wrap>
      <el-select v-model="who" filterable placeholder="选择档案" style="width:240px" @change="clear"><el-option v-for="p in people" :key="p.id" :label="p.name+' · '+p.room" :value="p.id!"/></el-select>
      <el-radio-group v-model="days" @change="clear"><el-radio :value="7">近 7 天</el-radio><el-radio :value="30">近 30 天</el-radio></el-radio-group>
      <el-button :disabled="!who" @click="read">查询</el-button><el-button @click="clear">清屏</el-button>
    </el-space>
    <el-table :data="rows" max-height="360"><el-table-column prop="time" label="记录时间"/><el-table-column prop="metric" label="指标"/><el-table-column prop="value" label="测量值"/><el-table-column label="提示"><template #default="{row}">{{row.flagged?'超出配置范围':'—'}}</template></el-table-column></el-table>
  </el-card>
  <el-card style="margin-top:16px">
    <template #header>设置小区提醒范围 · 仅对后续记录生效</template>
    <el-space wrap>
      <el-select v-model="metric" style="width:140px" @change="lo=undefined;hi=undefined"><el-option v-for="m in ['收缩压','舒张压','心率','血氧','血糖','体温']" :key="m" :value="m"/></el-select>
      <el-input-number v-model="lo" placeholder="下限"/>至<el-input-number v-model="hi" placeholder="上限"/>
      <el-button type="primary" @click="save">保存范围</el-button>
    </el-space>
  </el-card>
</template>
