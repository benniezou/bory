<!--
  BzSpace · BZ 基础组件（真实现，不包壳 Element Plus）
  对位 el-space（普查 7 处，全部零 prop，仅 class 钩子）。flex + gap 实现，
  不用负 margin / `* + *` margin hack；注释节点与 v-if 落空节点被过滤，不产生项与间距。
  size 只收命名档（tight/normal/loose → --bz-space-gap-*），数字在类型层即被拒绝。
  separator 独立 key（bz-space-sep-*），不占用子项 key；子节点原 key 保留，更新时原地复用。
-->
<script setup lang="ts">
import { Comment, Fragment, Text, computed, h, onMounted, ref, useAttrs, useSlots } from 'vue'
import type { FunctionalComponent, VNode } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import type { BzSpaceProps } from './BzSpace.types.ts'

defineOptions({ name: 'BzSpace', inheritAttrs: false })

const props = withDefaults(defineProps<BzSpaceProps>(), {
  direction: 'horizontal',
  alignment: 'center',
  wrap: false,
  size: 'normal',
  separator: undefined,
  separatorLabel: undefined,
})

const attrs = useAttrs()
const slots = useSlots()
const rootRef = ref<HTMLElement | null>(null)

/** 渲染包装：把 slot 子 vnode 原样输出，事件绑定与 key 都不经过字符串重建 */
const BzSpaceNode: FunctionalComponent<{ vnode: VNode }> = (nodeProps) => nodeProps.vnode
BzSpaceNode.props = { vnode: { type: Object, required: true } }

/** 拍平 Fragment、剔除注释/空文本/非 vnode（v-if 落空产生的 null、布尔占位） */
function flattenChildren(nodes: unknown[]): VNode[] {
  const out: VNode[] = []
  for (const raw of nodes) {
    if (!raw || typeof raw !== 'object' || !('type' in (raw as VNode))) continue
    const node = raw as VNode
    if (node.type === Comment) continue
    if (node.type === Fragment) {
      if (Array.isArray(node.children)) out.push(...flattenChildren(node.children))
      continue
    }
    if (node.type === Text && typeof node.children === 'string' && node.children.trim() === '') {
      continue
    }
    out.push(node)
  }
  return out
}

const items = computed(() => flattenChildren(slots.default?.() ?? []))

interface RenderEntry {
  key: string | number | symbol
  vnode: VNode
}

function itemKey(node: VNode, index: number): string | number | symbol {
  // 子节点自带 key 优先保留；无名节点用稳定前缀 + 序号，不与 separator key 冲突
  return node.key ?? `bz-space-item-${index}`
}

const hasSeparator = computed(() => Boolean(slots.separator) || Boolean(props.separator))

const nodes = computed<RenderEntry[]>(() => {
  const list = items.value
  const entries: RenderEntry[] = list.map((node, i) => ({ key: itemKey(node, i), vnode: node }))
  if (!hasSeparator.value || list.length < 2) return entries
  const withSep: RenderEntry[] = []
  entries.forEach((entry, i) => {
    withSep.push(entry)
    if (i < entries.length - 1) {
      const separatorVNode = slots.separator
        ? h('span', { class: 'bz-space__separator' }, slots.separator())
        : h(
            'span',
            {
              class: 'bz-space__separator',
              'aria-hidden': props.separatorLabel ? undefined : 'true',
              'aria-label': props.separatorLabel,
            },
            props.separator,
          )
      withSep.push({ key: `bz-space-sep-${String(entry.key)}`, vnode: separatorVNode })
    }
  })
  return withSep
})

const classes = computed(() => [
  'bz-space',
  `bz-space--${props.direction}`,
  `bz-space--align-${props.alignment}`,
  `bz-space--size-${props.size}`,
  { 'bz-space--wrap': props.wrap },
])

onMounted(() => {
  reportBzDiagnostics({ host: rootRef.value })
})
</script>

<template>
  <div ref="rootRef" :class="classes" v-bind="attrs">
    <BzSpaceNode v-for="entry in nodes" :key="entry.key" :vnode="entry.vnode" />
  </div>
</template>

<style scoped>
/* 间距全部来自 gap 令牌，不产生任何 margin hack；空子项被过滤故无多余间距 */
.bz-space {
  display: inline-flex;
  align-items: center;
}

.bz-space--vertical {
  flex-direction: column;
  align-items: stretch;
}
.bz-space--vertical.bz-space--align-start {
  align-items: flex-start;
}
.bz-space--vertical.bz-space--align-center {
  align-items: center;
}
.bz-space--vertical.bz-space--align-end {
  align-items: flex-end;
}

.bz-space--wrap {
  flex-wrap: wrap;
}

.bz-space--align-start {
  align-items: flex-start;
}
.bz-space--align-center {
  align-items: center;
}
.bz-space--align-end {
  align-items: flex-end;
}
.bz-space--align-baseline {
  align-items: baseline;
}
.bz-space--align-stretch {
  align-items: stretch;
}

/* ---- 命名间距档 ---- */
.bz-space--size-tight {
  gap: var(--bz-space-gap-tight);
}
.bz-space--size-normal {
  gap: var(--bz-space-gap-base);
}
.bz-space--size-loose {
  gap: var(--bz-space-gap-loose);
}

.bz-space__separator {
  display: inline-flex;
  align-items: center;
  color: var(--bz-color-text-tertiary);
  user-select: none;
}
</style>
