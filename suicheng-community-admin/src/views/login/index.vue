<script setup lang="ts">
import DemoLogin from './DemoLogin.vue'
import { demoEnabled } from '@/api/modules/demo'
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { authApi } from '@/api/modules/auth'
import loginBg from '@/assets/images/login-bg.jpg'
import AppIcon from '@/components/common/AppIcon.vue'
import { RoleEnum, type RoleType } from '@/enums/roleEnum'
import { useUserStore } from '@/store/modules/user'

const router = useRouter()
const userStore = useUserStore()
const formRef = ref<FormInstance>()
const loading = ref(false)
const remember = ref(true)

const form = reactive({
  username: 'admin',
  password: '',
  role: RoleEnum.MANAGER as RoleType,
})

const rules: FormRules = {
  username: [{ required: true, message: '请输入管理员账号', trigger: 'blur' }],
  password: [{ required: true, message: '请输入登录密码', trigger: 'blur' }],
}

const DEMO_ACCOUNTS: Array<{ label: string; username: string; name: string; role: RoleType; phone: string }> = [
  { label: '物业经理', username: 'admin', name: '陈经理', role: RoleEnum.MANAGER, phone: '139****0001' },
  { label: '财务结算', username: 'finance01', name: '李会计', role: RoleEnum.FINANCE, phone: '138****0023' },
  { label: '社区客服', username: 'kefu01', name: '张管家', role: RoleEnum.SERVICE, phone: '137****0055' },
  { label: '工程主管', username: 'repair01', name: '王主管', role: RoleEnum.REPAIR, phone: '139****6688' },
]

function fillDemo(acc: (typeof DEMO_ACCOUNTS)[number]) {
  form.username = acc.username
  form.password = '123456'
  form.role = acc.role
}

