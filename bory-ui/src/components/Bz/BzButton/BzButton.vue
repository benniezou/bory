<!--
  BzButton · BZ 基础组件（真实现，不包壳 Element Plus）
  尺寸来源：--bz-comp-control-height（随 data-bz-density 三档变化；未初始化时走 40px 诊断兜底）
  键盘：原生 <button>，Enter / Space 由浏览器语义触发 click，不额外绑定 keydown 以免双触发
-->
<script setup lang="ts">
import { computed, onMounted, ref, useAttrs } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import type { BzButtonProps } from './BzButton.types.ts'

defineOptions({ name: 'BzButton', inheritAttrs: false })

const props = withDefaults(defineProps<BzButtonProps>(), {
  type: 'primary',
  size: 'default',
  disabled: false,
  loading: false,
  nativeType: 'button',
  block: false,
})

const emit = defineEmits<{ (e: 'click', event: MouseEvent): void }>()
const attrs = useAttrs()
/** 根元素引用：诊断按「本组件所在就近密度作用域」判定，而不是只读根节点 */
const rootRef = ref<HTMLElement | null>(null)

/** disabled 与 loading 对外表现一致：不可交互、不可重复提交 */
const isDisabled = computed(() => props.disabled || props.loading)

const classes = computed(() => [
  'bz-button',
  `bz-button--${props.type}`,
  `bz-button--${props.size}`,
  {
    'bz-button--block': props.block,
    'bz-button--loading': props.loading,
    'bz-button--disabled': props.disabled,
  },
])

function handleClick(event: MouseEvent): void {
  if (isDisabled.value) {
    // 双保险：原生 disabled 已拦住真实点击，这里兜住程序化 dispatch 与冒泡
    event.preventDefault()
    event.stopPropagation()
    return
  }
  emit('click', event)
}

onMounted(() => {
  // BZ-R02：挂载即诊断，密度未初始化必须响亮报错。
  // 传 host：组件可能身处局部 [data-bz-density] 容器，只读根节点会把「已初始化」误报。
  reportBzDiagnostics({ host: rootRef.value })
})

defineExpose({ isDisabled })
</script>

<template>
  <button
    ref="rootRef"
    class="bz-button"
    :class="classes"
    :type="nativeType"
    :disabled="isDisabled"
    :aria-disabled="isDisabled ? 'true' : undefined"
    :aria-busy="loading ? 'true' : undefined"
    v-bind="attrs"
    @click="handleClick"
  >
    <span v-if="loading" class="bz-button__spinner" aria-hidden="true" />
    <span class="bz-button__label"><slot /></span>
  </button>
</template>

<style scoped>
.bz-button {
  position: relative;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: var(--bz-comp-button-gap);
  height: var(--bz-comp-control-height);
  padding: 0 var(--bz-comp-control-padding-x);
  border: var(--bz-border-width) solid transparent;
  border-radius: var(--bz-comp-control-radius);
  font-family: var(--bz-font-family-sans);
  font-size: var(--bz-comp-control-font-size);
  font-weight: var(--bz-comp-button-font-weight);
  line-height: var(--bz-line-height-tight);
  white-space: nowrap;
  cursor: pointer;
  transition:
    background-color var(--bz-duration-fast) ease,
    border-color var(--bz-duration-fast) ease,
    color var(--bz-duration-fast) ease;
}

.bz-button:focus-visible {
  outline: var(--bz-comp-focus-ring-width) solid var(--bz-comp-focus-ring-color);
  outline-offset: var(--bz-comp-focus-ring-offset);
  border-color: var(--bz-comp-focus-border-color);
}

/* ---- primary ---- */
.bz-button--primary {
  background: var(--bz-color-action-primary);
  color: var(--bz-color-action-primary-text);
}
.bz-button--primary:hover:not(:disabled) {
  background: var(--bz-color-action-primary-hover);
}
.bz-button--primary:active:not(:disabled) {
  background: var(--bz-color-action-primary-active);
}

/* ---- secondary ---- */
.bz-button--secondary {
  background: var(--bz-comp-button-secondary-bg);
  border-color: var(--bz-comp-button-secondary-border);
  color: var(--bz-comp-button-secondary-text);
}
.bz-button--secondary:hover:not(:disabled) {
  background: var(--bz-color-surface-hover);
}

/* ---- text ---- */
.bz-button--text {
  background: transparent;
  color: var(--bz-comp-button-text-text);
}
.bz-button--text:hover:not(:disabled) {
  background: var(--bz-color-action-soft);
}

/* ---- danger ---- */
.bz-button--danger {
  background: var(--bz-comp-button-danger-bg);
  color: var(--bz-comp-button-danger-text);
}
.bz-button--danger:hover:not(:disabled) {
  background: var(--bz-comp-button-danger-bg-hover);
}

/* ---- 尺寸（高度由密度令牌派生，不另设固定值） ---- */
.bz-button--small {
  height: var(--bz-comp-control-height-sm);
  padding: 0 var(--bz-comp-input-padding-x);
  font-size: var(--bz-font-size-sm);
}
.bz-button--large {
  height: var(--bz-comp-control-height-lg);
  padding: 0 var(--bz-space-gap-loose);
  font-size: var(--bz-font-size-lg);
}

.bz-button--block {
  display: flex;
  width: 100%;
}

.bz-button:disabled {
  opacity: var(--bz-comp-disabled-opacity);
  cursor: var(--bz-comp-disable-cursor);
}

.bz-button__spinner {
  /* 覆盖式加载态：spinner 绝对居中压在文字上，label 保留宽度（visibility 隐藏）
     —— 点击瞬间按钮宽度不跳动，避免布局抖动 */
  position: absolute;
  inset: 0;
  margin: auto;
  width: var(--bz-comp-button-spinner-size);
  height: var(--bz-comp-button-spinner-size);
  border: var(--bz-comp-spinner-ring-width) solid currentColor;
  border-top-color: transparent;
  border-radius: var(--bz-radius-pill);
  animation: bz-button-spin 0.8s linear infinite;
}

.bz-button--loading .bz-button__label {
  visibility: hidden;
}

@keyframes bz-button-spin {
  to {
    transform: rotate(360deg);
  }
}

@media (prefers-reduced-motion: reduce) {
  .bz-button__spinner {
    animation: none;
  }
}
</style>
