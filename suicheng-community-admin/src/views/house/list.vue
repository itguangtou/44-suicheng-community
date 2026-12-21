<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { houseApi, type HouseImportReport, type HouseKpiVo, type HouseVo } from '@/api/modules/house'
import KpiStrip, { type KpiItem } from '@/components/business/KpiStrip.vue'
import PageSearchCard from '@/components/business/PageSearchCard.vue'
import PageTableCard from '@/components/business/PageTableCard.vue'
import { fenToYuan } from '@/store/modules/adminData'

const loading = ref(false)
const list = ref<HouseVo[]>([])
const total = ref(0)
const page = ref(1)
const pageSize = ref(8)
const kpiData = ref<HouseKpiVo>({
  totalCount: 0,
  approvedCount: 0,
  unverifiedCount: 0,
  totalArrearsFen: 0,
})

const query = reactive({
  keyword: '',
  building: '',
  authStatus: '',
  onlyArrears: false,
})

const kpis = computed<KpiItem[]>(() => [
  { label: '在册房屋总数', value: `${kpiData.value.totalCount} 户`, sub: '含住宅及底层商铺', icon: 'home', tone: 'default' },
  { label: '已通过认证', value: `${kpiData.value.approvedCount} 户`, sub: '可正常线上缴费与报修', icon: 'check', tone: 'primary' },
  { label: '待审核 / 未认证', value: `${kpiData.value.unverifiedCount} 户`, sub: '需管家协助核验产权', icon: 'verify', tone: 'warning' },
  { label: '当前欠费总额', value: `¥${fenToYuan(kpiData.value.totalArrearsFen)}`, sub: '实时同步房屋台账余额', icon: 'receipt', tone: 'danger' },
])

async function loadKpi() {
  try {
    kpiData.value = await houseApi.getKpi(1)
  } catch {
    // http 拦截器已提示
  }
}

