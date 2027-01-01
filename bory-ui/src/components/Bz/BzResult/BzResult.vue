<script setup lang="ts">
/**
 * BzResult · 结果反馈（BZ-COMP2-feedback）
 * role 按 icon 判定（warning/error → alert，success/info → status）；
 * 图标容器 aria-hidden，形状差异 + 文字双通道表义，不依赖单一颜色。
 */
import { computed, onMounted, ref, useAttrs } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import type { BzResultProps } from './BzResult.types.ts'

defineOptions({ name: 'BzResult', inheritAttrs: false })

const props = withDefaults(defineProps<BzResultProps>(), {
  icon: 'info',
  title: undefined,
  subTitle: undefined,
})

const attrs = useAttrs()
const rootRef = ref<HTMLElement | null>(null)

/** 错误/警告是「需要立即知晓」的语义，必须强播报；成功/信息礼貌播报即可 */
const role = computed(() => (props.icon === 'warning' || props.icon === 'error' ? 'alert' : 'status'))

onMounted(() => {
  reportBzDiagnostics({ host: rootRef.value })
})
</script>

<template>
  <div
    ref="rootRef"
    class="bz-result"
    :class="[`bz-result--${icon}`]"
    :data-bz-result-icon="icon"
    :role="role"
    v-bind="attrs"
  >
    <div class="bz-result__figure" aria-hidden="true">
      <slot name="icon">
        <svg class="bz-result__glyph" viewBox="0 0 48 48" fill="none" focusable="false">
          <template v-if="icon === 'success'">
            <circle cx="24" cy="24" r="20" stroke="currentColor" stroke-width="3" />
            <path
              d="M15 25l6 6 12-13"
              stroke="currentColor"
              stroke-width="3"
              stroke-linecap="round"
              stroke-linejoin="round"
            />
          </template>
          <template v-else-if="icon === 'warning'">
            <path
              d="M24 6L43 40H5L24 6z"
              stroke="currentColor"
              stroke-width="3"
              stroke-linejoin="round"
            />
            <path d="M24 19v9" stroke="currentColor" stroke-width="3" stroke-linecap="round" />
            <circle cx="24" cy="33" r="1.8" fill="currentColor" />
          </template>
          <template v-else-if="icon === 'error'">
            <circle cx="24" cy="24" r="20" stroke="currentColor" stroke-width="3" />
            <path
              d="M17 17l14 14M31 17L17 31"
              stroke="currentColor"
              stroke-width="3"
              stroke-linecap="round"
            />
          </template>
          <template v-else>
            <circle cx="24" cy="24" r="20" stroke="currentColor" stroke-width="3" />
            <path d="M24 21v12" stroke="currentColor" stroke-width="3" stroke-linecap="round" />
            <circle cx="24" cy="15.5" r="1.8" fill="currentColor" />
          </template>
        </svg>
      </slot>
    </div>

    <div class="bz-result__title">
      <slot name="title">{{ props.title }}</slot>
    </div>

    <div v-if="props.subTitle || $slots['sub-title']" class="bz-result__sub-title">
      <slot name="sub-title">{{ props.subTitle }}</slot>
    </div>

    <div v-if="$slots.extra" class="bz-result__extra">
      <slot name="extra" />
    </div>
  </div>
</template>

<style scoped>
.bz-result {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: var(--bz-comp-result-gap);
  padding: var(--bz-comp-result-padding-y) var(--bz-comp-result-padding-x);
  text-align: center;
  font-family: var(--bz-font-family-sans);
  color: var(--bz-comp-result-sub-title-color);
}

.bz-result__figure {
  display: flex;
  align-items: center;
  justify-content: center;
  width: var(--bz-comp-result-icon-size);
  height: var(--bz-comp-result-icon-size);
}

.bz-result__glyph {
  display: block;
  width: 100%;
  height: 100%;
}

/* 图标色随语义；文字通道始终存在，颜色不是唯一表义手段 */
.bz-result--success .bz-result__figure {
  color: var(--bz-comp-result-success-color);
}

.bz-result--warning .bz-result__figure {
  color: var(--bz-comp-result-warning-color);
}

.bz-result--error .bz-result__figure {
  color: var(--bz-comp-result-error-color);
}

.bz-result--info .bz-result__figure {
  color: var(--bz-comp-result-info-color);
}

.bz-result__title {
  font-size: var(--bz-comp-result-title-font-size);
  font-weight: 500;
  line-height: var(--bz-line-height-tight);
  color: var(--bz-comp-result-title-color);
}

.bz-result__sub-title {
  max-width: 100%;
  font-size: var(--bz-comp-result-sub-title-font-size);
  line-height: var(--bz-line-height-base);
}

.bz-result__extra {
  display: flex;
  align-items: center;
  gap: var(--bz-space-inline-xs);
  margin-block-start: var(--bz-comp-result-extra-gap);
}
</style>
