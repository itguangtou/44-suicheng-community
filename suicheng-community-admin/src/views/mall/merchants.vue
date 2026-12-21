<script setup lang="ts">
import ShopApplications from "./ShopApplications.vue"
import { computed, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import KpiStrip, { type KpiItem } from '@/components/business/KpiStrip.vue'
import NoticeBanner from '@/components/business/NoticeBanner.vue'
import PageSearchCard from '@/components/business/PageSearchCard.vue'
import PageTableCard from '@/components/business/PageTableCard.vue'
import { useTablePagination } from '@/composables/web/useTablePagination'
import { fenToYuan, useAdminDataStore } from '@/store/modules/adminData'
import type { MerchantRow } from '@/types/admin'

const store = useAdminDataStore()

const query = reactive({
  keyword: '',
  category: '',
  status: '',
})

const filtered = computed(() =>
  store.merchants.filter((m) => {
    if (query.category && m.category !== query.category) return false
    if (query.status && m.status !== query.status) return false
    if (query.keyword.trim() && !m.name.includes(query.keyword.trim()) && !m.contact.includes(query.keyword.trim())) return false
    return true
  }),
)

const { page, pageSize, total, list, resetPage } = useTablePagination(filtered, 8)

const kpis = computed<KpiItem[]>(() => [
  { label: '在册社区商家', value: `${store.merchants.length} 家`, sub: '覆盖食堂/生鲜/百货/服务', icon: 'store' },
  { label: '正常营业中', value: `${store.merchants.filter((m) => m.status === 'approved').length} 家`, sub: '具备微信分账资格', icon: 'check', tone: 'primary' },
  { label: '待入驻初审', value: `${store.merchants.filter((m) => m.status === 'pending').length} 家`, sub: '需核验证照及收款账户', icon: 'verify', tone: 'warning' },
  { label: '本月累计成交额', value: `¥${fenToYuan(store.merchants.reduce((s, m) => s + m.monthGmv, 0))}`, sub: '均按配置费率代扣', icon: 'coins', tone: 'info' },
])

const rateVisible = ref(false)
const rulesVisible = ref(false)
const activeMerchant = ref<MerchantRow | null>(null)
const rateValue = ref(3.5)

function openRate(raw: unknown) {
  const row = raw as MerchantRow
  activeMerchant.value = row
  rateValue.value = row.rate
  rateVisible.value = true
}

function saveRate() {
  if (!activeMerchant.value) return
  store.updateMerchantRate(activeMerchant.value.id, rateValue.value)
  rateVisible.value = false
  ElMessage.success(`已将「${activeMerchant.value.name}」平台服务费率调整为 ${rateValue.value}%`)
}

function resetSearch() {
  query.keyword = ''
  query.category = ''
  query.status = ''
  resetPage()
}
</script>

<template>
  <div class="flex h-full flex-col gap-4 overflow-hidden">
    <div><ShopApplications /> <span class="text-sm text-gray-500">下方为演示台账，入驻申请独立审核</span></div>
    <KpiStrip :items="kpis" :cols="4" />

    <NoticeBanner
      type="info"
      title="商户准入原则"
      text="社区周边商户入驻须核验营业执照、食品/卫生许可证及真实对公或经营者结算账户，物业仅对交易进行合规监管与按比例提取服务费，不截留货款。"
    />

    <PageSearchCard title="商家台账检索" @search="resetPage" @reset="resetSearch">
      <el-form :inline="true" :model="query" class="flex flex-wrap items-center">
        <el-form-item label="商家/联系人">
          <el-input v-model="query.keyword" placeholder="商家名称 / 联系人" clearable style="width: 190px" />
        </el-form-item>
        <el-form-item label="经营类目">
          <el-select v-model="query.category" placeholder="全部类目" clearable style="width: 130px">
            <el-option v-for="c in ['社区食堂', '生鲜果蔬', '日用百货', '上门服务', '健康理疗']" :key="c" :label="c" :value="c" />
          </el-select>
        </el-form-item>
        <el-form-item label="经营状态">
          <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 130px">
            <el-option label="正常营业" value="approved" />
            <el-option label="待审核" value="pending" />
            <el-option label="已暂停" value="paused" />
            <el-option label="已驳回" value="rejected" />
          </el-select>
        </el-form-item>
      </el-form>
    </PageSearchCard>

    <PageTableCard
      v-model:page="page"
      v-model:page-size="pageSize"
      title="社区入驻商家台账与考核"
      :total="total"
    >
      <template #actions>
        <el-button @click="rulesVisible = true">考核与入驻规则</el-button>
        <el-button @click="ElMessage.success('已导出商家入驻台账')">导出台账</el-button>
        <el-button type="primary" @click="ElMessage.success('已复制社区商家扫码招募链接')">复制招募码</el-button>
      </template>

      <el-table :data="list" height="100%" border>
        <el-table-column prop="name" label="商户名称" min-width="155" />
        <el-table-column prop="category" label="经营类目" width="96" align="center" />
        <el-table-column prop="contact" label="联系人" width="95" />
        <el-table-column prop="license" label="资质证件" min-width="180" show-overflow-tooltip />
        <el-table-column label="服务费率" width="90" align="center">
          <template #default="{ row }"><span class="tabular">{{ row.rate.toFixed(1) }}%</span></template>
        </el-table-column>
        <el-table-column label="综合评分" width="88" align="center">
          <template #default="{ row }"><span class="tabular font-medium text-[#d97706]">{{ row.score.toFixed(1) }}</span></template>
        </el-table-column>
        <el-table-column label="本月成交" width="110" align="right">
          <template #default="{ row }"><span class="tabular font-semibold">¥{{ fenToYuan(row.monthGmv) }}</span></template>
        </el-table-column>
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-tag v-if="row.status === 'approved'" type="success" size="small">营业中</el-tag>
            <el-tag v-else-if="row.status === 'pending'" type="warning" size="small">待审核</el-tag>
            <el-tag v-else-if="row.status === 'paused'" type="info" size="small">已暂停</el-tag>
            <el-tag v-else type="danger" size="small">已驳回</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="175" fixed="right" align="center">
          <template #default="{ row }">
            <template v-if="row.status === 'pending'">
              <el-button link type="primary" @click="store.auditMerchant(row.id, 'approved'); ElMessage.success('已审核通过')">通过</el-button>
              <el-button link type="danger" @click="store.auditMerchant(row.id, 'rejected'); ElMessage.info('已驳回')">驳回</el-button>
            </template>
            <template v-else>
              <el-button link type="primary" @click="openRate(row)">调费率</el-button>
              <el-button
                v-if="row.status === 'approved'"
                link
                type="warning"
                @click="store.auditMerchant(row.id, 'paused'); ElMessage.warning('已暂停营业')"
              >
                暂停
              </el-button>
              <el-button
                v-else-if="row.status === 'paused'"
                link
                type="primary"
                @click="store.auditMerchant(row.id, 'approved'); ElMessage.success('已恢复营业')"
              >
                恢复
              </el-button>
            </template>
          </template>
        </el-table-column>
      </el-table>
    </PageTableCard>

    <el-dialog v-model="rulesVisible" title="社区商户考核与 6 步入驻规范" width="620px">
      <div class="space-y-4 text-[13px] text-[#4b5563]">
        <div class="rounded-md border border-[#eef0f3] bg-[#fafafb] p-3.5">
          <div class="mb-1.5 font-semibold text-[#111827]">社区商户服务考核与淘汰机制</div>
          <div>• 月度评分低于 4.0 分或有效差评率超过 5%，自动触发整改约谈并暂缓结算。</div>
          <div>• 出售过期变质商品或虚报服务价格经查实的，立即强制下架并清退。</div>
        </div>
        <div class="rounded-md border border-[#eef0f3] bg-[#fafafb] p-3.5">
          <div class="mb-1.5 font-semibold text-[#111827]">商家 6 步规范入驻流程</div>
          <div>提交申请与证照 → 物业初审与现场复核 → 签署社区公约与费率协议 → 开通微信二级商户号 → 上架首批商品抽检 → 正式对外营业。</div>
        </div>
      </div>
    </el-dialog>

    <el-dialog v-model="rateVisible" title="调整平台服务费率" width="400px">
      <el-form label-width="96px">
        <el-form-item label="当前商户">
          <span class="font-medium">{{ activeMerchant?.name }}</span>
        </el-form-item>
        <el-form-item label="服务费率(%)">
          <el-input-number v-model="rateValue" :min="0" :max="15" :step="0.5" :precision="1" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="rateVisible = false">取消</el-button>
        <el-button type="primary" @click="saveRate">保存费率</el-button>
      </template>
    </el-dialog>
  </div>
</template>
