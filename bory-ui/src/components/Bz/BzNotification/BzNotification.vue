<!--
  BzNotification · 原生通知卡片（BZ-COMP/message）
  - 右上角堆叠；弹出绝不抢占焦点（不 focus、不移焦，× 键键盘可达且焦点可见）。
  - 时长计时由 index.ts 工厂持有；本件纯展示 + × 事件上抛。
  - 样式全局非 scoped（命令式挂载节点拿不到 scoped 作用域属性），类名全量登记 selector-registry。
-->
<script setup lang="ts">
import { computed } from 'vue'
import type { BzNotificationProps, BzNotificationEmits } from './BzNotification.types.ts'

defineOptions({ name: 'BzNotification', inheritAttrs: false })

const props = withDefaults(defineProps<BzNotificationProps>(), {
  type: 'info',
  closing: false,
})

const emit = defineEmits<BzNotificationEmits>()

const isAssertive = computed(() => props.type === 'error' || props.type === 'warning')
const liveRole = computed(() => (isAssertive.value ? 'alert' : 'status'))
const livePoliteness = computed(() => (isAssertive.value ? 'assertive' : 'polite'))
</script>

<template>
  <div
    class="bz-root bz-notification"
    :class="[`bz-notification--${props.type}`, { 'bz-notification--closing': props.closing }]"
    :role="liveRole"
    :aria-live="livePoliteness"
  >
    <svg
      class="bz-notification__icon"
      viewBox="0 0 18 18"
      aria-hidden="true"
      fill="none"
      stroke="currentColor"
      stroke-width="1.5"
      stroke-linecap="round"
      stroke-linejoin="round"
    >
      <template v-if="props.type === 'success'">
        <circle cx="9" cy="9" r="7.2" />
        <path d="M6 9.2l2.2 2.2 3.9-4.7" />
      </template>
      <template v-else-if="props.type === 'warning'">
        <path d="M9 2.6l6.6 11.6H2.4L9 2.6z" />
        <path d="M9 7.2v3.5" />
        <circle cx="9" cy="12.8" r="0.4" fill="currentColor" stroke="none" />
      </template>
      <template v-else-if="props.type === 'error'">
        <circle cx="9" cy="9" r="7.2" />
        <path d="M6.6 6.6l4.8 4.8M11.4 6.6L6.6 11.4" />
      </template>
      <template v-else>
        <circle cx="9" cy="9" r="7.2" />
        <path d="M9 8.4v4.4" />
        <circle cx="9" cy="5.9" r="0.4" fill="currentColor" stroke="none" />
      </template>
    </svg>
    <div class="bz-notification__body">
      <div v-if="props.title" class="bz-notification__title">{{ props.title }}</div>
      <div class="bz-notification__content">{{ props.message }}</div>
    </div>
    <button
      type="button"
      class="bz-notification__close"
      aria-label="关闭通知"
      @click="emit('close')"
    >
      <svg viewBox="0 0 14 14" aria-hidden="true" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round">
        <path d="M3.5 3.5l7 7M10.5 3.5l-7 7" />
      </svg>
    </button>
  </div>
</template>

<style>
.bz-notification-list {
  position: fixed;
  top: var(--bz-comp-notification-list-offset);
  right: var(--bz-comp-notification-list-offset);
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: var(--bz-comp-notification-list-gap);
  z-index: var(--bz-comp-notification-z);
  pointer-events: none;
}

.bz-notification {
  position: relative;
  display: flex;
  align-items: flex-start;
  gap: var(--bz-comp-notification-gap);
  box-sizing: border-box;
  width: var(--bz-comp-notification-width);
  max-width: 100%;
  padding: var(--bz-comp-notification-padding-y) var(--bz-comp-notification-padding-x);
  border: var(--bz-border-width) solid var(--bz-comp-notification-border);
  border-inline-start-width: var(--bz-comp-notification-rail-width);
  border-radius: var(--bz-comp-notification-radius);
  background: var(--bz-comp-notification-bg);
  color: var(--bz-comp-notification-fg);
  box-shadow: var(--bz-comp-notification-elevation);
  pointer-events: auto;
  animation: bz-notification-in var(--bz-duration-base) ease;
  transition:
    opacity var(--bz-duration-fast) ease,
    transform var(--bz-duration-fast) ease;
}

.bz-notification--info {
  border-inline-start-color: var(--bz-comp-notification-info-fg);
}
.bz-notification--info .bz-notification__icon {
  color: var(--bz-comp-notification-info-fg);
}

.bz-notification--success {
  border-inline-start-color: var(--bz-comp-notification-success-fg);
}
.bz-notification--success .bz-notification__icon {
  color: var(--bz-comp-notification-success-fg);
}

.bz-notification--warning {
  border-inline-start-color: var(--bz-comp-notification-warning-fg);
}
.bz-notification--warning .bz-notification__icon {
  color: var(--bz-comp-notification-warning-fg);
}

.bz-notification--error {
  border-inline-start-color: var(--bz-comp-notification-error-fg);
}
.bz-notification--error .bz-notification__icon {
  color: var(--bz-comp-notification-error-fg);
}

.bz-notification--closing {
  opacity: 0;
  transform: translateX(var(--bz-comp-notification-list-offset));
}

.bz-notification__icon {
  flex: 0 0 auto;
  width: var(--bz-comp-notification-icon-size);
  height: var(--bz-comp-notification-icon-size);
}

.bz-notification__body {
  flex: 1 1 auto;
  min-width: 0;
}

.bz-notification__title {
  font-size: var(--bz-comp-notification-title-font-size);
  font-weight: 500;
  line-height: var(--bz-line-height-tight);
}

.bz-notification__content {
  font-size: var(--bz-comp-notification-body-font-size);
  line-height: var(--bz-line-height-base);
  color: var(--bz-comp-notification-sub-fg);
  word-break: break-word;
}

.bz-notification__close {
  flex: 0 0 auto;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: var(--bz-comp-notification-close-size);
  height: var(--bz-comp-notification-close-size);
  padding: 0;
  border: 0;
  border-radius: var(--bz-radius-control);
  background: transparent;
  color: var(--bz-color-text-tertiary);
  cursor: pointer;
}
.bz-notification__close svg {
  width: 60%;
  height: 60%;
}
.bz-notification__close:focus-visible {
  outline: var(--bz-comp-focus-ring-width) solid var(--bz-comp-focus-border-color);
  outline-offset: var(--bz-comp-focus-ring-offset);
}

@keyframes bz-notification-in {
  from {
    opacity: 0;
    transform: translateX(var(--bz-comp-notification-list-offset));
  }
}

@media (prefers-reduced-motion: reduce) {
  .bz-notification {
    animation: none;
    transition: none;
  }
  .bz-notification--closing {
    transform: none;
  }
}
</style>
