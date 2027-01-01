<!--
  BzButtonGroup · BZ 组合件
  职责：只做「相邻按钮拼接」的布局与边框收敛，不复制任何按钮能力。
    - 不渲染任何可聚焦原语：唯一根节点是 div[role="group"]，键盘焦点由组内 BzButton 承担
    - 不声明任何按钮 prop（variant / appearance / shape / loading / disabled 全部属于子级）
    - 不引入任何高度入口（D17 尺寸轴单一化：高度仍只由密度体系决定）
-->
<script setup lang="ts">
import { useAttrs } from 'vue'
import type { BzButtonGroupProps } from './BzButtonGroup.types.ts'

defineOptions({ name: 'BzButtonGroup', inheritAttrs: false })

const props = withDefaults(defineProps<BzButtonGroupProps>(), { block: false })
/** aria-label / aria-labelledby / class 等全部透传到根节点，组自身不吞任何属性 */
const attrs = useAttrs()
</script>

<template>
  <div
    class="bz-button-group"
    :class="{ 'bz-button-group--block': props.block }"
    role="group"
    v-bind="attrs"
  >
    <slot />
  </div>
</template>

<style scoped>
.bz-button-group {
  display: inline-flex;
  align-items: stretch;
}

/* 相邻边框合并：负外边距吃掉一份边框宽度，避免出现双线 */
.bz-button-group :deep(.bz-button + .bz-button) {
  margin-inline-start: calc(-1 * var(--bz-border-width));
}

/* 圆角只在组的两端保留，内部相邻角归零 */
.bz-button-group :deep(.bz-button:first-child) {
  border-start-end-radius: 0;
  border-end-end-radius: 0;
}
.bz-button-group :deep(.bz-button:last-child) {
  border-start-start-radius: 0;
  border-end-start-radius: 0;
}

/* 悬停 / 键盘焦点必须压在相邻按钮之上，否则描边与焦点环会被后一个按钮盖住 */
.bz-button-group :deep(.bz-button:hover),
.bz-button-group :deep(.bz-button:focus-visible) {
  z-index: 1;
}

.bz-button-group--block {
  display: flex;
  width: 100%;
}
.bz-button-group--block :deep(.bz-button) {
  flex: 1 1 0;
}
</style>
