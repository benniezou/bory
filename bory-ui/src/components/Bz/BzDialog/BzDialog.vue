<!--
  BzDialog · BZ 基础组件（权威 API：EP-10-02B-00 §5）
  · 单一职责模态基础设施：不内置按钮/表单/业务确认
  · 受控可见性：modelValue 为唯一显示来源，用户关闭只 emit update:modelValue(false)
  · 打开/关闭时序、焦点管理、滚动锁、顶层栈见 EP-10-02B-00 §5
-->
<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, ref, useAttrs, useSlots, watch } from 'vue'
import { reportBzDiagnosticOnce, reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import { captureBzAppearanceAttributes, type BzAppearanceAttributes } from '../_internal/context.ts'
import { nextBzId } from '../_internal/id.ts'
import {
  getBzDialogDepth,
  getBzDialogOrder,
  nextBzDialogId,
  popBzDialog,
  pushBzDialog,
  updateBzDialogEscapePolicy,
} from './dialog-stack.ts'
import { registerDialogRoot, unregisterDialogRoot } from './inert-guard.ts'
import { focusFirstInContainer } from './focus-trap.ts'
import type { BzDialogCloseReason, BzDialogProps, BzDialogUserCloseReason, BzDialogEmits } from './BzDialog.types.ts'

defineOptions({ name: 'BzDialog', inheritAttrs: false })

const props = withDefaults(defineProps<BzDialogProps>(), {
  title: undefined,
  size: 'md',
  closeOnMask: true,
  closeOnEsc: true,
  showClose: true,
  destroyOnClose: false,
  beforeClose: undefined,
})

const emit = defineEmits<BzDialogEmits>()

const attrs = useAttrs()
const slots = useSlots()
const rootRef = ref<HTMLElement | null>(null)
const panelRef = ref<HTMLElement | null>(null)

const dialogId = nextBzDialogId()
const titleId = nextBzId('bz-dialog-title')

const layerMounted = ref(false)
const layerVisible = ref(false)
const depth = ref(0)
const order = ref(0)
const appearanceAttrs = ref<BzAppearanceAttributes>({})

const hasTitle = computed(() => typeof props.title === 'string' && props.title.length > 0)
const hasHeaderSlot = computed(() => Boolean(slots.header))
const hasHeader = computed(() => hasTitle.value || hasHeaderSlot.value)
const renderHeader = computed(() => hasHeader.value || props.showClose)
const hasFooter = computed(() => Boolean(slots.footer))

const layerStyle = computed(() => ({
  zIndex: `calc(var(--bz-comp-overlay-z) + var(--bz-comp-overlay-z-step) * ${order.value})`,
}))
const panelClasses = computed(() => [`bz-dialog--${props.size}`, attrs.class])
const panelStyle = computed(() => attrs.style)
const resolvedLabelledBy = computed(() => {
  if (hasHeader.value) return titleId
  const attrLabelledBy = attrs['aria-labelledby']
  return typeof attrLabelledBy === 'string' && attrLabelledBy.length > 0 ? attrLabelledBy : undefined
})
const panelAttrs = computed<Record<string, unknown>>(() => {
  const out: Record<string, unknown> = {}
  for (const [key, value] of Object.entries(attrs)) {
    if (
      key === 'class' ||
      key === 'style' ||
      key === 'aria-labelledby' ||
      key === 'role' ||
      key === 'aria-modal' ||
      key === 'tabindex'
    ) {
      continue
    }
    out[key] = value
  }
  if (resolvedLabelledBy.value) out['aria-labelledby'] = resolvedLabelledBy.value
  return out
})

interface DialogCycle {
  opened: boolean
  closeRequested: boolean
  closeEmitted: boolean
  closedEmitted: boolean
  leaving: boolean
  cleaned: boolean
}

const LEAVE_FALLBACK_MS = 500

let activeCycle: DialogCycle | null = null
let leaveCycle: DialogCycle | null = null
let leaveToken = 0
let beforeCloseToken = 0
let pendingConfirm = false
let leaveFallbackTimer: ReturnType<typeof setTimeout> | null = null
let restoreTarget: HTMLElement | null = null
let unmounting = false
let warnedMissingLabel = false

// mask 精确判定：pointerdown 与 pointerup 都发生在 mask 才算点击遮罩
let maskPointerDown = false
let maskPointerUpTarget: EventTarget | null = null
let maskPointerTracking = false

function clearLeaveFallback(): void {
  if (leaveFallbackTimer !== null) {
    clearTimeout(leaveFallbackTimer)
    leaveFallbackTimer = null
  }
}

function scheduleLeaveFallback(cycle: DialogCycle): void {
  clearLeaveFallback()
  leaveFallbackTimer = setTimeout(() => {
    leaveFallbackTimer = null
    if (activeCycle !== cycle || !cycle.leaving || cycle.cleaned) return
    finishClose(cycle)
  }, LEAVE_FALLBACK_MS)
}

function warnMissingAccessibleName(): void {
  if (!import.meta.env.DEV || warnedMissingLabel) return
  if (hasHeader.value) return
  const ariaLabel = attrs['aria-label']
  const ariaLabelledby = attrs['aria-labelledby']
  if (
    (typeof ariaLabel === 'string' && ariaLabel.trim().length > 0) ||
    (typeof ariaLabelledby === 'string' && ariaLabelledby.trim().length > 0)
  ) {
    return
  }
  warnedMissingLabel = true
  console.warn('[BZ] BzDialog 缺少可访问名称：请提供 title / header slot 或 aria-label / aria-labelledby')
}

function handleOpen(cycle: DialogCycle): void {
  beforeCloseToken += 1
  pendingConfirm = false
  leaveToken += 1
  leaveCycle = null
  clearLeaveFallback()

  layerMounted.value = true
  layerVisible.value = true
  depth.value = 0
  order.value = 0

  const active = typeof document !== 'undefined' ? document.activeElement : null
  restoreTarget = active instanceof HTMLElement ? active : null
  appearanceAttrs.value = captureBzAppearanceAttributes(restoreTarget)

  void nextTick().then(() => {
    if (unmounting || activeCycle !== cycle || !props.modelValue) return
    const root = rootRef.value
    const panel = panelRef.value
    if (!root || !panel) return

    registerDialogRoot(dialogId, root)
    depth.value = pushBzDialog(dialogId, {
      closeOnEsc: props.closeOnEsc,
      onRequestClose: (reason) => {
        if (reason === 'escape') requestClose('escape')
      },
      restoreTarget,
      panel,
    })
    order.value = getBzDialogOrder(dialogId)
    reportBzDiagnostics({ host: root })
    warnMissingAccessibleName()
    focusFirstInContainer(panel)
    if (!cycle.opened) {
      cycle.opened = true
      emit('open')
    }
  })
}

function completeUserClose(cycle: DialogCycle, reason: BzDialogUserCloseReason): void {
  if (activeCycle !== cycle || cycle.cleaned || cycle.leaving || cycle.closeRequested) return
  if (!props.modelValue) return
  cycle.closeRequested = true
  beforeCloseToken += 1
  pendingConfirm = false
  emit('update:modelValue', false)
  if (!cycle.closeEmitted) {
    cycle.closeEmitted = true
    emit('close', reason)
  }
}

function handleBeforeCloseFailure(reason: BzDialogUserCloseReason): void {
  reportBzDiagnosticOnce(
    'before-close-error',
    `[BZ] beforeClose(${reason}) 抛出异常或 reject，已按拒绝关闭处理`,
  )
}

function requestClose(reason: BzDialogUserCloseReason): void {
  if (reason === 'close-button' && !props.showClose) return
  if (reason === 'mask' && !props.closeOnMask) return
  if (reason === 'escape' && !props.closeOnEsc) return
  const cycle = activeCycle
  if (!cycle || cycle.cleaned || cycle.leaving || cycle.closeRequested || !props.modelValue) return
  if (pendingConfirm) return

  if (!props.beforeClose) {
    completeUserClose(cycle, reason)
    return
  }

  let result: boolean | void | Promise<boolean | void>
  try {
    result = props.beforeClose(reason)
  } catch {
    handleBeforeCloseFailure(reason)
    return
  }

  const isThenable =
    result !== null &&
    (typeof result === 'object' || typeof result === 'function') &&
    typeof (result as PromiseLike<boolean | void>).then === 'function'

  if (!isThenable) {
    if (result === false) return
    completeUserClose(cycle, reason)
    return
  }

  const token = ++beforeCloseToken
  pendingConfirm = true
  Promise.resolve(result).then(
    (resolved) => {
      if (token !== beforeCloseToken || activeCycle !== cycle || cycle.cleaned || cycle.leaving) return
      pendingConfirm = false
      if (resolved === false) return
      completeUserClose(cycle, reason)
    },
    () => {
      if (token !== beforeCloseToken || activeCycle !== cycle || cycle.cleaned) return
      pendingConfirm = false
      handleBeforeCloseFailure(reason)
    },
  )
}

function beginLeave(cycle: DialogCycle): void {
  if (cycle.cleaned || cycle.leaving) return
  cycle.leaving = true
  leaveCycle = cycle
  const token = ++leaveToken
  if (props.destroyOnClose) {
    layerMounted.value = false
  } else {
    layerVisible.value = false
  }
  scheduleLeaveFallback(cycle)
  // token 保留在闭包里，便于后续诊断/防陈旧判断
  void token
}

function finishClose(cycle: DialogCycle): void {
  if (cycle.cleaned) return
  cycle.cleaned = true
  if (leaveCycle === cycle) leaveCycle = null
  leaveToken += 1
  clearLeaveFallback()

  if (props.destroyOnClose) {
    layerVisible.value = false
    layerMounted.value = false
  } else {
    layerVisible.value = false
  }

  unregisterDialogRoot(dialogId)
  popBzDialog(dialogId, { restoreFocus: true })
  depth.value = getBzDialogDepth(dialogId)
  order.value = getBzDialogOrder(dialogId)
  if (activeCycle === cycle) activeCycle = null

  if (!cycle.closedEmitted) {
    cycle.closedEmitted = true
    emit('closed')
  }
}

function handleAfterLeave(): void {
  const cycle = leaveCycle
  if (!cycle || activeCycle !== cycle || !cycle.leaving) return
  finishClose(cycle)
}

function handleLeaveCancelled(): void {
  if (props.modelValue && activeCycle && activeCycle.leaving) {
    activeCycle.leaving = false
    leaveCycle = null
    leaveToken += 1
    clearLeaveFallback()
  }
}

function handleProgrammaticClose(): void {
  const cycle = activeCycle
  if (!cycle || cycle.cleaned || cycle.leaving) return
  beforeCloseToken += 1
  pendingConfirm = false
  if (!cycle.closeEmitted) {
    cycle.closeEmitted = true
    emit('close', 'programmatic')
  }
  beginLeave(cycle)
}

function detachMaskPointerTracking(): void {
  if (!maskPointerTracking || typeof document === 'undefined') return
  document.removeEventListener('pointerup', handleDocumentPointerUp, true)
  document.removeEventListener('pointercancel', handleDocumentPointerCancel, true)
  maskPointerTracking = false
}

function handleMaskPointerDown(event: Event): void {
  if (!props.closeOnMask) return
  if (event.target !== event.currentTarget) return
  maskPointerDown = true
  maskPointerUpTarget = null
  if (!maskPointerTracking && typeof document !== 'undefined') {
    document.addEventListener('pointerup', handleDocumentPointerUp, true)
    document.addEventListener('pointercancel', handleDocumentPointerCancel, true)
    maskPointerTracking = true
  }
}

function handleDocumentPointerUp(event: Event): void {
  maskPointerUpTarget = event.target
  detachMaskPointerTracking()
}

function handleDocumentPointerCancel(): void {
  maskPointerDown = false
  maskPointerUpTarget = null
  detachMaskPointerTracking()
}

function handleMaskClick(event: MouseEvent): void {
  const clickedOnMask = event.target === event.currentTarget
  const startedOnMask = maskPointerDown
  const pointerUpTarget = maskPointerUpTarget
  maskPointerDown = false
  maskPointerUpTarget = null
  detachMaskPointerTracking()
  if (!clickedOnMask || !startedOnMask) return
  if (pointerUpTarget && pointerUpTarget !== event.currentTarget) return
  if (!props.closeOnMask) return
  requestClose('mask')
}

function handleCloseButtonClick(): void {
  requestClose('close-button')
}

watch(
  () => props.modelValue,
  (open: boolean) => {
    if (open) {
      const cycle: DialogCycle = {
        opened: false,
        closeRequested: false,
        closeEmitted: false,
        closedEmitted: false,
        leaving: false,
        cleaned: false,
      }
      activeCycle = cycle
      handleOpen(cycle)
    } else {
      handleProgrammaticClose()
    }
  },
  { immediate: true },
)

watch(
  () => props.closeOnEsc,
  (value: boolean) => updateBzDialogEscapePolicy(dialogId, value),
)

onBeforeUnmount(() => {
  unmounting = true
  beforeCloseToken += 1
  pendingConfirm = false
  leaveToken += 1
  leaveCycle = null
  clearLeaveFallback()
  detachMaskPointerTracking()
  maskPointerDown = false
  maskPointerUpTarget = null
  if (activeCycle) {
    activeCycle.cleaned = true
    activeCycle = null
  }
  if (typeof document === 'undefined') return
  unregisterDialogRoot(dialogId)
  popBzDialog(dialogId, { restoreFocus: false })
  depth.value = 0
  order.value = 0
})
</script>

<template>
  <Teleport to="body">
    <Transition name="bz-dialog" @after-leave="handleAfterLeave" @leave-cancelled="handleLeaveCancelled">
      <div
        v-if="layerMounted"
        v-show="layerVisible"
        ref="rootRef"
        class="bz-root bz-dialog-layer"
        data-bz-dialog-root
        :data-bz-dialog-depth="depth"
        :data-bz-dialog-order="order"
        v-bind="appearanceAttrs"
        :style="layerStyle"
      >
        <div
          class="bz-dialog-mask"
          @pointerdown="handleMaskPointerDown"
          @click="handleMaskClick"
        >
          <div
            ref="panelRef"
            class="bz-dialog"
            :class="panelClasses"
            role="dialog"
            aria-modal="true"
            tabindex="-1"
            v-bind="panelAttrs"
            :style="panelStyle"
          >
            <header v-if="renderHeader" class="bz-dialog__header">
              <div v-if="hasHeader" :id="titleId" class="bz-dialog__title">
                <slot name="header">{{ title }}</slot>
              </div>
              <button
                v-if="showClose"
                type="button"
                class="bz-dialog__close"
                aria-label="关闭对话框"
                @click="handleCloseButtonClick"
              >
                <svg
                  viewBox="0 0 16 16"
                  fill="none"
                  stroke="currentColor"
                  stroke-width="1.5"
                  stroke-linecap="round"
                  aria-hidden="true"
                >
                  <path d="M4 4l8 8M12 4l-8 8" />
                </svg>
              </button>
            </header>
            <div class="bz-dialog__body">
              <slot />
            </div>
            <footer v-if="hasFooter" class="bz-dialog__footer">
              <slot name="footer" />
            </footer>
          </div>
        </div>
      </div>
    </Transition>
  </Teleport>
</template>

<style scoped>
.bz-dialog-layer {
  position: fixed;
  inset: 0;
  z-index: var(--bz-comp-overlay-z);
  display: flex;
  align-items: center;
  justify-content: center;
}

.bz-dialog-mask {
  position: absolute;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  overflow: auto;
  background: var(--bz-comp-mask-color);
}

.bz-dialog {
  position: relative;
  display: flex;
  flex-direction: column;
  box-sizing: border-box;
  max-width: var(--bz-comp-dialog-max-width);
  max-height: calc(100vh - var(--bz-comp-dialog-viewport-gutter) * 2);
  background: var(--bz-comp-dialog-bg);
  color: var(--bz-comp-panel-text);
  border: var(--bz-border-width) solid var(--bz-color-border-default);
  border-radius: var(--bz-comp-overlay-radius);
  box-shadow: var(--bz-comp-panel-elevation);
  font-family: var(--bz-font-family-sans);
  font-size: var(--bz-font-size-base);
  outline: none;
}

.bz-dialog--sm {
  width: var(--bz-comp-dialog-width-sm);
}

.bz-dialog--md {
  width: var(--bz-comp-dialog-width-md);
}

.bz-dialog--lg {
  width: var(--bz-comp-dialog-width-lg);
}

.bz-dialog:focus-visible {
  box-shadow: var(--bz-comp-panel-elevation), 0 0 0 var(--bz-comp-focus-ring-width) var(--bz-comp-focus-border-color);
}

.bz-dialog__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex: 0 0 auto;
  gap: var(--bz-comp-panel-header-gap);
  padding: var(--bz-comp-panel-padding);
  border-bottom: var(--bz-border-width) solid var(--bz-color-border-default);
}

