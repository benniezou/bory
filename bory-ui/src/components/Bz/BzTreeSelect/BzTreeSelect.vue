<!--
  BzTreeSelect · 批准动作③「选择器壳 + BzTree 面板」
  · 壳只负责触发框、回显、浮层定位与开关；层级渲染/展开/三态勾选/键盘全部由 BzTree 承担
  · 取值语义逐条对齐 EP el-tree-select（tree-select.vue + tree.ts 实测回读）：
      取值键优先级 fields.value > node-key > value-key > 'value'
      expand-on-click-node = !check-strictly && 用户值
      default-expanded-keys = 用户值 ∪ 已选值的父链
      未开复选框时仅「叶子 / check-strictly 任意节点」可入值，点父节点行只展开
      非严格多选只把叶子键写入 modelValue；非严格单选取子树下第一个可用叶子，再点取消
  · 关闭条件：点击外部 / Esc / 单选点击可选节点后
-->
<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, useAttrs, watch } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import { useBzFloating } from '../_internal/floating.ts'
import { nextBzId } from '../_internal/id.ts'
import { useBzFormItemContext } from '../_internal/formContext.ts'
import BzTree from '../BzTree/BzTree.vue'
import type { BzTreeCheckInfo, BzTreeData, BzTreeKey } from '../BzTree/BzTree.types.ts'
import type { BzTreeSelectEmits, BzTreeSelectProps } from './BzTreeSelect.types.ts'

defineOptions({ name: 'BzTreeSelect', inheritAttrs: false })

const props = withDefaults(defineProps<BzTreeSelectProps>(), {
  modelValue: null,
  multiple: false,
  clearable: false,
  disabled: false,
  placeholder: '请选择',
  emptyText: '暂无数据',
  showCheckbox: false,
  checkStrictly: false,
  defaultExpandAll: false,
  defaultExpandedKeys: undefined,
  expandOnClickNode: true,
  accordion: false,
  lazy: false,
})

const emit = defineEmits<BzTreeSelectEmits>()

/** 禁用继承：props.disabled 与祖先 <BzForm disabled> / <BzFormItem> 上下文取并集（与 BzInput 同一权威） */
const formItem = useBzFormItemContext()
const effectiveDisabled = computed(() => props.disabled || (formItem?.disabled.value ?? false))

/** 文案关联：错误/提示（errorId + hintId）必须被 aria-describedby 引用，否则读屏读不到错在哪 */
const describedBy = computed(() => formItem?.describedBy.value)

/**
 * 名称/定位关联：combobox 不是 labelable 元素，`<label for>` 不产生可访问名称；
 * 挂到表单行里必须指到 labelId，并让 `<label for>` 能解析到真实元素。
 */
const controlId = formItem?.inputId ?? nextBzId('bz-tree-select')
const labelledBy = computed(() => (formItem?.hasLabel.value ? formItem.labelId : undefined))

const attrs = useAttrs()
const rootRef = ref<HTMLElement | null>(null)
const triggerRef = ref<HTMLElement | null>(null)
const panelRef = ref<HTMLElement | null>(null)
const treeRef = ref<InstanceType<typeof BzTree> | null>(null)
const open = ref(false)
const panelId = nextBzId('bz-tree-select-panel')

/** 字段归一：一份 valueField 同时喂给 BzTree 的 nodeKey 与 fields.value，避免双键源 */
const valueField = computed(() => props.fields?.value ?? props.nodeKey ?? props.valueKey ?? 'value')
const labelField = computed(() => props.fields?.label ?? 'label')
const childrenField = computed(() => props.fields?.children ?? 'children')
const disabledField = computed(() => props.fields?.disabled ?? 'disabled')

const treeFields = computed(() => ({
  label: labelField.value,
  children: childrenField.value,
  disabled: disabledField.value,
  value: valueField.value,
}))

function readKey(data: BzTreeData): BzTreeKey {
  return data[valueField.value] as BzTreeKey
}

function readLabel(data: BzTreeData): string {
  const raw = data[labelField.value]
  return raw === null || raw === undefined ? '' : String(raw)
}

function childrenOf(data: BzTreeData): BzTreeData[] {
  const raw = data[childrenField.value]
  return Array.isArray(raw) ? (raw as BzTreeData[]) : []
}

function isNodeDisabled(data: BzTreeData): boolean {
  return Boolean(data[disabledField.value])
}

/** 全量节点索引（不按展开态）：折叠时也要能回显标签、定位已选值的父链 */
const nodeIndex = computed(() => {
  const map = new Map<BzTreeKey, { parentKey: BzTreeKey | null; isLeaf: boolean }>()
  const walk = (nodes: BzTreeData[], parentKey: BzTreeKey | null): void => {
    for (const node of nodes) {
      const kids = childrenOf(node)
      map.set(readKey(node), { parentKey, isLeaf: kids.length === 0 })
      walk(kids, readKey(node))
    }
  }
  walk([...props.data], null)
  return map
})

const selectedKeys = computed<BzTreeKey[]>(() => {
  const value = props.modelValue
  if (value === null || value === undefined) return []
  if (Array.isArray(value)) return [...value]
  return [value as BzTreeKey]
})

/** 回显：从全量索引取标签，因此选中项处于折叠层级同样可见（优于 EP 需要 cacheData 的做法） */
const displayText = computed(() =>
  selectedKeys.value
    .map((key) => {
      const data = findData(key)
      return data ? readLabel(data) : ''
    })
    .filter((label) => label.length > 0)
    .join('，'),
)

const isPlaceholderVisible = computed(() => displayText.value.length === 0)

/** EP：multiple 隐含 show-checkbox */
const effectiveShowCheckbox = computed(() => props.showCheckbox || props.multiple)

