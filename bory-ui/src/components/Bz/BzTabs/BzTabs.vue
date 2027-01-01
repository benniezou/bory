<!--
  BzTabs · BZ 基础组件（真实现，不包壳 Element Plus）
  对标 el-tabs（业务实测 76 处）：v-model 受控 / variant 形态 / stretch / closable。
  键盘（WAI-ARIA tabs 自动激活模式）：ArrowLeft/Right/Up/Down 循环切换（跳过禁用项）、
  Home/End 跳首尾；roving tabindex 只允许激活项进 Tab 序。
  尺寸三档随 data-bz-density（--bz-comp-tab-* 令牌，见 tokens/components.scss）。
-->
<script setup lang="ts">
import { computed, nextTick, onMounted, ref, shallowRef, useAttrs } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import {
  provideBzTabsContext,
  type BzTabName,
  type BzTabPaneRegistration,
} from '../_internal/tabsContext.ts'
import type { BzTabsProps, BzTabsEmits } from './BzTabs.types.ts'

defineOptions({ name: 'BzTabs', inheritAttrs: false })

const props = withDefaults(defineProps<BzTabsProps>(), {
  modelValue: undefined,
  variant: 'line',
  stretch: false,
  closable: false,
})

const emit = defineEmits<BzTabsEmits>()
const attrs = useAttrs()
const rootRef = ref<HTMLElement | null>(null)

/** 已注册 pane（注册顺序 = 挂载顺序，与业务 v-for 顺序一致）；
 * shallowRef：成员是携带 ComputedRef 的登记表，不能被深层 unwrap 掉 .value 语义 */
const panes = shallowRef<BzTabPaneRegistration[]>([])
/** 非受控兜底：未绑 modelValue 时由内部维护激活项 */
const internalActive = ref<BzTabName | undefined>(undefined)

const isEnabled = (pane: BzTabPaneRegistration): boolean => !pane.disabled.value

const activeName = computed<BzTabName | undefined>(() => {
  const bound = props.modelValue ?? internalActive.value
  const list = panes.value
  if (bound !== undefined && list.some((pane) => pane.name === bound)) return bound
  return list.find(isEnabled)?.name
})

const closable = computed(() => props.closable === true)

function applySelect(name: BzTabName): void {
  if (props.modelValue === undefined) internalActive.value = name
  emit('update:modelValue', name)
  emit('tabChange', name)
}

function select(name: BzTabName): void {
  const pane = panes.value.find((item) => item.name === name)
  if (!pane || pane.disabled.value) return
  if (name === activeName.value) return
  applySelect(name)
}

function focusTab(pane: BzTabPaneRegistration): void {
  nextTick(() => {
    document.getElementById(pane.tabId)?.focus()
  })
}

function register(pane: BzTabPaneRegistration): void {
  if (!panes.value.some((item) => item.name === pane.name)) {
    panes.value = [...panes.value, pane]
  }
}

function unregister(pane: BzTabPaneRegistration): void {
  const index = panes.value.findIndex((item) => item.name === pane.name)
  if (index < 0) return
  const wasActive = activeName.value === pane.name
  const list = panes.value.slice()
  list.splice(index, 1)
  panes.value = list
  if (wasActive) {
    // 关闭/移除激活项后回落到相邻项：优先原位置（后继），否则前驱
    const enabled = list.filter(isEnabled)
    const neighbor = enabled[Math.min(index, enabled.length - 1)] ?? enabled[0]
    if (neighbor) applySelect(neighbor.name)
  }
}

function requestRemove(name: BzTabName): void {
  emit('tabRemove', name)
}

/** tablist 键盘导航（自动激活：方向键即切换，WAI-ARIA tabs pattern A） */
function onTablistKeydown(event: KeyboardEvent): void {
  const keys = ['ArrowRight', 'ArrowDown', 'ArrowLeft', 'ArrowUp', 'Home', 'End']
  if (!keys.includes(event.key)) return
  const enabled = panes.value.filter(isEnabled)
  if (enabled.length === 0) return
  event.preventDefault()
  const current = enabled.find((pane) => pane.name === activeName.value)
  let target: BzTabPaneRegistration | undefined
  if (event.key === 'Home') {
    target = enabled[0]
  } else if (event.key === 'End') {
    target = enabled[enabled.length - 1]
  } else {
    const delta = event.key === 'ArrowRight' || event.key === 'ArrowDown' ? 1 : -1
    const base = current ? enabled.indexOf(current) : delta === 1 ? -1 : 0
    target = enabled[(base + delta + enabled.length) % enabled.length]
  }
  if (!target) return
  if (target.name !== activeName.value) applySelect(target.name)
  focusTab(target)
}

provideBzTabsContext({
  activeName,
  closable,
  register,
  unregister,
  select,
  requestRemove,
})

const rootClasses = computed(() => [
  {
    'bz-tabs--card': props.variant === 'card',
    'bz-tabs--border-card': props.variant === 'border-card',
    'bz-tabs--stretch': props.stretch,
  },
])

function itemTabIndex(pane: BzTabPaneRegistration): number {
  // roving tabindex：只有激活且可用的 tab 可被 Tab 聚焦；禁用项永不进序
  return !pane.disabled.value && pane.name === activeName.value ? 0 : -1
}

onMounted(() => {
  reportBzDiagnostics({ host: rootRef.value })
})
</script>

