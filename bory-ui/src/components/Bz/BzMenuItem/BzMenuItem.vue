<!--
  BzMenuItem · BZ 基础组件（真实现，不包壳 Element Plus）
  无障碍（ARIA: menuitem）：
    可聚焦载体是 __body（a 或 button），外层 li 用 role="none" 只保留列表结构
    禁用走 aria-disabled 而非原生 disabled：原生 disabled 会让 AT 读不出禁用原因，
      而 roving tabindex 已把它移出 Tab 序（tabindex="-1"），方向键同样跳过它
    高亮不只靠颜色：命中 activeIndex 时补 aria-current（有 href 记 page，无 href 记 true）
  折叠态不给条目硬写 aria-label，而是把标题「视觉隐藏但留在无障碍树」：
    零 JS 测量、零字面值，槽位内容变化后名称不会过期。
  属性透传落在 __body（消费方的 class / aria-label / @click 都指这一行才可点）。
-->
<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, useAttrs, watch } from 'vue'
import { nextBzId } from '../_internal/id.ts'
import { useBzMenuContext, useBzMenuLevel, type BzMenuChildReg } from '../_internal/menuContext.ts'
import { reportBzDiagnostics, reportBzDiagnosticOnce } from '../../../design-system/runtime/diagnostics.ts'
import type { BzMenuIndex } from '../BzMenu/BzMenu.types.ts'
import type { BzMenuItemProps } from './BzMenuItem.types.ts'

defineOptions({ name: 'BzMenuItem', inheritAttrs: false })

const props = withDefaults(defineProps<BzMenuItemProps>(), {
  index: undefined,
  href: undefined,
  target: undefined,
  disabled: false,
})

const attrs = useAttrs()
const uid = nextBzId('bz-menu-item')
const bodyRef = ref<HTMLElement | null>(null)
const titleRef = ref<HTMLElement | null>(null)
const rootRef = ref<HTMLElement | null>(null)

const menu = useBzMenuContext()
const level = useBzMenuLevel()

const isDisabled = computed(() => props.disabled)
const isActive = computed(() => menu?.activeIndex.value !== undefined && menu?.activeIndex.value === props.index)
const isCollapse = computed(() => menu?.collapse.value ?? false)
/** 禁用时不再渲染成可导航的 a：href 连同链接语义一起撤掉，避免「看着能点其实被禁」 */
const isLink = computed(() => Boolean(props.href) && !isDisabled.value)
const ariaCurrent = computed(() => (isActive.value ? (isLink.value ? 'page' : 'true') : undefined))

const reg: BzMenuChildReg = {
  uid,
  isDisabled: () => isDisabled.value,
  isActive: () => isActive.value,
  focus: () => bodyRef.value?.focus(),
}

const tabIndex = computed(() => (level ? (level.isRoving(reg) ? 0 : -1) : 0))

function handleClick(event: MouseEvent): void {
  if (isDisabled.value) {
    event.preventDefault()
    event.stopPropagation()
    return
  }
  if (props.index === undefined || !menu) return
  menu.select(props.index, [...(level?.path.value ?? []), props.index])
}

/** 我的祖先链（命中我时父级子菜单要一起点亮，不能只靠颜色区分当前分组） */
function myPath(): BzMenuIndex[] {
  return [...(level?.path.value ?? [])]
}

watch(
  isActive,
  () => {
    if (!menu || props.index === undefined) return
    menu.reportActivePath(props.index, myPath())
  },
  { immediate: true },
)

/** 折叠态缺名称的检测只在挂载时跑一次：这是一条开发期告警，不值得为它维护 DOM 观测器 */
function checkCollapseLabel(): void {
  if (!isCollapse.value) return
  const labelled = Boolean((titleRef.value?.textContent ?? '').trim()) || Boolean(attrs['aria-label'])
  if (labelled) return
  reportBzDiagnosticOnce(
    'menu-collapsed-item-unlabeled',
    '[BZ] menu-collapsed-item-unlabeled：折叠菜单里的条目没有文字，折叠后只剩图标，' +
      '读屏与悬停都无法得知它是哪一级菜单。请给默认插槽补文字，或在条目上加 aria-label。',
  )
}

let dispose: (() => void) | undefined

onMounted(() => {
  dispose = level?.register(reg)
  checkCollapseLabel()
  reportBzDiagnostics({ host: rootRef.value })
})

