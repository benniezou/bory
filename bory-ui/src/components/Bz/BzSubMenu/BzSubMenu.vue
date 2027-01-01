<!--
  BzSubMenu · BZ 基础组件（真实现，不包壳 Element Plus）
  无障碍（ARIA: submenu of menubar / menu）：
    触发器 = role="menuitem" + aria-haspopup="true" + aria-expanded + aria-controls → 面板 id
    面板   = role="menu"（子面板一律纵向，父层横向时也照样上下导航）+ aria-labelledby → 触发器 id
  两种呈现：
    inline —— 纵向展开态，面板留在文档流里，靠 grid-template-rows 0fr→1fr 过渡（同 BzCollapseItem）
    popup  —— 横向 menubar 或纵向折叠态，面板 fixed 定位（借 _internal/floating.ts 做视口翻转），
              因此不需要 EP 的 teleported 也能逃出侧边栏的 overflow 裁剪；收起时直接卸载，不留悬空浮层
  折叠态标题不删除而是视觉隐藏，保证只剩图标时依旧有可访问名称。
-->
<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, useAttrs, watch } from 'vue'
import { nextBzId } from '../_internal/id.ts'
import { useBzFloating, type BzFloatingPlacement } from '../_internal/floating.ts'
import {
  createBzMenuLevel,
  provideBzMenuLevel,
  useBzMenuContext,
  useBzMenuLevel,
  type BzMenuChildReg,
  type BzMenuLevel,
} from '../_internal/menuContext.ts'
import { edgeEnabledItem, levelItemElements, type BzMenuAxis } from '../_internal/menuKeyboard.ts'
import { reportBzDiagnostics, reportBzDiagnosticOnce } from '../../../design-system/runtime/diagnostics.ts'
import type { BzMenuIndex } from '../BzMenu/BzMenu.types.ts'
import type { BzSubMenuProps } from './BzSubMenu.types.ts'

defineOptions({ name: 'BzSubMenu', inheritAttrs: false })

const props = withDefaults(defineProps<BzSubMenuProps>(), {
  index: undefined,
  title: undefined,
  disabled: false,
})

const attrs = useAttrs()
const uid = nextBzId('bz-submenu')
const triggerId = nextBzId('bz-submenu-trigger')
const panelId = nextBzId('bz-submenu-panel')

const rootRef = ref<HTMLElement | null>(null)
const triggerRef = ref<HTMLElement | null>(null)
const titleRef = ref<HTMLElement | null>(null)
const panelRef = ref<HTMLElement | null>(null)

const menu = useBzMenuContext()
const parentLevel = useBzMenuLevel()

const isDisabled = computed(() => props.disabled)
const isCollapse = computed(() => menu?.collapse.value ?? false)
const popupMode = computed(() => menu?.popupMode.value ?? false)
const open = computed(() => !isDisabled.value && (menu?.isOpen(uid) ?? false))
/** 子孙命中时整组点亮（EP 的 is-active 父级语义） */
const isActivePath = computed(
  () => props.index !== undefined && (menu?.activePath.value.includes(props.index) ?? false),
)
/** 子面板永远是纵向：横向 menubar 里下拉列表也只能上下走 */
const panelAxis = computed<BzMenuAxis>(() => 'vertical')
const placement = computed<BzFloatingPlacement>(() => (menu?.axis.value === 'horizontal' ? 'bottom' : 'right'))

const { style: popupStyle, update: updatePopup } = useBzFloating(triggerRef, panelRef, {
  placement,
  offset: 0,
  open,
})

const reg: BzMenuChildReg = {
  uid,
  isDisabled: () => isDisabled.value,
  isActive: () => isActivePath.value,
  focus: () => triggerRef.value?.focus(),
  hasPopup: () => true,
  focusFirstChild: () => {
    void nextTick(() => focusFirstChild())
  },
}

function focusFirstChild(): void {
  const first = edgeEnabledItem(levelItemElements(panelRef.value), 'first')
  panelLevel.focusItem(first)
}

/**
 * 面板元素双绑：floating.ts 要它算坐标，键盘层要它做「同级条目」查询。
 * v-if 收起时 Vue 会以 null 再调一次，两处的引用同步清空，不留悬空引用。
 */
function bindPanel(el: unknown): void {
  const node = el instanceof HTMLElement ? el : null
  panelRef.value = node
  panelLevel.el.value = node
}

