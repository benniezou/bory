<!--
  BzTreeSelect · T-18
  · 层级数据用 role="tree" 面板表达；单选/多选共用一套键盘导航
  · 关闭条件：点击外部 / Esc / 选中后（单选）
-->
<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, useAttrs, watch } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import { useBzFloating } from '../_internal/floating.ts'
import { nextBzId } from '../_internal/id.ts'
import { useBzFormItemContext } from '../_internal/formContext.ts'
import type {
  BzTreeNode,
  BzTreeSelectEmits,
  BzTreeSelectProps,
  BzTreeValue,
} from './BzTreeSelect.types.ts'

defineOptions({ name: 'BzTreeSelect', inheritAttrs: false })

const props = withDefaults(defineProps<BzTreeSelectProps>(), {
  modelValue: null,
  multiple: false,
  clearable: false,
  disabled: false,
  placeholder: '请选择',
  emptyText: '暂无数据',
})

const emit = defineEmits<BzTreeSelectEmits>()

/** 禁用继承：props.disabled 与祖先 <BzForm disabled> / <BzFormItem> 上下文取并集（与 BzInput 同一权威） */
const formItem = useBzFormItemContext()
const effectiveDisabled = computed(() => props.disabled || (formItem?.disabled.value ?? false))

/** 文案关联：错误/提示（errorId + hintId）必须被 aria-describedby 引用，否则读屏读不到错在哪 */
const describedBy = computed(() => formItem?.describedBy.value)

/**
 * 名称/定位关联：combobox 不是 labelable 元素，`<label for>` 不产生可访问名称；
 * 挂到表单行里必须指到 labelId，并让 `<label for>` 能解析到真实元素（此前 id 完全缺省）。
 */
const controlId = formItem?.inputId ?? nextBzId('bz-tree-select')
const labelledBy = computed(() => (formItem?.hasLabel.value ? formItem.labelId : undefined))

interface FlatNode {
  node: BzTreeNode
  depth: number
  index: number
}

const attrs = useAttrs()
const rootRef = ref<HTMLElement | null>(null)
const triggerRef = ref<HTMLElement | null>(null)
const panelRef = ref<HTMLElement | null>(null)
const open = ref(false)
const activeIndex = ref(0)
const panelId = nextBzId('bz-tree-select-panel')

const flat = computed<FlatNode[]>(() => {
  const out: FlatNode[] = []
  const walk = (nodes: readonly BzTreeNode[], depth: number): void => {
    for (const node of nodes) {
      out.push({ node, depth, index: out.length })
      if (node.children && node.children.length > 0) walk(node.children, depth + 1)
    }
  }
  walk(props.data, 1)
  return out
})

const selectedValues = computed<BzTreeValue[]>(() => {
  const value = props.modelValue
  if (value === null || value === undefined) return []
  if (Array.isArray(value)) return value.map((item: BzTreeValue) => item)
  return [value as BzTreeValue]
})

const selectedSet = computed(() => new Set<BzTreeValue>(selectedValues.value))

const displayText = computed(() => {
  if (selectedValues.value.length === 0) return ''
  const labels = flat.value
    .filter((item: FlatNode) => selectedSet.value.has(item.node.value))
    .map((item: FlatNode) => item.node.label)
  return labels.join('，')
})

const isPlaceholderVisible = computed(() => displayText.value.length === 0)

const { style: panelStyle, update: updateFloating } = useBzFloating(triggerRef, panelRef, {
  placement: 'bottom',
  open,
})

function emitValue(next: BzTreeValue | BzTreeValue[] | null): void {
  emit('update:modelValue', next)
  emit('change', next)
}

function toggleOpen(): void {
  if (effectiveDisabled.value) return
  open.value = !open.value
  if (open.value) {
    activeIndex.value = flat.value.findIndex((item: FlatNode) => selectedSet.value.has(item.node.value))
    if (activeIndex.value < 0) activeIndex.value = 0
    void nextTick(() => updateFloating())
  }
}

