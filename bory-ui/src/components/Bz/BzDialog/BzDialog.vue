<!--
  BzDialog · BZ 基础组件（真交互：Teleport / 遮罩 / ESC / 焦点捕获与恢复 / 无障碍属性）
  关键设计（回应评审关注的「Teleport 后主题与密度是否继承」）：
    令牌全部声明在 :root（html）上，Teleport 到 body 后仍处于 html 文档流内，
    CSS 自定义属性沿继承链下发，因此面板无需任何「补挂属性」逻辑即可拿到主题与密度。
-->
<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import {
  getBzDialogDepth,
  isTopBzDialog,
  nextBzDialogId,
  popBzDialog,
  pushBzDialog,
} from './dialog-stack.ts'
import type { BzDialogCloseReason, BzDialogProps } from './BzDialog.types.ts'

defineOptions({ name: 'BzDialog', inheritAttrs: false })

const props = withDefaults(defineProps<BzDialogProps>(), {
  modelValue: false,
  title: '',
  width: 520,
  closeOnClickModal: true,
  closeOnPressEscape: true,
  teleported: true,
  to: 'body',
  beforeClose: undefined,
})

const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
  (e: 'open'): void
  (e: 'close', reason: BzDialogCloseReason): void
}>()

const panelRef = ref<HTMLElement | null>(null)
// ID 必须来自模块作用域，否则多层 Dialog 的 titleId 会撞车
const dialogId = nextBzDialogId()
const titleId = `bz-dialog-title-${dialogId}`
/** 栈内深度（决定 z-index；仅栈顶响应 ESC） */
const depth = ref(0)
/**
 * 上下文外观（Scoped Density / 局部主题）：
 * 弹层 Teleport 到 body 后会脱离原来的业务容器，若主题/密度只挂在该容器上，
 * 弹层就会丢样式。因此打开时读取触发点最近的外观容器，把属性**复制到弹层根节点**，
 * 由 [data-bz-density='...'] 的容器无关选择器接管，令牌沿弹层子树下发。
 */
const ctxDensity = ref<string | null>(null)
const ctxTheme = ref<string | null>(null)

function captureAppearanceContext(): void {
  ctxDensity.value = null
  ctxTheme.value = null
  if (typeof document === 'undefined') return
  const active = document.activeElement as HTMLElement | null
  if (!active || typeof active.closest !== 'function') return
  const densityHost = active.closest('[data-bz-density]') as HTMLElement | null
  const themeHost = active.closest('[data-bz-theme]') as HTMLElement | null
  ctxDensity.value = densityHost?.dataset.bzDensity ?? null
  ctxTheme.value = themeHost?.dataset.bzTheme ?? null
}
let restoreTarget: HTMLElement | null = null
let closing = false

const dialogWidth = computed(() => (typeof props.width === 'number' ? `${props.width}px` : props.width))

const FOCUSABLE_SELECTOR = [
  'a[href]',
  'button:not([disabled])',
  'input:not([disabled])',
  'select:not([disabled])',
  'textarea:not([disabled])',
  '[tabindex]:not([tabindex="-1"])',
].join(',')

function focusableItems(): HTMLElement[] {
  const root = panelRef.value
  if (!root) return []
  return Array.from(root.querySelectorAll(FOCUSABLE_SELECTOR)) as HTMLElement[]
}

async function focusFirst(): Promise<void> {
  await nextTick()
  const items = focusableItems()
  if (items.length > 0) {
    items[0].focus()
  } else {
    panelRef.value?.focus()
  }
}

async function requestClose(reason: BzDialogCloseReason): Promise<void> {
  if (closing || !props.modelValue) return
  closing = true
  try {
    if (props.beforeClose) {
      const allowed = await props.beforeClose(reason)
      if (!allowed) return
    }
    emit('update:modelValue', false)
    emit('close', reason)
  } finally {
    closing = false
  }
}

function handleMaskClick(): void {
  if (props.closeOnClickModal) void requestClose('mask')
}

function handleKeydown(event: KeyboardEvent): void {
  if (event.key !== 'Tab') return
  const items = focusableItems()
  if (items.length === 0) {
    event.preventDefault()
    panelRef.value?.focus()
    return
  }
  const first = items[0]
  const last = items[items.length - 1]
  const active = document.activeElement as HTMLElement | null
  if (event.shiftKey) {
    if (active === first || !items.includes(active as HTMLElement)) {
      event.preventDefault()
      last.focus()
    }
    return
  }
  if (active === last || !items.includes(active as HTMLElement)) {
    event.preventDefault()
    first.focus()
  }
}

function handleGlobalKeydown(event: KeyboardEvent): void {
  if (event.key !== 'Escape' || !props.modelValue) return
  if (!props.closeOnPressEscape) return
  // 多层弹层：只有栈顶响应 ESC，其余层必须忽略（否则一次 ESC 会连关多层）
  if (!isTopBzDialog(dialogId)) return
  event.stopImmediatePropagation()
  void requestClose('escape')
}

