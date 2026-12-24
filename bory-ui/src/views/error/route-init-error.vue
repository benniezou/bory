<template>
  <div class="route-init-error">
    <div class="route-init-error__card">
      <div class="route-init-error__code">{{ statusInfo.code }}</div>
      <h1 class="route-init-error__title">{{ statusInfo.title }}</h1>
      <p class="route-init-error__desc">{{ statusInfo.description }}</p>
      <p v-if="retryError" class="route-init-error__retry-error">{{ retryError }}</p>
      <div class="route-init-error__actions">
        <button type="button" class="route-init-error__btn route-init-error__btn--primary" :disabled="retrying" @click="handleRetry">
          {{ retrying ? '重试中...' : '重试' }}
        </button>
        <button type="button" class="route-init-error__btn" :disabled="retrying" @click="handleBackLogin">
          返回登录
        </button>
        <button type="button" class="route-init-error__btn" :disabled="retrying" @click="handleReload">
          刷新页面
        </button>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import usePermissionStore, { retryInitRoutes } from '@/store/modules/permission'
import useUserStore from '@/store/modules/user'

const route = useRoute()
const router = useRouter()
const permissionStore = usePermissionStore()
const userStore = useUserStore()
const retrying = ref(false)
const retryError = ref('')

const statusInfo = computed(() => {
  const kind = permissionStore.routeInitError?.kind
  if (kind === 'timeout') {
    return {
      code: 'TIMEOUT',
      title: '页面加载超时',
      description: '页面初始化等待超时，请检查网络连接后重试。'
    }
  }
  if (kind === 'network') {
    return {
      code: 'NETWORK',
      title: '网络连接异常',
      description: '暂时无法连接到服务，请检查网络或稍后重试。'
    }
  }
  return {
    code: 'SERVICE',
    title: '页面加载失败',
    description: '页面路由加载失败，请稍后重试或重新登录。'
  }
})

function getRedirectTarget(): string {
  const raw = route.query.redirect
  const value = typeof raw === 'string' ? raw : Array.isArray(raw) ? String(raw[0] ?? '') : ''
  if (!value || !value.startsWith('/') || value.startsWith('//') || value.startsWith('/route-init-error')) {
    return '/'
  }
  return value
}

async function handleRetry(): Promise<void> {
  if (retrying.value) return
  retrying.value = true
  retryError.value = ''
  try {
    await retryInitRoutes()
    await router.replace(getRedirectTarget())
  } catch (error) {
    retryError.value = '重试失败，请检查网络或稍后再试。'
  } finally {
    retrying.value = false
  }
}

function handleBackLogin(): void {
  try {
    userStore.clearLocalSession()
  } catch (error) {
    console.warn('[route-init-error] clear session failed', {
      errorName: error instanceof Error ? error.name : undefined
    })
  }
  void router.replace('/login')
}

function handleReload(): void {
  window.location.reload()
}
</script>

<style scoped>
.route-init-error {
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 100vh;
  padding: 24px;
  box-sizing: border-box;
  background: #f5f7fa;
  color: #1f2937;
  font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", "PingFang SC", "Microsoft YaHei", sans-serif;
}

.route-init-error__card {
  width: 100%;
  max-width: 480px;
  padding: 36px 32px;
  box-sizing: border-box;
  border-radius: 12px;
  background: #ffffff;
  box-shadow: 0 8px 30px rgba(15, 23, 42, 0.08);
  text-align: center;
}

.route-init-error__code {
  display: inline-block;
  margin-bottom: 16px;
  padding: 4px 10px;
  border-radius: 999px;
  background: #eff6ff;
  color: #1d4ed8;
  font-size: 12px;
  font-weight: 600;
  letter-spacing: 0.08em;
}

.route-init-error__title {
  margin: 0 0 12px;
  font-size: 22px;
  font-weight: 600;
  line-height: 1.4;
}

.route-init-error__desc {
  margin: 0 0 20px;
  font-size: 14px;
  line-height: 1.7;
  color: #6b7280;
}

.route-init-error__retry-error {
  margin: 0 0 16px;
  font-size: 13px;
  color: #dc2626;
}

.route-init-error__actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 10px;
}

.route-init-error__btn {
  min-width: 96px;
  height: 36px;
  padding: 0 16px;
  border: 1px solid #d1d5db;
  border-radius: 6px;
  background: #ffffff;
  color: #374151;
  font-size: 14px;
  cursor: pointer;
}

.route-init-error__btn:hover:not(:disabled) {
  border-color: #93c5fd;
  color: #1d4ed8;
}

.route-init-error__btn--primary {
  border-color: #1d4ed8;
  background: #1d4ed8;
  color: #ffffff;
}

.route-init-error__btn--primary:hover:not(:disabled) {
  border-color: #1e40af;
  background: #1e40af;
  color: #ffffff;
}

.route-init-error__btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}
</style>
