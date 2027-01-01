<!--
  BzColorPicker · BZ 基础件（EP el-color-picker 替代）
  · 取色优先原生 <input type="color">（零第三方颜色依赖，hex 归一为自研纯函数）
  · 触发器为可聚焦 button，可访问名称包含当前具体色值（如「选择颜色 #3b82f6」/「未选择」）
  · 色值仅经 CSS 自定义属性注入样式承载（门禁：样式零字面色值），空值走 token 兜底
  · 弹层复用 _internal/floating（useBzFloating），Esc / 外点关闭、Esc 与选色后焦点还原（规则 §4）
  · change 仅在确认选择（预设点击 / 原生 change）时触发，面板内 input 实时同步 modelValue
  · 0 用量不实现：show-alpha、color-format、size（见批次报告映射表）
-->
<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, useAttrs, watch } from 'vue'
import { useBzFloating } from '../_internal/floating.ts'
import { normalizeHexColor, resolveNativeColor } from '../_internal/color-math.ts'
import { useBzFormItemContext } from '../_internal/formContext.ts'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import type { BzColorPickerProps, BzColorPickerEmits } from './BzColorPicker.types.ts'

defineOptions({ name: 'BzColorPicker', inheritAttrs: false })

const props = withDefaults(defineProps<BzColorPickerProps>(), {
  modelValue: null,
  predefine: () => [],
  disabled: false,
  name: undefined,
  ariaLabel: undefined,
})

const emit = defineEmits<BzColorPickerEmits>()

const attrs = useAttrs()
const formItem = useBzFormItemContext()
/** <BzForm disabled> 整表禁用必须下发（form-state-registry 判据 C 的并集表达式） */
const effectiveDisabled = computed(() => props.disabled || (formItem?.disabled.value ?? false))
/** 错误/提示文案经 aria-describedby 关联到触发器 */
const describedBy = computed(() => formItem?.describedBy.value)
const rootRef = ref<HTMLElement | null>(null)
const triggerRef = ref<HTMLElement | null>(null)
const panelRef = ref<HTMLElement | null>(null)

const normalized = computed<string | null>(() => normalizeHexColor(props.modelValue))
const colorText = computed(() => normalized.value ?? '未选择')
const triggerAriaLabel = computed(() => `${props.ariaLabel ?? '选择颜色'} ${colorText.value}`)
const nativeColor = computed(() => resolveNativeColor(normalized.value))

const triggerStyle = computed<Record<string, string>>(() => ({
  '--bz-color-picker-value': normalized.value ?? 'var(--bz-comp-color-picker-empty-bg)',
}))

const presetColors = computed<string[]>(() =>
  (props.predefine ?? [])
    .map((item) => normalizeHexColor(item))
    .filter((item): item is string => item !== null),
)

function presetStyle(hex: string): Record<string, string> {
  return { '--bz-color-picker-value': hex }
}

/* ---------------- 弹层开合 ---------------- */

const open = ref(false)
const { style: floatingStyle, update: updateFloating } = useBzFloating(triggerRef, panelRef, {
  placement: 'bottom',
  open,
})

function togglePanel(): void {
  if (effectiveDisabled.value) return
  open.value = !open.value
}

function closePanel(): void {
  open.value = false
}

function closePanelAndRestoreFocus(): void {
  closePanel()
  triggerRef.value?.focus()
}

function handleRootKeydown(event: Event): void {
  if ((event as KeyboardEvent).key !== 'Escape' || !open.value) return
  event.preventDefault()
  closePanelAndRestoreFocus()
}

function handleDocumentPointerDown(event: Event): void {
  const target = event.target as Node | null
  if (!target) return
  if (rootRef.value?.contains(target) || panelRef.value?.contains(target)) return
  closePanel()
}

watch(open, (isOpen) => {
  if (typeof document === 'undefined') return
  if (isOpen) document.addEventListener('mousedown', handleDocumentPointerDown)
  else document.removeEventListener('mousedown', handleDocumentPointerDown)
})

watch(open, (isOpen) => {
  if (isOpen) void nextTick(updateFloating)
})

/* ---------------- 取值（change 确认语义） ---------------- */

function commit(next: string | null): void {
  if (next !== normalized.value) emit('update:modelValue', next)
  emit('change', next)
}

function handleNativeInput(event: Event): void {
  const next = normalizeHexColor((event.target as HTMLInputElement).value)
  if (next !== normalized.value) emit('update:modelValue', next)
}

function handleNativeChange(event: Event): void {
  commit(normalizeHexColor((event.target as HTMLInputElement).value))
  closePanelAndRestoreFocus()
}

function handlePresetClick(hex: string): void {
  commit(hex)
  closePanelAndRestoreFocus()
}

/* ---------------- 生命周期与诊断 ---------------- */

onMounted(() => {
  reportBzDiagnostics({ host: rootRef.value })
})

onBeforeUnmount(() => {
  if (typeof document === 'undefined') return
  document.removeEventListener('mousedown', handleDocumentPointerDown)
})

defineExpose({ open: () => togglePanel(), close: closePanel, focus: () => triggerRef.value?.focus() })
</script>

