<script setup lang="ts">
import { computed } from 'vue'
import type { Home, Standard } from './ledger'
const rule = defineModel<Standard>({ required: true })
defineProps<{ homes: Home[] }>()
const price = computed({
  get: () => rule.value.amount / 100,
  set: n => { rule.value.amount = Math.round((n || 0) * 100) },
})
</script>

<template>
  <el-form-item label="收费项目"><el-input v-model="rule.item" maxlength="60" placeholder="例如物业管理费" /></el-form-item>
  <el-form-item label="计费方式">
    <el-radio-group v-model="rule.byArea">
      <el-radio :value="false">按户固定</el-radio>
      <el-radio :value="true">按建筑面积</el-radio>
    </el-radio-group>
  </el-form-item>
  <el-form-item :label="rule.byArea ? '单价（元/㎡）' : '金额（元/户）'">
    <el-input-number v-model="price" :min="0" :max="1000000" :precision="2" />
  </el-form-item>
  <el-form-item label="出账范围">
    <el-radio-group v-model="rule.scope">
      <el-radio-button value="all">整个小区</el-radio-button>
      <el-radio-button value="building">指定楼栋</el-radio-button>
      <el-radio-button value="houses">指定房屋</el-radio-button>
    </el-radio-group>
  </el-form-item>
  <el-form-item v-if="rule.scope === 'building'" label="楼栋">
    <el-select v-model="rule.building" filterable placeholder="选择楼栋">
      <el-option v-for="name in [...new Set(homes.map(h => h.building))]" :key="name" :value="name" />
    </el-select>
  </el-form-item>
  <el-form-item v-if="rule.scope === 'houses'" label="房屋">
    <el-select v-model="rule.houseIds" multiple filterable collapse-tags collapse-tags-tooltip placeholder="搜索房号，可多选">
      <el-option v-for="home in homes" :key="home.id" :value="home.id" :label="home.room" />
    </el-select>
  </el-form-item>
</template>
