<script setup lang="ts">
import PageSearchCard from '@/components/business/PageSearchCard.vue'
import PageTableCard from '@/components/business/PageTableCard.vue'
import { useFilteredTable } from '@/composables/web/useFilteredTable'
import { computed, onMounted, ref } from 'vue'
import { http } from '@/utils/http'

interface Follow { room: string; item: string; note: string; time: string }
const rows = ref<Follow[]>([])
const { query, applyFilters, resetFilters, page, pageSize, total, list } = useFilteredTable(
  { keyword: '', item: '' },
  ({ keyword, item }) => rows.value.filter(row =>
    (!item || row.item === item) && [row.room, row.item, row.note].some(text => text?.includes(keyword.trim()))),
)
const items = computed(() => [...new Set(rows.value.map(row => row.item))])
async function reload() {
  rows.value = await http.get<Follow[]>('/fees/follow')
}
onMounted(reload)
</script>

<template>
  <div class="flex h-full flex-col gap-4 overflow-auto">
    <PageSearchCard title="催缴跟进检索" @search="applyFilters" @reset="resetFilters">
      <el-form inline :model="query" @submit.prevent="applyFilters">
        <el-form-item label="关键词">
          <el-input v-model="query.keyword" clearable placeholder="房屋、科目或跟进内容" style="width: 230px" />
        </el-form-item>
        <el-form-item label="收费科目">
          <el-select v-model="query.item" clearable placeholder="全部" style="width: 160px">
            <el-option v-for="item in items" :key="item" :value="item" />
          </el-select>
        </el-form-item>
      </el-form>
    </PageSearchCard>

    <PageTableCard
      v-model:page="page"
      v-model:page-size="pageSize"
      :page-sizes="[10, 20, 50, 100]"
      title="催缴跟进记录" subtitle="最近 200 条"
      :total="total"
    >
      <template #actions>
        <el-button @click="reload">刷新列表</el-button>
        <el-button type="primary" @click="$router.push('/fee/bills')">选择账单并登记跟进</el-button>
      </template>
      <el-table :data="list" height="100%" border>
        <el-table-column prop="room" label="房屋" min-width="180" />
        <el-table-column prop="item" label="收费科目" width="160" />
        <el-table-column prop="note" label="跟进内容" min-width="260" />
        <el-table-column prop="time" label="登记时间" width="220" />
      </el-table>
    </PageTableCard>
  </div>
</template>
