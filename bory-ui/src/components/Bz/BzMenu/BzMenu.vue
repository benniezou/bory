<!--
  BzMenu · BZ 基础组件（真实现，不包壳 Element Plus）
  无障碍（ARIA: Menu Bar / Navigation Menubar）：
    role 由 mode 决定：horizontal → menubar，vertical → menu（两者的方向键语义相反，见 _internal/menuKeyboard.ts）
    aria-orientation 同步声明，AT 才能播报「横向菜单栏 / 纵向菜单」
    折叠或横向时子菜单改浮层，纵向展开时子菜单内联（grid 动画，见 BzSubMenu）
  高亮是受控的：activeIndex 只读，点击只上报 select，父组件不改值则高亮不变
    （对齐 EP default-active 的真实语义：业务在 @select 里跳路由，再由路由回写 activeIndex）
-->
<script setup lang="ts">
import { computed, onMounted, ref, useAttrs, watch } from 'vue'
import { createBzMenuLevel, provideBzMenuContext, provideBzMenuLevel } from '../_internal/menuContext.ts'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import type { BzMenuEmits, BzMenuIndex, BzMenuProps } from './BzMenu.types.ts'

defineOptions({ name: 'BzMenu', inheritAttrs: false })

const props = withDefaults(defineProps<BzMenuProps>(), {
  mode: 'vertical',
  activeIndex: undefined,
  collapse: false,
  uniqueOpened: false,
})

const emit = defineEmits<BzMenuEmits>()
const attrs = useAttrs()

const axis = computed(() => (props.mode === 'horizontal' ? 'horizontal' : 'vertical'))
/** EP 的 collapse 只对纵向菜单成立，横向传 collapse 一律忽略（不做静默半生效） */
const collapseActive = computed(() => props.mode === 'vertical' && props.collapse)
const popupMode = computed(() => axis.value === 'horizontal' || collapseActive.value)
const activeIndex = computed<BzMenuIndex | undefined>(() => props.activeIndex)

/** 展开态按「子菜单实例 uid」记录：index 可重复也可缺省，uid 才是稳定键 */
const openUids = ref<string[]>([])

function isOpen(uid: string): boolean {
  return openUids.value.includes(uid)
}

function setOpen(uid: string, open: boolean): void {
  if (!open) {
    openUids.value = openUids.value.filter((item) => item !== uid)
    return
  }
  // 弹层模式同时只应有一个浮层；内联模式按 uniqueOpened 决定能否并存
  openUids.value = popupMode.value || props.uniqueOpened ? [uid] : Array.from(new Set([...openUids.value, uid]))
}

function toggle(uid: string): void {
  setOpen(uid, !isOpen(uid))
}

function closeAll(): void {
  openUids.value = []
}

/** 路径激活链由命中项自己上报（同一时刻至多一条），owner 防止同层兄弟互相抹掉 */
const activePathSource = ref<BzMenuIndex[]>([])
const activePath = computed<BzMenuIndex[]>(() => activePathSource.value)
const activePathOwner = ref<BzMenuIndex | undefined>(undefined)

function reportActivePath(owner: BzMenuIndex, path: BzMenuIndex[]): void {
  if (owner === activeIndex.value) {
    activePathSource.value = path
    activePathOwner.value = owner
    return
  }
  if (activePathOwner.value === owner) {
    activePathSource.value = []
    activePathOwner.value = undefined
  }
}

const level = createBzMenuLevel({
  axis,
  isChildOpen: isOpen,
  setChildOpen: setOpen,
  onFocusMove: (uid) => {
    // 焦点在本层挪走时收掉旧浮层，避免鼠标/键盘切换后出现双浮层
    if (!popupMode.value) return
    openUids.value = uid ? openUids.value.filter((item) => item === uid) : []
  },
})
provideBzMenuLevel(level)

provideBzMenuContext({
  axis,
  collapse: collapseActive,
  popupMode,
  activeIndex,
  activePath,
  reportActivePath,
  isOpen,
  setOpen,
  toggle,
  select: (index, keyPath) => emit('select', index, keyPath),
})

watch(popupMode, () => closeAll())
watch(activeIndex, () => {
  activePathSource.value = []
  activePathOwner.value = undefined
})

const rootRef = ref<HTMLElement | null>(null)
/** 模板函数 ref：Vue 传入的类型比 Element 更宽，这里收窄一次再落两个引用 */
function bindRoot(node: unknown): void {
  const host = node instanceof HTMLElement ? node : null
  rootRef.value = host
  level.el.value = host
}

onMounted(() => {
  reportBzDiagnostics({ host: rootRef.value })
})

defineExpose({ isOpen, setOpen, toggle, closeAll, popupMode, collapseActive })
</script>

<template>
  <ul
    :ref="bindRoot"
    class="bz-menu"
    :class="{
      'bz-menu--vertical': axis === 'vertical',
      'bz-menu--horizontal': axis === 'horizontal',
      'bz-menu--collapse': collapseActive,
    }"
    :role="axis === 'horizontal' ? 'menubar' : 'menu'"
    :aria-orientation="axis"
    v-bind="attrs"
    @keydown="level.handleKeydown"
    @focusin="level.handleFocusin"
  >
    <slot />
  </ul>
</template>

<style scoped>
.bz-menu {
  display: flex;
  flex-direction: column;
  gap: var(--bz-comp-menu-item-gap);
  margin: 0;
  padding: 0;
  list-style: none;
  background: var(--bz-comp-menu-bg);
  color: var(--bz-comp-menu-text);
  font-family: var(--bz-font-family-sans);
}

/* 纵向（侧边栏）默认铺满容器宽度，横向（顶栏）按内容收缩 */
.bz-menu--vertical {
  inline-size: 100%;
}

.bz-menu--horizontal {
  flex-direction: row;
  flex-wrap: nowrap;
  align-items: center;
}

/* 折叠态：条目只剩图标，居中并去掉横向留白（宽度由布局容器决定，组件不写死） */
.bz-menu--collapse {
  align-items: center;
  padding-inline: 0;
}
</style>
