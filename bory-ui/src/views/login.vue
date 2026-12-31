<template>
  <div class="login-page">
    <!-- ==================== 左侧：制造现场品牌区 ==================== -->
    <section class="brand-panel">
      <div class="brand-bg" :class="{ 'is-loaded': bgLoaded }">
        <img
          src="@/assets/images/login-bg.jpg"
          alt=""
          loading="lazy"
          decoding="async"
          @load="bgLoaded = true"
        />
      </div>
      <div class="brand-overlay" />

      <div class="brand-content">
        <div class="brand-logo">
          <div class="logo-mark">
            <img src="@/assets/images/logo.svg" alt="BORY" />
          </div>
          <span class="brand-code">BORY · AREMS</span>
        </div>

        <h1 class="system-title">{{ title }}</h1>
        <p class="system-subtitle">汽车制造一体化协同平台</p>
        <p class="system-desc">
          物料、采购、仓储、生产、设备与项目<br />
          一体化协同管理
        </p>
        <div class="accent-bar" />

        <div class="module-panel" :class="{ 'is-expanded': modulesExpanded }">
          <div class="module-panel__head">
            <div class="module-panel__heading">
              <span class="module-panel__label">全部模块</span>
              <span class="module-panel__count">{{ LOGIN_MODULES.length }}</span>
            </div>
            <button
              type="button"
              class="module-toggle"
              :aria-expanded="modulesExpanded"
              aria-controls="login-module-grid"
              @click="toggleModules"
            >
              {{ modulesExpanded ? '收起模块' : '展开全部模块' }}
            </button>
          </div>

          <div v-if="modulesExpanded" class="module-tabs" role="tablist" aria-label="模块分组">
            <button
              type="button"
              role="tab"
              class="module-tab"
              :class="{ 'is-active': activeGroup === 'all' }"
              :aria-selected="activeGroup === 'all'"
              @click="activeGroup = 'all'"
            >
              全部
            </button>
            <button
              v-for="group in LOGIN_MODULE_GROUPS"
              :key="group.key"
              type="button"
              role="tab"
              class="module-tab"
              :class="{ 'is-active': activeGroup === group.key }"
              :aria-selected="activeGroup === group.key"
              @click="activeGroup = group.key"
            >
              {{ group.label }}
            </button>
          </div>

          <div id="login-module-grid" class="module-grid" role="group" aria-label="系统模块导览">
            <button
              v-for="item in visibleModules"
              :key="item.key"
              type="button"
              class="module-chip"
              :class="{ 'is-selected': selectedRedirect === item.redirect }"
              :aria-pressed="selectedRedirect === item.redirect"
              :data-module-key="item.key"
              :data-redirect="item.redirect"
              :title="`登录后前往${item.label}`"
              @click="handleModuleSelect(item)"
            >
              <span class="dot" />
              <span class="module-chip__label">{{ item.label }}</span>
            </button>
          </div>
        </div>
      </div>

      <footer class="brand-footer">
        <span class="status-dot" />
        <span>内网环境 · 授权账号访问</span>
      </footer>
    </section>

    <!-- ==================== 右侧：登录表单区 ==================== -->
    <section class="form-panel">
      <div class="form-card">
        <header class="form-header">
          <h2>用户登录</h2>
          <p>请输入您的系统账号信息</p>
        </header>

        <el-form
          ref="loginRef"
          :model="loginForm"
          :rules="loginRules"
          label-position="top"
          :hide-required-asterisk="true"
          class="login-form"
          @submit.prevent
        >
          <el-form-item prop="username" label="用户账号">
            <el-input
              v-model="loginForm.username"
              size="large"
              autocomplete="username"
              clearable
              placeholder="请输入用户名"
              @keyup.enter="handleLogin"
            >
              <template #prefix><svg-icon icon-class="user" class="input-icon" /></template>
            </el-input>
          </el-form-item>

          <el-form-item prop="password" label="登录密码">
            <el-input
              v-model="loginForm.password"
              type="password"
              size="large"
              autocomplete="current-password"
              show-password
              placeholder="请输入密码"
              @keyup.enter="handleLogin"
            >
              <template #prefix><svg-icon icon-class="password" class="input-icon" /></template>
            </el-input>
          </el-form-item>

          <el-form-item v-if="captchaEnabled" prop="code" label="验证码">
            <div class="captcha-row">
              <el-input
                v-model="loginForm.code"
                size="large"
                autocomplete="one-time-code"
                placeholder="请输入验证码"
                maxlength="4"
                @keyup.enter="handleLogin"
              >
                <template #prefix><svg-icon icon-class="validCode" class="input-icon" /></template>
              </el-input>
              <button
                type="button"
                class="captcha-box"
                title="点击刷新验证码"
                aria-label="验证码，点击刷新"
                aria-describedby="captcha-refresh-tip"
                :aria-busy="captchaLoading"
                :disabled="captchaLoading"
                @click="getCode"
              >
                <img v-if="codeUrl" :src="codeUrl" alt="算术验证码，点击刷新" />
                <span v-else>{{ captchaLoading ? '加载中…' : '点击获取' }}</span>
              </button>
            </div>
            <p id="captcha-refresh-tip" class="captcha-hint">看不清？点击刷新验证码</p>
          </el-form-item>

          <div class="form-meta">
            <el-checkbox v-model="loginForm.rememberMe">记住密码</el-checkbox>
            <router-link v-if="register" class="link" to="/register">立即注册</router-link>
            <span v-else class="help-text">忘记密码请联系管理员</span>
          </div>

          <BzButton
            variant="primary"
            class="submit-btn"
            :loading="loading"
            :disabled="loading"
            @click.prevent="handleLogin"
          >
            {{ loading ? '正在登录' : '登录系统' }}
          </BzButton>
        </el-form>
      </div>

      <footer class="form-footer">
        <span>{{ footerContent }}</span>
        <span class="version">v1.0.0</span>
      </footer>
    </section>
  </div>
