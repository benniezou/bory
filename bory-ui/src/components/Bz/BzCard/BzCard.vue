<script setup lang="ts">
/**
 * BzCard · BZ 基础组件（对标 el-card）
 * 结构：头部（标题 + 右侧动作区）+ 正文 + 可选页脚。
 * 层级：header prop 由 BZ 输出 h3（卡片位于页面 h2 之下，不越级）；
 *       使用 #header 插槽时层级交回调用方，BZ 不再叠加标题元素，避免出现双标题。
 * 密度：头部高度与三处内距全部走 --bz-comp-card-* 令牌，随祖先 [data-bz-density] 三档变化。
 * 无障碍：头部用普通 div 而非 header 元素——卡片在页面上以百计，
 *         用 header 会批量生成 banner 地标，反而毁掉地标语义；标题层级由 h3 承担。
 */
import { computed, onMounted, ref, useAttrs, useSlots } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import type { BzCardProps } from './BzCard.types.ts'

defineOptions({ name: 'BzCard', inheritAttrs: false })

const props = withDefaults(defineProps<BzCardProps>(), {
  header: undefined,
  shadow: 'hover',
  bodyStyle: undefined,
})

const attrs = useAttrs()
const slots = useSlots()
const rootRef = ref<HTMLElement | null>(null)

const hasHeader = computed(() => Boolean(slots.header) || Boolean(props.header))
const hasFooter = computed(() => Boolean(slots.footer))

onMounted(() => {
  reportBzDiagnostics({ host: rootRef.value })
})
</script>

<template>
  <div ref="rootRef" class="bz-card" :class="`bz-card--${shadow}`" v-bind="attrs">
    <div v-if="hasHeader" class="bz-card__header">
      <slot name="header">
        <h3 class="bz-card__title">{{ header }}</h3>
      </slot>
    </div>
    <div class="bz-card__body" :style="bodyStyle">
      <slot />
    </div>
    <div v-if="hasFooter" class="bz-card__footer">
      <slot name="footer" />
    </div>
  </div>
</template>

<style scoped>
.bz-card {
  display: flex;
  flex-direction: column;
  border: var(--bz-border-width) solid var(--bz-color-border-default);
  border-radius: var(--bz-comp-card-radius);
  background: var(--bz-color-surface-card);
  color: var(--bz-color-text-primary);
  font-family: var(--bz-font-family-sans);
  line-height: var(--bz-line-height-base);
}

.bz-card--always {
  box-shadow: var(--bz-elevation-1);
}

.bz-card--hover {
  box-shadow: none;
  transition: box-shadow var(--bz-duration-fast) ease;
}

.bz-card--hover:hover {
  box-shadow: var(--bz-elevation-2);
}

.bz-card--never {
  box-shadow: none;
}

.bz-card__header {
  display: flex;
  flex: 0 0 auto;
  align-items: center;
  gap: var(--bz-comp-card-header-gap);
  min-height: var(--bz-comp-card-header-height);
  padding: 0 var(--bz-comp-card-header-padding-inline);
  border-bottom: var(--bz-border-width) solid var(--bz-color-border-subtle);
}

.bz-card__title {
  margin: 0;
  color: var(--bz-color-text-primary);
  font-size: var(--bz-comp-card-title-font-size);
  font-weight: var(--bz-comp-card-title-font-weight);
  line-height: var(--bz-line-height-tight);
}

.bz-card__body {
  flex: 1 1 auto;
  padding: var(--bz-comp-card-padding);
}

.bz-card__footer {
  display: flex;
  flex: 0 0 auto;
  align-items: center;
  gap: var(--bz-comp-card-header-gap);
  padding: var(--bz-comp-card-padding);
  border-top: var(--bz-border-width) solid var(--bz-color-border-subtle);
  background: var(--bz-color-surface-subtle);
}
</style>
