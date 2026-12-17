<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import KpiStrip, { type KpiItem } from '@/components/business/KpiStrip.vue'
import NoticeBanner from '@/components/business/NoticeBanner.vue'
import PageSearchCard from '@/components/business/PageSearchCard.vue'
import PageTableCard from '@/components/business/PageTableCard.vue'
import { useTablePagination } from '@/composables/web/useTablePagination'
import { fenToYuan, useAdminDataStore } from '@/store/modules/adminData'
import type { HouseRow } from '@/types/admin'

const store = useAdminDataStore()

const query = reactive({
  keyword: '',
  building: '',
  authStatus: '',
  onlyArrears: false,
})

const filtered = computed(() =>
  store.houses.filter((h) => {
    if (query.keyword.trim()) {
      const kw = query.keyword.trim()
      if (!h.room.includes(kw) && !h.ownerName.includes(kw) && !h.phone.includes(kw)) return false
    }
    if (query.building && h.building !== query.building) return false
    if (query.authStatus && h.authStatus !== query.authStatus) return false
    if (query.onlyArrears && h.arrears <= 0) return false
    return true
  }),
)

const { page, pageSize, total, list, resetPage } = useTablePagination(filtered, 8)

const kpis = computed<KpiItem[]>(() => [
  { label: '在册房屋总数', value: `${store.houses.length} 户`, sub: '含住宅及底层商铺', icon: 'home', tone: 'default' },
  { label: '已通过认证', value: `${store.houses.filter((h) => h.authStatus === 'approved').length} 户`, sub: '可正常线上缴费与报修', icon: 'check', tone: 'primary' },
  { label: '待审核 / 未认证', value: `${store.houses.filter((h) => h.authStatus !== 'approved').length} 户`, sub: '需管家协助核验产权', icon: 'verify', tone: 'warning' },
  { label: '当前户均欠费总额', value: `¥${fenToYuan(store.houses.reduce((s, h) => s + h.arrears, 0))}`, sub: '实时同步物业账单模块', icon: 'receipt', tone: 'danger' },
])

const detailVisible = ref(false)
const currentHouse = ref<HouseRow | null>(null)
const addVisible = ref(false)
const addForm = reactive({
  room: '',
  building: '3栋',
  area: 108,
  type: '业主' as HouseRow['type'],
  ownerName: '',
  phone: '',
  authStatus: 'approved' as HouseRow['authStatus'],
})

function openDetail(raw: unknown) {
  currentHouse.value = raw as HouseRow
  detailVisible.value = true
}

function submitAdd() {
  if (!addForm.room.trim() || !addForm.ownerName.trim()) {
    ElMessage.warning('请填写完整房号与产权人姓名')
    return
  }
  store.addHouse({
    room: addForm.room.includes('荷香东苑') ? addForm.room.trim() : `荷香东苑 ${addForm.room.trim()}`,
    building: addForm.building,
    area: Number(addForm.area) || 100,
    type: addForm.type,
    ownerName: addForm.ownerName.trim(),
    phone: addForm.phone.trim() || '138****0000',
    authStatus: addForm.authStatus,
    arrears: 0,
  })
  addVisible.value = false
  addForm.room = ''
  addForm.ownerName = ''
  addForm.phone = ''
  ElMessage.success('已新增房屋档案')
}

function resetSearch() {
  query.keyword = ''
  query.building = ''
  query.authStatus = ''
  query.onlyArrears = false
  resetPage()
}

function downloadTemplate() {
  ElMessage.success('已生成「荷香东苑房屋批量导入模板.xlsx」（演示触发）')
}

function batchImport() {
  ElMessage.info('请上传填好房号、面积与业主手机号的标准 Excel 模板（演示占位）')
}
</script>

