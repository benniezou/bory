<!--
  BzButton · BZ 基础组件（真实现，不包壳 Element Plus）
  尺寸来源：--bz-comp-control-height（随 data-bz-density 三档变化；未初始化时走 40px 诊断兜底）
  键盘：原生 <button>，Enter / Space 由浏览器语义触发 click，不额外绑定 keydown 以免双触发
-->
<script setup lang="ts">
import { computed, onMounted, ref, useAttrs, useSlots } from 'vue'
import { reportBzDiagnosticOnce, reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import type { BzButtonProps, BzButtonEmits } from './BzButton.types.ts'

defineOptions({ name: 'BzButton', inheritAttrs: false })

const props = withDefaults(defineProps<BzButtonProps>(), {
  variant: 'secondary',
  appearance: 'solid',
  shape: 'rounded',
  disabled: false,
  loading: false,
  nativeType: 'button',
  block: false,
  iconOnly: false,
})

const emit = defineEmits<BzButtonEmits>()
const attrs = useAttrs()
const slots = useSlots()
/** 根元素引用：诊断按「本组件所在就近密度作用域」判定，而不是只读根节点 */
const rootRef = ref<HTMLElement | null>(null)

/** disabled 与 loading 对外表现一致：不可交互、不可重复提交 */
const isDisabled = computed(() => props.disabled || props.loading)

/** 是否提供了 #icon 插槽（无插槽时不渲染图标容器，避免留白） */
const hasIcon = computed(() => Boolean(slots.icon))

/**
 * 可访问名称判定：纯图标按钮没有可读文本，只能靠 aria-label / aria-labelledby。
 * 二者走 attrs 透传，因此在这里读 attrs 而不是 props。
 */
const hasAccessibleName = computed(() => {
  const label = attrs['aria-label']
  const labelledBy = attrs['aria-labelledby']
  const named =
    (typeof label === 'string' && label.trim().length > 0) ||
    (typeof labelledBy === 'string' && labelledBy.trim().length > 0)
  return named
})

const classes = computed(() => [
  'bz-button',
  `bz-button--${props.variant}`,
  {
    // 默认 solid 不加类：保证既有 2112 个调用点 DOM 零变化
    'bz-button--plain': props.appearance === 'plain',
    'bz-button--link': props.appearance === 'link',
    // 默认 rounded 不加类：同样保证既有调用点 DOM 零变化
    'bz-button--circle': props.shape === 'circle',
    'bz-button--block': props.block,
    'bz-button--loading': props.loading,
    'bz-button--disabled': props.disabled,
    'bz-button--with-icon': hasIcon.value,
    'bz-button--icon-only': props.iconOnly,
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
  // 纯图标按钮必须有可访问名称：缺名只有屏幕阅读器能发现，因此 DEV 期就响。
  // 生产构建保留语义、不刷日志（同一 code 每进程只报一次）。
  if (import.meta.env.DEV && props.iconOnly && !hasAccessibleName.value) {
    reportBzDiagnosticOnce(
      'icon-only-missing-name',
      '[BZ] BzButton iconOnly 缺少可访问名称：纯图标按钮必须提供 aria-label 或 aria-labelledby，' +
        '否则屏幕阅读器只会读出「按钮」。',
    )
  }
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
    <span v-if="hasIcon" class="bz-button__icon" aria-hidden="true"><slot name="icon" /></span>
    <span v-if="!iconOnly" class="bz-button__label"><slot /></span>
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
  /* 外圈用高对比令牌：浅色环令牌（blue-100）对白底仅 1.25:1，
     在 border-color 被变体规则吃掉（primary 边框为 transparent）时是唯一线索，实测不可见。
     规范 05A-02:60 只约定「边框 focus-border-color + 外圈宽度/偏移」，未锁定环色。 */
  outline: var(--bz-comp-focus-ring-width) solid var(--bz-comp-focus-border-color);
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


/* ---- 状态色相：success / warning / info（variant 扩展，D17 尺寸轴无关） ---- */
.bz-button--success {
  background: var(--bz-color-status-success);
  color: var(--bz-color-text-inverse);
}
.bz-button--success:hover:not(:disabled) {
  background: var(--bz-color-status-success-hover);
}
.bz-button--success:active:not(:disabled) {
  background: var(--bz-color-status-success-active);
}

.bz-button--warning {
  background: var(--bz-color-status-warning);
  color: var(--bz-color-text-inverse);
}
.bz-button--warning:hover:not(:disabled) {
  background: var(--bz-color-status-warning-hover);
}
.bz-button--warning:active:not(:disabled) {
  background: var(--bz-color-status-warning-active);
}

.bz-button--info {
  background: var(--bz-color-status-info);
  color: var(--bz-color-text-inverse);
}
.bz-button--info:hover:not(:disabled) {
  background: var(--bz-color-status-info-hover);
}
.bz-button--info:active:not(:disabled) {
  background: var(--bz-color-status-info-active);
}

/* ---- plain 叠加色相：浅底 + 描边 + 深色文字 ---- */
.bz-button--plain.bz-button--success {
  background: var(--bz-color-tone-ok-bg);
  border-color: var(--bz-color-tone-ok-border);
  color: var(--bz-color-status-success);
}
.bz-button--plain.bz-button--warning {
  background: var(--bz-color-tone-warn-bg);
  border-color: var(--bz-color-tone-warn-border);
  color: var(--bz-color-status-warning);
}
.bz-button--plain.bz-button--info {
  background: var(--bz-color-tone-info-bg);
  border-color: var(--bz-color-tone-info-border);
  color: var(--bz-color-status-info);
}

/* ---- link 叠加色相：只改文字色，透明底 ---- */
.bz-button--link.bz-button--success {
  color: var(--bz-color-status-success);
}
.bz-button--link.bz-button--warning {
  color: var(--bz-color-status-warning);
}
.bz-button--link.bz-button--info {
  color: var(--bz-color-status-info);
}
.bz-button--link.bz-button--success:hover:not(:disabled) {
  color: var(--bz-color-status-success-hover);
}
.bz-button--link.bz-button--warning:hover:not(:disabled) {
  color: var(--bz-color-status-warning-hover);
}
.bz-button--link.bz-button--info:hover:not(:disabled) {
  color: var(--bz-color-status-info-hover);
}

/* ---- shape: circle（只改圆角，不引入高度） ---- */
.bz-button--circle {
  border-radius: var(--bz-radius-pill);
}

/* ---- appearance: plain（浅底弱化；组合类优先级高于单类变体规则） ---- */
.bz-button--plain {
  background: var(--bz-color-surface-subtle);
  border-color: var(--bz-color-border-default);
  color: var(--bz-color-text-primary);
}
.bz-button--plain.bz-button--primary {
  background: var(--bz-color-action-soft);
  border-color: var(--bz-color-action-soft-border);
  color: var(--bz-color-action-primary);
}
.bz-button--plain.bz-button--danger {
  background: var(--bz-color-tone-bad-bg);
  border-color: var(--bz-color-tone-bad-border);
  color: var(--bz-color-status-danger);
}
.bz-button--plain.bz-button--secondary:hover:not(:disabled) {
  background: var(--bz-color-surface-hover);
}
.bz-button--plain.bz-button--primary:hover:not(:disabled) {
  background: var(--bz-color-action-soft);
  border-color: var(--bz-color-action-soft-border-hover);
  color: var(--bz-color-action-primary-hover);
}

/* ---- appearance: link（透明底、无固定高度；height:auto 不引入任何高度档） ---- */
.bz-button--link {
  height: auto;
  padding-inline: var(--bz-comp-button-link-padding-x);
  padding-block: 0;
  background: transparent;
  border-color: transparent;
  color: var(--bz-color-text-secondary);
}
.bz-button--link.bz-button--primary,
.bz-button--link.bz-button--text {
  color: var(--bz-color-action-primary);
}
.bz-button--link.bz-button--danger {
  color: var(--bz-color-status-danger);
}
.bz-button--link.bz-button--secondary {
  color: var(--bz-color-text-primary);
}
.bz-button--link.bz-button--primary:hover:not(:disabled),
.bz-button--link.bz-button--text:hover:not(:disabled) {
  color: var(--bz-color-action-primary-hover);
  background: transparent;
}
.bz-button--link.bz-button--primary:active:not(:disabled),
.bz-button--link.bz-button--text:active:not(:disabled) {
  color: var(--bz-color-action-primary-active);
}
.bz-button--link.bz-button--danger:hover:not(:disabled) {
  color: var(--bz-color-status-danger-hover);
  background: transparent;
}
.bz-button--link.bz-button--secondary:hover:not(:disabled) {
  color: var(--bz-color-action-primary);
  background: transparent;
}
/* 禁用：四变体统一中性灰（有意偏离 EP 的各自浅色档，见契约修订稿 D2） */
.bz-button--link:disabled {
  color: var(--bz-color-text-disabled);
  background: transparent;
  border-color: transparent;
}

/* ---- 图标（尺寸只吃 --bz-comp-icon-size，不新增尺寸变量） ---- */
.bz-button__icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 auto;
  width: var(--bz-comp-icon-size);
  height: var(--bz-comp-icon-size);
  line-height: 1;
}

/* 纯图标：正方形由 control-height 单链派生；无文字故左右内距归零 */
.bz-button--icon-only {
  width: var(--bz-comp-control-height);
  padding: 0;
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

/* 加载态：spinner 覆盖居中，图标同步隐藏 —— 两者都用 visibility，宽度不跳 */
.bz-button--loading .bz-button__icon {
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