</template>

<script setup lang="ts">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
import { getCodeImg } from "@/api/login"
import { ElMessage } from "element-plus"
import Cookies from "js-cookie"
import { encrypt, decrypt } from "@/utils/jsencrypt"
import useUserStore from '@/store/modules/user'
import defaultSettings from '@/settings'
import type { LoginForm } from '@/types/api/login'
import {
  LOGIN_MODULES,
  LOGIN_MODULE_GROUPS,
  DEFAULT_LOGIN_MODULES,
  resolveLoginRedirect,
  type LoginModuleGroupFilter,
  type LoginModuleItem
} from '@/views/loginModules'

const title = import.meta.env.VITE_APP_TITLE
const footerContent = defaultSettings.footerContent
const userStore = useUserStore()
const route = useRoute()
const router = useRouter()
const { proxy } = getCurrentInstance()

const modulesExpanded = ref(false)
const activeGroup = ref<LoginModuleGroupFilter>('all')
const selectedRedirect = ref<string | undefined>(undefined)

const visibleModules = computed<LoginModuleItem[]>(() => {
  if (!modulesExpanded.value) {
    return DEFAULT_LOGIN_MODULES
  }
  if (activeGroup.value === 'all') {
    return LOGIN_MODULES
  }
  return LOGIN_MODULES.filter((item) => item.group === activeGroup.value)
})

function toggleModules(): void {
  modulesExpanded.value = !modulesExpanded.value
  activeGroup.value = 'all'
}

function handleModuleSelect(item: LoginModuleItem): void {
  selectedRedirect.value = item.redirect
}

// 背景图加载完成后再淡入，弱网下先显示纯色底
const bgLoaded = ref(false)

const loginForm = ref<LoginForm>({
  username: "admin",
  password: "",
  rememberMe: false,
  code: "",
  uuid: ""
})

const loginRules = {
  username: [{ required: true, trigger: "blur", message: "请输入您的账号" }],
  password: [{ required: true, trigger: "blur", message: "请输入您的密码" }],
  code: [{ required: true, trigger: "change", message: "请输入验证码" }]
}

const codeUrl = ref("")
const loading = ref(false)
const captchaLoading = ref(false)
// 验证码开关
const captchaEnabled = ref(true)
// 注册开关
const register = ref(false)
const redirect = ref<string | undefined>(undefined)

watch(route, (newRoute: any) => {
    redirect.value = (newRoute.query && newRoute.query.redirect) as string | undefined
}, { immediate: true })

// 后端不可达跳转过来的一次性提示：读标记后立即删除，绝不带入登录后的业务路由
const LOGIN_HINT_KEY = 'bory:login-hint'
onMounted(() => {
  try {
    const hint = sessionStorage.getItem(LOGIN_HINT_KEY)
    if (!hint) return
    sessionStorage.removeItem(LOGIN_HINT_KEY)
    if (hint === 'backend_unreachable') {
      ElMessage({
        message: '后端服务暂不可用，请确认服务已启动后重新登录',
        type: 'warning',
        duration: 5000
      })
    }
  } catch {
    /* 隐私模式或存储被禁用时忽略 */
  }
})

