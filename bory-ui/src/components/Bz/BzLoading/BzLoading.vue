<!--
  BzLoading · 原生全屏遮罩（BZ-COMP/message）
  - 纯展示件；实例入栈/出栈与 setText 就地更新由 index.ts 工厂持有。
  - 不可交互语义复用 dialog-stack：入栈即触发 inert 守卫（背景内容 inert）与滚动锁，
    本层 aria-busy="true"，Esc 策略为不关闭（closeOnEsc=false，由工厂登记）。
  - 样式全局非 scoped；类名全量登记 selector-registry。
-->
<script setup lang="ts">
import { computed } from 'vue'
import type { BzLoadingProps } from './BzLoading.types.ts'

defineOptions({ name: 'BzLoading', inheritAttrs: false })

const props = withDefaults(defineProps<BzLoadingProps>(), {
  text: undefined,
  order: 0,
})

/** 层级与 BzDialog / BzMessageBox 同式：overlay-z + step * order，无硬编码数值 */
const layerStyle = computed(() => ({
  zIndex: `calc(var(--bz-comp-overlay-z) + var(--bz-comp-overlay-z-step) * ${props.order})`,
}))
</script>

<template>
  <div class="bz-loading-layer" :style="layerStyle" aria-busy="true">
    <svg
      class="bz-loading__spinner"
      viewBox="0 0 24 24"
      aria-hidden="true"
      fill="none"
      stroke="currentColor"
      :stroke-width="2"
      stroke-linecap="round"
    >
      <path d="M12 3.2a8.8 8.8 0 1 0 8.8 8.8" />
    </svg>
    <div v-if="props.text" class="bz-loading__text">{{ props.text }}</div>
  </div>
</template>

<style>
.bz-loading-layer {
  position: fixed;
  inset: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: var(--bz-comp-loading-gap);
  background: var(--bz-comp-loading-mask);
  color: var(--bz-comp-loading-fg);
}

.bz-loading__spinner {
  width: var(--bz-comp-loading-spinner-size);
  height: var(--bz-comp-loading-spinner-size);
  animation: bz-loading-spin 0.9s linear infinite;
}

.bz-loading__text {
  font-size: var(--bz-comp-loading-text-font-size);
  line-height: var(--bz-line-height-base);
}

@keyframes bz-loading-spin {
  to {
    transform: rotate(360deg);
  }
}

@media (prefers-reduced-motion: reduce) {
  .bz-loading__spinner {
    animation: none;
  }
}
</style>