function restoreFocus(): void {
  const target = restoreTarget
  restoreTarget = null
  if (target && typeof target.focus === 'function' && document.contains(target)) {
    target.focus()
  }
}

watch(
  () => props.modelValue,
  (open: boolean) => {
    if (typeof document === 'undefined') return
    if (open) {
      restoreTarget = (document.activeElement as HTMLElement | null) ?? null
      captureAppearanceContext()
      depth.value = pushBzDialog(dialogId)
      document.addEventListener('keydown', handleGlobalKeydown, true)
      emit('open')
      void focusFirst()
    } else {
      popBzDialog(dialogId)
      depth.value = getBzDialogDepth(dialogId)
      document.removeEventListener('keydown', handleGlobalKeydown, true)
      restoreFocus()
    }
  },
  { immediate: true },
)

onMounted(() => {
  reportBzDiagnostics()
})

onBeforeUnmount(() => {
  if (typeof document === 'undefined') return
  popBzDialog(dialogId)
  document.removeEventListener('keydown', handleGlobalKeydown, true)
  restoreFocus()
})

defineExpose({ requestClose, focusFirst, getDepth: () => depth.value })
</script>

<template>
  <Teleport :to="to" :disabled="!teleported">
    <div
      v-if="modelValue"
      class="bz-dialog-root"
      data-bz-dialog-root
      :data-bz-dialog-depth="depth"
      :data-bz-density="ctxDensity ?? undefined"
      :data-bz-theme="ctxTheme ?? undefined"
      :style="{ zIndex: `calc(var(--bz-comp-overlay-z) + var(--bz-comp-overlay-z-step) * ${depth})` }"
    >
      <div class="bz-dialog__mask" @click="handleMaskClick" />
      <div
        ref="panelRef"
        class="bz-dialog"
        role="dialog"
        aria-modal="true"
        :aria-labelledby="title ? titleId : undefined"
        tabindex="-1"
        :style="{ width: dialogWidth }"
        @keydown="handleKeydown"
      >
        <header v-if="title || $slots.header" class="bz-dialog__header">
          <slot name="header">
            <h3 :id="titleId" class="bz-dialog__title">{{ title }}</h3>
          </slot>
          <button type="button" class="bz-dialog__close" aria-label="关闭" @click="requestClose('close-button')">×</button>
        </header>
        <div class="bz-dialog__body">
          <slot />
        </div>
        <footer v-if="$slots.footer" class="bz-dialog__footer">
          <slot name="footer" />
        </footer>
      </div>
    </div>
  </Teleport>
</template>

<style scoped>
.bz-dialog-root {
  position: fixed;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  /* z-index 由实例按栈深度注入（见 :style），此处不写死 */
}

.bz-dialog__mask {
  position: absolute;
  inset: 0;
  background: var(--bz-comp-mask-color);
}

.bz-dialog {
  position: relative;
  display: flex;
  flex-direction: column;
  max-width: var(--bz-comp-dialog-max-width);
  max-height: calc(100vh - var(--bz-comp-dialog-viewport-gutter) * 2);
  background: var(--bz-comp-panel-bg);
  color: var(--bz-comp-panel-text);
  border-radius: var(--bz-comp-overlay-radius);
  box-shadow: var(--bz-comp-panel-elevation);
  font-family: var(--bz-font-family-sans);
  font-size: var(--bz-font-size-base);
  outline: none;
}

.bz-dialog:focus-visible {
  box-shadow: var(--bz-comp-panel-elevation), 0 0 0 var(--bz-comp-focus-ring-width) var(--bz-comp-focus-ring-color);
}

.bz-dialog__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--bz-comp-panel-header-gap);
  padding: var(--bz-comp-panel-padding);
  border-bottom: var(--bz-border-width) solid var(--bz-color-border-default);
}

.bz-dialog__title {
  margin: 0;
  font-size: var(--bz-font-size-lg);
  font-weight: 600;
  line-height: var(--bz-line-height-tight);
}

.bz-dialog__close {
  flex: 0 0 auto;
  width: var(--bz-comp-dialog-close-size);
  height: var(--bz-comp-dialog-close-size);
  padding: 0;
  border: 0;
  border-radius: var(--bz-radius-pill);
  background: transparent;
  color: var(--bz-color-text-tertiary);
  font-size: var(--bz-font-size-lg);
  line-height: 1;
  cursor: pointer;
}

.bz-dialog__close:hover {
  background: var(--bz-color-surface-hover);
  color: var(--bz-color-text-primary);
}

.bz-dialog__body {
  flex: 1 1 auto;
  overflow: auto;
  padding: var(--bz-comp-panel-padding);
}

.bz-dialog__footer {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: var(--bz-comp-panel-footer-gap);
  padding: var(--bz-comp-panel-padding);
  border-top: var(--bz-border-width) solid var(--bz-color-border-default);
}
</style>
