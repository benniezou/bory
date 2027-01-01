<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, onUpdated, ref, useSlots, watch } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import {
  provideBzFormItemContext,
  useBzFormContext,
  type BzFormItemHandle,
} from '../_internal/formContext.ts'
import { nextBzId, nextBzUid } from '../_internal/id.ts'
import {
  getBzPathValue,
  matchBzFormRules,
  normalizeBzFormRuleList,
  runBzValidationRules,
  setBzPathValue,
  type BzFormRule,
  type BzFormTrigger,
} from '../_internal/validation.ts'
import type { BzFormItemProps } from './BzFormItem.types.ts'

defineOptions({ name: 'BzFormItem' })

const props = withDefaults(defineProps<BzFormItemProps>(), {
  prop: undefined,
  label: '',
  rules: undefined,
  required: undefined,
  hint: '',
  error: undefined,
  labelWidth: undefined,
  for: undefined,
  validateStatus: '',
  showMessage: undefined,
  inlineMessage: undefined,
})

const form = useBzFormContext()
const slots = useSlots()
const rootRef = ref<HTMLElement | null>(null)
const contentRef = ref<HTMLElement | null>(null)
const uid = nextBzUid()
const uidText = nextBzId('bz-form-item')
const inputId = `${uidText}-control`
const labelId = `${uidText}-label`
const errorId = `${uidText}-error`
const hintId = `${uidText}-hint`
/**
 * `<label for>` 只认「真实存在且有 id 的控件」：分组件（CheckboxGroup/RadioGroup）与
 * 上传投放区都没有可被 for 命中的元素，此时输出 for 会指向不存在的 id（点标签什么也不发生）。
 * 因此这里改成可空，找不到就干脆不输出 for。
 */
const controlId = ref<string | null>(inputId)
const internalError = ref<string | null>(null)
let validationVersion = 0
let registered = false

function cloneValue<T>(value: T): T {
  if (Array.isArray(value)) return [...value] as T
  if (value && typeof value === 'object') {
    try {
      return JSON.parse(JSON.stringify(value)) as T
    } catch {
      return value
    }
  }
  return value
}

// 挂载时快照（支持 a.b.c / list[0].x 路径），resetField 恢复到此值
const initialValue = props.prop && form ? cloneValue(getBzPathValue(form.model, props.prop)) : undefined

/** 上下文级联：项未显式声明时回退表单级（EP 语义） */
const showMessage = computed(() => props.showMessage ?? form?.showMessage.value ?? true)
const inlineMessage = computed(() => props.inlineMessage ?? form?.inlineMessage.value ?? false)
const asteriskPosition = computed(() => form?.requireAsteriskPosition.value ?? 'start')
const itemLabelStyle = computed(() =>
  props.labelWidth ? { '--bz-form-label-width': props.labelWidth } : undefined,
)

const displayError = computed(() => {
  // 外部强制成功态：隐藏既有错误（EP validateStatus 优先级）
  if (props.validateStatus === 'success') return ''
  return props.error !== undefined ? props.error : internalError.value ?? ''
})
/** 无效态：错误消息或外部强制 error */
const invalid = computed(
  () => props.validateStatus === 'error' || displayError.value.length > 0,
)
/** 实际渲染的消息区内容：showMessage=false 时不输出文本（无效态仍保留） */
const shownMessage = computed(() => (showMessage.value ? displayError.value : ''))
const disabled = computed(() => form?.disabled.value || false)
const labelPosition = computed(() => form?.labelPosition.value ?? 'left')
const showRequiredMark = computed(() => form?.showRequiredMark.value ?? true)

const resolvedRules = computed<BzFormRule[]>(() => {
  const fromForm = props.prop ? (form?.getRules(props.prop) ?? []) : []
  const fromItem = normalizeBzFormRuleList(props.rules)
  return [...fromForm, ...fromItem]
})
const isRequired = computed(() => {
  if (props.required !== undefined) return props.required
  return resolvedRules.value.some((rule) => rule.required === true)
})
/** label 元素是否真的渲染（模板里 `v-if="label || $slots.label"`），供非 labelable 控件判断能否用 aria-labelledby */
const hasLabel = computed(() => Boolean(props.label) || Boolean(slots.label))
const describedBy = computed(() => {
  const ids: string[] = []
  if (shownMessage.value) ids.push(errorId)
  if (props.hint) ids.push(hintId)
  return ids.length > 0 ? ids.join(' ') : undefined
})

function fieldLabel(): string {
  return props.label || props.prop || '字段'
}

function matchingRules(trigger?: BzFormTrigger): BzFormRule[] {
  return matchBzFormRules(resolvedRules.value, trigger)
}

async function validate(trigger?: BzFormTrigger): Promise<boolean> {
  if (!props.prop || !form) {
    internalError.value = null
    return true
  }
  const rules = matchingRules(trigger)
  if (rules.length === 0) {
    if (!trigger || trigger === 'submit') {
      validationVersion += 1
      internalError.value = null
    }
    return true
  }
  const version = ++validationVersion
  const model = form.model
  const message = await runBzValidationRules(
    getBzPathValue(model, props.prop),
    rules,
    model,
    fieldLabel(),
    props.prop,
  )
  if (version !== validationVersion) {
    return !invalid.value
  }
  internalError.value = message
  return message === null
}

function clearValidate(): void {
  validationVersion += 1
  internalError.value = null
}

function resetField(): void {
  validationVersion += 1
  internalError.value = null
  if (props.prop && form) {
    setBzPathValue(form.model, props.prop, cloneValue(initialValue))
  }
}

