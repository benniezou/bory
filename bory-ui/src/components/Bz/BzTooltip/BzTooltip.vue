<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, onUpdated, ref, useAttrs, watch, useSlots } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import { captureBzAppearanceAttributes, type BzAppearanceAttributes } from '../_internal/context.ts'
import { useBzFloating } from '../_internal/floating.ts'
import { nextBzId } from '../_internal/id.ts'
import type { BzTooltipProps, BzTooltipEmits } from './BzTooltip.types.ts'

defineOptions({ name: 'BzTooltip', inheritAttrs: false })

const props = withDefaults(defineProps<BzTooltipProps>(), {
  content: '',
  placement: 'top',
  trigger: 'hover',
  disabled: false,
  delay: 200,
  interactive: false,
})

const emit = defineEmits<BzTooltipEmits>()

const attrs = useAttrs()
const slots = useSlots()
const tooltipId = nextBzId('bz-tooltip')
const rootRef = ref<HTMLElement | null>(null)
const triggerRef = ref<HTMLElement | null>(null)
const popperRef = ref<HTMLElement | null>(null)
const open = ref(false)
const appearanceAttrs = ref<BzAppearanceAttributes>({})
const triggerHasFocusableChild = ref(false)

const FOCUSABLE_DESCENDANT_SELECTOR = [
  'a[href]',
  'area[href]',
  'button',
  'input:not([type="hidden"])',
  'select',
  'textarea',
  'iframe',
  '[contenteditable]:not([contenteditable="false"])',
  '[tabindex]',
].join(', ')

function syncTriggerFocusableChild(): void {
  const trigger = triggerRef.value
  if (!trigger) return
  const candidates = Array.from(trigger.querySelectorAll<HTMLElement>(FOCUSABLE_DESCENDANT_SELECTOR))
  triggerHasFocusableChild.value = candidates.some((el) => {
    if (el.hasAttribute('disabled') || el.hasAttribute('hidden') || el.hasAttribute('inert')) return false
    if (el.getAttribute('aria-hidden') === 'true' || el.getAttribute('tabindex') === '-1') return false
    return !el.closest('[hidden], [inert], [aria-hidden="true"]')
  })
}

let openTimer: ReturnType<typeof setTimeout> | null = null
let closeTimer: ReturnType<typeof setTimeout> | null = null

const hasContent = computed(() => props.content.trim().length > 0 || !!slots.content)
const placement = computed(() => props.placement)
const { style: floatingStyle, update: updateFloating } = useBzFloating(triggerRef, popperRef, {
  placement,
  open,
})

function clearTimers(): void {
  if (openTimer !== null) {
    clearTimeout(openTimer)
    openTimer = null
  }
  if (closeTimer !== null) {
    clearTimeout(closeTimer)
    closeTimer = null
  }
}

function showTooltip(): void {
  if (props.disabled || !hasContent.value || open.value) return
  open.value = true
  appearanceAttrs.value = captureBzAppearanceAttributes(triggerRef.value)
  emit('open')
  emit('update:open', true)
  void nextTick(updateFloating)
}

function hideTooltip(): void {
  if (!open.value) return
  open.value = false
  emit('close')
  emit('update:open', false)
}

function scheduleOpen(): void {
  if (props.disabled || !hasContent.value || open.value) return
  if (closeTimer !== null) {
    clearTimeout(closeTimer)
    closeTimer = null
  }
  const delay = Math.max(0, props.delay)
  if (delay === 0) {
    showTooltip()
    return
  }
  if (openTimer !== null) return
  openTimer = setTimeout(() => {
    openTimer = null
    showTooltip()
  }, delay)
}

function scheduleClose(): void {
  if (!open.value) return
  if (openTimer !== null) {
    clearTimeout(openTimer)
    openTimer = null
  }
  const delay = Math.max(0, props.delay)
  if (delay === 0) {
    hideTooltip()
    return
  }
  if (closeTimer !== null) return
  closeTimer = setTimeout(() => {
    closeTimer = null
    hideTooltip()
  }, delay)
}

function cancelScheduledClose(): void {
  if (closeTimer !== null) {
    clearTimeout(closeTimer)
    closeTimer = null
  }
}

function handleMouseEnter(): void {
  if (props.trigger !== 'hover') return
  cancelScheduledClose()
  scheduleOpen()
}

function handleMouseLeave(): void {
  if (props.trigger !== 'hover') return
  scheduleClose()
}

function handleFocusIn(): void {
  if (props.disabled) return
  if (props.trigger === 'focus' || props.trigger === 'hover') {
    clearTimers()
    showTooltip()
  }
}

function handleFocusOut(event: FocusEvent): void {
  if (props.disabled) return
  const nextTarget = event.relatedTarget as Node | null
  if (nextTarget && (rootRef.value?.contains(nextTarget) || popperRef.value?.contains(nextTarget))) {
    return
  }
  if (props.trigger === 'focus' || props.trigger === 'hover') {
    clearTimers()
    hideTooltip()
  }
}

