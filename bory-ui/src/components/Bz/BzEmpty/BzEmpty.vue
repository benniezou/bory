<script setup lang="ts">
import { computed, onMounted, ref, useAttrs } from 'vue'

import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import { BzButton } from '../BzButton/index.ts'
import type { BzEmptyEmits, BzEmptyProps, BzEmptyState } from './BzEmpty.types.ts'

defineOptions({ name: 'BzEmpty', inheritAttrs: false })

const DEFAULT_TITLE: Record<BzEmptyState, string> = {
  default: '暂无数据',
  search: '没有找到匹配的结果',
  forbidden: '无权限查看',
  error: '加载失败',
}

const props = withDefaults(defineProps<BzEmptyProps>(), {
  state: 'default',
  title: undefined,
  description: undefined,
  actionText: undefined,
  imageSize: undefined,
})

const emit = defineEmits<BzEmptyEmits>()

const attrs = useAttrs()
const rootRef = ref<HTMLElement | null>(null)

const resolvedTitle = computed(() => props.title || DEFAULT_TITLE[props.state])
const resolvedDescription = computed(() => props.description ?? '')

/**
 * `imageSize` 只做上限，不决定尺寸：
 * 缺省边长由 --bz-comp-empty-image-size 提供（随 data-bz-density 三档 60/72/80），
 * 显式值只写成 max-width / max-height，因此实际渲染 = min(imageSize, density 上限)，
 * 既不会超过显式值，也不会突破当前密度上限。
 */
const figureStyle = computed(() => {
  const n = props.imageSize
  if (typeof n !== 'number' || !Number.isFinite(n) || n <= 0) return undefined
  return { maxWidth: `${n}px`, maxHeight: `${n}px` }
})

onMounted(() => {
  reportBzDiagnostics({ host: rootRef.value })
})
</script>

<template>
  <div
    ref="rootRef"
    class="bz-empty"
    :data-bz-empty-state="state"
    role="status"
    v-bind="attrs"
  >
    <div class="bz-empty__figure" :style="figureStyle" aria-hidden="true">
      <slot name="icon">
        <svg class="bz-empty__art" viewBox="0 0 96 72" fill="none" focusable="false">
          <rect
            x="2"
            y="2"
            width="92"
            height="68"
            rx="8"
            stroke="currentColor"
            stroke-width="1.5"
            stroke-dasharray="6 6"
          />
          <path d="M28 46h40" stroke="currentColor" stroke-width="2" stroke-linecap="round" />
          <path
            d="M36 32h24"
            stroke="currentColor"
            stroke-width="2"
            stroke-linecap="round"
            opacity="0.6"
          />
        </svg>
      </slot>
    </div>

    <div class="bz-empty__title">
      <slot name="title">{{ resolvedTitle }}</slot>
    </div>

    <div v-if="resolvedDescription || $slots.description" class="bz-empty__description">
      <slot name="description">{{ resolvedDescription }}</slot>
    </div>

    <div v-if="$slots.action || actionText" class="bz-empty__actions">
      <slot name="action">
        <BzButton variant="secondary" @click="emit('action')">{{ actionText }}</BzButton>
      </slot>
    </div>
  </div>
</template>

<style scoped>
.bz-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: var(--bz-space-stack-sm);
  padding: var(--bz-space-gap-loose);
  text-align: center;
  color: var(--bz-color-text-secondary);
  font-family: var(--bz-font-family-sans);
}

.bz-empty__figure {
  display: flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 auto;
  width: var(--bz-comp-empty-image-size);
  height: var(--bz-comp-empty-image-size);
  color: var(--bz-color-text-tertiary);
}

.bz-empty__art {
  display: block;
  width: 100%;
  height: 100%;
}

.bz-empty__title {
  font-size: var(--bz-font-size-base);
  font-weight: 500;
  line-height: var(--bz-line-height-tight);
  color: var(--bz-color-text-primary);
}

.bz-empty__description {
  max-width: 100%;
  font-size: var(--bz-font-size-sm);
  line-height: var(--bz-line-height-base);
  color: var(--bz-color-text-secondary);
}

.bz-empty__actions {
  display: flex;
  align-items: center;
  gap: var(--bz-space-inline-xs);
}

.bz-empty[data-bz-empty-state='forbidden'] .bz-empty__figure,
.bz-empty[data-bz-empty-state='error'] .bz-empty__figure {
  color: var(--bz-color-text-disabled);
}
</style>
