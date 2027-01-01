<!--
  BzCollapse · BZ 基础组件（真实现，不包壳 Element Plus）
  职责：持有「哪些面板展开」这一组状态，向下通过 collapseContext 暴露读/写入口。
  - modelValue === undefined 为非受控（EP 实测 2/2 调用点即此用法）；传值即完全受控，组件绝不自改；
  - accordion 与多选互斥：accordion 下把受控数组裁到第一项并抛 DEV 诊断，不静默多项展开；
  - 不渲染任何可聚焦原语：标题按钮属于 BzCollapseItem，本组件只做状态与外观容器。
-->
<script setup lang="ts">
import { computed, onMounted, ref, useAttrs, watch } from 'vue'
import { reportBzDiagnosticOnce, reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import {
  normalizeBzCollapseModelValue,
  provideBzCollapseContext,
  type BzCollapseName,
} from '../_internal/collapseContext.ts'
import type { BzCollapseProps, BzCollapseEmits } from './BzCollapse.types.ts'

defineOptions({ name: 'BzCollapse', inheritAttrs: false })

const props = withDefaults(defineProps<BzCollapseProps>(), {
  modelValue: undefined,
  accordion: false,
})

const emit = defineEmits<BzCollapseEmits>()
const attrs = useAttrs()
const rootRef = ref<HTMLElement | null>(null)

/** 受控判定：undefined 才是非受控；null / [] 都是「受控但无展开项」 */
const isControlled = computed(() => props.modelValue !== undefined)
const internal = ref<BzCollapseName[]>([])

const rawNames = computed<BzCollapseName[]>(() =>
  isControlled.value ? normalizeBzCollapseModelValue(props.modelValue) : internal.value,
)

/** accordion 的互斥语义在此收口：只认第一个（注册/DOM 顺序即数组顺序） */
const activeNames = computed<BzCollapseName[]>(() =>
  props.accordion ? rawNames.value.slice(0, 1) : rawNames.value,
)

function isOpen(name: BzCollapseName): boolean {
  return activeNames.value.includes(name)
}

function toggle(name: BzCollapseName): void {
  const open = isOpen(name)
  const next = props.accordion
    ? open
      ? null
      : name
    : open
      ? activeNames.value.filter((n) => n !== name)
      : [...activeNames.value, name]
  if (!isControlled.value) {
    internal.value = next === null ? [] : Array.isArray(next) ? next : [next]
  }
  emit('update:modelValue', next)
  emit('change', next)
}

provideBzCollapseContext({ accordion: computed(() => props.accordion), activeNames, isOpen, toggle })

watch(
  [rawNames, () => props.accordion],
  ([names, accordion]) => {
    if (import.meta.env.DEV && accordion && names.length > 1) {
      reportBzDiagnosticOnce(
        'collapse-accordion-multi',
        '[BZ] BzCollapse accordion 模式下出现多个展开项（' +
          names.join(', ') +
          '）：手风琴语义互斥，已只保留第一项。请改用单值 v-model 或关闭 accordion。',
      )
    }
  },
  { immediate: true },
)

onMounted(() => {
  reportBzDiagnostics({ host: rootRef.value })
})

defineExpose({ activeNames, isOpen, toggle })
</script>

<template>
  <div ref="rootRef" class="bz-collapse" v-bind="attrs">
    <slot />
  </div>
</template>

<style scoped>
.bz-collapse {
  display: flex;
  flex-direction: column;
  border: var(--bz-border-width) solid var(--bz-comp-collapse-border);
  border-radius: var(--bz-comp-collapse-radius);
  background: var(--bz-comp-collapse-bg);
  color: var(--bz-comp-collapse-header-text);
  overflow: hidden;
}
</style>
