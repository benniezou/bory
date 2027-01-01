<!--
  BzDivider · BZ 基础组件（真实现，不包壳 Element Plus）
  对标 el-divider（业务实测 137 处；content-position 显式 left 123 处、vertical 6 处）。
  ARIA：纯装饰（无文字）→ aria-hidden，不滥用 role；带文字（语义分隔）→
  role="separator" + aria-orientation 随 direction。间距三档随 data-bz-density
  （--bz-comp-divider-* 令牌，见 tokens/components.scss）。
-->
<script setup lang="ts">
import { computed, onMounted, ref, useAttrs, useSlots } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import type { BzDividerProps } from './BzDivider.types.ts'

defineOptions({ name: 'BzDivider', inheritAttrs: false })

const props = withDefaults(defineProps<BzDividerProps>(), {
  direction: 'horizontal',
  contentPosition: 'center',
  dashed: false,
})

const attrs = useAttrs()
const slots = useSlots()
const rootRef = ref<HTMLElement | null>(null)

const isVertical = computed(() => props.direction === 'vertical')
/** 有文字才是「语义分隔」；无文字按纯装饰处理 */
const hasText = computed(() => Boolean(slots.default))

const rootClasses = computed(() => [
  {
    'bz-divider--vertical': isVertical.value,
    'bz-divider--dashed': props.dashed,
    // center 为默认布局，不加位置类（与 BzButton「默认不加类」口径一致）
    'bz-divider--left': !isVertical.value && props.contentPosition === 'left',
    'bz-divider--right': !isVertical.value && props.contentPosition === 'right',
  },
])

onMounted(() => {
  reportBzDiagnostics({ host: rootRef.value })
})
</script>

<template>
  <div
    ref="rootRef"
    class="bz-divider"
    :class="rootClasses"
    :role="hasText ? 'separator' : undefined"
    :aria-orientation="hasText ? direction : undefined"
    :aria-hidden="hasText ? undefined : 'true'"
    v-bind="attrs"
  >
    <span v-if="hasText" class="bz-divider__text">
      <slot />
    </span>
  </div>
</template>

<style scoped>
.bz-divider {
  display: flex;
  align-items: center;
  box-sizing: border-box;
  margin-block: var(--bz-comp-divider-spacing-block);
  font-family: var(--bz-font-family-sans);
  font-size: var(--bz-comp-divider-font-size);
  color: var(--bz-comp-divider-text-color);
  white-space: nowrap;
}

.bz-divider::before,
.bz-divider::after {
  content: '';
  flex: 1 1 0;
  border-top: var(--bz-border-width) solid var(--bz-comp-divider-line-color);
}

.bz-divider--dashed::before,
.bz-divider--dashed::after {
  border-top-style: dashed;
}

/* 文字位置：left/right 缩短同侧线段（EP content-position；业务实测以 left 为主） */
.bz-divider--left::before {
  flex: 0 0 var(--bz-comp-divider-lead-basis);
}

.bz-divider--right::after {
  flex: 0 0 var(--bz-comp-divider-lead-basis);
}

.bz-divider__text {
  padding-inline: var(--bz-comp-divider-text-gap);
}

/* 竖向：行内细线，两侧间距随密度三档 */
.bz-divider--vertical {
  display: inline-flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  align-self: center;
  height: var(--bz-comp-divider-vertical-height);
  margin-block: 0;
  margin-inline: var(--bz-comp-divider-spacing-inline);
  border-inline-start: var(--bz-border-width) solid var(--bz-comp-divider-line-color);
}

.bz-divider--vertical::before,
.bz-divider--vertical::after {
  display: none;
}

.bz-divider--vertical.bz-divider--dashed {
  border-inline-start-style: dashed;
}
</style>