/** EP：check-strictly 打开时行点击不展开 */
const rowClickExpands = computed(() => !props.checkStrictly && props.expandOnClickNode)

/** EP：已展开键 = 用户值 ∪ 已选值的父链 */
const mergedExpandedKeys = computed<BzTreeKey[]>(() => {
  const keys = new Set<BzTreeKey>(props.defaultExpandedKeys ?? [])
  for (const key of selectedKeys.value) {
    let parent = nodeIndex.value.get(key)?.parentKey
    while (parent !== null && parent !== undefined) {
      if (keys.has(parent)) break
      keys.add(parent)
      parent = nodeIndex.value.get(parent)?.parentKey
    }
  }
  return [...keys]
})

const { style: panelStyle, update: updateFloating } = useBzFloating(triggerRef, panelRef, {
  placement: 'bottom',
  open,
})

function findData(key: BzTreeKey): BzTreeData | null {
  const stack: BzTreeData[] = [...props.data]
  while (stack.length > 0) {
    const node = stack.pop()!
    if (readKey(node) === key) return node
    stack.push(...childrenOf(node))
  }
  return null
}

/** EP getChildCheckedKeys：非严格单选取子树下第一个可用叶子 */
function firstEnabledLeaf(data: BzTreeData): BzTreeKey | null {
  const kids = childrenOf(data)
  if (kids.length === 0) return isNodeDisabled(data) ? null : readKey(data)
  for (const kid of kids) {
    const found = firstEnabledLeaf(kid)
    if (found !== null) return found
  }
  return null
}

function emitValue(next: BzTreeKey | BzTreeKey[] | null): void {
  emit('update:modelValue', next)
  emit('change', next)
}

/** 受控同步：BzTree 自持勾选态，modelValue 变化后把键集回灌（非严格模式由 BzTree 级联出半态） */
function syncCheckedKeys(): void {
  if (!open.value || !effectiveShowCheckbox.value) return
  treeRef.value?.setCheckedKeys(selectedKeys.value)
}

function toggleOpen(): void {
  if (effectiveDisabled.value) return
  open.value = !open.value
  if (open.value) {
    void nextTick(() => {
      updateFloating()
      syncCheckedKeys()
    })
  }
}

function closePanel(): void {
  open.value = false
}

function closeAndRestoreFocus(): void {
  closePanel()
  triggerRef.value?.focus()
}

/** EP onNodeClick：复选框态下值由 @check 决定；否则仅 check-strictly 或叶子可入值，其余交给行点击展开 */
function onNodeClick(data: BzTreeData): void {
  if (effectiveShowCheckbox.value) return
  const key = readKey(data)
  const entry = nodeIndex.value.get(key)
  if (!entry) return
  if (props.checkStrictly || entry.isLeaf) {
    emitValue(key)
    closePanel()
  }
}

/** EP onCheck：strict 取全量键；非严格 multiple 只留叶子；非严格单选取第一个可用叶子并可取消 */
function onCheck(data: BzTreeData, info: BzTreeCheckInfo): void {
  const key = readKey(data)
  if (props.checkStrictly) {
    emitValue(props.multiple ? [...info.checkedKeys] : info.checkedKeys.includes(key) ? key : null)
    return
  }
  if (props.multiple) {
    emitValue(info.checkedKeys.filter((item) => nodeIndex.value.get(item)?.isLeaf === true))
    return
  }
  const leaf = firstEnabledLeaf(data)
  // 取消判定取自勾选后的树态而非 modelValue：未受控（父组件不回写）时同样能正确收敛
  const nowChecked = leaf !== null && info.checkedKeys.includes(leaf)
  emitValue(nowChecked ? leaf : null)
}

function clearSelection(event: MouseEvent): void {
  event.stopPropagation()
  if (effectiveDisabled.value) return
  emitValue(props.multiple ? [] : null)
}

/** 面板键盘归 BzTree（tabindex=0 + aria-activedescendant）；壳只补它没有的 Esc 与「方向键打开」 */
function onTriggerKeydown(event: KeyboardEvent): void {
  if (effectiveDisabled.value) return
  if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
    event.preventDefault()
    if (!open.value) {
      toggleOpen()
      void nextTick(() => treeRef.value?.$el.focus())
    }
    return
  }
  if (event.key === 'Enter' || event.key === ' ') {
    if (!open.value) {
      event.preventDefault()
      toggleOpen()
      void nextTick(() => treeRef.value?.$el.focus())
    }
    return
  }
  if (event.key === 'Escape' && open.value) {
    event.preventDefault()
    closeAndRestoreFocus()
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

watch([() => props.modelValue, () => props.data], () => {
  void nextTick(() => syncCheckedKeys())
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
      <div
        v-if="open"
        :id="panelId"
        ref="panelRef"
        class="bz-tree-select__panel"
        :style="panelStyle"
        @keydown.esc="closeAndRestoreFocus"
      >
        <BzTree
          ref="treeRef"
          :data="data"
          :fields="treeFields"
          :node-key="valueField"
          :show-checkbox="effectiveShowCheckbox"
          :check-strictly="checkStrictly"
          :default-expand-all="defaultExpandAll"
          :default-expanded-keys="mergedExpandedKeys"
          :expand-on-click-node="rowClickExpands"
          :accordion="accordion"
          :lazy="lazy"
          :load="load"
          :highlight-current="!multiple"
          :current-node-key="multiple ? null : (selectedKeys[0] ?? null)"
          :empty-text="emptyText"
          :aria-label="ariaLabel ?? placeholder"
          @node-click="onNodeClick"
          @check="onCheck"
        />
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
</style>