function handleClick(): void {
  if (props.disabled || props.trigger !== 'click') return
  clearTimers()
  if (open.value) hideTooltip()
  else showTooltip()
}

function handleTriggerKeydown(event: KeyboardEvent): void {
  if (event.key === 'Escape' && open.value) {
    event.preventDefault()
    event.stopPropagation()
    clearTimers()
    hideTooltip()
    return
  }
  if (
    props.trigger === 'click' &&
    (event.key === 'Enter' || event.key === ' ') &&
    event.target === triggerRef.value
  ) {
    event.preventDefault()
    handleClick()
  }
}

function handleDocumentClick(event: Event): void {
  const target = event.target as Node | null
  if (!target || !open.value) return
  if (rootRef.value?.contains(target) || popperRef.value?.contains(target)) return
  if (props.trigger === 'click') hideTooltip()
}

function handleDocumentKeydown(event: KeyboardEvent): void {
  if (event.key === 'Escape' && open.value) {
    clearTimers()
    hideTooltip()
  }
}

function handlePopperEnter(): void {
  if (!props.interactive) return
  cancelScheduledClose()
}

function handlePopperLeave(): void {
  if (!props.interactive) return
  scheduleClose()
}

watch(
  () => props.disabled,
  (disabled) => {
    if (disabled) {
      clearTimers()
      hideTooltip()
    }
  },
)

watch(open, (isOpen) => {
  if (typeof document === 'undefined') return
  if (isOpen) {
    document.addEventListener('click', handleDocumentClick)
    document.addEventListener('keydown', handleDocumentKeydown)
  } else {
    document.removeEventListener('click', handleDocumentClick)
    document.removeEventListener('keydown', handleDocumentKeydown)
  }
})

onMounted(() => {
  syncTriggerFocusableChild()
  reportBzDiagnostics({ host: rootRef.value })
})

onUpdated(syncTriggerFocusableChild)

onBeforeUnmount(() => {
  clearTimers()
  if (typeof document !== 'undefined') {
    document.removeEventListener('click', handleDocumentClick)
    document.removeEventListener('keydown', handleDocumentKeydown)
  }
})

defineExpose({ show: showTooltip, hide: hideTooltip, open })
</script>

<template>
  <span
    ref="rootRef"
    class="bz-tooltip"
    v-bind="attrs"
    @keydown="handleTriggerKeydown"
  >
    <span
      ref="triggerRef"
      class="bz-tooltip__trigger"
      :tabindex="disabled || triggerHasFocusableChild ? undefined : 0"
      :aria-describedby="open && !disabled ? tooltipId : undefined"
      @mouseenter="handleMouseEnter"
      @mouseleave="handleMouseLeave"
      @focusin="handleFocusIn"
      @focusout="handleFocusOut"
      @click="handleClick"
    >
      <slot />
    </span>
    <Teleport to="body">
      <div
        v-if="open && !disabled"
        :id="tooltipId"
        ref="popperRef"
        class="bz-tooltip__popper"
        :class="{ 'bz-tooltip__popper--interactive': interactive }"
        role="tooltip"
        v-bind="appearanceAttrs"
        :style="floatingStyle"
        @mouseenter="handlePopperEnter"
        @mouseleave="handlePopperLeave"
      >
        <slot name="content">
          <span class="bz-tooltip__content">{{ content }}</span>
        </slot>
      </div>
    </Teleport>
  </span>
</template>

<style scoped>
.bz-tooltip {
  display: inline-flex;
  font-family: var(--bz-font-family-sans);
}

.bz-tooltip__trigger {
  display: inline-flex;
  align-items: center;
  border-radius: var(--bz-radius-control);
  outline: none;
}

.bz-tooltip__trigger:focus-visible {
  /* 触发件多为 span（无 border 变化），外圈是唯一线索，必须高对比 */
  box-shadow: 0 0 0 var(--bz-comp-focus-ring-width) var(--bz-comp-focus-border-color);
}

.bz-tooltip__popper {
  box-sizing: border-box;
  color-scheme: light;
  max-width: var(--bz-comp-tooltip-max-width);
  padding: var(--bz-comp-tooltip-padding-y) var(--bz-comp-tooltip-padding-x);
  border-radius: var(--bz-comp-popper-radius);
  background: var(--bz-comp-tooltip-bg);
  color: var(--bz-comp-tooltip-text);
  box-shadow: var(--bz-elevation-2);
  font-family: var(--bz-font-family-sans);
  font-size: var(--bz-font-size-sm);
  line-height: var(--bz-line-height-tight);
  pointer-events: none;
}

.bz-tooltip__popper--interactive {
  pointer-events: auto;
}

.bz-tooltip__content {
  display: inline-block;
  word-break: break-word;
}
</style>