async function loadList() {
  loading.value = true
  try {
    const res = await houseApi.pageHouses({
      communityId: 1,
      current: page.value,
      size: pageSize.value,
      keyword: query.keyword.trim() || undefined,
      building: query.building || undefined,
      authStatus: query.authStatus || undefined,
      onlyArrears: query.onlyArrears ? true : undefined,
    })
    list.value = res.records || []
    total.value = res.total || 0
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  if (page.value !== 1) {
    page.value = 1
  } else {
    loadList()
  }
}

function resetSearch() {
  query.keyword = ''
  query.building = ''
  query.authStatus = ''
  query.onlyArrears = false
  handleSearch()
}

watch([page, pageSize], () => {
  loadList()
})

onMounted(() => {
  loadKpi()
  loadList()
})

const detailVisible = ref(false)
const currentHouse = ref<HouseVo | null>(null)
const formVisible = ref(false)
const isEditMode = ref(false)
const submitting = ref(false)
const importVisible = ref(false)
const importing = ref(false)
const selectedFile = ref<File | null>(null)
const importReport = ref<HouseImportReport | null>(null)

async function downloadTemplate() {
  try {
    const blob = await houseApi.downloadImportTemplate()
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = '房屋台账批量导入模板.xlsx'
    link.click()
    URL.revokeObjectURL(url)
    ElMessage.success('模板下载成功')
  } catch {
    // http 拦截器已提示
  }
}

function openImport() {
  selectedFile.value = null
  importReport.value = null
  importVisible.value = true
}

function onFileChange(event: Event) {
  const input = event.target as HTMLInputElement
  selectedFile.value = input.files?.[0] || null
  importReport.value = null
}

async function submitImport() {
  if (!selectedFile.value) {
    ElMessage.warning('请先选择 .xlsx 或 .xls 文件')
    return
  }
  importing.value = true
  try {
    const report = await houseApi.importExcel(selectedFile.value, 1)
    importReport.value = report
    ElMessage.success(`导入完成：成功 ${report.successCount} 条，跳过 ${report.skipCount} 条，失败 ${report.failCount} 条`)
    loadKpi()
    loadList()
  } finally {
    importing.value = false
  }
}
const houseForm = reactive({
  id: '' as string | number,
  building: '3栋',
  unit: '1单元',
  roomNo: '',
  area: 108,
  houseType: '业主' as HouseVo['houseType'],
  ownerName: '',
  ownerPhone: '',
  authStatus: 'unverified' as HouseVo['authStatus'],
})

async function openDetail(raw: unknown) {
  const row = raw as HouseVo
  try {
    currentHouse.value = await houseApi.getDetail(row.id)
    detailVisible.value = true
  } catch {
    // http 拦截器已提示
  }
}

function openCreate() {
  isEditMode.value = false
  houseForm.id = ''
  houseForm.building = '3栋'
  houseForm.unit = '1单元'
  houseForm.roomNo = ''
  houseForm.area = 108
  houseForm.houseType = '业主'
  houseForm.ownerName = ''
  houseForm.ownerPhone = ''
  houseForm.authStatus = 'unverified'
  formVisible.value = true
}

function openEdit(raw: unknown) {
  const row = raw as HouseVo
  isEditMode.value = true
  houseForm.id = row.id
  houseForm.building = row.building
  houseForm.unit = row.unit
  houseForm.roomNo = row.roomNo
  houseForm.area = Number(row.area)
  houseForm.houseType = row.houseType
  houseForm.ownerName = row.ownerName
  houseForm.ownerPhone = row.ownerPhone
  houseForm.authStatus = row.authStatus
  formVisible.value = true
}

async function submitHouse() {
  if (!houseForm.roomNo.trim() || !houseForm.ownerName.trim()) {
    ElMessage.warning('请填写完整房号与产权人姓名')
    return
  }
  submitting.value = true
  try {
    const payload: Record<string, unknown> = {
      communityId: 1,
      communityName: '荷香东苑',
      building: houseForm.building,
      unit: houseForm.unit.trim() || '1单元',
      roomNo: houseForm.roomNo.trim(),
      area: Number(houseForm.area) || 100,
      houseType: houseForm.houseType,
      ownerName: houseForm.ownerName.trim(),
      ownerPhone: houseForm.ownerPhone.trim(),
      authStatus: houseForm.authStatus,
    }
    if (isEditMode.value) {
      payload.id = houseForm.id
      await houseApi.updateHouse(payload)
      ElMessage.success('已更新房屋档案')
    } else {
      await houseApi.createHouse(payload)
      ElMessage.success('已新增房屋档案')
    }
    formVisible.value = false
    loadKpi()
    loadList()
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div class="flex h-full flex-col gap-4 overflow-hidden">
    <KpiStrip :items="kpis" :cols="4" />

    <PageSearchCard title="房屋与业主检索" @search="handleSearch" @reset="resetSearch">
      <el-form :inline="true" :model="query" class="flex flex-wrap items-center">
        <el-form-item label="关键词">
          <el-input v-model="query.keyword" placeholder="房号 / 业主 / 手机号" clearable style="width: 190px" />
        </el-form-item>
        <el-form-item label="楼栋">
          <el-select v-model="query.building" placeholder="全部楼栋" clearable style="width: 130px">
            <el-option v-for="b in ['1栋', '2栋', '3栋', '4栋', '5栋', '6栋', '商铺']" :key="b" :label="b" :value="b" />
          </el-select>
        </el-form-item>
        <el-form-item label="认证状态">
          <el-select v-model="query.authStatus" placeholder="全部状态" clearable style="width: 130px">
            <el-option label="已认证" value="approved" />
            <el-option label="待审核" value="pending" />
            <el-option label="未认证" value="unverified" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-checkbox v-model="query.onlyArrears" @change="handleSearch">仅看欠费户</el-checkbox>
        </el-form-item>
      </el-form>
    </PageSearchCard>

    <PageTableCard
      v-model:page="page"
      v-model:page-size="pageSize"
      title="房屋台账列表"
      :total="total"
    >
      <template #actions>
        <el-button @click="downloadTemplate">下载模板</el-button>
        <el-button @click="openImport">批量导入</el-button>
        <el-button @click="loadList">刷新台账</el-button>
        <el-button type="primary" @click="openCreate">新增房屋</el-button>
      </template>

      <el-table v-loading="loading" :data="list" height="100%" border>
        <el-table-column prop="fullRoom" label="房屋全称" min-width="195" show-overflow-tooltip />
        <el-table-column prop="building" label="楼栋" width="76" align="center" />
        <el-table-column label="建筑面积" width="96" align="right">
          <template #default="{ row }">
            <span class="tabular">{{ row.area }} ㎡</span>
          </template>
        </el-table-column>
        <el-table-column prop="houseType" label="房屋类型" width="88" align="center" />
        <el-table-column prop="ownerName" label="登记人" width="110" />
        <el-table-column label="联系电话" width="124">
          <template #default="{ row }">
            <span class="tabular">{{ row.ownerPhone || '—' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="认证状态" width="96" align="center">
          <template #default="{ row }">
            <el-tag v-if="row.authStatus === 'approved'" type="success" size="small">已认证</el-tag>
            <el-tag v-else-if="row.authStatus === 'pending'" type="warning" size="small">待审核</el-tag>
            <el-tag v-else-if="row.authStatus === 'rejected'" type="danger" size="small">已驳回</el-tag>
            <el-tag v-else type="info" size="small">未认证</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="当前欠费" width="110" align="right">
          <template #default="{ row }">
            <span class="tabular font-semibold" :class="row.arrearsFen > 0 ? 'text-[#dc2626]' : 'text-[#0e8a5f]'">
              ¥{{ fenToYuan(row.arrearsFen || 0) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="160" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">成员与授权</el-button>
            <el-button link type="info" @click="openEdit(row)">编辑</el-button>
          </template>
        </el-table-column>
      </el-table>
    </PageTableCard>

    <el-dialog v-model="detailVisible" title="房屋家庭成员与授权详情" width="580px">
      <div v-if="currentHouse" class="space-y-4">
        <div class="grid grid-cols-2 gap-3 rounded-md border border-[#eef0f3] bg-[#fafafb] p-3.5 text-xs">
          <div><span class="text-[#8c959f]">房号：</span><span class="font-medium text-[#111827]">{{ currentHouse.fullRoom }}</span></div>
          <div><span class="text-[#8c959f]">产权人：</span><span class="font-medium text-[#111827]">{{ currentHouse.ownerName }}</span></div>
          <div><span class="text-[#8c959f]">面积：</span><span class="tabular">{{ currentHouse.area }} ㎡</span></div>
          <div><span class="text-[#8c959f]">欠费余额：</span><span class="tabular font-semibold text-[#dc2626]">¥{{ fenToYuan(currentHouse.arrearsFen || 0) }}</span></div>
        </div>
        <el-table :data="currentHouse.members || []" border size="small" empty-text="暂无已通过认证的户内成员">
          <el-table-column prop="name" label="姓名" width="96" />
          <el-table-column prop="relation" label="关系" width="84" align="center" />
          <el-table-column prop="phone" label="手机号" width="124" />
          <el-table-column label="主房屋" width="76" align="center">
            <template #default="{ row }">{{ row.isMain ? '是' : '否' }}</template>
          </el-table-column>
          <el-table-column prop="authPerms" label="家属授权权限" show-overflow-tooltip>
            <template #default="{ row }">{{ row.authPerms || '基础业主权限' }}</template>
          </el-table-column>
        </el-table>
      </div>
      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="formVisible" :title="isEditMode ? '编辑房屋档案' : '新增房屋档案'" width="480px">
      <el-form :model="houseForm" label-width="88px">
        <el-form-item label="所属楼栋">
          <el-select v-model="houseForm.building" class="w-full">
            <el-option v-for="b in ['1栋', '2栋', '3栋', '4栋', '5栋', '6栋', '商铺']" :key="b" :label="b" :value="b" />
          </el-select>
        </el-form-item>
        <el-form-item label="单元">
          <el-input v-model="houseForm.unit" placeholder="如：2单元" />
        </el-form-item>
        <el-form-item label="房号">
          <el-input v-model="houseForm.roomNo" placeholder="如：801室" />
        </el-form-item>
        <el-form-item label="建筑面积">
          <el-input-number v-model="houseForm.area" :min="20" :max="600" />
        </el-form-item>
        <el-form-item label="房屋类型">
          <el-radio-group v-model="houseForm.houseType">
            <el-radio value="业主">业主</el-radio>
            <el-radio value="家属">家属</el-radio>
            <el-radio value="租户">租户</el-radio>
            <el-radio value="商铺">商铺</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="产权人">
          <el-input v-model="houseForm.ownerName" placeholder="请输入登记人姓名" />
        </el-form-item>
        <el-form-item label="联系电话">
          <el-input v-model="houseForm.ownerPhone" placeholder="请输入手机号" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="formVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitHouse">
          {{ isEditMode ? '保存修改' : '确认新增' }}
        </el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="importVisible" title="Excel 批量导入房屋台账" width="520px">
      <div class="space-y-4 text-[13px]">
        <div class="flex items-center justify-between rounded-md border border-[#eef0f3] bg-[#fafafb] px-3.5 py-2.5 text-[#4b5563]">
          <span>请先下载标准模板，按列填写后上传（已存在的房号自动跳过）</span>
          <el-button link type="primary" @click="downloadTemplate">下载模板</el-button>
        </div>

        <input
          type="file"
          accept=".xlsx,.xls"
          class="block w-full rounded-md border border-[#d1d5db] px-3 py-2 text-xs text-[#374151]"
          @change="onFileChange"
        />

        <div v-if="importReport" class="space-y-2 rounded-md border border-[#e5e7eb] bg-[#f9fafb] p-3">
          <div class="flex flex-wrap gap-4 font-medium">
            <span>总计：{{ importReport.total }}</span>
            <span class="text-[#0e8a5f]">成功：{{ importReport.successCount }}</span>
            <span class="text-[#d97706]">跳过：{{ importReport.skipCount }}</span>
            <span class="text-[#dc2626]">失败：{{ importReport.failCount }}</span>
          </div>
          <div v-if="importReport.errors?.length" class="max-h-32 space-y-1 overflow-y-auto text-xs text-[#dc2626]">
            <div v-for="(err, idx) in importReport.errors" :key="idx">{{ err }}</div>
          </div>
        </div>
      </div>
      <template #footer>
        <el-button @click="importVisible = false">关闭</el-button>
        <el-button type="primary" :loading="importing" @click="submitImport">开始导入</el-button>
      </template>
    </el-dialog>
  </div>
</template>
