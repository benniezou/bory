<!--
  BzLink · BZ 基础组件（真实现，不包壳 Element Plus）
  对位 el-link（普查 33 处：type=31、underline=23、@click=30、href=3、icon=0、external=0）。
  键盘/读屏：href 渲染 <a>，无 href 渲染原生 <button type="button">（Enter/Space 由浏览器语义触发），
  不用 div + @click。disabled 用 tabindex=-1 + aria-disabled 移出 Tab 序并拦截 click。
  视觉一致性：a 与 button 共用 .bz-link 样式，颜色全部走 --bz-color-* / --bz-comp-link-* 令牌。
-->
<script setup lang="ts">
import { computed, onMounted, ref, useAttrs, useSlots } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import type { BzLinkProps, BzLinkEmits, BzLinkUnderline } from './BzLink.types.ts'

defineOptions({ name: 'BzLink', inheritAttrs: false })

const props = withDefaults(defineProps<BzLinkProps>(), {
  tone: 'normal',
  href: undefined,
  external: false,
  underline: 'hover',
  disabled: false,
})

const emit = defineEmits<BzLinkEmits>()
const attrs = useAttrs()
const slots = useSlots()
const rootRef = ref<HTMLElement | null>(null)

/** EP 兼容：boolean 的 underline 归一到三档（true=always，false=hover） */
const underlineMode = computed<BzLinkUnderline>(() => {
  if (typeof props.underline === 'boolean') return props.underline ? 'always' : 'hover'
  return props.underline
})

const classes = computed(() => [
  'bz-link',
  `bz-link--${props.tone}`,
  {
    // 默认 hover 档不加类，保持与既有「悬停出现下划线」直觉一致
    'bz-link--underline-always': underlineMode.value === 'always',
    'bz-link--underline-never': underlineMode.value === 'never',
    'bz-link--disabled': props.disabled,
  },
])

/** disabled 时移出 Tab 序；非 disabled 时不输出 tabindex，保留原生可聚焦性 */
const tabIndex = computed(() => (props.disabled ? '-1' : undefined))

/** 是否提供了 #icon 插槽（无插槽时不渲染图标容器，避免留白） */
const hasIcon = computed(() => Boolean(slots.icon))

const externalRel = 'noopener noreferrer'

function handleClick(event: MouseEvent): void {
  if (props.disabled) {
    // disabled 的 <a href> 仍可被程序化点击，这里兜住不发事件、不导航
    event.preventDefault()
    event.stopPropagation()
    return
  }
  emit('click', event)
}

onMounted(() => {
  reportBzDiagnostics({ host: rootRef.value })
})
</script>

<template>
  <a
    v-if="href"
    ref="rootRef"
    :class="classes"
    :href="href"
    :target="external ? '_blank' : undefined"
    :rel="external ? externalRel : undefined"
    :aria-disabled="disabled ? 'true' : undefined"
    :tabindex="tabIndex"
    v-bind="attrs"
    @click="handleClick"
  >
    <span v-if="hasIcon" class="bz-link__icon" aria-hidden="true"><slot name="icon" /></span>
    <slot />
    <span v-if="external" class="bz-link__external-hint">（在新窗口打开）</span>
  </a>
  <button
    v-else
    ref="rootRef"
    :class="classes"
    type="button"
    :aria-disabled="disabled ? 'true' : undefined"
    :tabindex="tabIndex"
    v-bind="attrs"
    @click="handleClick"
  >
    <span v-if="hasIcon" class="bz-link__icon" aria-hidden="true"><slot name="icon" /></span>
    <slot />
  </button>
</template>

<style scoped>
.bz-link {
  /* a 与 button 共用同一视觉：按钮重置 + 文本颜色继承，不写死色值 */
  display: inline-flex;
  align-items: center;
  gap: var(--bz-comp-link-gap);
  padding: 0;
  border: 0;
  background: transparent;
  font-family: inherit;
  font-size: inherit;
  line-height: inherit;
  text-align: inherit;
  text-decoration: none;
  text-underline-offset: var(--bz-comp-link-underline-offset);
  cursor: pointer;
  transition: color var(--bz-duration-fast) ease;
}

/* ---- 下划线三档 ---- */
.bz-link:hover {
  text-decoration: underline;
}
.bz-link--underline-always {
  text-decoration: underline;
}
.bz-link--underline-never:hover {
  text-decoration: none;
}

/* ---- 语义色档 ---- */
.bz-link--normal {
  color: var(--bz-color-text-primary);
}
.bz-link--normal:hover:not(.bz-link--disabled) {
  color: var(--bz-color-action-primary-hover);
}

.bz-link--primary {
  color: var(--bz-color-action-primary);
}
.bz-link--primary:hover:not(.bz-link--disabled) {
  color: var(--bz-color-action-primary-hover);
}
.bz-link--primary:active:not(.bz-link--disabled) {
  color: var(--bz-color-action-primary-active);
}

.bz-link--success {
  color: var(--bz-color-status-success);
}
.bz-link--success:hover:not(.bz-link--disabled) {
  color: var(--bz-color-status-success-hover);
}
.bz-link--success:active:not(.bz-link--disabled) {
  color: var(--bz-color-status-success-active);
}

.bz-link--warning {
  color: var(--bz-color-status-warning);
}
.bz-link--warning:hover:not(.bz-link--disabled) {
  color: var(--bz-color-status-warning-hover);
}
.bz-link--warning:active:not(.bz-link--disabled) {
  color: var(--bz-color-status-warning-active);
}

.bz-link--danger {
  color: var(--bz-color-status-danger);
}
.bz-link--danger:hover:not(.bz-link--disabled) {
  color: var(--bz-color-status-danger-hover);
}
.bz-link--danger:active:not(.bz-link--disabled) {
  color: var(--bz-color-status-danger);
}

.bz-link--info {
  color: var(--bz-color-status-info);
}
.bz-link--info:hover:not(.bz-link--disabled) {
  color: var(--bz-color-status-info-hover);
}
.bz-link--info:active:not(.bz-link--disabled) {
  color: var(--bz-color-status-info-active);
}

/* 已访问：仅真实 <a href> 生效；visited 档只允许改颜色 */
a.bz-link:visited {
  color: var(--bz-comp-link-visited);
}

/* ---- 禁用：只改颜色与光标，不动尺寸 ---- */
.bz-link--disabled {
  color: var(--bz-color-text-disabled);
  cursor: var(--bz-comp-disable-cursor);
}
a.bz-link--disabled:visited {
  color: var(--bz-color-text-disabled);
}
.bz-link--disabled:hover {
  text-decoration: none;
}

/* ---- 焦点可见 ---- */
.bz-link:focus-visible {
  outline: var(--bz-comp-focus-ring-width) solid var(--bz-comp-focus-ring-color);
  outline-offset: var(--bz-comp-focus-ring-offset);
  border-radius: var(--bz-radius-chip);
  text-decoration-color: var(--bz-comp-focus-border-color);
}

/* ---- 图标（装饰性，语义由文字承载） ---- */
.bz-link__icon {
  display: inline-flex;
  align-items: center;
  flex: 0 0 auto;
}

/* 外链无障碍标识：视觉隐藏但可被读屏朗读，尺寸用 em 不写 px */
.bz-link__external-hint {
  position: absolute;
  width: 0.1em;
  height: 0.1em;
  overflow: hidden;
  clip-path: inset(50%);
  white-space: nowrap;
}

@media (prefers-reduced-motion: reduce) {
  .bz-link {
    transition: none;
  }
}
</style>
