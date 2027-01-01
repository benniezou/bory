<script setup lang="ts">
import { computed, onMounted, ref, useAttrs } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import type { BzCheckTagProps, BzCheckTagEmits } from './BzCheckTag.types.ts'

defineOptions({ name: 'BzCheckTag', inheritAttrs: false })

const props = withDefaults(defineProps<BzCheckTagProps>(), {
  checked: undefined,
  disabled: false,
})

const emit = defineEmits<BzCheckTagEmits>()

const attrs = useAttrs()
const rootRef = ref<HTMLElement | null>(null)
const internalChecked = ref(false)

/** checked 传入即受控；否则用内部状态 */
const controlled = computed(() => props.checked !== undefined)
const checked = computed(() => (controlled.value ? props.checked === true : internalChecked.value))
const effectiveDisabled = computed(() => props.disabled)

function handleClick(): void {
  if (effectiveDisabled.value) return
  const next = !checked.value
  if (!controlled.value) internalChecked.value = next
  emit('update:checked', next)
  emit('change', next)
}

onMounted(() => {
  reportBzDiagnostics({ host: rootRef.value })
})
</script>

<template>
  <button
    ref="rootRef"
    type="button"
    class="bz-check-tag"
    :class="{
      'bz-check-tag--checked': checked,
      'bz-check-tag--disabled': effectiveDisabled,
    }"
    :aria-pressed="checked ? 'true' : 'false'"
    :disabled="effectiveDisabled"
    v-bind="attrs"
    @click="handleClick"
  >
    <svg
      v-if="checked"
      class="bz-check-tag__icon"
      viewBox="0 0 16 16"
      fill="none"
      stroke="currentColor"
      stroke-width="2"
      stroke-linecap="round"
      stroke-linejoin="round"
      aria-hidden="true"
    >
      <path d="M2.5 8.5l3.5 3.5 7.5-8" />
    </svg>
    <span class="bz-check-tag__text"><slot /></span>
  </button>
</template>

<style scoped>
/* 结构/令牌复用 BzTag（--bz-comp-tag-*），只增加「按下态」差异：
   勾选图标 + 字重 + 主色边框，选中不依赖单一颜色区分 */
.bz-check-tag {
  display: inline-flex;
  align-items: center;
  gap: var(--bz-comp-tag-gap);
  max-width: 100%;
  height: var(--bz-comp-tag-height);
  padding: 0 var(--bz-comp-tag-padding-x);
  border: var(--bz-border-width) solid var(--bz-color-tone-mute-border);
  border-radius: var(--bz-radius-chip);
  background: var(--bz-color-tone-mute-bg);
  color: var(--bz-color-text-primary);
  font-family: var(--bz-font-family-sans);
  font-size: var(--bz-font-size-xs);
  line-height: var(--bz-line-height-tight);
  white-space: nowrap;
  cursor: pointer;
  box-sizing: border-box;
  transition:
    background var(--bz-duration-fast) ease,
    border-color var(--bz-duration-fast) ease,
    color var(--bz-duration-fast) ease;
}

.bz-check-tag:hover:not(:disabled) {
  border-color: var(--bz-color-action-primary);
}

.bz-check-tag:focus-visible {
  outline: var(--bz-comp-focus-ring-width) solid var(--bz-comp-focus-border-color);
  outline-offset: var(--bz-comp-focus-ring-offset);
}

.bz-check-tag--checked {
  border-color: var(--bz-color-action-primary);
  background: var(--bz-color-action-soft);
  color: var(--bz-color-action-primary);
  font-weight: var(--bz-comp-check-tag-font-weight);
}

.bz-check-tag--disabled {
  opacity: var(--bz-comp-disabled-opacity);
  cursor: var(--bz-comp-disable-cursor);
}

.bz-check-tag__icon {
  flex: 0 0 auto;
  width: var(--bz-comp-check-tag-icon-size);
  height: var(--bz-comp-check-tag-icon-size);
}

.bz-check-tag__text {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>
