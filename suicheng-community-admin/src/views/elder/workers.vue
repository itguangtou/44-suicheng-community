<script setup lang="ts">
import { reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import PageSearchCard from '@/components/business/PageSearchCard.vue'
import PageTableCard from '@/components/business/PageTableCard.vue'
import { http } from '@/utils/http'
import { categories } from './care'
import { useCarePage } from './useCarePage'

interface Worker {
  id?: string
  name: string
  gender: string
  skills: string
  qualification: string
  workload: number
}

const defaults = { keyword: '', gender: '', skill: '', qualification: '' }
const query = reactive({ ...defaults })
const { page, pageSize, total, rows, loading, search, load } = useCarePage<Worker>(
  '/care/workers/page', () => ({ ...query }),
)
const worker = ref<Worker>()
const skills = ref<string[]>([])
const saving = ref(false)

function reset() {
  Object.assign(query, defaults)
  search()
}

function edit(row?: Worker) {
  skills.value = row ? row.skills.split(',') : []
  worker.value = row ? { ...row } : { name: '', gender: '', skills: '', qualification: '', workload: 0 }
}

async function save() {
  const draft = worker.value
  if (!draft || saving.value) return
  if (!draft.name.trim() || !draft.gender || !draft.qualification.trim() || !skills.value.length) {
    ElMessage.warning('请填写姓名、性别、备案资质并选择可派项目')
    return
  }
  saving.value = true
  try {
    await http.post('/care/workers', { ...draft, skills: skills.value.join(',') })
    worker.value = undefined
    ElMessage.success('备案已保存')
    await load()
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <div class="flex h-full flex-col gap-4 overflow-hidden">
    <PageSearchCard title="服务人员检索" @search="search" @reset="reset">
      <el-form inline :model="query" @submit.prevent="search">
        <el-form-item label="姓名"><el-input v-model="query.keyword" clearable placeholder="请输入姓名" style="width: 160px" @keyup.enter="search" /></el-form-item>
        <el-form-item label="性别">
          <el-select v-model="query.gender" clearable placeholder="全部" style="width: 100px">
            <el-option v-for="gender in ['男', '女']" :key="gender" :value="gender" />
          </el-select>
        </el-form-item>
        <el-form-item label="服务技能">
          <el-select v-model="query.skill" clearable placeholder="全部技能" style="width: 150px">
            <el-option v-for="skill in categories" :key="skill" :value="skill" />
          </el-select>
        </el-form-item>
        <el-form-item label="备案资质"><el-input v-model="query.qualification" clearable placeholder="请输入资质" style="width: 160px" @keyup.enter="search" /></el-form-item>
      </el-form>
    </PageSearchCard>
    <PageTableCard v-model:page="page" v-model:page-size="pageSize" :page-sizes="[10, 20, 50, 100]" title="备案人员列表" icon="users" :total="total">
      <template #actions>
        <el-button @click="load">刷新列表</el-button>
        <el-button type="primary" @click="edit()">新增备案</el-button>
      </template>
      <el-table v-loading="loading" :data="rows" row-key="id" height="100%" border empty-text="暂无符合条件的备案人员">
        <el-table-column prop="name" label="姓名" min-width="120" show-overflow-tooltip />
        <el-table-column prop="gender" label="性别" width="80" align="center" />
        <el-table-column label="服务技能" min-width="220">
          <template #default="{ row }">
            <div class="flex flex-wrap gap-1">
              <el-tag v-for="skill in row.skills.split(',')" :key="skill" size="small">{{ skill }}</el-tag>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="qualification" label="备案资质" min-width="180" show-overflow-tooltip />
        <el-table-column prop="workload" label="在办订单" width="110" align="center" />
        <el-table-column label="操作" fixed="right" width="90" align="center">
          <template #default="{ row }"><el-button link type="primary" @click="edit(row as Worker)">编辑</el-button></template>
        </el-table-column>
      </el-table>
    </PageTableCard>
    <el-dialog :model-value="!!worker" :title="worker?.id ? '编辑人员备案' : '新增人员备案'" width="560px" :close-on-click-modal="false" @close="worker = undefined">
      <el-form v-if="worker" label-width="96px">
        <el-form-item label="姓名" required><el-input v-model="worker.name" maxlength="40" /></el-form-item>
        <el-form-item label="性别" required>
          <el-radio-group v-model="worker.gender"><el-radio value="男">男</el-radio><el-radio value="女">女</el-radio></el-radio-group>
        </el-form-item>
        <el-form-item label="备案资质" required><el-input v-model="worker.qualification" maxlength="80" placeholder="请输入备案资质或证书名称" /></el-form-item>
        <el-form-item label="可派项目" required>
          <el-checkbox-group v-model="skills" class="grid grid-cols-3">
            <el-checkbox v-for="skill in categories" :key="skill" :value="skill">{{ skill }}</el-checkbox>
          </el-checkbox-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button :disabled="saving" @click="worker = undefined">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>
