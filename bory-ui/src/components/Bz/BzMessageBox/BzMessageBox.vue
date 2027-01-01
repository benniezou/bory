<!--
  BzMessageBox · 原生模态确认框（BZ-COMP/message）
  - 纯展示 + 事件上抛：Promise 结算与栈生命周期由 index.ts 工厂持有。
  - 复用 BzDialog 同一套基础设施（dialog-stack / focus-trap / inert-guard / scroll-lock），
    遮罩、Esc、焦点进入/陷阱/恢复语义与 BzDialog 完全一致，属性名同名。
  - 样式全局非 scoped；类名全量登记 selector-registry。
-->
<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import BzButton from '../BzButton/BzButton.vue'
import { nextBzId } from '../_internal/id.ts'
import type { BzMessageBoxProps, BzMessageBoxEmits } from './BzMessageBox.types.ts'

defineOptions({ name: 'BzMessageBox', inheritAttrs: false })

const props = withDefaults(defineProps<BzMessageBoxProps>(), {
  dialogId: undefined,
  order: 0,
  variant: 'confirm',
  type: undefined,
  confirmText: '确定',
  cancelText: '取消',
  showClose: true,
  closeOnMask: true,
  closeOnEsc: true,
  dangerouslyUseHTMLString: false,
  inputPlaceholder: undefined,
  inputValue: '',
  inputType: 'text',
  inputPattern: undefined,
  inputErrorMessage: undefined,
  inputValidator: undefined,
  closing: false,
})

const emit = defineEmits<BzMessageBoxEmits>()

/** 标题锚点：role=dialog 通过 aria-labelledby 取可访问名称 */
const localUid = nextBzId('bz-message-box')
const titleId = computed(() => `bz-message-box-title-${props.dialogId ?? localUid}`)
const errorId = computed(() => `bz-message-box-error-${props.dialogId ?? localUid}`)

const isPrompt = computed(() => props.variant === 'prompt')
const isTextarea = computed(() => isPrompt.value && props.inputType === 'textarea')

/** 层叠顺序：与 BzDialog 同式（overlay-z + step * order），无硬编码数值 z-index */
const layerStyle = computed(() => ({
  zIndex: `calc(var(--bz-comp-overlay-z) + var(--bz-comp-overlay-z-step) * ${props.order})`,
}))

const text = ref(props.inputValue ?? '')
const errorText = ref('')
// sync：输入即刻清空错误，同一任务内「先输入后点确认」不会被延迟的 watch 误清新错误
watch(text, () => {
  errorText.value = ''
}, { flush: 'sync' })

/** prompt 校验：inputPattern / inputValidator 任一失败即阻断确认（同既有 30 处用法口径） */
function validateInput(): boolean {
  const value = text.value
  if (props.inputPattern && !props.inputPattern.test(value)) {
    errorText.value = props.inputErrorMessage ?? '输入格式不正确'
    return false
  }
  const verdict = props.inputValidator?.(value)
  if (verdict === false || typeof verdict === 'string') {
    errorText.value = typeof verdict === 'string' && verdict ? verdict : '输入不合法'
    return false
  }
  return true
}

function onConfirm(): void {
  if (props.closing) return
  if (isPrompt.value && !validateInput()) return
  emit('confirm', isPrompt.value ? { value: text.value } : {})
}

function onCancel(): void {
  if (props.closing) return
  emit('dismiss', 'cancel-button')
}

function onHeaderClose(): void {
  if (props.closing) return
  emit('dismiss', 'close-button')
}

/* 遮罩：与 BzDialog 同款「pointerdown + click 同落遮罩」判定，防键盘合成点击与拖拽误关 */
let maskPressed = false
function onMaskPointerDown(): void {
  maskPressed = true
}
function onMaskClick(): void {
  const pressed = maskPressed
  maskPressed = false
  if (!pressed || props.closing || !props.closeOnMask) return
  emit('dismiss', 'mask')
}
</script>