function handleLogin(): void {
  if (loading.value) return
  proxy.$refs.loginRef.validate((valid: boolean) => {
    if (valid) {
      loading.value = true
      // 勾选了需要记住密码设置在 cookie 中设置记住用户名和密码
      if (loginForm.value.rememberMe) {
        Cookies.set("username", loginForm.value.username, { expires: 30 })
        Cookies.set("password", encrypt(loginForm.value.password), { expires: 30 })
        Cookies.set("rememberMe", loginForm.value.rememberMe, { expires: 30 })
      } else {
        // 否则移除
        Cookies.remove("username")
        Cookies.remove("password")
        Cookies.remove("rememberMe")
      }
      // 调用action的登录方法
      userStore.login(loginForm.value).then(() => {
        const query = route.query
        const otherQueryParams = Object.keys(query).reduce((acc: Record<string, any>, cur) => {
          if (cur !== "redirect") {
            acc[cur] = query[cur]
          }
          return acc
        }, {})
        const targetPath = resolveLoginRedirect(selectedRedirect.value, redirect.value)
        const redirectTarget = router.resolve(targetPath)
        router.push({
          path: redirectTarget.path || "/index",
          query: { ...otherQueryParams, ...redirectTarget.query },
          hash: redirectTarget.hash
        })
      }).catch(() => {
        loading.value = false
        // 登录失败后旧验证码已失效：立即清空输入并换一张
        clearCaptchaInput()
        if (captchaEnabled.value) {
          getCode()
        }
      })
    }
  })
}

function clearCaptchaInput(): void {
  loginForm.value.code = ""
  const form = proxy.$refs.loginRef as { clearValidate?: (props?: string | string[]) => void } | undefined
  form?.clearValidate?.("code")
}

function getCode(): void {
  if (captchaLoading.value) return
  captchaLoading.value = true
  getCodeImg()
    .then((res) => {
      captchaEnabled.value = res.captchaEnabled === undefined ? true : res.captchaEnabled
      if (captchaEnabled.value) {
        codeUrl.value = `data:image/jpeg;base64,${res.img}`
        loginForm.value.uuid = res.uuid
      } else {
        codeUrl.value = ""
        loginForm.value.uuid = ""
      }
      clearCaptchaInput()
    })
    .catch(() => {
      // 请求拦截器已提示错误；清空旧 uuid，用户点击验证码区域即可重试
      loginForm.value.uuid = ""
      clearCaptchaInput()
    })
    .finally(() => {
      captchaLoading.value = false
    })
}

function getCookie(): void {
  const username = Cookies.get("username")
  const password = Cookies.get("password")
  const rememberMe = Cookies.get("rememberMe")
  const decrypted = password === undefined ? undefined : decrypt(password)
  loginForm.value = {
    ...loginForm.value,
    username: username === undefined ? loginForm.value.username : username,
    password: decrypted === undefined || decrypted === false ? loginForm.value.password : decrypted,
    rememberMe: rememberMe === undefined ? false : rememberMe === "true"
  }
}

getCode()
getCookie()
</script>

<style lang="scss" scoped>
@use '@/assets/styles/tokens.scss' as t;

$field-height: 40px;
$field-radius: 6px;
$surface-input: #0f172a;
$surface-input-focus: #111c33;
$input-text: #f8fafc;

.login-page {
  display: grid;
  grid-template-columns: 1.35fr 1fr;
  min-height: 100vh;
  background: t.$brand-800;
  color: t.$white;
}

