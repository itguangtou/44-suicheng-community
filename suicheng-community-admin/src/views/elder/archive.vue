<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { houseApi, type HouseMemberVo } from '@/api/modules/house'
import { http } from '@/utils/http'
import { levels, profiles, type Profile } from './care'

const rows = ref<Profile[]>([])
const options = ref<HouseMemberVo[]>([])
const query = ref('')
const filtered = computed(()=>rows.value.filter(p=>(p.name+p.room).includes(query.value.trim())))
const form = ref<Profile>()
const saving = ref(false)
const selected = ref('')
async function refresh() { rows.value = await profiles() }
onMounted(refresh)
async function search(keyword:string) {
  const page = await houseApi.pageVerify({ current:1,size:50,authStatus:'approved',keyword })
  options.value = page.records.filter(m=>m.userId)
}
function open(row?:Profile) {
  selected.value=''
  form.value=row ? {...row} : {userId:'',houseId:'',room:'',name:'',birth:'',ability:'自理',
    emergencyName:'',emergencyPhone:'',monthLimit:0,visitLimit:0,benefitUntil:null}
  if (!row) search('')
}
function select(id:string) {
  const m=options.value.find(o=>String(o.id)===id)
  if (m && form.value) Object.assign(form.value,{userId:String(m.userId),houseId:String(m.houseId),name:m.name})
}
async function save() {
  if (!form.value?.userId) return ElMessage.warning('请先选择已认证住户')
  saving.value=true
  try {
    await http.post('/care/profiles',form.value)
    form.value=undefined
    ElMessage.success('档案已保存')
    await refresh()
  } finally { saving.value=false }
}
</script>
<template>
  <el-card>
    <template #header>养老档案 · {{filtered.length}} 人</template>
    <el-space><el-input v-model="query" clearable placeholder="姓名或房屋"/><el-button type="primary" @click="open()">建立档案</el-button></el-space>
    <el-table :data="filtered" stripe>
      <el-table-column prop="name" label="姓名"/><el-table-column prop="room" label="房屋" min-width="160"/>
      <el-table-column prop="ability" label="能力等级"/>
      <el-table-column label="月补贴上限"><template #default="{row}">¥{{row.monthLimit/100}}</template></el-table-column>
      <el-table-column prop="benefitUntil" label="补贴有效至" width="140"/>
      <el-table-column label="健康查看"><template #default="{row}">{{row.share?'已授权':'未授权'}}</template></el-table-column>
      <el-table-column label="操作"><template #default="{row}"><el-button link type="primary" @click="open(row as Profile)">编辑</el-button></template></el-table-column>
    </el-table>
  </el-card>
  <el-dialog :model-value="!!form" title="养老档案" width="560" @close="form=undefined">
    <el-form v-if="form" label-width="130">
      <el-form-item label="认证住户">
        <span v-if="form.id">{{form.room}}</span>
        <el-select v-else v-model="selected" remote filterable :remote-method="search" placeholder="搜索认证住户" @change="select">
          <el-option v-for="m in options" :key="m.id" :value="String(m.id)" :label="m.fullRoom+' · '+m.name"/>
        </el-select>
      </el-form-item>
      <el-form-item label="姓名"><el-input v-model="form.name" maxlength="40"/></el-form-item>
      <el-form-item label="出生日期"><el-date-picker v-model="form.birth" value-format="YYYY-MM-DD" placeholder="须年满 60 周岁"/></el-form-item>
      <el-form-item label="能力等级"><el-radio-group v-model="form.ability"><el-radio v-for="l in levels" :key="l" :value="l">{{l}}</el-radio></el-radio-group></el-form-item>
      <el-form-item label="紧急联系人"><el-input v-model="form.emergencyName"/></el-form-item>
      <el-form-item label="联系人手机"><el-input v-model="form.emergencyPhone" maxlength="11" placeholder="更换号码将撤销原联系人授权"/></el-form-item>
      <el-form-item label="单次补贴上限/分"><el-input-number v-model="form.visitLimit" :min="0" :precision="0"/></el-form-item>
      <el-form-item label="月补贴上限/分"><el-input-number v-model="form.monthLimit" :min="0" :precision="0"/></el-form-item>
      <el-form-item label="补贴有效至"><el-date-picker v-model="form.benefitUntil" value-format="YYYY-MM-DD"/></el-form-item>
    </el-form>
    <template #footer><el-button type="primary" :loading="saving" @click="save">保存</el-button></template>
  </el-dialog>
</template>
