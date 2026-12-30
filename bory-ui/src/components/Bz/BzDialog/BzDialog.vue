<!--
  BzDialog · BZ 基础组件（真交互：Teleport / 遮罩 / ESC / 焦点捕获与恢复 / 无障碍属性）
  关键设计（回应评审关注的「Teleport 后主题与密度是否继承」）：
    令牌全部声明在 :root（html）上，Teleport 到 body 后仍处于 html 文档流内，
    CSS 自定义属性沿继承链下发，因此面板无需任何「补挂属性」逻辑即可拿到主题与密度。
-->
<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, useSlots, watch } from 'vue'
import { reportBzDiagnosticOnce, reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import {
  getBzDialogDepth,
  getBzDialogOrder,
  isTopBzDialog,
  nextBzDialogId,
  popBzDialog,
  pushBzDialog,
  updateBzDialogEscapePolicy,
} from './dialog-stack.ts'
import {
  registerDialogRoot,
  syncInert,
  unregisterDialogRoot,
} from './inert-guard.ts'
import {
  focusFirstInContainer,
  handleFocusTrapKeyDown,
  isFocusInside,
} from './focus-trap.ts'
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

const rootRef = ref<HTMLElement | null>(null)
const panelRef = ref<HTMLElement | null>(null)
/** 正文区：首焦优先落在这里，避免默认落到标题栏「关闭」按钮（回车误关） */
const bodyRef = ref<HTMLElement | null>(null)
// ID 必须来自模块作用域，否则多层 Dialog 的 titleId 会撞车
const dialogId = nextBzDialogId()
const titleId = `bz-dialog-title-${dialogId}`
const descId = `bz-dialog-desc-${dialogId}`
const slots = useSlots()
const hasDesc = computed(() => !!slots.description || !!props.description?.trim())
/** 栈内深度下标（data-bz-dialog-depth，语义/测试用） */
const depth = ref(0)
/** 层级序号（z-index 计算用，单调不复用） */
const order = ref(0)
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
let closing = false

const dialogWidth = computed(() => (typeof props.width === 'number' ? `${props.width}px` : props.width))

/**
 * 首焦：正文区首个可聚焦元素 → 显式 [data-bz-autofocus] → 容器内首个 → 面板本身。
 * 异步内容（过渡动画、远程表单）可能晚一拍才可聚焦，因此在微任务里再补一次尝试，
 * 且仅在「焦点仍不在弹层内」时才动手，避免抢走用户刚点的位置。
 */
async function focusFirst(): Promise<void> {
  await nextTick()
  focusFirstInContainer(panelRef.value, { priorityRoot: bodyRef.value })

  // 异步内容兜底：只在「什么都没聚焦」（activeElement 仍是 body）时补一次。
  // 不能用 isFocusInside 判断——用户可能在弹层刚打开时就把焦点放到弹层外侧的控件上，
  // 那时再抢回来属于抢焦。
  await new Promise((resolve) => setTimeout(resolve, 0))
  if (typeof document !== 'undefined' && document.activeElement === document.body) {
    focusFirstInContainer(panelRef.value, { priorityRoot: bodyRef.value })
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
  } catch {
    reportBzDiagnosticOnce(
      'before-close-error',
      `[BZ] beforeClose(${reason}) 抛出异常，已按拒绝关闭处理`,
    )
    return
  } finally {
    closing = false
  }
  emit('update:modelValue', false)
  emit('close', reason)
}

function handleMaskClick(): void {
  if (props.closeOnClickModal) void requestClose('mask')
}

function handleKeydown(event: KeyboardEvent): void {
  // 多层时只有栈顶拦截 Tab（下层的循环不能和上层抢焦点）
  handleFocusTrapKeyDown(event, panelRef.value, () => isTopBzDialog(dialogId))
}

watch(
  () => props.modelValue,
  (open: boolean) => {
    if (typeof document === 'undefined') return
    if (open) {
      captureAppearanceContext()
      // 栈内记录触发点、按需挂全局监听、ESC 只派发给栈顶（全部收在 dialog-stack 里）
      depth.value = pushBzDialog(dialogId, {
        closeOnEsc: props.closeOnPressEscape,
        onRequestClose: () => void requestClose('escape'),
      })
      order.value = getBzDialogOrder(dialogId)
      void nextTick().then(() => {
        if (!props.modelValue || !rootRef.value) return
        registerDialogRoot(dialogId, rootRef.value)
        if (isTopBzDialog(dialogId)) syncInert(dialogId)
      })
      emit('open')
      void focusFirst()
    } else {
      // 先注销，syncInert 才能拿到「已不含本层」的栈顶
      unregisterDialogRoot(dialogId)
      // 出栈时由栈校验触发点是否仍可用并恢复焦点
      popBzDialog(dialogId)
      depth.value = getBzDialogDepth(dialogId)
      order.value = getBzDialogOrder(dialogId)
    }
  },
  { immediate: true },
)

watch(
  () => props.closeOnPressEscape,
  (value: boolean) => updateBzDialogEscapePolicy(dialogId, value),
)

onMounted(() => {
  reportBzDiagnostics()
})

onBeforeUnmount(() => {
  if (typeof document === 'undefined') return
  unregisterDialogRoot(dialogId)
  // 卸载期不恢复焦点：避免父级整块销毁时把焦点抢到已被移除的元素上产生抖动
  popBzDialog(dialogId, { restoreFocus: false })
})

defineExpose({ requestClose, focusFirst, getDepth: () => depth.value })
</script>

<template>
  <Teleport :to="to" :disabled="!teleported">
    <div
      v-if="modelValue"
      ref="rootRef"
      class="bz-dialog-root"
      data-bz-dialog-root
      :data-bz-dialog-depth="depth"
      :data-bz-density="ctxDensity ?? undefined"
      :data-bz-theme="ctxTheme ?? undefined"
      :data-bz-dialog-order="order"
      :style="{ zIndex: `calc(var(--bz-comp-overlay-z) + var(--bz-comp-overlay-z-step) * ${order})` }"
    >
      <div class="bz-dialog__mask" @click="handleMaskClick" />
      <div
        ref="panelRef"
        class="bz-dialog"
        role="dialog"
        aria-modal="true"
        :aria-labelledby="title ? titleId : undefined"
        :aria-describedby="hasDesc ? descId : undefined"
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
        <div v-if="hasDesc" :id="descId" class="bz-dialog__desc">
          <slot name="description">{{ description }}</slot>
        </div>
        <div ref="bodyRef" class="bz-dialog__body">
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

.bz-dialog__desc {
  padding: var(--bz-space-inline-sm) var(--bz-comp-panel-padding) 0;
  color: var(--bz-color-text-tertiary);
  font-size: var(--bz-font-size-sm);
  line-height: var(--bz-line-height-base);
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