/* -------- 左侧品牌与工业背景区 -------- */
.brand-panel {
  position: relative;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  min-width: 0;
  padding: 48px 64px 32px;
  overflow: hidden;

  .brand-bg {
    position: absolute;
    inset: 0;
    background: t.$brand-800;
    opacity: 0;
    transition: opacity .5s ease;

    &.is-loaded { opacity: 1; }

    img {
      width: 100%;
      height: 100%;
      object-fit: cover;
      object-position: center 62%;
      filter: saturate(.72) contrast(.96) brightness(.86);
      transform: scale(1.02);
    }
  }

  .brand-overlay {
    position: absolute;
    inset: 0;
    background: linear-gradient(
      90deg,
      rgba(11, 19, 36, .88) 0%,
      rgba(15, 23, 42, .72) 55%,
      rgba(15, 23, 42, .86) 100%
    );
    -webkit-backdrop-filter: blur(2px);
    backdrop-filter: blur(2px);
  }

  .brand-content,
  .brand-footer {
    position: relative;
    z-index: 1;
  }

  .brand-content {
    display: flex;
    flex-direction: column;
    min-height: 0;
  }

  .brand-logo {
    display: inline-flex;
    align-items: center;
    gap: 14px;
    margin-bottom: 36px;

    .logo-mark {
      display: grid;
      place-items: center;
      width: 40px;
      height: 40px;
      border-radius: 10px;
      background: rgba(37, 99, 235, .16);
      border: 1px solid rgba(147, 197, 253, .28);

      img {
        width: 22px;
        height: 22px;
        object-fit: contain;
      }
    }

    .brand-code {
      font-size: 13px;
      letter-spacing: .14em;
      color: rgba(203, 213, 225, .82);
    }
  }

  .system-title {
    margin: 0 0 10px;
    font-size: 36px;
    font-weight: 600;
    letter-spacing: 1px;
    line-height: 1.3;
    color: t.$white;
  }

  .system-subtitle {
    margin: 0 0 12px;
    font-size: 16px;
    letter-spacing: .5px;
    color: t.$accent-100;
  }

  .system-desc {
    max-width: 460px;
    margin: 0 0 24px;
    font-size: 14px;
    line-height: 1.7;
    color: rgba(203, 213, 225, .78);
  }

  .accent-bar {
    width: 44px;
    height: 3px;
    margin-bottom: 28px;
    border-radius: 999px;
    background: t.$accent-500;
  }

  .module-panel {
    width: 100%;
    max-width: 540px;
  }

  .module-panel__head {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 12px;
    margin-bottom: 10px;
  }

  .module-panel__heading {
    display: inline-flex;
    align-items: center;
    gap: 8px;
    min-width: 0;
  }

  .module-panel__label {
    font-size: 13px;
    font-weight: 500;
    letter-spacing: .4px;
    color: rgba(226, 232, 240, .9);
  }

  .module-panel__count {
    display: inline-grid;
    place-items: center;
    min-width: 22px;
    height: 20px;
    padding: 0 6px;
    border-radius: 999px;
    border: 1px solid rgba(147, 197, 253, .24);
    background: rgba(59, 130, 246, .18);
    font-size: 11px;
    line-height: 1;
    color: rgba(191, 219, 254, .95);
  }

  .module-toggle {
    flex-shrink: 0;
    padding: 2px 4px;
    border: 0;
    border-radius: 4px;
    background: transparent;
    font: inherit;
    font-size: 12px;
    color: rgba(147, 197, 253, .92);
    cursor: pointer;
    transition: color .15s ease;

    &:hover {
      color: t.$white;
    }

    &:focus-visible {
      outline: 2px solid t.$accent-500;
      outline-offset: 2px;
    }
  }

  .module-tabs {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: 6px;
    margin-bottom: 8px;
  }

  .module-tab {
    padding: 4px 10px;
    border-radius: 999px;
    border: 1px solid rgba(148, 163, 184, .2);
    background: rgba(255, 255, 255, .04);
    font: inherit;
    font-size: 12px;
    line-height: 1.4;
    color: rgba(203, 213, 225, .78);
    cursor: pointer;
    transition: border-color .15s ease, background-color .15s ease, color .15s ease;

    &:hover {
      border-color: rgba(96, 165, 250, .5);
      color: t.$white;
    }

    &.is-active {
      border-color: rgba(96, 165, 250, .7);
      background: rgba(37, 99, 235, .22);
      color: t.$white;
    }

    &:focus-visible {
      outline: 2px solid t.$accent-500;
      outline-offset: 2px;
    }
  }

  .module-grid {
    display: grid;
    grid-template-columns: repeat(3, minmax(0, 1fr));
    gap: 8px;
    max-width: 540px;
    scrollbar-width: thin;
    scrollbar-color: rgba(148, 163, 184, .35) transparent;
  }

  .module-panel.is-expanded .module-grid {
    max-height: 212px;
    padding-right: 4px;
    overflow-y: auto;
    overscroll-behavior: contain;
    scrollbar-gutter: stable;
  }

  .module-chip {
    display: flex;
    align-items: center;
    gap: 7px;
    width: 100%;
    min-width: 0;
    padding: 8px 10px;
    border-radius: 8px;
    border: 1px solid rgba(148, 163, 184, .18);
    background: rgba(255, 255, 255, .05);
    box-shadow: inset 0 1px 0 rgba(255, 255, 255, .06);
    -webkit-backdrop-filter: blur(8px);
    backdrop-filter: blur(8px);
    font: inherit;
    font-size: 12.5px;
    line-height: 1.35;
    color: rgba(226, 232, 240, .92);
    text-align: left;
    cursor: pointer;
    transition: border-color .15s ease, background-color .15s ease, color .15s ease, box-shadow .15s ease;

    &:hover {
      border-color: rgba(96, 165, 250, .5);
      background: rgba(59, 130, 246, .12);
      color: t.$white;
    }

    &.is-selected {
      border-color: rgba(96, 165, 250, .82);
      background: rgba(37, 99, 235, .24);
      color: t.$white;
      box-shadow: 0 0 0 1px rgba(59, 130, 246, .22), inset 0 1px 0 rgba(255, 255, 255, .08);
    }

    &:focus-visible {
      outline: 2px solid t.$accent-500;
      outline-offset: 2px;
    }

    .dot {
      width: 6px;
      height: 6px;
      flex-shrink: 0;
      border-radius: 50%;
      background: t.$accent-500;
      box-shadow: 0 0 6px rgba(59, 130, 246, .55);
    }

    &.is-selected .dot {
      background: t.$accent-100;
    }
  }

  .module-chip__label {
    min-width: 0;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  .brand-footer {
    display: flex;
    align-items: center;
    gap: 8px;
    font-size: 12px;
    color: rgba(148, 163, 184, .82);

    .status-dot {
      width: 7px;
      height: 7px;
      flex-shrink: 0;
      border-radius: 50%;
      background: t.$accent-500;
      box-shadow: 0 0 8px rgba(43, 115, 168, .45);
    }
  }
}

/* -------- 右侧登录表单区 -------- */
.form-panel {
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  min-width: 0;
  padding: 48px 40px 32px;
  background: t.$brand-900;
  border-left: 1px solid rgba(148, 163, 184, .12);

  .form-card {
    width: 100%;
    max-width: 380px;
    margin: auto;
  }

  .form-header {
    margin-bottom: 28px;
    padding-bottom: 16px;
    border-bottom: 1px solid rgba(148, 163, 184, .14);

    h2 {
      margin: 0 0 6px;
      font-size: 26px;
      font-weight: 600;
      letter-spacing: .5px;
      color: t.$white;
    }

    p {
      margin: 0;
      font-size: 13px;
      color: rgba(148, 163, 184, .82);
    }
  }

  .login-form {
    :deep(.el-form-item) {
      display: block;
      margin-bottom: 18px;
    }

    :deep(.el-form-item__label) {
      display: block;
      height: auto;
      margin-bottom: 6px;
      padding: 0;
      font-size: 13px;
      font-weight: 500;
      line-height: 1.4;
      letter-spacing: .2px;
      color: rgba(203, 213, 225, .88);
    }

    :deep(.el-form-item__content) {
      display: block;
      line-height: normal;
    }

    :deep(.el-form-item__error) {
      padding-top: 3px;
      font-size: 11.5px;
    }

    :deep(.el-input) {
      width: 100%;
      --el-input-height: #{$field-height};
      --el-input-inner-height: #{$field-height - 2px};
    }

    :deep(.el-input__wrapper) {
      height: $field-height;
      padding: 1px 12px;
      border-radius: $field-radius;
      background-color: $surface-input;
      box-shadow: 0 0 0 1px rgba(148, 163, 184, .24) inset;
      transition: box-shadow .18s ease, background-color .18s ease;

      &:hover {
        box-shadow: 0 0 0 1px rgba(148, 163, 184, .42) inset;
      }

      &.is-focus {
        background-color: $surface-input-focus;
        box-shadow:
          0 0 0 1px t.$accent-500 inset,
          0 0 0 3px rgba(59, 130, 246, .14);
      }
    }

    :deep(.el-input__wrapper:has(input:-webkit-autofill).is-focus) {
      box-shadow:
        0 0 0 1px t.$accent-500 inset,
        0 0 0 3px rgba(59, 130, 246, .14);
    }

    :deep(.el-input__inner) {
      color: $input-text;
      caret-color: #7cc4fa;

      &::placeholder {
        color: rgba(148, 163, 184, .68);
      }

      &:-webkit-autofill,
      &:-webkit-autofill:hover,
      &:-webkit-autofill:focus,
      &:-webkit-autofill:active {
        -webkit-text-fill-color: $input-text !important;
        caret-color: #7cc4fa;
        border-radius: 4px;
        -webkit-box-shadow: 0 0 0 1000px $surface-input inset !important;
        box-shadow: 0 0 0 1000px $surface-input inset !important;
        transition: background-color 99999s ease-in-out 0s, color 99999s ease-in-out 0s;
      }
    }

    :deep(.el-input__prefix),
    :deep(.el-input__suffix) {
      color: rgba(148, 163, 184, .82);
    }

    :deep(.input-icon) {
      width: 15px;
      height: 15px;
    }

    :deep(.el-checkbox__label) {
      font-size: 12px;
      color: rgba(226, 232, 240, .74);
    }

    :deep(.el-checkbox__inner) {
      border-radius: 3px;
      background: rgba(15, 23, 42, .9);
      border-color: rgba(148, 163, 184, .4);
    }

    :deep(.el-checkbox__input.is-checked .el-checkbox__inner) {
      background-color: t.$accent-600;
      border-color: t.$accent-600;
    }

    :deep(.el-checkbox__input.is-checked + .el-checkbox__label) {
      color: rgba(241, 245, 249, .88);
    }
  }

  .captcha-row {
    display: flex;
    align-items: center;
    gap: 10px;
    width: 100%;

    :deep(.el-input) {
      flex: 1;
      min-width: 0;
    }
  }

  .captcha-box {
    display: flex;
    align-items: center;
    justify-content: center;
    flex-shrink: 0;
    width: 112px;
    height: $field-height;
    padding: 0;
    overflow: hidden;
    border: 1px solid rgba(148, 163, 184, .28);
    border-radius: $field-radius;
    background: $surface-input;
    cursor: pointer;
    transition: border-color .18s ease, box-shadow .18s ease;

    &:hover:not(:disabled) {
      border-color: t.$accent-500;
      box-shadow: 0 0 0 3px rgba(59, 130, 246, .12);
    }

    &:disabled {
      cursor: progress;
      opacity: .82;
    }

    &:focus-visible {
      outline: 2px solid t.$accent-500;
      outline-offset: 2px;
    }

    img {
      display: block;
      width: 100%;
      height: 100%;
      object-fit: cover;
    }

    span {
      font-size: 12px;
      color: rgba(241, 245, 249, .86);
    }
  }

  .captcha-hint {
    margin: 4px 0 0;
    font-size: 11.5px;
    line-height: 1.4;
    color: rgba(148, 163, 184, .75);
    text-align: right;
  }

  .form-meta {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 12px;
    margin: 4px 0 22px;
    font-size: 12px;

    .link {
      color: t.$accent-500;
      transition: color .15s ease;

      &:hover { color: t.$accent-100; }
    }

    .help-text {
      color: rgba(148, 163, 184, .78);
    }
  }

  .submit-btn {
    width: 100%;
    height: 42px;
    border: none;
    border-radius: $field-radius;
    font-size: 15px;
    font-weight: 500;
    letter-spacing: 2px;
    color: t.$white;
    background: linear-gradient(135deg, t.$accent-500 0%, t.$accent-600 100%);
    box-shadow: 0 8px 20px rgba(37, 99, 235, .28);
    transition: filter .18s ease, box-shadow .18s ease, transform .18s ease;

    &:hover:not(:disabled) {
      filter: brightness(1.08);
      box-shadow: 0 10px 24px rgba(37, 99, 235, .36);
    }

    &:active:not(:disabled) {
      transform: translateY(1px);
    }

    &:focus-visible {
      outline: 2px solid t.$accent-100;
      outline-offset: 2px;
    }

    &:disabled {
      opacity: .72;
      cursor: not-allowed;
      box-shadow: none;
    }
  }

  .form-footer {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    justify-content: space-between;
    gap: 8px 12px;
    font-size: 12px;
    line-height: 1.5;
    color: rgba(148, 163, 184, .62);

    .version {
      flex-shrink: 0;
      white-space: nowrap;
      color: rgba(148, 163, 184, .72);
    }
  }
}

@media (max-width: 960px) {
  .login-page {
    grid-template-columns: 1fr;
  }

  .brand-panel {
    display: none;
  }

  .form-panel {
    min-height: 100vh;
    padding: 40px 24px 28px;
    border-left: none;
  }
}
</style>
