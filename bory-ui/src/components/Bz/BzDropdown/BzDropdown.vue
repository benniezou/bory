<!--
  BzDropdown · el-dropdown 替代（普查证据见 BZ-COMP/tree-dropdown.md）
  · 浮层复用 _internal/floating（fixed + flip/shift，z 走 --bz-z-popover 语义，无数字 z-index）
  · Teleport 面板按 BzSelect 先例回放 data-bz-density/-theme 外观属性
  · 菜单项为 options 数据驱动（BzRadioGroup options 先例）；#dropdown 插槽保留 EP 逃生门
  · 键盘：Enter/Space/ArrowDown 打开并聚焦首项，↑↓/Home/End roving（跳过 disabled），
    Enter 选中，Escape 关闭并归还焦点；外部 mousedown 关闭
-->
<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, useAttrs, useSlots, watch, type Ref } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import { captureBzAppearanceAttributes, type BzAppearanceAttributes } from '../_internal/context.ts'
import { useBzFloating } from '../_internal/floating.ts'
import { nextBzId } from '../_internal/id.ts'
import BzButton from '../BzButton/BzButton.vue'
import type {
  BzDropdownEmits,
  BzDropdownOption,
  BzDropdownProps,
} from './BzDropdown.types.ts'

defineOptions({ name: 'BzDropdown', inheritAttrs: false })

const props = withDefaults(defineProps<BzDropdownProps>(), {
  options: undefined,
  trigger: 'click',
  placement: 'bottom',
  offset: undefined,
  hideOnClick: true,
  disabled: false,
  splitButton: false,
  splitButtonDisabled: false,
  ariaLabel: undefined,
  matchTriggerWidth: true,
})

const emit = defineEmits<BzDropdownEmits>()

const attrs = useAttrs()
const slots = useSlots()
const rootRef = ref<HTMLElement | null>(null)
const triggerRef = ref<HTMLElement | null>(null)
const caretRef = ref<InstanceType<typeof BzButton> | null>(null)
const panelRef = ref<HTMLElement | null>(null)
const open = ref(false)
const appearanceAttrs = ref<BzAppearanceAttributes>({})
const panelId = nextBzId('bz-dropdown-panel')

const anchorEl = computed<HTMLElement | null>(() => {
  if (props.splitButton) {
    const el = caretRef.value?.$el
    return el instanceof HTMLElement ? el : null
  }
  return triggerRef.value
})
const anchorRef = ref<HTMLElement | null>(null)
watch(
  [anchorEl, open],
  () => {
    anchorRef.value = anchorEl.value
  },
  { immediate: true },
)

const floatingPlacement = computed(() => props.placement)
const { style: floatingStyle, update: updateFloating } = useBzFloating(
  anchorRef as Ref<HTMLElement | null>,
  panelRef,
  { placement: floatingPlacement, offset: props.offset, open },
)

const panelStyle = computed(() => {
  const base: Record<string, string> = { ...floatingStyle.value }
  if (props.matchTriggerWidth && anchorRef.value) {
    const width = anchorRef.value.getBoundingClientRect().width
    if (width > 0) base.minWidth = `${Math.round(width)}px`
  }
  return base
})

const menuItems = computed<BzDropdownOption[]>(() => (props.options ? [...props.options] : []))

function setOpen(on: boolean, refocus = false): void {
  if (open.value === on) return
  if (on && props.disabled) return
  open.value = on
  if (on) {
    appearanceAttrs.value = captureBzAppearanceAttributes(rootRef.value)
    void nextTickPaint(() => updateFloating())
  } else if (refocus) {
    anchorRef.value?.focus()
  }
  emit('visible-change', on)
}

/** 面板渲染后再定位（jsdom / 浏览器一致的时序） */
function nextTickPaint(fn: () => void): void {
  queueMicrotask(() => {
    fn()
    queueMicrotask(fn)
  })
}

function toggle(): void {
  setOpen(!open.value)
}

function enabledItemEls(): HTMLElement[] {  const panel = panelRef.value
  if (!panel) return []
  return Array.from(
    panel.querySelectorAll<HTMLElement>('.bz-dropdown__item:not(.bz-dropdown__item--disabled)'),
  )
}

function focusItem(index: number): void {
  const items = enabledItemEls()
  if (items.length === 0) return
  const clamped = Math.min(Math.max(index, 0), items.length - 1)
  items[clamped]?.focus()
}