function focusControl(): void {
  findFocusableControl()?.focus()
}

function findFocusableControl(): HTMLElement | null {
  const container = contentRef.value
  if (!container) return null
  return container.querySelector<HTMLElement>(
    'input:not([type="hidden"]):not([disabled]), textarea:not([disabled]), select:not([disabled]), [role="combobox"]:not([aria-disabled="true"]), [tabindex]:not([tabindex="-1"])',
  )
    ?? container.querySelector<HTMLElement>('button:not([disabled])')
}

function scrollIntoView(): void {
  const target = findFocusableControl() ?? rootRef.value
  target?.scrollIntoView?.({ behavior: 'smooth', block: 'center' })
}

function syncControlId(): void {
  const control = contentRef.value?.querySelector<HTMLElement>(
    'input:not([type="hidden"]), textarea, select, [role="combobox"], [role="switch"]',
  )
  const next = control?.id || null
  if (controlId.value !== next) controlId.value = next
  // 可达必填语义独立于视觉星号：hide-required-asterisk 只去装饰，不删语义
  if (control) {
    if (isRequired.value) control.setAttribute('aria-required', 'true')
    else control.removeAttribute('aria-required')
  }
}

watch(isRequired, syncControlId)

const handle: BzFormItemHandle = {
  uid,
  get prop() {
    return props.prop
  },
  validate,
  clearValidate,
  resetField,
  focusControl,
  scrollIntoView,
  getError: () => displayError.value || undefined,
}

provideBzFormItemContext({
  inputId,
  labelId,
  errorId,
  hintId,
  invalid,
  disabled,
  describedBy,
  hasLabel,
  onBlur: () => {
    void validate('blur')
  },
  onChange: () => {
    void validate('change')
  },
})

onMounted(() => {
  syncControlId()
  if (form) {
    form.registerItem(handle)
    registered = true
  }
  reportBzDiagnostics({ host: rootRef.value })
})

onUpdated(syncControlId)

onBeforeUnmount(() => {
  if (form && registered) form.unregisterItem(uid)
})

defineExpose({ validate, clearValidate, resetField, focusControl })
</script>

<template>
  <div
    ref="rootRef"
    class="bz-form-item"
    :class="{
      'bz-form-item--invalid': invalid,
      'bz-form-item--warning': validateStatus === 'warning',
      'bz-form-item--success': validateStatus === 'success',
      'bz-form-item--label-top': labelPosition === 'top',
      'bz-form-item--label-right': labelPosition === 'right',
      'bz-form-item--required': isRequired,
      'bz-form-item--inline-message': inlineMessage,
    }"
    :style="itemLabelStyle"
  >
    <label
      v-if="label || $slots.label"
      :id="labelId"
      class="bz-form-item__label"
      :for="props.for ?? controlId ?? undefined"
    >
      <span
        v-if="isRequired && showRequiredMark && asteriskPosition === 'start'"
        class="bz-form-item__required"
        aria-hidden="true"
      >*</span>
      <slot name="label">{{ label }}</slot>
      <span
        v-if="isRequired && showRequiredMark && asteriskPosition === 'end'"
        class="bz-form-item__required"
        aria-hidden="true"
      >*</span>
    </label>
    <div ref="contentRef" class="bz-form-item__content">
      <slot />
      <div v-if="shownMessage" :id="errorId" class="bz-form-item__error" role="alert">
        <slot name="error" :error="shownMessage">{{ shownMessage }}</slot>
      </div>
      <div v-if="hint || $slots.hint" :id="hintId" class="bz-form-item__hint">
        <slot name="hint">{{ hint }}</slot>
      </div>
    </div>
  </div>
</template>

<style scoped>
.bz-form-item {
  display: grid;
  grid-template-columns: var(--bz-form-label-width, auto) minmax(0, 1fr);
  align-items: start;
  gap: var(--bz-comp-form-label-gap);
}

.bz-form-item--label-top {
  grid-template-columns: minmax(0, 1fr);
}

.bz-form-item--label-right .bz-form-item__label {
  justify-content: flex-end;
}

.bz-form-item--inline-message .bz-form-item__content {
  flex-direction: row;
  flex-wrap: wrap;
  align-items: center;
}

.bz-form-item--warning .bz-form-item__label {
  color: var(--bz-color-status-warning);
}

.bz-form-item--success .bz-form-item__label {
  color: var(--bz-color-status-success);
}

.bz-form-item__label {
  display: inline-flex;
  align-items: center;
  gap: var(--bz-space-inline-xs);
  min-height: var(--bz-comp-control-height);
  color: var(--bz-color-text-secondary);
  font-family: var(--bz-font-family-sans);
  font-size: var(--bz-font-size-sm);
  line-height: var(--bz-line-height-tight);
  white-space: nowrap;
}

.bz-form-item--label-top .bz-form-item__label {
  min-height: 0;
}

.bz-form-item__required {
  color: var(--bz-color-status-danger);
}

.bz-form-item__content {
  display: flex;
  flex-direction: column;
  gap: var(--bz-space-inline-xs);
  min-width: 0;
}

.bz-form-item__error {
  color: var(--bz-color-status-danger);
  font-family: var(--bz-font-family-sans);
  font-size: var(--bz-font-size-xs);
  line-height: var(--bz-line-height-tight);
}

.bz-form-item__hint {
  color: var(--bz-color-text-tertiary);
  font-family: var(--bz-font-family-sans);
  font-size: var(--bz-font-size-xs);
  line-height: var(--bz-line-height-tight);
}
</style>
