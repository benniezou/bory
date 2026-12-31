<script setup lang="ts">
/**
 * BzTextarea · T-17 衍生
 * autosize 用原生 scrollHeight 计算，不引入第三方自适应库；三档密度只影响字号与内距。
 */
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import { nextBzId } from '../_internal/id.ts'
import { useBzFormItemContext } from '../_internal/formContext.ts'
import type { BzTextareaProps, BzTextareaEmits } from './BzTextarea.types.ts'

defineOptions({ name: 'BzTextarea' })

const props = withDefaults(defineProps<BzTextareaProps>(), {
  modelValue: '',
  rows: 3,
  autosize: false,
  maxlength: undefined,
  disabled: false,
  readonly: false,
  invalid: false,
  id: undefined,
  name: undefined,
  placeholder: undefined,
  ariaLabel: undefined,
})

const emit = defineEmits<BzTextareaEmits>()

/** 禁用继承：props.disabled 与祖先 <BzForm disabled> / <BzFormItem> 上下文取并集（与 BzInput 同一权威） */
const formItem = useBzFormItemContext()
const effectiveDisabled = computed(() => props.disabled || (formItem?.disabled.value ?? false))

/** 校验态继承：<BzFormItem> 校验失败时控件必须描红并暴露 aria-invalid（与 BzInput 同一权威） */
const effectiveInvalid = computed(() => props.invalid || (formItem?.invalid.value ?? false))

/**
 * 文案关联：<BzFormItem> 的错误/提示（errorId + hintId）必须被 aria-describedby 引用。
 * 缺这一条时，读屏只知道「invalid」却读不到错在哪 —— 与 disabled/invalid 同一类漏接。
 */
const describedBy = computed(() => formItem?.describedBy.value)

const fallbackId = nextBzId('bz-textarea')
const inputId = computed(() => props.id ?? fallbackId)
const fieldRef = ref<HTMLTextAreaElement | null>(null)

function lineHeight(): number {
  const el = fieldRef.value
  if (!el) return 0
  const styles = getComputedStyle(el)
  const value = Number.parseFloat(styles.lineHeight || '0')
  if (Number.isFinite(value) && value > 0) return value
  const fontSize = Number.parseFloat(styles.fontSize || '0')
  return Number.isFinite(fontSize) ? fontSize * 1.4 : 0
}

async function syncHeight(): Promise<void> {
  if (!props.autosize) return
  await nextTick()
  const el = fieldRef.value
  if (!el) return
  const config = typeof props.autosize === 'object' ? props.autosize : {}
  const minRows = config.minRows ?? props.rows
  const maxRows = config.maxRows
  const unit = lineHeight()
  el.style.height = 'auto'
  const border = el.offsetHeight - el.clientHeight
  let height = el.scrollHeight + border
  if (unit > 0 && minRows) height = Math.max(height, unit * minRows + border)
  if (unit > 0 && maxRows) height = Math.min(height, unit * maxRows + border)
  el.style.height = `${Math.round(height)}px`
  el.style.overflowY = el.scrollHeight + border > height ? 'auto' : 'hidden'
}

function onInput(event: Event): void {
  const target = event.target as HTMLTextAreaElement
  emit('update:modelValue', target.value)
  void syncHeight()
}

onMounted(() => {
  // BZ-R02：挂载即上报（host 取本控件元素，局部密度容器不被误报为「未初始化」）
  reportBzDiagnostics({ host: fieldRef.value })
  void syncHeight()
})

watch(
  () => props.modelValue,
  () => {
    void syncHeight()
  },
)
</script>

<template>
  <textarea
    :id="inputId"
    ref="fieldRef"
    class="bz-textarea__field"
    :class="{
      'bz-textarea--disabled': effectiveDisabled,
      'bz-textarea--readonly': readonly,
      'bz-textarea--invalid': effectiveInvalid,
    }"
    :name="name"
    :rows="rows"
    :maxlength="maxlength"
    :placeholder="placeholder"
    :disabled="effectiveDisabled"
    :readonly="readonly"
    :aria-label="ariaLabel"
    :aria-invalid="effectiveInvalid ? 'true' : undefined"
    :aria-describedby="describedBy"
    :value="modelValue"
    @input="onInput"
    @change="emit('change', ($event.target as HTMLTextAreaElement).value)"
  />
</template>

<style>
.bz-textarea__field {
  display: block;
  width: 100%;
  box-sizing: border-box;
  padding: var(--bz-space-inline-xs) var(--bz-comp-control-padding-x);
  background: var(--bz-comp-input-bg);
  border: var(--bz-border-width) solid var(--bz-comp-input-border);
  border-radius: var(--bz-comp-control-radius);
  font-family: var(--bz-font-family-sans);
  font-size: var(--bz-comp-control-font-size);
  line-height: var(--bz-line-height-tight);
  color: var(--bz-comp-input-text);
  resize: vertical;
  transition: border-color var(--bz-duration-fast) ease;
}

.bz-textarea__field:focus {
  outline: none;
  border-color: var(--bz-comp-focus-border-color);
  box-shadow: 0 0 0 var(--bz-comp-focus-ring-width) var(--bz-comp-focus-ring-color);
}

.bz-textarea__field::placeholder {
  color: var(--bz-comp-input-placeholder);
}

.bz-textarea--disabled {
  opacity: var(--bz-comp-disabled-opacity);
  cursor: var(--bz-comp-disable-cursor);
  resize: none;
}

.bz-textarea--readonly {
  background: var(--bz-comp-readonly-bg);
  color: var(--bz-comp-readonly-text);
}

.bz-textarea--invalid {
  border-color: var(--bz-comp-input-error-border);
  background: var(--bz-comp-input-error-bg);
}
</style>
