<script setup lang="ts">
import PageSearchCard from '@/components/business/PageSearchCard.vue'
import PageTableCard from '@/components/business/PageTableCard.vue'
import { useFilteredTable } from '@/composables/web/useFilteredTable'
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { houseApi, type HouseMemberVo } from '@/api/modules/house'
import { http } from '@/utils/http'
import { levels, profiles, type Profile } from './care'

const rows = ref<Profile[]>([])
const options = ref<HouseMemberVo[]>([])
const { query, applyFilters, resetFilters, page, pageSize, total, list } = useFilteredTable(
  { keyword: '', ability: '', share: '' },
  ({ keyword, ability, share }) => rows.value.filter(p =>
    (!ability || p.ability === ability) && (!share || !!p.share === (share === 'yes')) &&
    (p.name + p.room).includes(keyword.trim())),
)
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
  <div class="flex h-full flex-col gap-4 overflow-auto">
    <PageSearchCard title="养老档案检索" @search="applyFilters" @reset="resetFilters">
      <el-form inline :model="query" @submit.prevent="applyFilters">
        <el-form-item label="关键词">
          <el-input v-model="query.keyword" clearable placeholder="姓名或房屋" style="width: 230px" />
        </el-form-item>
        <el-form-item label="能力等级">
          <el-select v-model="query.ability" clearable placeholder="全部" style="width: 160px">
            <el-option v-for="level in levels" :key="level" :value="level" />
          </el-select>
        </el-form-item>
        <el-form-item label="健康查看">
          <el-select v-model="query.share" clearable placeholder="全部" style="width: 160px">
            <el-option label="已授权" value="yes" />
            <el-option label="未授权" value="no" />
          </el-select>
        </el-form-item>
      </el-form>
    </PageSearchCard>

    <PageTableCard
      v-model:page="page"
      v-model:page-size="pageSize"
      :page-sizes="[10, 20, 50, 100]"
      title="养老档案"
      :total="total"
    >
      <template #actions>
        <el-button @click="refresh">刷新列表</el-button>
        <el-button type="primary" @click="open()">建立档案</el-button>
      </template>
      <el-table :data="list" height="100%" border>
        <el-table-column prop="name" label="姓名"/><el-table-column prop="room" label="房屋" min-width="160"/>
        <el-table-column prop="ability" label="能力等级"/>
        <el-table-column label="月补贴上限"><template #default="{row}">¥{{row.monthLimit/100}}</template></el-table-column>
        <el-table-column prop="benefitUntil" label="补贴有效至" width="140"/>
        <el-table-column label="健康查看"><template #default="{row}">{{row.share?'已授权':'未授权'}}</template></el-table-column>
        <el-table-column fixed="right" width="100" label="操作"><template #default="{row}"><el-button link type="primary" @click="open(row as Profile)">编辑</el-button></template></el-table-column>
      </el-table>
    </PageTableCard>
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
  </div>
</template>