<template>
  <div class="bz-message-box-layer" :style="layerStyle">
    <div class="bz-message-box-mask" @pointerdown="onMaskPointerDown" @click="onMaskClick" />
    <div
      class="bz-root bz-message-box"
      :class="[
        props.type ? `bz-message-box--${props.type}` : '',
        { 'bz-message-box--closing': props.closing },
      ]"
      role="dialog"
      aria-modal="true"
      :aria-labelledby="titleId"
    >
      <div class="bz-message-box__header">
        <h2 :id="titleId" class="bz-message-box__title">{{ props.title }}</h2>
        <button
          v-if="props.showClose"
          type="button"
          class="bz-message-box__close"
          aria-label="关闭"
          @click="onHeaderClose"
        >
          <svg viewBox="0 0 14 14" aria-hidden="true" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round">
            <path d="M3.5 3.5l7 7M10.5 3.5l-7 7" />
          </svg>
        </button>
      </div>

      <div class="bz-message-box__body">
        <svg
          v-if="props.type"
          class="bz-message-box__icon"
          viewBox="0 0 16 16"
          aria-hidden="true"
          fill="none"
          stroke="currentColor"
          stroke-width="1.5"
          stroke-linecap="round"
          stroke-linejoin="round"
        >
          <template v-if="props.type === 'success'">
            <circle cx="8" cy="8" r="6.4" />
            <path d="M5.3 8.2l2 2 3.5-4.3" />
          </template>
          <template v-else-if="props.type === 'warning'">
            <path d="M8 2.3L14.6 13.5H1.4L8 2.3z" />
            <path d="M8 6.4v3.1" />
            <circle cx="8" cy="11.6" r="0.4" fill="currentColor" stroke="none" />
          </template>
          <template v-else-if="props.type === 'error'">
            <circle cx="8" cy="8" r="6.4" />
            <path d="M5.9 5.9l4.2 4.2M10.1 5.9L5.9 10.1" />
          </template>
          <template v-else>
            <circle cx="8" cy="8" r="6.4" />
            <path d="M8 7.4v3.9" />
            <circle cx="8" cy="5.2" r="0.4" fill="currentColor" stroke="none" />
          </template>
        </svg>
        <div class="bz-message-box__main">
          <!-- 富文本模式：内容视为可信 HTML（仅迁移既有 alert 富文本用法，业务侧自行确保无用户输入） -->
          <!-- eslint-disable-next-line vue/no-v-html -->
          <div v-if="props.dangerouslyUseHTMLString" class="bz-message-box__content" v-html="props.message" />
          <div v-else class="bz-message-box__content">{{ props.message }}</div>

          <div v-if="isPrompt" class="bz-message-box__field">
            <textarea
              v-if="isTextarea"
              v-model="text"
              class="bz-message-box__input"
              rows="3"
              :autofocus="!props.closing"
              :aria-label="props.message"
              :placeholder="props.inputPlaceholder"
              :aria-invalid="errorText ? 'true' : undefined"
              :aria-describedby="errorText ? errorId : undefined"
            />
            <input
              v-else
              v-model="text"
              type="text"
              class="bz-message-box__input"
              :autofocus="!props.closing"
              :aria-label="props.message"
              :placeholder="props.inputPlaceholder"
              :aria-invalid="errorText ? 'true' : undefined"
              :aria-describedby="errorText ? errorId : undefined"
            />
          </div>
          <p v-if="errorText" :id="errorId" class="bz-message-box__error" role="alert">{{ errorText }}</p>
        </div>
      </div>

      <div class="bz-message-box__footer">
        <BzButton variant="secondary" @click="onCancel">{{ props.cancelText }}</BzButton>
        <BzButton variant="primary" @click="onConfirm">{{ props.confirmText }}</BzButton>
      </div>
    </div>
  </div>
</template>

<style>
.bz-message-box-layer {
  position: fixed;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
}

.bz-message-box-mask {
  position: absolute;
  inset: 0;
  background: var(--bz-comp-mask-color);
}

