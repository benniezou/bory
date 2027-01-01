<!--
  BzText · BZ 基础组件（真实现，不包壳 Element Plus）
  对位 el-text（普查 15 处）。行内/块级静态文本容器：标签可配、语义色、截断（单行/多行）。
  不做浮层：截断提示与 BzTooltip 组合使用（用法见交付报告）。
  非法 tag：DEV 用 reportBzDiagnosticOnce 响亮报错并回退 span。
-->
<script setup lang="ts">
import { computed, onMounted, ref, useAttrs } from 'vue'
import { reportBzDiagnosticOnce, reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import type { BzTextProps } from './BzText.types.ts'

defineOptions({ name: 'BzText', inheritAttrs: false })

const props = withDefaults(defineProps<BzTextProps>(), {
  tag: 'span',
  tone: undefined,
  size: undefined,
  bold: false,
  truncated: false,
  lineClamp: undefined,
})

const attrs = useAttrs()
const rootRef = ref<HTMLElement | null>(null)

/** 合法标签：小写字母开头的 HTML 名；危险/上下文敏感标签一律拒绝（防注入与结构破坏） */
const SAFE_TAG_RE = /^[a-z][a-z0-9]*$/
const BLOCKED_TAGS = new Set([
  'script',
  'style',
  'iframe',
  'object',
  'embed',
  'link',
  'meta',
  'base',
  'template',
  'slot',
])

const resolvedTag = computed(() => {
  const tag = props.tag
  if (SAFE_TAG_RE.test(tag) && !BLOCKED_TAGS.has(tag)) return tag
  if (import.meta.env.DEV) {
    reportBzDiagnosticOnce(
      'text-invalid-tag',
      `[BZ] BzText tag="${tag}" 不是安全的 HTML 标签名（须为小写字母开头的合法标签，且不得为 ${[...BLOCKED_TAGS].join('/')}），已回退 span。`,
    )
  }
  return 'span'
})

/** 多行截断：行数走内联自定义属性注入（纯数字，无 px 字面值） */
const clampStyle = computed(() => {
  const n = props.lineClamp
  if (typeof n === 'number' && n > 0) return { '--bz-text-line-clamp': String(n) }
  return undefined
})

const classes = computed(() => [
  'bz-text',
  {
    [`bz-text--${props.tone}`]: Boolean(props.tone),
    [`bz-text--${props.size}`]: Boolean(props.size),
    'bz-text--bold': props.bold,
    'bz-text--truncated': props.truncated,
    'bz-text--clamp': typeof props.lineClamp === 'number' && props.lineClamp > 0,
  },
])

onMounted(() => {
  reportBzDiagnostics({ host: rootRef.value })
})
</script>

<template>
  <component
    :is="resolvedTag"
    ref="rootRef"
    :class="classes"
    :style="clampStyle"
    v-bind="attrs"
  >
    <slot />
  </component>
</template>

<style scoped>
.bz-text {
  font-family: var(--bz-font-family-sans);
  line-height: var(--bz-line-height-base);
}

/* ---- 语义色档（与 BzTag tone 同名同令牌轴） ---- */
.bz-text--normal {
  color: var(--bz-color-text-primary);
}
.bz-text--primary {
  color: var(--bz-color-action-primary);
}
.bz-text--success {
  color: var(--bz-color-status-success);
}
.bz-text--warning {
  color: var(--bz-color-status-warning);
}
.bz-text--danger {
  color: var(--bz-color-status-danger);
}
.bz-text--info {
  color: var(--bz-color-text-secondary);
}

/* ---- 字号档：命名档全部来自字号令牌 ---- */
.bz-text--sm {
  font-size: var(--bz-font-size-sm);
}
.bz-text--base {
  font-size: var(--bz-font-size-base);
}
.bz-text--lg {
  font-size: var(--bz-font-size-lg);
}

.bz-text--bold {
  font-weight: var(--bz-comp-text-font-weight-bold);
}

/* ---- 截断 ---- */
.bz-text--truncated {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* 多行 clamp：行数由内联 --bz-text-line-clamp 注入，样式块不出现数字档 */
.bz-text--clamp {
  display: -webkit-box;
  -webkit-box-orient: vertical;
  overflow: hidden;
  line-height: var(--bz-comp-text-clamp-line-height);
  -webkit-line-clamp: var(--bz-text-line-clamp);
  line-clamp: var(--bz-text-line-clamp);
}
</style>
