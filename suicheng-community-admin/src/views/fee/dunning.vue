<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { http } from '@/utils/http'

interface Follow { room: string; item: string; note: string; time: string }
const rows = ref<Follow[]>([])
const keyword = ref('')
const filtered = computed(() => rows.value.filter(row => [row.room,row.item,row.note].some(text => text.includes(keyword.value.trim()))))
async function reload() {
  rows.value = await http.get<Follow[]>('/fees/follow')
}
onMounted(reload)
</script>

<template>
  <el-card>
    <template #header>
      <div class="flex items-center gap-4">
        <strong>最近 200 条催缴跟进</strong>
        <el-input v-model="keyword" placeholder="搜索房屋、科目或跟进内容" clearable style="width:300px" />
        <el-button @click="reload">刷新</el-button>
        <el-button type="primary" @click="$router.push('/fee/bills')">选择账单并登记跟进</el-button>
      </div>
    </template>
    <el-table :data="filtered" border max-height="600">
      <el-table-column prop="room" label="房屋" min-width="180" />
      <el-table-column prop="item" label="收费科目" width="160" />
      <el-table-column prop="note" label="跟进内容" min-width="260" />
      <el-table-column prop="time" label="登记时间" width="220" />
    </el-table>
  </el-card>
</template>
