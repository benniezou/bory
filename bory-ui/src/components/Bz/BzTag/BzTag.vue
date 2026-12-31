<script setup lang="ts">
import { computed, onMounted, ref, useAttrs } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import type { BzTagProps, BzTagEmits } from './BzTag.types.ts'

defineOptions({ name: 'BzTag', inheritAttrs: false })

const props = withDefaults(defineProps<BzTagProps>(), {
  tone: 'neutral',
  closable: false,
  disabled: false,
  closeLabel: undefined,
})

const emit = defineEmits<BzTagEmits>()

const attrs = useAttrs()
const rootRef = ref<HTMLElement | null>(null)
const label = computed(() => props.closeLabel ?? '移除')

function handleClose(): void {
  if (props.disabled) return
  emit('close')
}

onMounted(() => {
  reportBzDiagnostics({ host: rootRef.value })
})
</script>

<template>
  <span
    ref="rootRef"
    class="bz-tag"
    :class="[`bz-tag--${tone}`, { 'bz-tag--disabled': disabled }]"
    :aria-disabled="disabled ? 'true' : undefined"
    v-bind="attrs"
  >
    <span class="bz-tag__text"><slot /></span>
    <button
      v-if="closable && !disabled"
      type="button"
      class="bz-tag__close"
      :aria-label="label"
      @click.stop="handleClose"
    >
      ×
    </button>
  </span>
</template>

<style scoped>
.bz-tag {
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
}

.bz-tag--primary {
  border-color: var(--bz-color-action-primary);
  background: var(--bz-color-action-soft);
  color: var(--bz-color-action-primary);
}

.bz-tag--success {
  border-color: var(--bz-color-tone-ok-border);
  background: var(--bz-color-tone-ok-bg);
}

.bz-tag--warning {
  border-color: var(--bz-color-tone-warn-border);
  background: var(--bz-color-tone-warn-bg);
}

.bz-tag--danger {
  border-color: var(--bz-color-tone-bad-border);
  background: var(--bz-color-tone-bad-bg);
}

.bz-tag--info {
  border-color: var(--bz-color-tone-info-border);
  background: var(--bz-color-tone-info-bg);
}

.bz-tag--disabled {
  opacity: var(--bz-comp-disabled-opacity);
  cursor: var(--bz-comp-disable-cursor);
}

.bz-tag__text {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.bz-tag__close {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 auto;
  padding: 0;
  border: 0;
  border-radius: var(--bz-radius-pill);
  background: transparent;
  color: inherit;
  font-size: var(--bz-font-size-sm);
  line-height: 1;
  cursor: pointer;
}

.bz-tag__close:focus-visible {
  outline: var(--bz-focus-width) solid var(--bz-comp-focus-border-color);
  outline-offset: var(--bz-comp-focus-ring-offset);
}
</style>