.bz-message-box {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: var(--bz-comp-message-box-gap);
  box-sizing: border-box;
  width: var(--bz-comp-message-box-width);
  max-width: var(--bz-comp-message-box-max-width);
  padding: var(--bz-comp-message-box-padding-y) var(--bz-comp-message-box-padding-x);
  border: var(--bz-border-width) solid var(--bz-comp-message-box-border);
  border-radius: var(--bz-comp-message-box-radius);
  background: var(--bz-comp-message-box-bg);
  color: var(--bz-comp-message-box-fg);
  box-shadow: var(--bz-comp-message-box-elevation);
  transition:
    opacity var(--bz-duration-fast) ease,
    transform var(--bz-duration-fast) ease;
}

.bz-message-box--closing {
  opacity: 0;
  transform: translateY(calc(-1 * var(--bz-space-inline-xs)));
}

.bz-message-box--info .bz-message-box__icon {
  color: var(--bz-comp-message-box-info-fg);
}
.bz-message-box--success .bz-message-box__icon {
  color: var(--bz-comp-message-box-success-fg);
}
.bz-message-box--warning .bz-message-box__icon {
  color: var(--bz-comp-message-box-warning-fg);
}
.bz-message-box--error .bz-message-box__icon {
  color: var(--bz-comp-message-box-error-fg);
}

.bz-message-box__header {
  display: flex;
  align-items: center;
  gap: var(--bz-comp-message-box-gap);
}

.bz-message-box__title {
  flex: 1 1 auto;
  min-width: 0;
  margin: 0;
  font-size: var(--bz-comp-message-box-title-font-size);
  font-weight: 600;
  line-height: var(--bz-line-height-tight);
}

.bz-message-box__close {
  flex: 0 0 auto;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: var(--bz-comp-message-box-close-size);
  height: var(--bz-comp-message-box-close-size);
  padding: 0;
  border: 0;
  border-radius: var(--bz-radius-control);
  background: transparent;
  color: var(--bz-color-text-tertiary);
  cursor: pointer;
}
.bz-message-box__close svg {
  width: 55%;
  height: 55%;
}
.bz-message-box__close:focus-visible {
  outline: var(--bz-comp-focus-ring-width) solid var(--bz-comp-focus-border-color);
  outline-offset: var(--bz-comp-focus-ring-offset);
}

.bz-message-box__body {
  display: flex;
  align-items: flex-start;
  gap: var(--bz-comp-message-box-gap);
  font-size: var(--bz-comp-message-box-body-font-size);
  line-height: var(--bz-line-height-base);
}

.bz-message-box__icon {
  flex: 0 0 auto;
  width: var(--bz-comp-message-box-icon-size);
  height: var(--bz-comp-message-box-icon-size);
}

.bz-message-box__main {
  flex: 1 1 auto;
  min-width: 0;
}

.bz-message-box__content {
  color: var(--bz-comp-message-box-fg);
  word-break: break-word;
}

.bz-message-box__field {
  margin-block-start: var(--bz-comp-message-box-gap);
}

.bz-message-box__input {
  box-sizing: border-box;
  width: 100%;
  min-height: var(--bz-comp-control-height);
  padding: var(--bz-space-inline-xs) var(--bz-comp-input-padding-x);
  border: var(--bz-border-width) solid var(--bz-comp-message-box-input-border);
  border-radius: var(--bz-radius-control);
  background: var(--bz-color-surface-card);
  color: var(--bz-comp-message-box-fg);
  font-family: inherit;
  font-size: var(--bz-comp-message-box-body-font-size);
  line-height: var(--bz-line-height-base);
}
textarea.bz-message-box__input {
  resize: vertical;
}
.bz-message-box__input:focus-visible {
  border-color: var(--bz-comp-focus-border-color);
  outline: var(--bz-comp-focus-ring-width) solid var(--bz-comp-focus-ring-color);
  outline-offset: 0;
}

.bz-message-box__error {
  margin: var(--bz-space-inline-xs) 0 0;
  color: var(--bz-comp-message-box-error-fg);
  font-size: var(--bz-comp-message-box-error-font-size);
  line-height: var(--bz-line-height-base);
}

.bz-message-box__footer {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: var(--bz-space-inline-sm);
}

@media (prefers-reduced-motion: reduce) {
  .bz-message-box {
    transition: none;
  }
  .bz-message-box--closing {
    transform: none;
  }
}
</style>
