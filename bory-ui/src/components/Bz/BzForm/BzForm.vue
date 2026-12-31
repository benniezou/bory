<script setup lang="ts">
import { computed, onMounted, ref, useAttrs } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import {
  provideBzFormContext,
  type BzFormItemHandle,
  type BzFormLabelPosition,
} from '../_internal/formContext.ts'
import { normalizeBzFormRuleList } from '../_internal/validation.ts'
import type { BzFormProps, BzFormRule, BzFormTrigger, BzFormEmits } from './BzForm.types.ts'

defineOptions({ name: 'BzForm', inheritAttrs: false })

const props = withDefaults(defineProps<BzFormProps>(), {
  rules: () => ({}),
  disabled: false,
  labelPosition: 'left',
  labelWidth: undefined,
  showRequiredMark: true,
})

const emit = defineEmits<BzFormEmits>()

const attrs = useAttrs()
const rootRef = ref<HTMLElement | null>(null)
const items: BzFormItemHandle[] = []

const disabled = computed(() => props.disabled)
const labelPosition = computed<BzFormLabelPosition>(() => props.labelPosition)
const labelWidth = computed(() => props.labelWidth)
const showRequiredMark = computed(() => props.showRequiredMark)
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

async function validateAll(): Promise<{
  valid: boolean
  errors: Record<string, string>
  firstInvalid?: BzFormItemHandle
}> {
  const snapshot = [...items]
  const results = await Promise.all(
    snapshot.map(async (item) => ({ item, ok: await item.validate('submit') })),
  )
  const errors: Record<string, string> = {}
  let firstInvalid: BzFormItemHandle | undefined
  for (const { item, ok } of results) {
    if (ok) continue
    if (!firstInvalid) firstInvalid = item
    const message = item.getError()
    if (item.prop) {
      errors[item.prop] = message ?? '校验失败'
    }
  }
  return { valid: results.every(({ ok }) => ok), errors, firstInvalid }
}

async function validate(): Promise<boolean> {
  const result = await validateAll()
  return result.valid
}

async function validateField(prop: string): Promise<boolean> {
  const targets = items.filter((item) => item.prop === prop)
  if (targets.length === 0) return true
  const results = await Promise.all(targets.map((item) => item.validate('submit')))
  return results.every(Boolean)
}

function clearValidate(prop?: string): void {
  const targets = prop ? items.filter((item) => item.prop === prop) : items
  for (const item of targets) item.clearValidate()
}

function resetFields(): void {
  for (const item of [...items]) item.resetField()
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
  getRules,
  registerItem,
  unregisterItem,
})

onMounted(() => {
  reportBzDiagnostics({ host: rootRef.value })
})

defineExpose({ validate, validateField, clearValidate, resetFields })
</script>

<template>
  <form
    ref="rootRef"
    class="bz-form"
    :class="{ 'bz-form--disabled': disabled }"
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
</style>