.bz-dialog__title {
  flex: 1 1 auto;
  min-width: 0;
  font-size: var(--bz-font-size-lg);
  font-weight: 600;
  line-height: var(--bz-line-height-tight);
}

.bz-dialog__close {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 auto;
  width: var(--bz-comp-dialog-close-size);
  height: var(--bz-comp-dialog-close-size);
  margin-left: auto;
  padding: 0;
  border: 0;
  border-radius: var(--bz-radius-pill);
  background: transparent;
  color: var(--bz-color-text-tertiary);
  line-height: 1;
  cursor: pointer;
}

.bz-dialog__close svg {
  display: block;
  width: 100%;
  height: 100%;
}

.bz-dialog__close:hover {
  background: var(--bz-color-surface-hover);
  color: var(--bz-color-text-primary);
}

.bz-dialog__close:focus-visible {
  outline: var(--bz-comp-focus-ring-width) solid var(--bz-comp-focus-border-color);
  outline-offset: var(--bz-comp-focus-ring-offset);
}

.bz-dialog__body {
  flex: 1 1 auto;
  min-height: 0;
  overflow: auto;
  padding: var(--bz-comp-panel-padding);
}

.bz-dialog__footer {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  flex: 0 0 auto;
  gap: var(--bz-comp-panel-footer-gap);
  padding: var(--bz-comp-panel-padding);
  border-top: var(--bz-border-width) solid var(--bz-color-border-default);
}

.bz-dialog-enter-active,
.bz-dialog-leave-active {
  transition: opacity var(--bz-duration-fast) ease;
}

.bz-dialog-enter-active .bz-dialog,
.bz-dialog-leave-active .bz-dialog {
  transition:
    transform var(--bz-duration-fast) ease,
    opacity var(--bz-duration-fast) ease;
}

.bz-dialog-enter-from,
.bz-dialog-leave-to {
  opacity: 0;
}

.bz-dialog-enter-from .bz-dialog,
.bz-dialog-leave-to .bz-dialog {
  transform: translateY(var(--bz-space-inline-sm));
}

@media (prefers-reduced-motion: reduce) {
  .bz-dialog-enter-active,
  .bz-dialog-leave-active,
  .bz-dialog-enter-active .bz-dialog,
  .bz-dialog-leave-active .bz-dialog {
    transition: none;
  }
}
</style>
