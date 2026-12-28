<template>
  <div class="aerps-bootstrap" :data-phase="phase">
    <div class="aerps-bootstrap__topbar" aria-hidden="true">
      <span class="skel skel--brand"></span>
      <span class="skel skel--nav"></span>
      <span class="skel skel--nav"></span>
      <span class="skel skel--nav"></span>
      <span class="skel skel--actions"></span>
    </div>

    <div class="aerps-bootstrap__body" aria-hidden="true">
      <aside class="aerps-bootstrap__rail">
        <span v-for="n in 8" :key="n" class="skel skel--rail-item"></span>
      </aside>
      <main class="aerps-bootstrap__main">
        <div class="aerps-bootstrap__tabs">
          <span v-for="n in 4" :key="n" class="skel skel--tab"></span>
        </div>
        <section class="aerps-bootstrap__card">
          <div class="aerps-bootstrap__toolbar">
            <span class="skel skel--toolbar"></span>
            <span class="skel skel--toolbar skel--short"></span>
          </div>
          <div class="aerps-bootstrap__rows">
            <span v-for="n in 8" :key="n" class="skel skel--row"></span>
          </div>
        </section>
      </main>
    </div>

    <div v-if="isLoading" class="aerps-bootstrap__status" role="status" aria-live="polite">
      系统初始化中…（{{ elapsedSeconds }}s）
    </div>
    <div
      v-else
      class="aerps-bootstrap__notice"
      role="alertdialog"
      aria-modal="true"
      aria-labelledby="aerps-bootstrap-title"
      aria-describedby="aerps-bootstrap-desc"
    >
      <span class="notice-badge">{{ badgeText }} · 第 {{ attempt }} 次尝试</span>
      <h1 id="aerps-bootstrap-title" class="notice-title">正在连接 arems 业务服务</h1>
      <p id="aerps-bootstrap-desc" class="notice-desc">
        {{ errorMessage || '初始化尚未完成，请稍后重试。' }}
        <span class="notice-wait">已等待 {{ elapsedSeconds }}s</span>
      </p>
      <div class="notice-actions">
        <button
          type="button"
          class="notice-action notice-action--primary"
          data-action="retry"
          @click="emit('retry')"
        >
          立即重试
        </button>
        <button
          type="button"
          class="notice-action"
          data-action="reset-cache"
          @click="emit('reset-cache')"
        >
          清缓存并重载
        </button>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import type { BootstrapPhase } from '@/composables/useAppBootstrap'

const props = defineProps<{
  phase: BootstrapPhase
  elapsedSeconds: number
  errorMessage: string
  attempt: number
}>()

const emit = defineEmits<{
  (event: 'retry'): void
  (event: 'reset-cache'): void
}>()

const isLoading = computed(() => props.phase === 'idle' || props.phase === 'loading')
const badgeText = computed(() => (props.phase === 'failed' ? '初始化异常' : '初始化超时'))
</script>

<style scoped>
.aerps-bootstrap {
  position: fixed;
  inset: 0;
  z-index: var(--z-boot-overlay, 1210);
  display: flex;
  flex-direction: column;
  overflow: hidden;
  background: var(--bg-canvas);
  color: var(--text-primary);
  font-family: var(--font-sans);
}

.aerps-bootstrap__topbar {
  display: flex;
  align-items: center;
  flex: 0 0 var(--topbar-height);
  gap: 14px;
  padding: 0 16px;
  background: var(--bg-topbar);
  border-bottom: 1px solid var(--border-topbar);
}

.aerps-bootstrap__body {
  display: flex;
  flex: 1;
  min-height: 0;
}

.aerps-bootstrap__rail {
  display: flex;
  flex: 0 0 200px;
  flex-direction: column;
  gap: 14px;
  padding: 16px 14px;
  background: var(--bg-surface);
  border-right: 1px solid var(--border-hairline);
}

.aerps-bootstrap__main {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 10px;
  min-width: 0;
  padding: 10px 14px 14px;
}

.aerps-bootstrap__tabs {
  display: flex;
  align-items: center;
  flex: 0 0 var(--tabbar-height);
  gap: 10px;
  padding: 0 10px;
  background: var(--bg-surface);
  border: 1px solid var(--border-hairline);
  border-radius: var(--radius-sm);
}

.aerps-bootstrap__card {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 14px;
  min-height: 0;
  padding: 14px 16px;
  overflow: hidden;
  background: var(--bg-surface);
  border: 1px solid var(--border-hairline);
  border-radius: var(--radius-md);
}

.aerps-bootstrap__toolbar {
  display: flex;
  align-items: center;
  gap: 10px;
}

.aerps-bootstrap__rows {
  display: flex;
  flex-direction: column;
  gap: 15px;
  padding-top: 4px;
}