<template>
  <div
    ref="rootRef"
    class="bz-tabs"
    :class="rootClasses"
    v-bind="attrs"
  >
    <div
      class="bz-tabs__header"
      role="tablist"
      @keydown="onTablistKeydown"
    >
      <button
        v-for="pane in panes"
        :key="String(pane.name)"
        type="button"
        role="tab"
        class="bz-tabs__item"
        :class="{
          'bz-tabs__item--active': pane.name === activeName,
          'bz-tabs__item--disabled': pane.disabled.value,
        }"
        :id="pane.tabId"
        :aria-selected="pane.name === activeName ? 'true' : 'false'"
        :aria-controls="pane.panelId"
        :aria-disabled="pane.disabled.value ? 'true' : undefined"
        :tabindex="itemTabIndex(pane)"
        @click="select(pane.name)"
      >
        <span class="bz-tabs__label">{{ pane.label.value }}</span>
        <span
          v-if="pane.closable.value"
          class="bz-tabs__close"
          role="button"
          tabindex="-1"
          aria-label="关闭页签"
          @click.stop="requestRemove(pane.name)"
        >&times;</span>
      </button>
    </div>
    <div class="bz-tabs__content">
      <slot />
    </div>
  </div>
</template>

<style scoped>
.bz-tabs {
  display: flex;
  flex-direction: column;
  min-width: 0;
  font-family: var(--bz-font-family-sans);
  font-size: var(--bz-comp-tab-font-size);
  color: var(--bz-comp-tab-text);
}

.bz-tabs__header {
  position: relative;
  display: flex;
  align-items: center;
  border-bottom: var(--bz-border-width) solid var(--bz-comp-tab-border);
}

.bz-tabs__item {
  position: relative;
  display: inline-flex;
  align-items: center;
  gap: var(--bz-comp-control-gap);
  box-sizing: border-box;
  height: var(--bz-comp-tab-height);
  padding: 0 var(--bz-comp-tab-padding-x);
  border: none;
  background: none;
  color: inherit;
  font: inherit;
  line-height: var(--bz-line-height-tight);
  white-space: nowrap;
  cursor: pointer;
  transition:
    color var(--bz-duration-fast) ease,
    background-color var(--bz-duration-fast) ease,
    border-color var(--bz-duration-fast) ease;
}

.bz-tabs__item:hover:not(.bz-tabs__item--disabled) {
  color: var(--bz-comp-tab-hover-text);
}

/* 默认 line 形态的激活指示条（伪元素，不额外占类名） */
.bz-tabs__item--active {
  color: var(--bz-comp-tab-active-text);
}

.bz-tabs__item--active::after {
  content: '';
  position: absolute;
  bottom: 0;
  left: var(--bz-comp-tab-padding-x);
  right: var(--bz-comp-tab-padding-x);
  height: var(--bz-comp-tab-ink-height);
  border-radius: var(--bz-comp-tab-ink-height);
  background: var(--bz-comp-tab-active-text);
}

.bz-tabs__item:focus-visible {
  outline: var(--bz-comp-focus-ring-width) solid var(--bz-comp-focus-border-color);
  outline-offset: var(--bz-comp-focus-ring-offset);
  box-shadow: 0 0 0 var(--bz-comp-focus-ring-width) var(--bz-comp-focus-ring-color);
}

.bz-tabs__item--disabled {
  color: var(--bz-comp-tab-disabled-text);
  cursor: var(--bz-comp-disable-cursor);
}

.bz-tabs__label {
  display: inline-block;
}

.bz-tabs__close {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: var(--bz-comp-tab-close-size);
  height: var(--bz-comp-tab-close-size);
  border-radius: var(--bz-radius-chip);
  color: var(--bz-color-text-tertiary);
  line-height: 1;
  cursor: pointer;
}

.bz-tabs__close:hover {
  background: var(--bz-color-surface-hover);
  color: var(--bz-comp-tab-hover-text);
}

.bz-tabs__close:focus-visible {
  outline: var(--bz-comp-focus-ring-width) solid var(--bz-comp-focus-border-color);
  outline-offset: var(--bz-comp-focus-ring-offset);
}

.bz-tabs__content {
  padding-top: var(--bz-comp-tab-content-padding);
  color: var(--bz-color-text-primary);
}

/* card 形态：页签带边框、激活页签与内容连通（EP type="card"） */
.bz-tabs--card .bz-tabs__item {
  border: var(--bz-border-width) solid var(--bz-comp-tab-border);
  border-radius: var(--bz-comp-control-radius) var(--bz-comp-control-radius) 0 0;
  background: var(--bz-comp-tab-card-bg);
}

.bz-tabs--card .bz-tabs__item + .bz-tabs__item {
  margin-left: calc(var(--bz-border-width) * -1);
}

.bz-tabs--card .bz-tabs__item--active {
  background: var(--bz-comp-input-bg);
  border-bottom-color: transparent;
}

.bz-tabs--card .bz-tabs__item--active::after {
  display: none;
}

/* border-card 形态：整框 + 头部分隔底色（EP type="border-card"，实测 5 处） */
.bz-tabs--border-card {
  border: var(--bz-border-width) solid var(--bz-comp-tab-border);
  border-radius: var(--bz-radius-control);
  background: var(--bz-comp-input-bg);
}

.bz-tabs--border-card .bz-tabs__header {
  background: var(--bz-comp-tab-header-bg);
}

.bz-tabs--border-card .bz-tabs__item {
  border-right: var(--bz-border-width) solid transparent;
}

.bz-tabs--border-card .bz-tabs__item + .bz-tabs__item {
  border-left: var(--bz-border-width) solid var(--bz-comp-tab-border);
}

.bz-tabs--border-card .bz-tabs__item--active {
  background: var(--bz-comp-input-bg);
}

.bz-tabs--border-card .bz-tabs__item--active::after {
  display: none;
}

.bz-tabs--border-card .bz-tabs__content {
  padding: var(--bz-comp-tab-content-padding);
}

/* stretch：等分撑满（EP stretch，实测 1 处） */
.bz-tabs--stretch .bz-tabs__item {
  flex: 1 1 0;
  justify-content: center;
}
</style>
