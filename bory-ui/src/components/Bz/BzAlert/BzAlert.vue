<script setup lang="ts">
/**
 * BzAlert · BZ 基础组件（对标 el-alert）
 * 结构：字形位 + 内容区（标题 / 正文）+ 关闭按钮。
 * 密度：不接受 prop，只随祖先 [data-bz-density] 三档（令牌见 design-system/tokens/components.scss 末尾）。
 * 图标：零图标库依赖，内置 16 视图框描边字形（与 BzDialog 关闭按钮同源做法），可被 #icon 覆盖。
 */
import { computed, onMounted, ref, useAttrs, useSlots } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import type { BzAlertEmits, BzAlertProps, BzAlertType } from './BzAlert.types.ts'

defineOptions({ name: 'BzAlert', inheritAttrs: false })

/** 状态字形：16×16 视图框内的单条描边路径（circle / check / triangle / cross） */
const ALERT_GLYPH: Record<BzAlertType, string> = {
  info: 'M8 1.8a6.2 6.2 0 1 0 0 12.4 6.2 6.2 0 0 0 0-12.4Z M8 7.4v4 M8 5.1v0.1',
  success: 'M8 1.8a6.2 6.2 0 1 0 0 12.4 6.2 6.2 0 0 0 0-12.4Z M10.9 5.5 7.1 9.3 5.1 7.3',
  warning: 'M8 2.1 14.5 13.4H1.5Z M8 6.2v3.4 M8 11.4v0.1',
  error: 'M8 1.8a6.2 6.2 0 1 0 0 12.4 6.2 6.2 0 0 0 0-12.4Z M10.4 5.6 5.6 10.4 M5.6 5.6 10.4 10.4',
}

/** error / warning 属于需要打断的错误语义，其余为状态说明 */
const ALERT_ROLES: Record<BzAlertType, 'alert' | 'status'> = {
  info: 'status',
  success: 'status',
  warning: 'alert',
  error: 'alert',
}

const props = withDefaults(defineProps<BzAlertProps>(), {
  type: 'info',
  title: undefined,
  description: undefined,
  closable: true,
  closeLabel: undefined,
  showIcon: false,
  center: false,
})

const emit = defineEmits<BzAlertEmits>()

const attrs = useAttrs()
const slots = useSlots()
const rootRef = ref<HTMLElement | null>(null)
const visible = ref(true)

const hasTitle = computed(() => Boolean(props.title) || Boolean(slots.title))
const hasBody = computed(() => Boolean(props.description) || Boolean(slots.default))
const glyph = computed(() => ALERT_GLYPH[props.type])
const role = computed(() => ALERT_ROLES[props.type])
const closeName = computed(() => props.closeLabel ?? '关闭提醒')

const rootClasses = computed(() => [
  `bz-alert--${props.type}`,
  {
    'bz-alert--center': props.center,
    'bz-alert--with-description': hasBody.value,
  },
])

function handleClose(): void {
  visible.value = false
  emit('close')
}

onMounted(() => {
  reportBzDiagnostics({ host: rootRef.value })
})
</script>

<template>
  <div
    v-if="visible"
    ref="rootRef"
    class="bz-alert"
    :class="rootClasses"
    :role="role"
    v-bind="attrs"
  >
    <span v-if="showIcon" class="bz-alert__icon" aria-hidden="true">
      <slot name="icon">
        <svg
          viewBox="0 0 16 16"
          fill="none"
          stroke="currentColor"
          stroke-width="1.4"
          stroke-linecap="round"
          stroke-linejoin="round"
          focusable="false"
        >
          <path :d="glyph" />
        </svg>
      </slot>
    </span>

    <div class="bz-alert__content">
      <p v-if="hasTitle" class="bz-alert__title">
        <slot name="title">{{ title }}</slot>
      </p>
      <div v-if="hasBody" class="bz-alert__description">
        <slot>{{ description }}</slot>
      </div>
    </div>

    <button
      v-if="closable"
      type="button"
      class="bz-alert__close"
      :aria-label="closeName"
      @click="handleClose"
    >
      <svg
        viewBox="0 0 16 16"
        fill="none"
        stroke="currentColor"
        stroke-width="1.5"
        stroke-linecap="round"
        aria-hidden="true"
        focusable="false"
      >
        <path d="M4 4l8 8M12 4l-8 8" />
      </svg>
    </button>
  </div>