.skel {
  position: relative;
  display: block;
  overflow: hidden;
  background: var(--bg-subtle);
  border-radius: var(--radius-sm);
}

.skel::after {
  content: '';
  position: absolute;
  inset: 0;
  background: linear-gradient(90deg, transparent, rgba(255, 255, 255, 0.55), transparent);
  transform: translateX(-100%);
  animation: aerps-bootstrap-shimmer 1.6s ease-in-out infinite;
}

.aerps-bootstrap__topbar .skel {
  background: var(--bg-topbar-hover);
}

.aerps-bootstrap__topbar .skel::after {
  background: linear-gradient(90deg, transparent, rgba(255, 255, 255, 0.08), transparent);
}

.skel--brand {
  width: 112px;
  height: 16px;
}

.skel--nav {
  width: 58px;
  height: 11px;
  opacity: 0.72;
}

.skel--actions {
  width: 148px;
  height: 14px;
  margin-left: auto;
  opacity: 0.72;
}

.skel--rail-item {
  width: 100%;
  height: 12px;
}

.skel--rail-item:nth-child(3n) {
  width: 72%;
}

.skel--rail-item:nth-child(4n + 1) {
  width: 86%;
}

.skel--tab {
  width: 88px;
  height: 14px;
}

.skel--tab:first-child {
  width: 104px;
  background: var(--brand-primary);
  opacity: 0.35;
}

.skel--toolbar {
  width: 172px;
  height: 14px;
}

.skel--toolbar.skel--short {
  width: 96px;
}

.skel--row {
  width: 100%;
  height: 11px;
}

.skel--row:nth-child(3n + 1) {
  width: 92%;
}

.skel--row:nth-child(3n + 2) {
  width: 78%;
}

.skel--row:nth-child(4n) {
  width: 64%;
}

.aerps-bootstrap__status {
  position: absolute;
  left: 50%;
  bottom: 28px;
  display: inline-flex;
  align-items: center;
  padding: 8px 16px;
  color: var(--text-secondary);
  font-size: var(--erp-font-sm, 12px);
  background: var(--bg-surface);
  border: 1px solid var(--border-hairline);
  border-radius: var(--radius-md);
  box-shadow: var(--erp-shadow-sm);
  transform: translateX(-50%);
}

.aerps-bootstrap__notice {
  position: absolute;
  top: 50%;
  left: 50%;
  width: min(480px, calc(100vw - 32px));
  padding: 24px 24px 20px;
  background: var(--bg-surface);
  border: 1px solid var(--border-hairline);
  border-radius: var(--radius-md);
  box-shadow: var(--erp-shadow-lg);
  transform: translate(-50%, -50%);
}

.notice-badge {
  display: inline-flex;
  align-items: center;
  padding: 2px 9px;
  color: var(--status-pending);
  font-size: var(--erp-font-xs, 11.5px);
  letter-spacing: 0.4px;
  background: var(--erp-warning-bg);
  border: 1px solid var(--erp-warning-border);
  border-radius: 999px;
}

.notice-title {
  margin: 12px 0 8px;
  color: var(--text-primary);
  font-size: 18px;
  font-weight: 600;
  line-height: 1.4;
}

.notice-desc {
  margin: 0;
  color: var(--text-secondary);
  font-size: var(--erp-font-base, 13px);
  line-height: 1.7;
}

.notice-wait {
  display: block;
  margin-top: 6px;
  color: var(--text-muted);
  font-size: var(--erp-font-xs, 11.5px);
}

.notice-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-top: 18px;
}

.notice-action {
  height: 30px;
  padding: 0 14px;
  color: var(--text-primary);
  font-size: var(--erp-font-sm, 12px);
  background: var(--bg-surface);
  border: 1px solid var(--border-strong);
  border-radius: var(--radius-sm);
  cursor: pointer;
  transition: border-color 0.15s ease, background-color 0.15s ease, color 0.15s ease;
}

.notice-action:hover {
  border-color: var(--brand-primary);
  color: var(--brand-primary);
}

.notice-action--primary {
  color: var(--erp-on-accent);
  background: var(--brand-primary);
  border-color: var(--brand-primary);
}

.notice-action--primary:hover {
  color: var(--erp-on-accent);
  filter: brightness(1.06);
}

.notice-action:focus-visible {
  outline: 2px solid var(--brand-primary);
  outline-offset: 2px;
}

@keyframes aerps-bootstrap-shimmer {
  100% {
    transform: translateX(100%);
  }
}

@media (max-width: 720px) {
  .aerps-bootstrap__rail {
    display: none;
  }
}

@media (prefers-reduced-motion: reduce) {
  .skel::after {
    animation: none;
  }

  .notice-action {
    transition: none;
  }
}
</style>