/** 面板自己是一层可导航列表：注册表、roving tabindex、方向键都独立于父层 */
const panelLevel: BzMenuLevel = createBzMenuLevel({
  axis: panelAxis,
  path: [...(parentLevel?.path.value ?? []), ...(props.index === undefined ? [] : [props.index])],
  isChildOpen: (childUid) => menu?.isOpen(childUid) ?? false,
  setChildOpen: (childUid, next) => menu?.setOpen(childUid, next),
  closeSelf: () => {
    menu?.setOpen(uid, false)
    triggerRef.value?.focus()
  },
})
provideBzMenuLevel(panelLevel)

const tabIndex = computed(() => (parentLevel ? (parentLevel.isRoving(reg) ? 0 : -1) : 0))

function handleClick(event: MouseEvent): void {
  if (isDisabled.value) {
    event.preventDefault()
    event.stopPropagation()
    return
  }
  menu?.toggle(uid)
}

/** 折叠 / 横向才有的悬停开合：内联纵向列表不该被路过即展开打断（EP 同款差异） */
function handlePointerEnter(): void {
  if (!popupMode.value || isDisabled.value) return
  menu?.setOpen(uid, true)
}

function handlePointerLeave(): void {
  if (!popupMode.value) return
  menu?.setOpen(uid, false)
}

/** 折叠态缺名称检测：只在挂载时跑一次，够用于开发期告警 */
function checkCollapseLabel(): void {
  if (!isCollapse.value) return
  const labelled = Boolean((titleRef.value?.textContent ?? '').trim()) || Boolean(attrs['aria-label'])
  if (labelled) return
  reportBzDiagnosticOnce(
    'menu-collapsed-item-unlabeled',
    '[BZ] menu-collapsed-item-unlabeled：折叠菜单里的分组没有文字标题，折叠后只剩图标，' +
      '读屏与悬停都无法得知它是哪一级菜单。请用 title 或 #title 插槽给出文字。',
  )
}

let dispose: (() => void) | undefined

onMounted(() => {
  dispose = parentLevel?.register(reg)
  checkCollapseLabel()
  reportBzDiagnostics({ host: rootRef.value })
})

onBeforeUnmount(() => dispose?.())

/** 弹层是 v-if 挂载的，浮层坐标必须在展开后的那一帧再算一次 */
watch(open, async (next) => {
  if (next && popupMode.value) {
    await nextTick()
    updatePopup()
  }
})
</script>

<template>
  <li
    ref="rootRef"
    class="bz-submenu"
    role="none"
    :class="{
      'bz-submenu--open': open,
      'bz-submenu--collapse': isCollapse,
      'bz-submenu--active-path': isActivePath,
      'bz-submenu--disabled': isDisabled,
    }"
    @pointerenter="handlePointerEnter"
    @pointerleave="handlePointerLeave"
  >
    <button
      ref="triggerRef"
      :id="triggerId"
      type="button"
      class="bz-submenu__trigger"
      role="menuitem"
      aria-haspopup="true"
      :aria-expanded="open ? 'true' : 'false'"
      :aria-controls="!popupMode || open ? panelId : undefined"
      :tabindex="tabIndex"
      :aria-disabled="isDisabled ? 'true' : undefined"
      :data-bz-menu-uid="uid"
      v-bind="attrs"
      @click="handleClick"
    >
      <span v-if="$slots.icon" class="bz-submenu__icon"><slot name="icon" /></span>
      <span ref="titleRef" class="bz-submenu__title"><slot name="title">{{ props.title }}</slot></span>
      <span class="bz-submenu__arrow" aria-hidden="true" />
    </button>

    <div
      v-if="!popupMode || open"
      class="bz-submenu__wrap"
      :class="popupMode ? 'bz-submenu__wrap--popup' : 'bz-submenu__wrap--inline'"
      :style="popupMode ? popupStyle : undefined"
    >
      <ul
        :id="panelId"
        :ref="bindPanel"
        class="bz-submenu__panel"
        role="menu"
        :aria-labelledby="triggerId"
        @keydown="panelLevel.handleKeydown"
        @focusin="panelLevel.handleFocusin"
      >
        <slot />
      </ul>
    </div>
  </li>
</template>

<style scoped>
.bz-submenu {
  list-style: none;
  display: flex;
  flex-direction: column;
  position: relative;
}