function closePanel(): void {
  open.value = false
}

function selectNode(item: FlatNode): void {
  if (effectiveDisabled.value || item.node.disabled) return
  if (props.multiple) {
    const next = [...selectedValues.value]
    const position = next.indexOf(item.node.value)
    if (position >= 0) next.splice(position, 1)
    else next.push(item.node.value)
    emitValue(next)
    return
  }
  emitValue(item.node.value)
  closePanel()
}

function clearSelection(event: MouseEvent): void {
  event.stopPropagation()
  if (effectiveDisabled.value) return
  emitValue(props.multiple ? [] : null)
}

function moveActive(step: number): void {
  const total = flat.value.length
  if (total === 0) return
  let next = activeIndex.value
  for (let guard = 0; guard < total; guard += 1) {
    next = (next + step + total) % total
    const candidate = flat.value[next]
    if (candidate && !candidate.node.disabled) break
  }
  activeIndex.value = next
}

function onTriggerKeydown(event: KeyboardEvent): void {
  if (effectiveDisabled.value) return
  if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
    event.preventDefault()
    if (!open.value) {
      toggleOpen()
      return
    }
    moveActive(event.key === 'ArrowDown' ? 1 : -1)
    return
  }
  if (event.key === 'Enter' || event.key === ' ') {
    event.preventDefault()
    if (!open.value) {
      toggleOpen()
      return
    }
    const current = flat.value[activeIndex.value]
    if (current) selectNode(current)
    return
  }
  if (event.key === 'Escape' && open.value) {
    event.preventDefault()
    closePanel()
  }
}

function isInside(node: Node | null): boolean {
  if (!node) return false
  return Boolean(panelRef.value?.contains(node) || triggerRef.value?.contains(node))
}

function onDocumentPointerDown(event: PointerEvent): void {
  if (isInside(event.target as Node | null)) return
  closePanel()
}

watch(open, (isPanelOpen: boolean) => {
  if (typeof document === 'undefined') return
  if (isPanelOpen) document.addEventListener('pointerdown', onDocumentPointerDown, true)
  else document.removeEventListener('pointerdown', onDocumentPointerDown, true)
})

onBeforeUnmount(() => {
  if (typeof document === 'undefined') return
  document.removeEventListener('pointerdown', onDocumentPointerDown, true)
})

// BZ-R02：挂载即上报（host 取本组件根，局部密度容器不被误报为「未初始化」）
onMounted(() => {
  reportBzDiagnostics({ host: rootRef.value })
})
</script>

<template>
  <div ref="rootRef" class="bz-tree-select" v-bind="attrs">
    <button
      ref="triggerRef"
      type="button"
      class="bz-tree-select__trigger"
      role="combobox"
      :id="controlId"
      :aria-labelledby="labelledBy"
      :aria-expanded="open"
      aria-haspopup="tree"
      :aria-controls="panelId"
      :aria-describedby="describedBy"
      :disabled="effectiveDisabled"
      @click="toggleOpen"
      @keydown="onTriggerKeydown"
    >
      <span v-if="isPlaceholderVisible" class="bz-tree-select__placeholder">{{ placeholder }}</span>
      <span v-else class="bz-tree-select__value">{{ displayText }}</span>
      <span
        v-if="clearable && !effectiveDisabled && !isPlaceholderVisible"
        class="bz-tree-select__clear"
        role="presentation"
        @click="clearSelection"
      >
        ×
      </span>
    </button>
    <Teleport to="body">
      <div v-if="open" :id="panelId" ref="panelRef" class="bz-tree-select__panel" role="tree" :style="panelStyle">
        <p v-if="flat.length === 0" class="bz-tree-select__empty">{{ emptyText }}</p>
        <div
          v-for="item in flat"
          :key="item.node.value"
          class="bz-tree-select__item"
          :class="{
            'bz-tree-select__item--selected': selectedSet.has(item.node.value),
            'bz-tree-select__item--active': item.index === activeIndex,
            'bz-tree-select__item--disabled': item.node.disabled,
          }"
          role="treeitem"
          :aria-selected="selectedSet.has(item.node.value)"
          :aria-level="item.depth"
          :aria-disabled="item.node.disabled || undefined"
          :data-bz-tree-index="item.index"
          @click="selectNode(item)"
        >
          {{ item.node.label }}
        </div>
      </div>
    </Teleport>
  </div>
