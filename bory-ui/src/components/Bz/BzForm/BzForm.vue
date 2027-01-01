<script setup lang="ts">
import { computed, onMounted, ref, useAttrs, watch } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import {
  provideBzFormContext,
  type BzFormItemHandle,
  type BzFormLabelPosition,
} from '../_internal/formContext.ts'
import { normalizeBzFormRuleList } from '../_internal/validation.ts'
import type {
  BzArrayable,
  BzFormAsteriskPosition,
  BzFormProps,
  BzFormRule,
  BzFormValidateCallback,
  BzFormValidateFailure,
  BzFormEmits,
  BzValidateFieldsError,
} from './BzForm.types.ts'

defineOptions({ name: 'BzForm', inheritAttrs: false })

const props = withDefaults(defineProps<BzFormProps>(), {
  rules: () => ({}),
  disabled: false,
  labelPosition: 'left',
  labelWidth: undefined,
  showRequiredMark: true,
  inline: false,
  showMessage: true,
  inlineMessage: false,
  hideRequiredAsterisk: false,
  requireAsteriskPosition: 'start',
  validateOnRuleChange: true,
  rejectOnInvalid: false,
})

const emit = defineEmits<BzFormEmits>()

const attrs = useAttrs()
const rootRef = ref<HTMLElement | null>(null)
const items: BzFormItemHandle[] = []

const disabled = computed(() => props.disabled)
const labelPosition = computed<BzFormLabelPosition>(() => props.labelPosition)
const labelWidth = computed(() => props.labelWidth)
const showRequiredMark = computed(() => props.showRequiredMark && !props.hideRequiredAsterisk)
const showMessage = computed(() => props.showMessage)
const inlineMessage = computed(() => props.inlineMessage)
const requireAsteriskPosition = computed<BzFormAsteriskPosition>(
  () => props.requireAsteriskPosition,
)
const formStyle = computed<Record<string, string> | undefined>(() =>
  props.labelWidth ? { '--bz-form-label-width': props.labelWidth } : undefined,
)

function getRules(prop?: string): BzFormRule[] {
  if (!prop) return []
  return normalizeBzFormRuleList(props.rules?.[prop])
}

function registerItem(item: BzFormItemHandle): void {
  if (!items.some((existing) => existing.uid === item.uid)) items.push(item)
}

function unregisterItem(uid: number): void {
  const index = items.findIndex((item) => item.uid === uid)
  if (index >= 0) items.splice(index, 1)
}

interface AggregateResult {
  valid: boolean
  errors: Record<string, string>
  fields: BzValidateFieldsError
  firstInvalid?: BzFormItemHandle
}

async function validateAll(targets?: BzFormItemHandle[]): Promise<AggregateResult> {
  const snapshot = (targets ?? [...items]).slice()
  const results = await Promise.all(
    snapshot.map(async (item) => ({ item, ok: await item.validate('submit') })),
  )
  const errors: Record<string, string> = {}
  const fields: BzValidateFieldsError = {}
  let firstInvalid: BzFormItemHandle | undefined
  for (const { item, ok } of results) {
    if (ok) continue
    if (!firstInvalid) firstInvalid = item
    const message = item.getError()
    if (item.prop) {
      errors[item.prop] = message ?? '校验失败'
      fields[item.prop] = [message ?? '校验失败']
    }
  }
  return { valid: results.every(({ ok }) => ok), errors, fields, firstInvalid }
}

/** EP 语义结算：callback 形态永不 reject；无 callback 且 rejectOnInvalid=true 时抛 failure */
function settle(result: AggregateResult, callback?: BzFormValidateCallback): boolean {
  if (result.valid) {
    callback?.(true)
    return true
  }
  if (callback) {
    callback(false, result.fields)
    return false
  }
  if (props.rejectOnInvalid) {
    const failure: BzFormValidateFailure = {
      errors: Object.values(result.fields).map((msgs) => new Error(msgs[0] ?? '校验失败')),
      fields: result.fields,
    }
    throw failure
  }
  return false
}

function selectTargets(propsArg?: BzArrayable<string>): BzFormItemHandle[] {
  if (propsArg === undefined) return [...items]
  const list = Array.isArray(propsArg) ? propsArg : [propsArg]
  return items.filter((item) => item.prop !== undefined && list.includes(item.prop))
}

async function validate(callback?: BzFormValidateCallback): Promise<boolean> {
  const result = await validateAll()
  return settle(result, callback)
}

async function validateField(
  propsArg?: BzArrayable<string>,
  callback?: BzFormValidateCallback,
): Promise<boolean> {
  const targets = selectTargets(propsArg)
  if (propsArg !== undefined && targets.length === 0) return true
  const result = await validateAll(targets)
  return settle(result, callback)
}

function clearValidate(propsArg?: BzArrayable<string>): void {
  const list = propsArg === undefined ? undefined : Array.isArray(propsArg) ? propsArg : [propsArg]
  const targets = list ? items.filter((item) => item.prop !== undefined && list.includes(item.prop)) : items
  for (const item of [...targets]) item.clearValidate()
}

function resetFields(propsArg?: BzArrayable<string>): void {
  for (const item of selectTargets(propsArg)) item.resetField()
}

function scrollToField(prop: string): void {
  const target = items.find((item) => item.prop === prop)
  target?.scrollIntoView()
}

async function handleSubmit(): Promise<void> {
  const { valid, errors, firstInvalid } = await validateAll()
  if (valid) {
    emit('submit', props.model)
    return
  }
  firstInvalid?.focusControl()
  emit('invalid', errors)
}

provideBzFormContext({
  get model() {
    return props.model
  },
  disabled,
  labelPosition,
  labelWidth,
  showRequiredMark,
  showMessage,
  inlineMessage,
  requireAsteriskPosition,
  getRules,
  registerItem,
  unregisterItem,
})

watch(
  () => props.rules,
  () => {
    // EP validate-on-rule-change：规则变化后静默重校验（仅刷新已注册字段的错误态，不发 invalid 事件）
    if (props.validateOnRuleChange) void validateAll()
  },
  { deep: true, flush: 'post' },
)

onMounted(() => {
  reportBzDiagnostics({ host: rootRef.value })
})

defineExpose({ validate, validateField, clearValidate, resetFields, scrollToField })
</script>

<template>
  <form
    ref="rootRef"
    class="bz-form"
    :class="{ 'bz-form--disabled': disabled, 'bz-form--inline': inline }"
    :style="formStyle"
    v-bind="attrs"
    novalidate
    @submit.prevent="handleSubmit"
  >
    <slot />
  </form>
</template>

<style scoped>
.bz-form {
  display: flex;
  flex-direction: column;
  gap: var(--bz-comp-form-item-gap);
  font-family: var(--bz-font-family-sans);
  color: var(--bz-color-text-primary);
}

.bz-form--disabled {
  cursor: var(--bz-comp-disable-cursor);
}

.bz-form--inline {
  flex-direction: row;
  flex-wrap: wrap;
  align-items: flex-start;
}
</style>