.bz-submenu__trigger {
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
  cursor: pointer;
  transition:
    background-color var(--bz-duration-fast) ease,
    color var(--bz-duration-fast) ease;
}

.bz-submenu__trigger:hover:not([aria-disabled='true']) {
  background: var(--bz-comp-menu-hover-bg);
}

.bz-submenu__trigger:focus-visible {
  /* 触发器无 border-color 变化，外圈即唯一焦点线索，必须用高对比令牌（门禁 focus-visible A） */
  outline: var(--bz-comp-focus-ring-width) solid var(--bz-comp-focus-border-color);
  outline-offset: var(--bz-comp-focus-ring-offset);
}

.bz-submenu__icon {
  display: inline-flex;
  align-items: center;
  flex: none;
}

.bz-submenu__title {
  min-inline-size: 0;
  overflow-wrap: anywhere;
}

.bz-submenu__arrow {
  flex: none;
  inline-size: calc(var(--bz-comp-menu-arrow-size) / 2);
  block-size: calc(var(--bz-comp-menu-arrow-size) / 2);
  border-inline-end: var(--bz-border-width) solid currentColor;
  border-block-end: var(--bz-border-width) solid currentColor;
  transform: rotate(45deg);
  transition: transform var(--bz-duration-base) ease;
}

.bz-submenu--open .bz-submenu__arrow {
  transform: rotate(-135deg);
}

/* 子孙命中时整组点亮：颜色 + 左侧选中条，与条目高亮同一套令牌 */
.bz-submenu--active-path > .bz-submenu__trigger {
  color: var(--bz-comp-menu-active-text);
  box-shadow: inset var(--bz-comp-menu-active-bar-width) 0 0 var(--bz-comp-menu-active-text);
}

/* 禁用只改颜色与光标，不动 height / padding / font-size / border-radius（门禁 §3-9） */
.bz-submenu--disabled > .bz-submenu__trigger {
  color: var(--bz-comp-menu-disabled-text);
  cursor: var(--bz-comp-disable-cursor);
  user-select: none;
}

/*
 * 内联展开：grid-template-rows 0fr → 1fr（同 BzCollapseItem 的理由，
 * 见 BZ-COMP/collapse-menu.md —— 不写死 max-height，也不用 JS 量 scrollHeight）。
 */
.bz-submenu__wrap {
  display: grid;
  grid-template-rows: 0fr;
  transition: grid-template-rows var(--bz-duration-base) ease;
}

.bz-submenu--open > .bz-submenu__wrap--inline {
  grid-template-rows: 1fr;
}

.bz-submenu__wrap--inline > .bz-submenu__panel {
  min-block-size: 0;
  overflow: hidden;
}

/* 折叠态：图标居中，标题视觉隐藏但保留在无障碍树里 */
.bz-submenu--collapse > .bz-submenu__trigger {
  justify-content: center;
}

.bz-submenu--collapse .bz-submenu__title {
  position: absolute;
  inset-inline-start: 0;
  inline-size: 0;
  block-size: 0;
  overflow: hidden;
  clip-path: inset(50%);
  white-space: nowrap;
}

/* 浮层：坐标由 _internal/floating.ts 以 fixed 写入，这里只负责脱离网格并补层级外观 */
.bz-submenu__wrap--popup {
  display: block;
}

.bz-submenu__wrap--popup .bz-submenu__panel {
  min-inline-size: var(--bz-comp-menu-popup-min-width);
  border: var(--bz-border-width) solid var(--bz-comp-menu-border);
  border-radius: var(--bz-comp-menu-popup-radius);
  background: var(--bz-comp-menu-bg);
  box-shadow: var(--bz-comp-menu-popup-elevation);
}

.bz-submenu__panel {
  display: flex;
  flex-direction: column;
  gap: var(--bz-comp-menu-item-gap);
  margin: 0;
  padding: var(--bz-comp-menu-group-padding-inline);
  list-style: none;
  color: var(--bz-comp-menu-text);
  font-family: var(--bz-font-family-sans);
}

/* 动效降级（门禁 §3-13） */
@media (prefers-reduced-motion: reduce) {
  .bz-submenu__wrap,
  .bz-submenu__arrow,
  .bz-submenu__trigger {
    transition: none;
  }
}
</style>
