<script setup lang="ts">
/**
 * BzSwitch · T-19
 * 原生 button[role=switch]，无第三方依赖；轨迹与拇指尺寸全部来自图标令牌，
 * 因此三档密度下轨迹不会与控件高度脱节。
 */
import { computed, onMounted, ref } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import { useBzFormItemContext } from '../_internal/formContext.ts'
import type { BzSwitchProps, BzSwitchEmits } from './BzSwitch.types.ts'

defineOptions({ name: 'BzSwitch' })

const props = withDefaults(defineProps<BzSwitchProps>(), {
  modelValue: false,
  activeValue: true,
  inactiveValue: false,
  disabled: false,
  label: undefined,
  id: undefined,
  name: undefined,
})

const emit = defineEmits<BzSwitchEmits>()

/**
 * 禁用继承：props.disabled 与祖先 <BzForm disabled> / <BzFormItem> 的上下文取并集。
 * 与 BzInput / BzSelect / BzCheckbox / BzRadio 同一权威，避免「表单整体禁用时本控件仍可点」。
 */
const formItem = useBzFormItemContext()
const effectiveDisabled = computed(() => props.disabled || (formItem?.disabled.value ?? false))

/** 文案关联：错误/提示（errorId + hintId）必须被 aria-describedby 引用，否则读屏读不到错在哪 */
const describedBy = computed(() => formItem?.describedBy.value)

/**
 * 名称关联：`button[role=switch]` 不是 labelable 元素，`<label for>` 不会给它名称，
 * 没有自身 `label` prop 时必须显式指到表单行的 labelId（否则读屏只有「开关」没有字段名）。
 * id 优先取调用方传入，其次取表单下发的 inputId，让 `<label for>` 至少能解析到真实元素。
 */
const effectiveId = computed(() => props.id ?? formItem?.inputId)
const labelledBy = computed(() =>
  props.label || !formItem?.hasLabel.value ? undefined : formItem.labelId,
)

const checked = computed(() => props.modelValue === props.activeValue)

function toggle(): void {
  if (effectiveDisabled.value) return
  const next = checked.value ? props.inactiveValue : props.activeValue
  emit('update:modelValue', next)
  emit('change', next)
}

const rootRef = ref<HTMLElement | null>(null)

// BZ-R02：挂载即上报（host 取本组件根，局部密度容器不被误报为「未初始化」）
onMounted(() => {
  reportBzDiagnostics({ host: rootRef.value })
})
</script>

<template>
  <button
    ref="rootRef"
    :id="effectiveId"
    type="button"
    role="switch"
    class="bz-switch"
    :class="{ 'bz-switch--checked': checked, 'bz-switch--disabled': effectiveDisabled }"
    :name="name"
    :aria-checked="checked ? 'true' : 'false'"
    :aria-label="label"
    :aria-labelledby="labelledBy"
    :aria-describedby="describedBy"
    :disabled="effectiveDisabled"
    @click="toggle"
  >
    <span class="bz-switch__track" aria-hidden="true">
      <span class="bz-switch__thumb" />
    </span>
    <span v-if="$slots.default" class="bz-switch__label"><slot /></span>
  </button>
</template>

<style>
.bz-switch {
  display: inline-flex;
  align-items: center;
  gap: var(--bz-comp-control-gap);
  height: var(--bz-comp-control-height);
  padding: 0;
  border: 0;
  background: transparent;
  font-family: var(--bz-font-family-sans);
  font-size: var(--bz-comp-control-font-size);
  line-height: var(--bz-line-height-tight);
  color: var(--bz-comp-input-text);
  cursor: pointer;
}

.bz-switch:focus-visible {
  /* role=switch 不产生 border-color 变化，外圈即唯一线索，必须用高对比令牌 */
  outline: var(--bz-comp-focus-ring-width) solid var(--bz-comp-focus-border-color);
  outline-offset: var(--bz-comp-focus-ring-offset);
  border-radius: var(--bz-comp-control-radius);
}

.bz-switch__track {
  position: relative;
  display: inline-flex;
  flex: none;
  align-items: center;
  box-sizing: border-box;
  width: calc(var(--bz-comp-icon-size) * 2 + var(--bz-space-inline-xs) * 3);
  height: calc(var(--bz-comp-icon-size) + var(--bz-space-inline-xs) * 2);
  border: var(--bz-border-width) solid var(--bz-comp-input-border);
  border-radius: var(--bz-radius-pill);
  background: var(--bz-comp-input-bg);
  transition: background-color var(--bz-duration-fast) ease;
}

.bz-switch__thumb {
  position: absolute;
  left: var(--bz-space-inline-xs);
  width: var(--bz-comp-icon-size);
  height: var(--bz-comp-icon-size);
  border-radius: var(--bz-radius-pill);
  background: var(--bz-color-surface-hover);
  transition: transform var(--bz-duration-fast) ease;
}

.bz-switch--checked .bz-switch__track {
  border-color: var(--bz-color-action-primary);
  background: var(--bz-color-action-primary);
}

.bz-switch--checked .bz-switch__thumb {
  transform: translateX(calc(var(--bz-comp-icon-size) + var(--bz-space-inline-xs)));
  background: var(--bz-color-action-primary-text);
}

.bz-switch__label {
  white-space: nowrap;
}

.bz-switch--disabled {
  opacity: var(--bz-comp-disabled-opacity);
  cursor: var(--bz-comp-disable-cursor);
}
</style>