function onTriggerClick(): void {
  if (props.trigger !== 'click') return
  toggle()
}

function onTriggerKeydown(event: KeyboardEvent): void {
  if (props.disabled) return
  if (event.key === 'Enter' || event.key === ' ' || event.key === 'ArrowDown') {
    event.preventDefault()
    setOpen(true)
    queueMicrotask(() => focusItem(0))
  }
}

function onMainClick(event: MouseEvent): void {
  if (props.disabled || props.splitButtonDisabled) return
  emit('click', event)
}

function onItemKeydown(event: KeyboardEvent): void {
  if (event.key === 'Tab') {
    setOpen(false)
    return
  }
  if (event.key === 'Escape') {
    event.preventDefault()
    setOpen(false, true)
    return
  }
  const items = enabledItemEls()
  const index = items.indexOf(document.activeElement as HTMLElement)
  switch (event.key) {
    case 'ArrowDown':
      event.preventDefault()
      focusItem(index < 0 ? 0 : index + 1)
      break
    case 'ArrowUp':
      event.preventDefault()
      focusItem(index < 0 ? items.length - 1 : index - 1)
      break
    case 'Home':
      event.preventDefault()
      focusItem(0)
      break
    case 'End':
      event.preventDefault()
      focusItem(items.length - 1)
      break
    case 'Enter':
      event.preventDefault()
      if (index >= 0) items[index].click()
      break
    default:
      break
  }
}

function selectItem(option: BzDropdownOption): void {
  if (option.disabled || props.disabled) return
  emit('command', option.command)
  if (props.hideOnClick) setOpen(false)
}

function onDocumentMousedown(event: MouseEvent): void {
  if (!open.value) return
  const target = event.target as Node | null
  if (!target) return
  if (rootRef.value?.contains(target) || panelRef.value?.contains(target)) return
  setOpen(false)
}

watch(open, (on) => {
  if (typeof document === 'undefined') return
  if (on) document.addEventListener('mousedown', onDocumentMousedown, true)
  else document.removeEventListener('mousedown', onDocumentMousedown, true)
})

function onRootMouseenter(): void {
  if (props.trigger !== 'hover') return
  setOpen(true)
}

function onRootMouseleave(): void {
  if (props.trigger !== 'hover') return
  setOpen(false)
}

onMounted(() => {
  reportBzDiagnostics({ host: rootRef.value })
})

onBeforeUnmount(() => {
  if (typeof document !== 'undefined') {
    document.removeEventListener('mousedown', onDocumentMousedown, true)
  }
})
</script>

<template>
  <div
    ref="rootRef"
    class="bz-dropdown"
    v-bind="attrs"
    @mouseenter="onRootMouseenter"
    @mouseleave="onRootMouseleave"
  >
    <template v-if="splitButton">
      <span class="bz-dropdown__split">
        <BzButton
          class="bz-dropdown__split-main"
          :disabled="disabled || splitButtonDisabled"
          @click="onMainClick"
        >
          <slot />
        </BzButton>
        <BzButton
          ref="caretRef"
          class="bz-dropdown__split-caret"
          icon-only
          :aria-label="ariaLabel ?? '打开操作菜单'"
          :aria-haspopup="'menu'"
          :aria-expanded="open ? 'true' : 'false'"
          :aria-controls="open ? panelId : undefined"
          :disabled="disabled"
          @click="toggle"
        >
          <template #icon>▾</template>
        </BzButton>
      </span>
    </template>
    <div
      v-else
      ref="triggerRef"
      class="bz-dropdown__trigger"
      :class="{ 'bz-dropdown__trigger--disabled': disabled }"
      role="button"
      :tabindex="disabled ? -1 : 0"
      :aria-haspopup="'menu'"
      :aria-expanded="open ? 'true' : 'false'"
      :aria-controls="open ? panelId : undefined"
      :aria-disabled="disabled ? 'true' : undefined"
      :aria-label="ariaLabel"
      @click="onTriggerClick"
      @keydown="onTriggerKeydown"
    >
      <slot />
    </div>

    <Teleport to="body">
      <div
        v-if="open"
        ref="panelRef"
        :id="panelId"
        class="bz-dropdown__panel"
        :style="panelStyle"
        role="presentation"
        v-bind="appearanceAttrs"
        @keydown="onItemKeydown"
      >
        <slot v-if="slots.dropdown" name="dropdown" />
        <template v-else>
          <div class="bz-dropdown__menu" role="menu">
            <div
              v-for="option in menuItems"
              :key="String(option.command)"
              class="bz-dropdown__item"
              :class="{
                'bz-dropdown__item--disabled': option.disabled,
                'bz-dropdown__item--divided': option.divided,
              }"
              role="menuitem"
              tabindex="-1"
              :data-bz-command="String(option.command)"
              :aria-disabled="option.disabled ? 'true' : undefined"
              @click="selectItem(option)"
            >
              <span v-if="option.icon" class="bz-dropdown__item-icon" aria-hidden="true">{{
                option.icon
              }}</span>
              {{ option.label }}
            </div>
          </div>
          <div v-if="menuItems.length === 0" class="bz-dropdown__empty">暂无操作</div>
        </template>
      </div>
    </Teleport>
  </div>