async function handleLogin() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  loading.value = true
  try {
    const res = await authApi.adminLogin({
      username: form.username.trim(),
      password: form.password,
    })
    userStore.setToken(res.token)
    userStore.setUserInfo({
      id: String(res.sysUser.id),
      name: res.sysUser.realName,
      role: res.sysUser.roleCode,
      roleLabel: res.sysUser.roleLabel,
      phone: res.sysUser.phone,
      permKeys: res.permKeys,
    })
    userStore.setPermKeys(res.permKeys || [])
    ElMessage.success(`欢迎回来，${res.sysUser.realName}（${res.sysUser.roleLabel}）`)
    router.replace('/dashboard')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <DemoLogin v-if="demoEnabled" />
  <div v-else class="min-h-screen bg-white lg:grid lg:grid-cols-12">
    <!-- 左侧实景社区视觉区（桌面端全高展示） -->
    <section class="relative hidden overflow-hidden bg-[#13261f] lg:col-span-7 lg:flex lg:flex-col lg:justify-between xl:col-span-8">
      <img
        :src="loginBg"
        alt="绥城生活 · 荷香东苑实景"
        class="absolute inset-0 h-full w-full object-cover object-center"
      />
      <div
        class="pointer-events-none absolute inset-0"
        style="
          background:
            linear-gradient(180deg, rgba(12, 24, 19, 0.42) 0%, rgba(12, 24, 19, 0.08) 38%, rgba(12, 24, 19, 0.72) 100%),
            linear-gradient(90deg, rgba(12, 24, 19, 0.36) 0%, rgba(12, 24, 19, 0) 55%);
        "
      />

      <!-- 左上角品牌标识 -->
      <header class="relative z-10 flex items-center gap-3 px-10 pt-9">
        <div class="flex h-9 w-9 items-center justify-center rounded-lg bg-[#0e8a5f] text-white shadow-sm">
          <AppIcon name="building" :size="18" />
        </div>
        <div class="text-white">
          <div class="text-[15px] font-semibold tracking-wide">绥城生活</div>
          <div class="text-[11px] text-white/75">SUICHENG PROPERTY WORKBENCH</div>
        </div>
      </header>

      <!-- 左下角克制场地信息 -->
      <footer class="relative z-10 max-w-[540px] px-10 pb-10 text-white">
        <p class="text-[12px] font-medium tracking-wider text-white/80">
          建宁城投物业 · 荷香东苑服务中心
        </p>
        <h1 class="mt-2 text-[28px] leading-snug font-semibold tracking-tight text-white">
          社区物业运营与居家养老管理平台
        </h1>
        <p class="mt-3 text-[13px] tracking-wide text-white/75">
          房屋认证 · 物业账单 · 工程报修 · 社区商业 · 居家照护
        </p>
      </footer>
    </section>

    <!-- 移动端 / 平板顶部实景横幅 -->
    <div class="relative h-44 overflow-hidden bg-[#13261f] sm:h-52 lg:hidden">
      <img :src="loginBg" alt="绥城生活社区实景" class="h-full w-full object-cover object-center" />
      <div
        class="absolute inset-0"
        style="background: linear-gradient(180deg, rgba(12, 24, 19, 0.25) 0%, rgba(12, 24, 19, 0.78) 100%)"
      />
      <div class="relative z-10 flex h-full flex-col justify-between p-6 text-white">
        <div class="flex items-center gap-2.5">
          <div class="flex h-8 w-8 items-center justify-center rounded-md bg-[#0e8a5f] text-white">
            <AppIcon name="building" :size="16" />
          </div>
          <span class="text-[15px] font-semibold">绥城生活</span>
        </div>
        <div>
          <div class="text-[17px] font-semibold">物业管理与居家养老后台</div>
          <div class="mt-0.5 text-[12px] text-white/80">荷香东苑 · 建宁城投物业服务中心</div>
        </div>
      </div>
    </div>

    <!-- 右侧纯净登录表单区 -->
    <main class="flex flex-col justify-between bg-white px-6 py-8 sm:px-12 lg:col-span-5 lg:px-12 lg:py-10 xl:col-span-4 xl:px-14">
      <!-- 桌面端顶部辅助信息 -->
      <div class="hidden items-center justify-between text-[12px] text-[#8c959f] lg:flex">
        <span>物业管理终端</span>
        <span>荷香东苑小区</span>
      </div>

      <!-- 核心登录表单 -->
      <div class="mx-auto my-auto w-full max-w-[360px] py-6 lg:py-0">
        <div class="mb-7">
          <h2 class="text-[22px] font-semibold tracking-tight text-[#111827]">登录工作台</h2>
          <p class="mt-1.5 text-[13px] text-[#6b7280]">请使用物业工作人员账号登录系统</p>
        </div>

        <el-form
          ref="formRef"
          :model="form"
          :rules="rules"
          label-position="top"
          size="large"
          class="login-form"
          @submit.prevent="handleLogin"
        >
          <el-form-item label="账号" prop="username">
            <el-input
              v-model="form.username"
              placeholder="请输入管理员账号"
              clearable
              @keyup.enter="handleLogin"
            />
          </el-form-item>

          <el-form-item label="密码" prop="password">
            <el-input
              v-model="form.password"
              type="password"
              show-password
              placeholder="请输入登录密码"
              @keyup.enter="handleLogin"
            />
          </el-form-item>

          <div class="mt-1 mb-6 flex items-center justify-between text-[12.5px] text-[#6b7280]">
            <el-checkbox v-model="remember">记住登录状态</el-checkbox>
            <span class="text-[#9ca3af]">演示模式免密校验</span>
          </div>

          <el-button
            type="primary"
            class="login-submit-btn w-full"
            :loading="loading"
            @click="handleLogin"
          >
            登录
          </el-button>
        </el-form>

        <!-- 演示角色快速填充 -->
        <div class="mt-8 border-t border-[#eef0f3] pt-5">
          <div class="mb-2.5 flex items-center justify-between text-[12px] text-[#8c959f]">
            <span>快捷填充演示账号</span>
            <span>点击切换角色</span>
          </div>
          <div class="grid grid-cols-2 gap-2">
            <button
              v-for="acc in DEMO_ACCOUNTS"
              :key="acc.username"
              type="button"
              class="flex cursor-pointer items-center justify-between rounded-md border px-3 py-2 text-left text-[12px] transition"
              :class="
                form.username === acc.username
                  ? 'border-[#0e8a5f] bg-[#f4fbf8] text-[#0e8a5f]'
                  : 'border-[#e5e7eb] bg-[#fafafb] text-[#374151] hover:border-[#d1d5db] hover:bg-white'
              "
              @click="fillDemo(acc)"
            >
              <span class="font-medium">{{ acc.label }}</span>
              <span class="font-mono text-[11px] opacity-70">{{ acc.username }}</span>
            </button>
          </div>
        </div>
      </div>

      <!-- 底部版权 -->
      <div class="text-center text-[11.5px] text-[#9ca3af] lg:text-left">
        绥城生活社区服务平台 · 建宁城投物业
      </div>
    </main>
  </div>
</template>

<style scoped>
.login-form :deep(.el-form-item) {
  margin-bottom: 18px;
}

.login-form :deep(.el-form-item__label) {
  padding-bottom: 6px;
  font-size: 13px;
  font-weight: 500;
  color: #374151;
}

.login-form :deep(.el-input__wrapper) {
  border-radius: 6px;
  box-shadow: 0 0 0 1px #d1d5db inset;
  background-color: #ffffff;
  transition: box-shadow 0.15s ease;
}

.login-form :deep(.el-input__wrapper:hover) {
  box-shadow: 0 0 0 1px #9ca3af inset;
}

.login-form :deep(.el-input__wrapper.is-focus) {
  box-shadow: 0 0 0 1.5px #0e8a5f inset;
}

.login-submit-btn {
  height: 42px;
  border-radius: 6px;
  font-size: 14px;
  font-weight: 500;
  letter-spacing: 0.02em;
}
</style>