onBeforeUnmount(() => {
  dispose?.()
  if (props.index !== undefined) menu?.reportActivePath(props.index, [])
})
</script>

<template>
  <li ref="rootRef" class="bz-menu-item" role="none" :class="{ 'bz-menu-item--active': isActive, 'bz-menu-item--disabled': isDisabled, 'bz-menu-item--collapse': isCollapse }">
    <a
      v-if="isLink"
      ref="bodyRef"
      class="bz-menu-item__body"
      role="menuitem"
      :href="props.href"
      :target="props.target || undefined"
      :rel="props.target ? 'noopener' : undefined"
      :tabindex="tabIndex"
      :aria-current="ariaCurrent"
      :data-bz-menu-uid="uid"
      v-bind="attrs"
      @click="handleClick"
    >
      <span v-if="$slots.icon" class="bz-menu-item__icon"><slot name="icon" /></span>
      <span ref="titleRef" class="bz-menu-item__title"><slot /></span>
    </a>
    <button
      v-else
      ref="bodyRef"
      type="button"
      class="bz-menu-item__body"
      role="menuitem"
      :tabindex="tabIndex"
      :aria-current="ariaCurrent"
      :aria-disabled="isDisabled ? 'true' : undefined"
      :data-bz-menu-uid="uid"
      v-bind="attrs"
      @click="handleClick"
    >
      <span v-if="$slots.icon" class="bz-menu-item__icon"><slot name="icon" /></span>
      <span ref="titleRef" class="bz-menu-item__title"><slot /></span>
    </button>
  </li>
</template>

<style scoped>
.bz-menu-item {
  list-style: none;
  display: flex;
}

.bz-menu-item__body {
  position: relative;
  display: flex;
  align-items: center;
  gap: var(--bz-comp-control-gap);
  inline-size: 100%;
  box-sizing: border-box;
  /* 高度 / 内距 / 字号三轴唯一来源：密度驱动的控件令牌 */
  min-block-size: var(--bz-comp-control-height);
  padding: 0 var(--bz-comp-control-padding-x);
  border: 0;
  background: transparent;
  color: var(--bz-comp-menu-text);
  font-family: var(--bz-font-family-sans);
  font-size: var(--bz-comp-control-font-size);
  line-height: var(--bz-line-height-tight);
  text-align: start;
  text-decoration: none;
  cursor: pointer;
  transition:
    background-color var(--bz-duration-fast) ease,
    color var(--bz-duration-fast) ease;
}

.bz-menu-item__body:hover:not([aria-disabled='true']) {
  background: var(--bz-comp-menu-hover-bg);
}

.bz-menu-item__body:focus-visible {
  /* 条目行没有 border-color 变化，外圈即唯一焦点线索，必须用高对比令牌（门禁 focus-visible A） */
  outline: var(--bz-comp-focus-ring-width) solid var(--bz-comp-focus-border-color);
  outline-offset: var(--bz-comp-focus-ring-offset);
}

.bz-menu-item__icon {
  display: inline-flex;
  align-items: center;
  flex: none;
}

.bz-menu-item__title {
  min-inline-size: 0;
  overflow-wrap: anywhere;
}

/* 高亮不靠颜色单打独斗：另有 aria-current；内阴影做左侧选中条，不产生布局位移 */
.bz-menu-item--active .bz-menu-item__body {
  background: var(--bz-comp-menu-active-bg);
  color: var(--bz-comp-menu-active-text);
  box-shadow: inset var(--bz-comp-menu-active-bar-width) 0 0 var(--bz-comp-menu-active-text);
}

/* 禁用只改颜色与光标，不动 height / padding / font-size / border-radius（门禁 §3-9） */
.bz-menu-item--disabled .bz-menu-item__body {
  color: var(--bz-comp-menu-disabled-text);
  cursor: var(--bz-comp-disable-cursor);
  user-select: none;
}

/* 折叠态：图标居中，文字视觉隐藏但仍留在无障碍树里 */
.bz-menu-item--collapse .bz-menu-item__body {
  justify-content: center;
}

.bz-menu-item--collapse .bz-menu-item__title {
  position: absolute;
  inset-inline-start: 0;
  inline-size: 0;
  block-size: 0;
  overflow: hidden;
  clip-path: inset(50%);
  white-space: nowrap;
}
</style>