<template>
  <div class="flex h-full flex-col gap-4 overflow-hidden">
    <KpiStrip :items="kpis" :cols="4" />

    <NoticeBanner
      type="info"
      title="数据归属说明"
      text="业主基础房产档案由物业统一维护；小程序端住户可自助提交房屋绑定或家属授权申请，经物业核验通过后自动同步门禁与缴费权限。"
    />

    <!-- 搜索区域 -->
    <PageSearchCard title="房屋与业主检索" @search="resetPage" @reset="resetSearch">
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
            <el-option label="审核中" value="pending" />
            <el-option label="未认证" value="unverified" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-checkbox v-model="query.onlyArrears">仅看欠费户</el-checkbox>
        </el-form-item>
      </el-form>
    </PageSearchCard>

    <!-- 列表区域 -->
    <PageTableCard
      v-model:page="page"
      v-model:page-size="pageSize"
      title="房屋台账列表"
      :total="total"
    >
      <template #actions>
        <el-button @click="downloadTemplate">下载模板</el-button>
        <el-button @click="batchImport">批量导入</el-button>
        <el-button type="primary" @click="addVisible = true">新增房屋</el-button>
      </template>

      <el-table :data="list" height="100%" border>
        <el-table-column prop="room" label="房屋全称" min-width="190" />
        <el-table-column prop="building" label="楼栋" width="76" align="center" />
        <el-table-column label="建筑面积" width="96" align="right">
          <template #default="{ row }">
            <span class="tabular">{{ row.area }} ㎡</span>
          </template>
        </el-table-column>
        <el-table-column prop="type" label="住户身份" width="88" align="center" />
        <el-table-column prop="ownerName" label="登记人" width="110" />
        <el-table-column label="联系电话" width="124">
          <template #default="{ row }">
            <span class="tabular">{{ row.phone }}</span>
          </template>
        </el-table-column>
        <el-table-column label="认证状态" width="96" align="center">
          <template #default="{ row }">
            <el-tag v-if="row.authStatus === 'approved'" type="success" size="small">已认证</el-tag>
            <el-tag v-else-if="row.authStatus === 'pending'" type="warning" size="small">审核中</el-tag>
            <el-tag v-else type="info" size="small">未认证</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="当前欠费" width="110" align="right">
          <template #default="{ row }">
            <span class="tabular font-semibold" :class="row.arrears > 0 ? 'text-[#dc2626]' : 'text-[#0e8a5f]'">
              ¥{{ fenToYuan(row.arrears) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="130" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">成员与门禁</el-button>
          </template>
        </el-table-column>
      </el-table>
    </PageTableCard>

    <!-- 详情弹窗：家庭成员与门禁设备 -->
    <el-dialog v-model="detailVisible" title="房屋家庭成员与门禁卡信息" width="560px">
      <div v-if="currentHouse" class="space-y-4">
        <div class="grid grid-cols-2 gap-3 rounded-md border border-[#eef0f3] bg-[#fafafb] p-3.5 text-xs">
          <div><span class="text-[#8c959f]">房号：</span><span class="font-medium text-[#111827]">{{ currentHouse.room }}</span></div>
          <div><span class="text-[#8c959f]">产权人：</span><span class="font-medium text-[#111827]">{{ currentHouse.ownerName }}</span></div>
          <div><span class="text-[#8c959f]">面积：</span><span class="tabular">{{ currentHouse.area }} ㎡</span></div>
          <div><span class="text-[#8c959f]">欠费余额：</span><span class="tabular font-semibold text-[#dc2626]">¥{{ fenToYuan(currentHouse.arrears) }}</span></div>
        </div>
        <el-table :data="currentHouse.members" border size="small" empty-text="暂无登记家庭成员及门禁卡">
          <el-table-column prop="name" label="姓名" />
          <el-table-column prop="relation" label="关系" width="90" />
          <el-table-column prop="phone" label="手机号" />
          <el-table-column prop="accessCard" label="门禁授权编号" />
        </el-table>
      </div>
      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
      </template>
    </el-dialog>

    <!-- 新增房屋弹窗 -->
    <el-dialog v-model="addVisible" title="新增房屋档案" width="480px">
      <el-form :model="addForm" label-width="88px">
        <el-form-item label="房号">
          <el-input v-model="addForm.room" placeholder="如：3栋2单元801室" />
        </el-form-item>
        <el-form-item label="所属楼栋">
          <el-select v-model="addForm.building" class="w-full">
            <el-option v-for="b in ['1栋', '2栋', '3栋', '4栋', '5栋', '6栋', '商铺']" :key="b" :label="b" :value="b" />
          </el-select>
        </el-form-item>
        <el-form-item label="建筑面积">
          <el-input-number v-model="addForm.area" :min="20" :max="600" />
        </el-form-item>
        <el-form-item label="住户身份">
          <el-radio-group v-model="addForm.type">
            <el-radio value="业主">业主</el-radio>
            <el-radio value="家属">家属</el-radio>
            <el-radio value="租户">租户</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="产权人">
          <el-input v-model="addForm.ownerName" placeholder="请输入登记人姓名" />
        </el-form-item>
        <el-form-item label="联系电话">
          <el-input v-model="addForm.phone" placeholder="请输入手机号" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="addVisible = false">取消</el-button>
        <el-button type="primary" @click="submitAdd">确认新增</el-button>
      </template>
    </el-dialog>
  </div>
</template>
