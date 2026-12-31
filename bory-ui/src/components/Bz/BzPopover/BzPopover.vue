<!--
  BzPopover · T-15 / S2-7
  · 非模态浮层：不做焦点陷阱、不做滚动锁（那是 BzDialog 的职责）
  · 单一职责：只负责「开合 + 定位 + 关闭条件」，内容全部来自插槽
-->
<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, useAttrs, watch } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import { useBzFloating } from '../_internal/floating.ts'
import { nextBzId } from '../_internal/id.ts'
import type { BzPopoverProps, BzPopoverEmits } from './BzPopover.types.ts'

defineOptions({ name: 'BzPopover', inheritAttrs: false })

const props = withDefaults(defineProps<BzPopoverProps>(), {
  modelValue: undefined,
  placement: 'bottom',
  trigger: 'click',
  offset: 6,
  disabled: false,
  ariaLabel: undefined,
})

const emit = defineEmits<BzPopoverEmits>()

const attrs = useAttrs()
const rootRef = ref<HTMLElement | null>(null)
const triggerRef = ref<HTMLElement | null>(null)
const panelRef = ref<HTMLElement | null>(null)
const innerOpen = ref(false)

const panelId = nextBzId('bz-popover-panel')
const isControlled = computed(() => props.modelValue !== undefined)
const isOpen = computed(() => (isControlled.value ? Boolean(props.modelValue) : innerOpen.value))
const placement = computed(() => props.placement)

const { style: floatingStyle, update: updateFloating } = useBzFloating(triggerRef, panelRef, {
  placement,
  offset: props.offset,
  open: isOpen,
})

function setOpen(next: boolean): void {
  if (props.disabled) return
  if (next === isOpen.value) return
  if (!isControlled.value) innerOpen.value = next
  emit('update:modelValue', next)
  if (next) emit('open')
  else emit('close')
  if (next) void nextTick(() => updateFloating())
}

function toggle(): void {
  setOpen(!isOpen.value)
}

function onTriggerClick(): void {
  if (props.trigger !== 'click') return
  toggle()
}

function onTriggerEnter(): void {
  if (props.trigger === 'hover') setOpen(true)
}

function onTriggerLeave(): void {
  if (props.trigger === 'hover') setOpen(false)
}

function onTriggerFocus(): void {
  if (props.trigger === 'focus') setOpen(true)
}

function onTriggerBlur(event: FocusEvent): void {
  if (props.trigger !== 'focus') return
  const next = event.relatedTarget as Node | null
  if (next && panelRef.value?.contains(next)) return
  setOpen(false)
}

function onTriggerKeydown(event: KeyboardEvent): void {
  if (event.key === 'Enter' || event.key === ' ' || event.key === 'ArrowDown') {
    if (props.trigger !== 'click') return
    event.preventDefault()
    if (!isOpen.value) setOpen(true)
  }
  if (event.key === 'Escape' && isOpen.value) {
    event.preventDefault()
    setOpen(false)
  }
}

function isInside(node: Node | null): boolean {
  if (!node) return false
  if (panelRef.value?.contains(node)) return true
  return Boolean(triggerRef.value?.contains(node))
}

function onDocumentPointerDown(event: PointerEvent): void {
  const target = event.target as Node | null
  if (isInside(target)) return
  setOpen(false)
}

function onDocumentKeydown(event: KeyboardEvent): void {
  if (event.key !== 'Escape' || !isOpen.value) return
  setOpen(false)
  const focusable = (triggerRef.value as unknown as HTMLElement | null)?.querySelector(
    'button, a[href], [tabindex]',
  ) as HTMLElement | null
  focusable?.focus()
}

function bindDocument(): void {
  if (typeof document === 'undefined') return
  document.addEventListener('pointerdown', onDocumentPointerDown, true)
  document.addEventListener('keydown', onDocumentKeydown)
}

function unbindDocument(): void {
  if (typeof document === 'undefined') return
  document.removeEventListener('pointerdown', onDocumentPointerDown, true)
  document.removeEventListener('keydown', onDocumentKeydown)
}

watch(isOpen, (isPanelOpen: boolean) => (isPanelOpen ? bindDocument() : unbindDocument()), { immediate: true })
onBeforeUnmount(unbindDocument)

// BZ-R02：挂载即上报（host 取本组件根，局部密度容器不被误报为「未初始化」）
onMounted(() => {
  reportBzDiagnostics({ host: rootRef.value })
})
</script>

<template>
  <span ref="rootRef" class="bz-popover" v-bind="attrs">
    <span
      ref="triggerRef"
      class="bz-popover__trigger"
      :aria-expanded="isOpen"
      aria-haspopup="dialog"
      :aria-controls="panelId"
      @click="onTriggerClick"
      @mouseenter="onTriggerEnter"
      @mouseleave="onTriggerLeave"
      @focusin="onTriggerFocus"
      @focusout="onTriggerBlur"
      @keydown="onTriggerKeydown"
    >
      <slot name="reference" />
    </span>
    <Teleport to="body">
      <div
        v-if="isOpen"
        :id="panelId"
        ref="panelRef"
        class="bz-popover__panel"
        role="dialog"
        :aria-label="ariaLabel"
        :style="floatingStyle"
      >
        <slot />
      </div>
    </Teleport>
  </span>
</template>

<style scoped>
.bz-popover {
  display: inline-flex;
  font-family: var(--bz-font-family-sans);
}

.bz-popover__trigger {
  display: inline-flex;
  align-items: center;
  border-radius: var(--bz-radius-control);
  outline: none;
}

.bz-popover__trigger:focus-within {
  box-shadow: 0 0 0 var(--bz-comp-focus-ring-width) var(--bz-comp-focus-border-color);
}

.bz-popover__panel {
  box-sizing: border-box;
  max-width: var(--bz-comp-tooltip-max-width);
  padding: var(--bz-space-gap-tight);
  border: var(--bz-border-width) solid var(--bz-comp-input-border);
  border-radius: var(--bz-comp-popper-radius);
  background: var(--bz-comp-panel-bg);
  color: var(--bz-comp-input-text);
  box-shadow: var(--bz-comp-panel-elevation);
  font-family: var(--bz-font-family-sans);
  font-size: var(--bz-comp-control-font-size);
  line-height: var(--bz-line-height-tight);
}
</style>
