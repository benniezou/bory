<script setup lang="ts">
import { computed, onMounted, ref, useAttrs } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import BzTag from '../../Bz/BzTag/BzTag.vue'
import { resolveErpDictItems } from './dict-resolve.ts'
import type { ErpDictOption, ErpDictTagProps } from './ErpDictTag.types.ts'

defineOptions({ name: 'ErpDictTag', inheritAttrs: false })

const props = withDefaults(defineProps<ErpDictTagProps>(), {
  value: undefined,
  options: undefined,
  dictType: undefined,
  provider: undefined,
  separator: ',',
  showValue: true,
})

const attrs = useAttrs()
const rootRef = ref<HTMLElement | null>(null)

const resolvedOptions = computed<ErpDictOption[]>(() => {
  if (props.options !== undefined) return props.options
  if (props.provider && props.dictType) return props.provider.get(props.dictType) ?? []
  return []
})

const items = computed(() =>
  resolveErpDictItems(props.value, resolvedOptions.value, props.separator, props.showValue),
)

onMounted(() => {
  reportBzDiagnostics({ host: rootRef.value })
})
</script>

<template>
  <span ref="rootRef" class="bz-erp-dict-tag" v-bind="attrs">
    <BzTag v-for="item in items" :key="item.key" :tone="item.tone">
      {{ item.label }}
    </BzTag>
  </span>
</template>

<style scoped>
.bz-erp-dict-tag {
  display: inline-flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--bz-comp-tag-gap);
}
</style>
