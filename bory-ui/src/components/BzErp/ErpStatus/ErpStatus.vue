<script setup lang="ts">
import { computed, onMounted, ref, useAttrs } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import { useBzStatusProvider } from './ErpStatus.context.ts'
import { resolveErpStatus } from './status-registry.ts'
import type { ErpStatusProps } from './ErpStatus.types.ts'

defineOptions({ name: 'ErpStatus', inheritAttrs: false })

const props = withDefaults(defineProps<ErpStatusProps>(), {
  domain: 'common',
  label: undefined,
})

const attrs = useAttrs()
const rootRef = ref<HTMLElement | null>(null)
const provider = useBzStatusProvider()

const resolved = computed(() =>
  resolveErpStatus(props.status, props.domain, provider, props.label),
)

onMounted(() => {
  reportBzDiagnostics({ host: rootRef.value })
})
</script>

<template>
  <span
    ref="rootRef"
    class="bz-erp-status"
    :class="`bz-erp-status--${resolved.tone}`"
    :aria-label="resolved.label"
    v-bind="attrs"
  >
    <span class="bz-erp-status__dot" aria-hidden="true" />
    <span v-if="resolved.icon" class="bz-erp-status__icon" aria-hidden="true">
      {{ resolved.icon }}
    </span>
    <span class="bz-erp-status__label">{{ resolved.label }}</span>
  </span>
</template>

<style scoped>
.bz-erp-status {
  display: inline-flex;
  align-items: center;
  gap: var(--bz-comp-status-gap);
  max-width: 100%;
  padding: var(--bz-space-inline-xs) var(--bz-comp-status-padding-x);
  border: var(--bz-border-width) solid var(--bz-color-tone-mute-border);
  border-radius: var(--bz-radius-chip);
  background: var(--bz-color-tone-mute-bg);
  color: var(--bz-color-text-primary);
  font-family: var(--bz-font-family-sans);
  font-size: var(--bz-font-size-xs);
  line-height: var(--bz-line-height-tight);
  white-space: nowrap;
}

.bz-erp-status--info {
  border-color: var(--bz-color-tone-info-border);
  background: var(--bz-color-tone-info-bg);
}

.bz-erp-status--success {
  border-color: var(--bz-color-tone-ok-border);
  background: var(--bz-color-tone-ok-bg);
}

.bz-erp-status--warning {
  border-color: var(--bz-color-tone-warn-border);
  background: var(--bz-color-tone-warn-bg);
}

.bz-erp-status--danger {
  border-color: var(--bz-color-tone-bad-border);
  background: var(--bz-color-tone-bad-bg);
}

.bz-erp-status__dot {
  flex: 0 0 auto;
  width: var(--bz-space-inline-xs);
  height: var(--bz-space-inline-xs);
  border-radius: var(--bz-radius-pill);
  background: var(--bz-color-text-tertiary);
}

.bz-erp-status--info .bz-erp-status__dot {
  background: var(--bz-color-status-info);
}

.bz-erp-status--success .bz-erp-status__dot {
  background: var(--bz-color-status-success);
}

.bz-erp-status--warning .bz-erp-status__dot {
  background: var(--bz-color-status-warning);
}

.bz-erp-status--danger .bz-erp-status__dot {
  background: var(--bz-color-status-danger);
}

.bz-erp-status__icon {
  flex: 0 0 auto;
}

.bz-erp-status__label {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>