</template>

<style scoped>
.bz-dropdown {
  position: relative;
  display: inline-flex;
}

.bz-dropdown__trigger {
  display: inline-flex;
  align-items: center;
  gap: var(--bz-comp-control-gap);
  border-radius: var(--bz-radius-control);
  font-family: var(--bz-font-family-sans);
  outline: none;
  cursor: pointer;
}

.bz-dropdown__trigger:focus-visible {
  outline: var(--bz-border-width) solid var(--bz-comp-focus-border-color);
  outline-offset: calc(var(--bz-border-width) * 2);
  box-shadow: 0 0 0 var(--bz-comp-focus-ring-width) var(--bz-comp-focus-ring-color);
}

.bz-dropdown__trigger--disabled {
  opacity: var(--bz-comp-disabled-opacity);
  cursor: var(--bz-comp-disable-cursor);
}

.bz-dropdown__split {
  display: inline-flex;
  align-items: stretch;
}

.bz-dropdown__split-main :deep(.bz-button) {
  border-start-end-radius: 0;
  border-end-end-radius: 0;
}

.bz-dropdown__split-caret :deep(.bz-button) {
  border-start-start-radius: 0;
  border-end-start-radius: 0;
  margin-inline-start: calc(var(--bz-border-width) * -1);
}

.bz-dropdown__panel {
  box-sizing: border-box;
  background: var(--bz-comp-popper-bg);
  border: var(--bz-border-width) solid var(--bz-comp-popper-border);
  border-radius: var(--bz-comp-popper-radius);
  box-shadow: var(--bz-comp-popper-elevation);
  padding: var(--bz-comp-dropdown-panel-padding);
  color: var(--bz-comp-panel-text);
  font-family: var(--bz-font-family-sans);
  font-size: var(--bz-comp-control-font-size);
}

.bz-dropdown__menu {
  display: flex;
  flex-direction: column;
}

.bz-dropdown__item {
  position: relative;
  display: flex;
  align-items: center;
  gap: var(--bz-comp-control-gap);
  box-sizing: border-box;
  min-height: var(--bz-comp-dropdown-item-height);
  padding-inline: var(--bz-comp-dropdown-item-padding-x);
  border-radius: var(--bz-radius-control);
  line-height: var(--bz-line-height-tight);
  white-space: nowrap;
  cursor: pointer;
  outline: none;
}

.bz-dropdown__item:hover {
  background: var(--bz-color-surface-hover);
}

.bz-dropdown__item:focus-visible {
  background: var(--bz-color-surface-hover);
  box-shadow: inset 0 0 0 var(--bz-border-width) var(--bz-comp-focus-border-color);
}

.bz-dropdown__item--divided::before {
  content: '';
  position: absolute;
  inset-inline: 0;
  top: calc(var(--bz-comp-dropdown-panel-padding) * -0.5);
  border-block-start: var(--bz-border-width) solid var(--bz-comp-popper-border);
}

.bz-dropdown__item--disabled {
  opacity: var(--bz-comp-disabled-opacity);
  cursor: var(--bz-comp-disable-cursor);
}

.bz-dropdown__item-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 auto;
  width: var(--bz-comp-icon-size);
  color: var(--bz-color-text-tertiary);
}

.bz-dropdown__empty {
  padding: var(--bz-space-stack-sm) var(--bz-comp-dropdown-item-padding-x);
  color: var(--bz-comp-input-placeholder);
}
</style>
