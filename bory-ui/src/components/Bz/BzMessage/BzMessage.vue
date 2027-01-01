<!--
  BzMessage · 原生轻提示（BZ-COMP/message）
  - 纯展示件：时长计时与退场落定由 index.ts 命令式工厂持有（组件不注册、不自毁，避免计时器泄漏）。
  - 无障碍：error/warning → role=alert + aria-live=assertive；info/success → role=status + polite。
  - 样式为全局非 scoped：工厂直接挂载到 body 的命令式节点拿不到 scoped 作用域属性；
    类名已全量登记 selector-registry（集合相等门禁）。
  - 尺寸/字号/图标随 data-bz-density 三档变化（令牌见 tokens/components.scss 末尾 BzMessage 段）。
-->
<script setup lang="ts">
import { computed } from 'vue'
import type { BzMessageProps } from './BzMessage.types.ts'

defineOptions({ name: 'BzMessage', inheritAttrs: false })

const props = withDefaults(defineProps<BzMessageProps>(), {
  type: 'info',
  closing: false,
})

/** error / warning 属打断性反馈，走 assertive；其余为顺位播报 */
const isAssertive = computed(() => props.type === 'error' || props.type === 'warning')
const liveRole = computed(() => (isAssertive.value ? 'alert' : 'status'))
const livePoliteness = computed(() => (isAssertive.value ? 'assertive' : 'polite'))
</script>

<template>
  <div
    class="bz-root bz-message"
    :class="[`bz-message--${props.type}`, { 'bz-message--closing': props.closing }]"
    :role="liveRole"
    :aria-live="livePoliteness"
  >
    <svg
      class="bz-message__icon"
      viewBox="0 0 16 16"
      aria-hidden="true"
      fill="none"
      stroke="currentColor"
      stroke-width="1.5"
      stroke-linecap="round"
      stroke-linejoin="round"
    >
      <template v-if="props.type === 'success'">
        <circle cx="8" cy="8" r="6.4" />
        <path d="M5.3 8.2l2 2 3.5-4.3" />
      </template>
      <template v-else-if="props.type === 'warning'">
        <path d="M8 2.3L14.6 13.5H1.4L8 2.3z" />
        <path d="M8 6.4v3.1" />
        <circle cx="8" cy="11.6" r="0.4" fill="currentColor" stroke="none" />
      </template>
      <template v-else-if="props.type === 'error'">
        <circle cx="8" cy="8" r="6.4" />
        <path d="M5.9 5.9l4.2 4.2M10.1 5.9L5.9 10.1" />
      </template>
      <template v-else>
        <circle cx="8" cy="8" r="6.4" />
        <path d="M8 7.4v3.9" />
        <circle cx="8" cy="5.2" r="0.4" fill="currentColor" stroke="none" />
      </template>
    </svg>
    <span class="bz-message__content">{{ props.message }}</span>
  </div>
</template>

<style>
.bz-message-list {
  position: fixed;
  top: var(--bz-comp-message-list-offset);
  left: 50%;
  transform: translateX(-50%);
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: var(--bz-comp-message-list-gap);
  z-index: var(--bz-comp-message-z);
  pointer-events: none;
}

.bz-message {
  display: inline-flex;
  align-items: center;
  gap: var(--bz-comp-message-gap);
  box-sizing: border-box;
  max-width: var(--bz-comp-message-max-width);
  padding: var(--bz-comp-message-padding-y) var(--bz-comp-message-padding-x);
  border: var(--bz-border-width) solid var(--bz-comp-message-border);
  border-radius: var(--bz-comp-message-radius);
  background: var(--bz-comp-message-bg);
  color: var(--bz-comp-message-fg);
  font-size: var(--bz-comp-message-font-size);
  line-height: var(--bz-line-height-base);
  box-shadow: var(--bz-comp-message-elevation);
  pointer-events: auto;
  animation: bz-message-in var(--bz-duration-base) ease;
  transition:
    opacity var(--bz-duration-fast) ease,
    transform var(--bz-duration-fast) ease;
}

.bz-message--info {
  background: var(--bz-comp-message-info-bg);
  border-color: var(--bz-comp-message-info-border);
}
.bz-message--info .bz-message__icon {
  color: var(--bz-comp-message-info-fg);
}

.bz-message--success {
  background: var(--bz-comp-message-success-bg);
  border-color: var(--bz-comp-message-success-border);
}
.bz-message--success .bz-message__icon {
  color: var(--bz-comp-message-success-fg);
}

.bz-message--warning {
  background: var(--bz-comp-message-warning-bg);
  border-color: var(--bz-comp-message-warning-border);
}
.bz-message--warning .bz-message__icon {
  color: var(--bz-comp-message-warning-fg);
}

.bz-message--error {
  background: var(--bz-comp-message-error-bg);
  border-color: var(--bz-comp-message-error-border);
}
.bz-message--error .bz-message__icon {
  color: var(--bz-comp-message-error-fg);
}

.bz-message--closing {
  opacity: 0;
  transform: translateY(calc(-1 * var(--bz-comp-message-list-offset)));
}

.bz-message__icon {
  flex: 0 0 auto;
  width: var(--bz-comp-message-icon-size);
  height: var(--bz-comp-message-icon-size);
}

.bz-message__content {
  min-width: 0;
  word-break: break-word;
}

@keyframes bz-message-in {
  from {
    opacity: 0;
    transform: translateY(calc(-1 * var(--bz-comp-message-list-offset)));
  }
}

@media (prefers-reduced-motion: reduce) {
  .bz-message {
    animation: none;
    transition: none;
  }
  .bz-message--closing {
    transform: none;
  }
}
</style>