</template>

<style scoped>
.bz-alert {
  display: flex;
  align-items: flex-start;
  gap: var(--bz-comp-alert-gap);
  padding: var(--bz-comp-alert-padding-block) var(--bz-comp-alert-padding-inline);
  border: var(--bz-border-width) solid var(--bz-color-tone-mute-border);
  border-radius: var(--bz-comp-alert-radius);
  background: var(--bz-color-tone-mute-bg);
  color: var(--bz-color-text-primary);
  font-family: var(--bz-font-family-sans);
  font-size: var(--bz-comp-alert-font-size);
  line-height: var(--bz-line-height-base);
}

.bz-alert__icon {
  display: inline-flex;
  flex: 0 0 auto;
  align-items: center;
  justify-content: center;
  width: var(--bz-comp-icon-size);
  height: var(--bz-comp-icon-size);
  color: var(--bz-color-text-secondary);
}

.bz-alert__icon svg {
  display: block;
  width: 100%;
  height: 100%;
}

.bz-alert__content {
  display: flex;
  flex: 1 1 auto;
  flex-direction: column;
  gap: var(--bz-comp-alert-content-gap);
  min-width: 0;
}

.bz-alert__title {
  margin: 0;
  color: var(--bz-color-text-primary);
  font-weight: var(--bz-comp-alert-title-font-weight);
  line-height: var(--bz-line-height-tight);
}

.bz-alert__description {
  margin: 0;
  color: var(--bz-color-text-secondary);
}

.bz-alert__close {
  display: inline-flex;
  flex: 0 0 auto;
  align-items: center;
  justify-content: center;
  width: var(--bz-comp-alert-close-size);
  height: var(--bz-comp-alert-close-size);
  margin-inline-start: auto;
  padding: 0;
  border: 0;
  border-radius: var(--bz-radius-pill);
  background: transparent;
  color: var(--bz-color-text-tertiary);
  line-height: 1;
  cursor: pointer;
}

.bz-alert__close svg {
  display: block;
  width: 100%;
  height: 100%;
}

.bz-alert__close:hover {
  background: var(--bz-color-surface-hover);
  color: var(--bz-color-text-primary);
}

.bz-alert__close:focus-visible {
  outline: var(--bz-comp-focus-ring-width) solid var(--bz-comp-focus-border-color);
  outline-offset: var(--bz-comp-focus-ring-offset);
}

.bz-alert--center {
  justify-content: center;
  text-align: center;
}

.bz-alert--center .bz-alert__content {
  align-items: center;
}

.bz-alert--center .bz-alert__close {
  margin-inline-start: 0;
}

/* 色调：与 BzTag / ErpStatus 同一套语义 tone 令牌，不自造色板 */
.bz-alert--info {
  border-color: var(--bz-color-tone-info-border);
  background: var(--bz-color-tone-info-bg);
}

.bz-alert--info .bz-alert__icon {
  color: var(--bz-color-status-info);
}

.bz-alert--success {
  border-color: var(--bz-color-tone-ok-border);
  background: var(--bz-color-tone-ok-bg);
}

.bz-alert--success .bz-alert__icon {
  color: var(--bz-color-status-success);
}

.bz-alert--warning {
  border-color: var(--bz-color-tone-warn-border);
  background: var(--bz-color-tone-warn-bg);
}

.bz-alert--warning .bz-alert__icon {
  color: var(--bz-color-status-warning);
}

.bz-alert--error {
  border-color: var(--bz-color-tone-bad-border);
  background: var(--bz-color-tone-bad-bg);
}

.bz-alert--error .bz-alert__icon {
  color: var(--bz-color-status-danger);
}

/* 带正文时字形与标题首行对齐（EP 的 is-with-description 语义） */
.bz-alert--with-description {
  align-items: flex-start;
}
</style>
