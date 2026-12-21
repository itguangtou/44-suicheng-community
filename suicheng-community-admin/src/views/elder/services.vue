<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { http } from '@/utils/http'
import { categories, levels } from './care'

interface Item { id?:string; category:string; name:string; levels:string; price:number; minutes:number; capacity:number; enabled:boolean; risky:boolean }
interface Worker { name:string; gender:string; skills:string; qualification:string; workload:number }
const items=ref<Item[]>([]), workers=ref<Worker[]>([])
const item=ref<Item>(), worker=ref<Worker>()
const selected=ref<string[]>([])
async function load() {
  items.value=await http.get<Item[]>('/care/items')
  workers.value=await http.get<Worker[]>('/care/workers')
}
onMounted(load)
function edit(row?:Item) {
  selected.value=row ? row.levels.split(',') : [...levels]
  item.value=row ? {...row} : {category:'上门服务',name:'',levels:'',price:0,minutes:60,capacity:1,enabled:false,risky:false}
}
function add() {
  selected.value=[]
  worker.value={name:'',gender:'',skills:'',qualification:'',workload:0}
}
const busy=ref(false)
async function save() {
  busy.value=true
  try {
    if (item.value) await http.post('/care/items',{...item.value,levels:(item.value.category==='上门服务'?levels:selected.value).join(',')})
    else await http.post('/care/workers',{...worker.value,skills:selected.value.join(',')})
    item.value=undefined
    worker.value=undefined
    ElMessage.success('已保存')
    await load()
  } finally {busy.value=false}
}
</script>
<template>
  <el-card>
    <template #header><el-space>上门与养老项目<el-button type="primary" @click="edit()">新增项目</el-button></el-space></template>
    <el-table :data="items" stripe>
      <el-table-column prop="name" label="项目"/><el-table-column prop="category" label="类别"/>
      <el-table-column label="单价"><template #default="{row}">¥{{row.price/100}}</template></el-table-column>
      <el-table-column prop="minutes" label="时长/分钟"/><el-table-column prop="capacity" label="时段容量"/>
      <el-table-column label="状态"><template #default="{row}">{{row.enabled?'开放':'停用'}} {{row.risky?' · 双确认':''}}</template></el-table-column>
      <el-table-column label="操作"><template #default="{row}"><el-button link type="primary" @click="edit(row as Item)">编辑</el-button></template></el-table-column>
    </el-table>
  </el-card>
  <el-card style="margin-top:16px">
    <template #header><el-space>备案人员<el-button @click="add">录入人员</el-button></el-space></template>
    <el-table :data="workers"><el-table-column prop="name" label="姓名"/><el-table-column prop="gender" label="性别"/>
      <el-table-column prop="skills" label="技能"/><el-table-column prop="qualification" label="资质"/><el-table-column prop="workload" label="在办"/>
    </el-table>
  </el-card>
  <el-dialog :model-value="!!item || !!worker" :title="item?'项目配置':'人员备案'" @close="item=undefined;worker=undefined">
    <el-form v-if="item" label-width="110">
      <el-form-item label="分类"><el-select v-model="item.category" :disabled="!!item.id"><el-option v-for="c in categories" :key="c" :value="c"/></el-select></el-form-item>
      <el-form-item label="项目名称"><el-input v-model="item.name"/></el-form-item>
      <el-form-item label="单价/分"><el-input-number v-model="item.price" :min="0" :precision="0"/></el-form-item>
      <el-form-item label="时长/分钟"><el-input-number v-model="item.minutes" :min="1" :max="720" :precision="0"/></el-form-item>
      <el-form-item label="时段容量"><el-input-number v-model="item.capacity" :min="1" :precision="0"/></el-form-item>
      <template v-if="item.category!=='上门服务'">
        <el-form-item label="适用等级"><el-checkbox-group v-model="selected"><el-checkbox v-for="l in levels" :key="l" :value="l">{{l}}</el-checkbox></el-checkbox-group></el-form-item>
        <el-form-item label="高风险"><el-switch v-model="item.risky"/>　助医、助浴、协助进食自动要求双确认</el-form-item>
      </template>
      <el-form-item label="开放预约"><el-switch v-model="item.enabled"/></el-form-item>
    </el-form>
    <el-form v-if="worker" label-width="100">
      <el-form-item label="姓名"><el-input v-model="worker.name"/></el-form-item>
      <el-form-item label="性别"><el-input v-model="worker.gender"/></el-form-item>
      <el-form-item label="备案资质"><el-input v-model="worker.qualification"/></el-form-item>
      <el-form-item label="可派项目"><el-checkbox-group v-model="selected"><el-checkbox v-for="c in categories" :key="c" :value="c">{{c}}</el-checkbox></el-checkbox-group></el-form-item>
    </el-form>
    <template #footer><el-button type="primary" :loading="busy" @click="save">保存</el-button></template>
  </el-dialog>
</template>
