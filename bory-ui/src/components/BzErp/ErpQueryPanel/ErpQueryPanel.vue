<script setup lang="ts">
import { computed, onMounted, ref, useAttrs, useSlots } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import BzButton from '../../Bz/BzButton/BzButton.vue'
import { nextBzUid } from '../../Bz/_internal/id.ts'
import type { ErpQueryPanelProps, ErpQueryPanelEmits } from './ErpQueryPanel.types.ts'

defineOptions({ name: 'ErpQueryPanel', inheritAttrs: false })

const props = withDefaults(defineProps<ErpQueryPanelProps>(), {
  loading: false,
  collapsible: true,
  defaultExpanded: false,
  columns: 4,
  title: '查询条件',
  searchText: '查询',
  resetText: '重置',
  advancedText: undefined,
})

const emit = defineEmits<ErpQueryPanelEmits>()

const attrs = useAttrs()
const slots = useSlots()
const rootRef = ref<HTMLFormElement | null>(null)
const expanded = ref(props.defaultExpanded)
const advancedId = `bz-erp-query-panel-advanced-${nextBzUid()}`

const hasAdvanced = computed(() => Boolean(slots.advanced))
const advancedVisible = computed(() => (props.collapsible ? expanded.value : true))
const toggleText = computed(
  () => props.advancedText ?? (expanded.value ? '收起' : '展开'),
)

function handleSearch(): void {
  if (props.loading) return
  emit('search')
}

function handleReset(): void {
  emit('reset')
}

function toggleExpanded(): void {
  if (!props.collapsible) return
  expanded.value = !expanded.value
  emit('expand-change', expanded.value)
}

onMounted(() => {
  reportBzDiagnostics({ host: rootRef.value })
})
</script>

<template>
  <form
    ref="rootRef"
    class="bz-erp-query-panel"
    novalidate
    v-bind="attrs"
    @submit.prevent="handleSearch"
  >
    <div class="bz-erp-query-panel__header">
      <h2 class="bz-erp-query-panel__title">{{ title }}</h2>
      <BzButton
        v-if="collapsible && hasAdvanced"
        variant="text"
        
        :aria-expanded="expanded ? 'true' : 'false'"
        :aria-controls="advancedId"
        @click="toggleExpanded"
      >
        {{ toggleText }}
        <span class="bz-erp-query-panel__toggle-icon" aria-hidden="true">
          {{ expanded ? '▴' : '▾' }}
        </span>
      </BzButton>
    </div>

    <div class="bz-erp-query-panel__body">
      <div
        class="bz-erp-query-panel__grid"
        :class="`bz-erp-query-panel__grid--${columns}`"
      >
        <slot />
      </div>

      <div
        v-if="hasAdvanced"
        v-show="advancedVisible"
        :id="advancedId"
        class="bz-erp-query-panel__advanced"
        :class="`bz-erp-query-panel__grid--${columns}`"
        :data-columns="columns"
      >
        <slot name="advanced" />
      </div>
    </div>

    <div class="bz-erp-query-panel__footer">
      <div class="bz-erp-query-panel__actions">
        <slot name="actions" />
      </div>
      <div class="bz-erp-query-panel__buttons">
        <BzButton variant="secondary" :disabled="loading" @click="handleReset">
          {{ resetText }}
        </BzButton>
        <BzButton variant="primary" native-type="submit" :loading="loading">
          {{ searchText }}
        </BzButton>
      </div>
    </div>
  </form>
</template>

<style scoped>
.bz-erp-query-panel {
  display: flex;
  flex-direction: column;
  gap: var(--bz-space-stack-base);
  padding: var(--bz-comp-panel-padding);
  border: var(--bz-border-width) solid var(--bz-color-border-default);
  border-radius: var(--bz-comp-panel-radius);
  background: var(--bz-comp-panel-bg);
  color: var(--bz-comp-panel-text);
  font-family: var(--bz-font-family-sans);
}

.bz-erp-query-panel__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--bz-comp-panel-header-gap);
}

.bz-erp-query-panel__title {
  margin: 0;
  color: var(--bz-color-text-primary);
  font-size: var(--bz-font-size-lg);
  font-weight: 600;
  line-height: var(--bz-line-height-tight);
}

.bz-erp-query-panel__toggle-icon {
  display: inline-block;
  margin-left: var(--bz-space-inline-xs);
}

.bz-erp-query-panel__body {
  display: flex;
  flex-direction: column;
  gap: var(--bz-space-stack-sm);
}

.bz-erp-query-panel__grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: var(--bz-space-gap-base);
  align-items: start;
}

.bz-erp-query-panel__grid--1 {
  grid-template-columns: repeat(1, minmax(0, 1fr));
}

.bz-erp-query-panel__grid--2 {
  grid-template-columns: repeat(2, minmax(0, 1fr));
}

.bz-erp-query-panel__grid--3 {
  grid-template-columns: repeat(3, minmax(0, 1fr));
}

.bz-erp-query-panel__grid--4 {
  grid-template-columns: repeat(4, minmax(0, 1fr));
}

.bz-erp-query-panel__advanced {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: var(--bz-space-gap-base);
  align-items: start;
  padding-top: var(--bz-space-stack-sm);
  border-top: var(--bz-border-width) solid var(--bz-color-border-subtle);
}

.bz-erp-query-panel__advanced[data-columns='1'] {
  grid-template-columns: repeat(1, minmax(0, 1fr));
}

.bz-erp-query-panel__advanced[data-columns='2'] {
  grid-template-columns: repeat(2, minmax(0, 1fr));
}

.bz-erp-query-panel__advanced[data-columns='3'] {
  grid-template-columns: repeat(3, minmax(0, 1fr));
}

.bz-erp-query-panel__advanced[data-columns='4'] {
  grid-template-columns: repeat(4, minmax(0, 1fr));
}

.bz-erp-query-panel__footer {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: var(--bz-comp-panel-footer-gap);
}

.bz-erp-query-panel__actions,
.bz-erp-query-panel__buttons {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--bz-comp-control-gap);
}

.bz-erp-query-panel__actions:empty {
  display: none;
}

@media (max-width: 80em) {
  .bz-erp-query-panel__grid--4 {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }

  .bz-erp-query-panel__advanced[data-columns='4'] {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}

@media (max-width: 60em) {
  .bz-erp-query-panel__grid--3,
  .bz-erp-query-panel__grid--4 {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .bz-erp-query-panel__advanced[data-columns='3'],
  .bz-erp-query-panel__advanced[data-columns='4'] {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 40em) {
  .bz-erp-query-panel__grid,
  .bz-erp-query-panel__advanced {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