</template>

<style scoped>
.bz-tree-select {
  display: inline-flex;
  font-family: var(--bz-font-family-sans);
}

.bz-tree-select__trigger {
  display: inline-flex;
  align-items: center;
  gap: var(--bz-comp-control-gap);
  box-sizing: border-box;
  height: var(--bz-comp-control-height);
  padding: 0 var(--bz-comp-control-padding-x);
  border: var(--bz-border-width) solid var(--bz-comp-input-border);
  border-radius: var(--bz-comp-control-radius);
  background: var(--bz-comp-input-bg);
  color: var(--bz-comp-input-text);
  font-size: var(--bz-comp-control-font-size);
  line-height: var(--bz-line-height-tight);
  cursor: pointer;
  transition: border-color var(--bz-duration-fast) ease;
}

.bz-tree-select__trigger:focus-visible {
  outline: none;
  border-color: var(--bz-comp-focus-border-color);
  box-shadow: 0 0 0 var(--bz-comp-focus-ring-width) var(--bz-comp-focus-ring-color);
}

.bz-tree-select__trigger:disabled {
  cursor: var(--bz-comp-disable-cursor);
  opacity: var(--bz-comp-disabled-opacity);
}

.bz-tree-select__placeholder {
  color: var(--bz-comp-input-placeholder);
}

.bz-tree-select__value {
  max-width: calc(var(--bz-comp-control-height) * 8);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.bz-tree-select__clear {
  color: var(--bz-color-text-tertiary);
  cursor: pointer;
}

.bz-tree-select__clear:hover {
  color: var(--bz-comp-input-text);
}

.bz-tree-select__panel {
  box-sizing: border-box;
  min-width: calc(var(--bz-comp-control-height) * 6);
  max-height: calc(var(--bz-comp-control-height) * 8);
  overflow-y: auto;
  padding: var(--bz-space-inline-xs);
  border: var(--bz-border-width) solid var(--bz-comp-input-border);
  border-radius: var(--bz-comp-popper-radius);
  background: var(--bz-comp-panel-bg);
  box-shadow: var(--bz-comp-panel-elevation);
}

.bz-tree-select__empty {
  margin: 0;
  padding: var(--bz-space-inline-xs) var(--bz-comp-control-padding-x);
  color: var(--bz-comp-input-placeholder);
  font-size: var(--bz-comp-control-font-size);
}

.bz-tree-select__item {
  padding: var(--bz-space-inline-xs) var(--bz-comp-control-padding-x);
  border-radius: var(--bz-radius-control);
  color: var(--bz-comp-input-text);
  font-size: var(--bz-comp-control-font-size);
  line-height: var(--bz-line-height-tight);
  cursor: pointer;
}

.bz-tree-select__item[aria-level='2'] {
  padding-left: var(--bz-space-gap-base);
}

.bz-tree-select__item[aria-level='3'] {
  padding-left: var(--bz-space-page-pad);
}

.bz-tree-select__item--active {
  background: var(--bz-color-surface-hover);
}

.bz-tree-select__item--selected {
  color: var(--bz-color-action-primary);
  font-weight: var(--bz-comp-button-font-weight);
}

.bz-tree-select__item--disabled {
  color: var(--bz-color-text-tertiary);
  cursor: var(--bz-comp-disable-cursor);
  opacity: var(--bz-comp-disabled-opacity);
}
</style>