<template>
  <div
    ref="rootRef"
    class="bz-color-picker"
    :class="{ 'bz-color-picker--disabled': effectiveDisabled }"
    v-bind="attrs"
    @keydown="handleRootKeydown"
  >
    <button
      ref="triggerRef"
      type="button"
      class="bz-color-picker__trigger"
      :style="triggerStyle"
      :disabled="effectiveDisabled"
      :aria-disabled="effectiveDisabled ? 'true' : undefined"
      :aria-describedby="describedBy"
      aria-haspopup="dialog"
      :aria-expanded="open ? 'true' : 'false'"
      :aria-label="triggerAriaLabel"
      @click="togglePanel"
    >
      <span class="bz-color-picker__swatch" aria-hidden="true" />
      <span class="bz-color-picker__label">{{ colorText }}</span>
    </button>
    <input
      v-if="props.name"
      type="hidden"
      :name="props.name"
      :value="normalized ?? ''"
    />
    <div
      v-if="open"
      ref="panelRef"
      class="bz-color-picker__panel"
      role="dialog"
      aria-label="选择颜色"
      :style="floatingStyle"
    >
      <p class="bz-color-picker__group-label">自定义</p>
      <input
        class="bz-color-picker__native"
        type="color"
        aria-label="自定义颜色"
        :value="nativeColor"
        @input="handleNativeInput"
        @change="handleNativeChange"
      />
      <template v-if="presetColors.length">
        <p class="bz-color-picker__group-label">预设颜色</p>
        <div class="bz-color-picker__presets" role="group" aria-label="预设颜色">
          <button
            v-for="hex in presetColors"
            :key="hex"
            type="button"
            class="bz-color-picker__preset"
            :style="presetStyle(hex)"
            :aria-label="`预设颜色 ${hex}`"
            @click="handlePresetClick(hex)"
          />
        </div>
      </template>
    </div>
  </div>
</template>

<style scoped>
.bz-color-picker {
  position: relative;
  display: inline-flex;
  font-family: var(--bz-font-family-sans);
}

.bz-color-picker__trigger {
  display: inline-flex;
  align-items: center;
  gap: var(--bz-comp-color-picker-gap);
  min-width: var(--bz-comp-color-picker-trigger-min-width);
  height: var(--bz-comp-color-picker-trigger-height);
  padding: 0 var(--bz-comp-color-picker-trigger-padding-x);
  border: var(--bz-border-width) solid var(--bz-comp-color-picker-border);
  border-radius: var(--bz-comp-color-picker-radius);
  background: var(--bz-comp-color-picker-bg);
  color: var(--bz-comp-color-picker-text);
  font-size: var(--bz-font-size-sm);
  cursor: pointer;
  transition:
    border-color var(--bz-duration-fast) ease,
    box-shadow var(--bz-duration-fast) ease;
}

.bz-color-picker__swatch {
  flex: none;
  width: var(--bz-comp-color-picker-swatch-size);
  height: var(--bz-comp-color-picker-swatch-size);
  border: var(--bz-border-width) solid var(--bz-comp-color-picker-swatch-border);
  border-radius: var(--bz-radius-chip);
  /* 色值由 :style 注入的自定义属性承载，空值回退 token */
  background: var(--bz-color-picker-value, var(--bz-comp-color-picker-empty-bg));
}

.bz-color-picker__label {
  font-variant-numeric: tabular-nums;
}

.bz-color-picker__trigger:focus-visible {
  outline: var(--bz-comp-focus-ring-width) solid var(--bz-comp-focus-border-color);
  outline-offset: var(--bz-comp-focus-ring-offset);
}

/* 禁用只改颜色与光标，不改盒高（门禁 §3.9） */
.bz-color-picker--disabled .bz-color-picker__trigger {
  opacity: var(--bz-comp-disabled-opacity);
  cursor: var(--bz-comp-disable-cursor);
}

.bz-color-picker__panel {
  display: flex;
  flex-direction: column;
  gap: var(--bz-comp-color-picker-panel-gap);
  width: var(--bz-comp-color-picker-panel-width);
  padding: var(--bz-comp-color-picker-panel-padding);
  border: var(--bz-border-width) solid var(--bz-comp-popper-border);
  border-radius: var(--bz-comp-popper-radius);
  background: var(--bz-comp-popper-bg);
  box-shadow: var(--bz-comp-popper-elevation);
}

.bz-color-picker__group-label {
  margin: 0;
  font-size: var(--bz-font-size-sm);
  color: var(--bz-comp-panel-text);
}

.bz-color-picker__native {
  width: 100%;
  height: var(--bz-comp-color-picker-native-height);
  border: var(--bz-border-width) solid var(--bz-comp-color-picker-border);
  border-radius: var(--bz-radius-chip);
  background: var(--bz-comp-color-picker-bg);
  cursor: pointer;
}

.bz-color-picker__native:focus-visible {
  outline: var(--bz-comp-focus-ring-width) solid var(--bz-comp-focus-border-color);
  outline-offset: var(--bz-comp-focus-ring-offset);
}

.bz-color-picker__presets {
  display: flex;
  flex-wrap: wrap;
  gap: var(--bz-comp-color-picker-preset-gap);
}

.bz-color-picker__preset {
  width: var(--bz-comp-color-picker-preset-size);
  height: var(--bz-comp-color-picker-preset-size);
  padding: 0;
  border: var(--bz-border-width) solid var(--bz-comp-color-picker-swatch-border);
  border-radius: var(--bz-radius-chip);
  /* 预设色同样经自定义属性注入，样式零字面值 */
  background: var(--bz-color-picker-value);
  cursor: pointer;
}

.bz-color-picker__preset:focus-visible {
  outline: var(--bz-comp-focus-ring-width) solid var(--bz-comp-focus-border-color);
  outline-offset: var(--bz-comp-focus-ring-offset);
}

@media (prefers-reduced-motion: reduce) {
  .bz-color-picker__trigger {
    transition: none;
  }
}
</style>
