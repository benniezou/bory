import { computed, inject, provide, ref, shallowRef, type ComputedRef, type InjectionKey, type Ref } from 'vue'
import {
  edgeEnabledItem,
  isDisabledMenuItem,
  levelItemElements,
  menuItemUid,
  nextEnabledItem,
  resolveBzMenuKeyAction,
  type BzMenuAxis,
} from './menuKeyboard.ts'

/**
 * BzMenu 父子上下文（沿用 _internal/choiceContext.ts + collapseContext.ts 的 InjectionKey 模式）
 * ------------------------------------------------------------------
 * 分两层：
 *  1. **根上下文**（BZ_MENU_KEY）：整棵菜单共享的模式、折叠、高亮、开合与 select 上报；
 *  2. **层上下文**（BZ_MENU_LEVEL_KEY）：每个「可导航列表」一份 —— 根菜单一份、每个子菜单面板一份。
 *     子菜单面板会重新 provide 层上下文，于是方向键天然只在同一层内循环，
 *     跨层只由「右/下进入、左/Esc 退出」这三条键位负责。
 * 键盘动作需要的能力（是否有弹层、是否已展开、把焦点送进子层）由条目注册时以闭包交出，
 * 层级容器因此不必认识具体组件实例，只认 uid。
 */

export type BzMenuIndex = string | number

/** 条目（菜单项 / 子菜单触发器）向所属层登记的能力 */
export interface BzMenuChildReg {
  uid: string
  isDisabled: () => boolean
  isActive: () => boolean
  focus: () => void
  /** 是否为带子面板的条目（子菜单触发器） */
  hasPopup?: () => boolean
  /** 键盘「进入子层」：由条目自己把焦点交给首个可用子项 */
  focusFirstChild?: () => void
}

export interface BzMenuLevelOptions {
  axis: ComputedRef<BzMenuAxis>
  /** 本层某条目的子面板是否已展开 */
  isChildOpen: (uid: string) => boolean
  /** 展开 / 收起本层某条目的子面板 */
  setChildOpen: (uid: string, open: boolean) => void
  /** 关闭本层自身（子面板专用；根层不传，ArrowLeft / Escape 即为空操作） */
  closeSelf?: () => void
  /** 焦点在本层内移动过（弹层模式据此互斥，避免悬空浮层） */
  onFocusMove?: (uid: string | null) => void
}

export interface BzMenuLevel {
  /** 层容器元素（挂 role="menu" / role="menubar"） */
  el: Ref<HTMLElement | null>
  /** 祖先链 index（不含本层条目自身），用于拼 keyPath */
  path: ComputedRef<BzMenuIndex[]>
  register: (reg: BzMenuChildReg) => () => void
  /** roving tabindex：当前焦点条目优先，其次命中高亮的条目，最后首个可用条目 */
  isRoving: (reg: BzMenuChildReg) => boolean
  /** 把焦点交给本层某元素并同步 roving（跨层「进入子面板」时由父层调用） */
  focusItem: (node: HTMLElement | null) => void
  handleKeydown: (event: KeyboardEvent) => void
  handleFocusin: (event: FocusEvent) => void
}

export function createBzMenuLevel(options: BzMenuLevelOptions & { path?: BzMenuIndex[] }): BzMenuLevel {
  const el = ref<HTMLElement | null>(null)
  const children = shallowRef<BzMenuChildReg[]>([])
  const currentUid = ref<string | null>(null)
  const path = computed<BzMenuIndex[]>(() => options.path ?? [])

  function register(reg: BzMenuChildReg): () => void {
    children.value = [...children.value, reg]
    return () => {
      children.value = children.value.filter((item) => item !== reg)
      if (currentUid.value === reg.uid) currentUid.value = null
    }
  }

  function isRoving(reg: BzMenuChildReg): boolean {
    if (currentUid.value) return currentUid.value === reg.uid
    const active = children.value.find((item) => item.isActive() && !item.isDisabled())
    if (active) return active.uid === reg.uid
    const first = children.value.find((item) => !item.isDisabled())
    return first ? first.uid === reg.uid : false
  }

  function focusItem(node: HTMLElement | null): void {
    if (!node) return
    node.focus()
    const uid = menuItemUid(node)
    currentUid.value = uid
    options.onFocusMove?.(uid)
  }

  function handleFocusin(event: FocusEvent): void {
    const target = (event.target as Element | null)?.closest('[role="menuitem"]')
    if (!target) return
    if (target.closest('[role="menu"], [role="menubar"]') !== el.value) return
    currentUid.value = menuItemUid(target)
  }

  function handleKeydown(event: KeyboardEvent): void {
    const container = el.value
    if (!container) return
    const target = (event.target as Element | null)?.closest('[role="menuitem"]')
    if (!target) return
    const items = levelItemElements(container)
    const index = items.indexOf(target as HTMLElement)
    // 不属于本层（嵌套面板里的条目）：交给该面板自己的 keydown，绝不双处理
    if (index === -1) return
    const uid = menuItemUid(target)
    const reg = uid ? children.value.find((item) => item.uid === uid) : undefined
    const hasPopup = reg?.hasPopup?.() === true
    const action = resolveBzMenuKeyAction({
      axis: options.axis.value,
      key: event.key,
      hasPopup,
      popupOpen: hasPopup && reg ? options.isChildOpen(reg.uid) : false,
    })
    if (action === 'none') return
    // 菜单认识的键一律吃掉，避免 Space 滚页、方向键滚容器、Enter 触发原生表单行为
    event.preventDefault()
    switch (action) {
      case 'next':
        focusItem(nextEnabledItem(items, index, 1))
        break
      case 'prev':
        focusItem(nextEnabledItem(items, index, -1))
        break
      case 'first':
        focusItem(edgeEnabledItem(items, 'first'))
        break
      case 'last':
        focusItem(edgeEnabledItem(items, 'last'))
        break
      case 'open':
        if (reg) {
          options.setChildOpen(reg.uid, true)
          reg.focusFirstChild?.()
        }
        break
      case 'closeChildren':
        if (reg) options.setChildOpen(reg.uid, false)
        break
      case 'close':
        if (hasPopup && reg) options.setChildOpen(reg.uid, false)
        else options.closeSelf?.()
        break
      case 'activate':
        // 统一走原生 click：激活逻辑只在条目自己的 click 处理器里写一份
        if (!isDisabledMenuItem(target)) (target as HTMLElement).click()
        break
      default:
        break
    }
  }

  return { el, path, register, isRoving, focusItem, handleKeydown, handleFocusin }
}

export interface BzMenuRootContext {
  axis: ComputedRef<BzMenuAxis>
  /** 折叠是否真正生效（EP 的 collapse 只对纵向有意义） */
  collapse: ComputedRef<boolean>
  /** 子菜单是否以浮层呈现：横向 menubar 或纵向折叠 */
  popupMode: ComputedRef<boolean>
  activeIndex: ComputedRef<BzMenuIndex | undefined>
  /** 当前命中项的祖先 index 链，父级子菜单据此标记「路径激活」而不只靠颜色 */
  activePath: ComputedRef<BzMenuIndex[]>
  /** 条目上报自己的祖先链；owner 用于避免同层兄弟互相抹掉 */
  reportActivePath: (owner: BzMenuIndex, path: BzMenuIndex[]) => void
  isOpen: (uid: string) => boolean
  setOpen: (uid: string, open: boolean) => void
  toggle: (uid: string) => void
  /** 条目被激活（已按 aria-disabled / disabled 过滤） */
  select: (index: BzMenuIndex, keyPath: BzMenuIndex[]) => void
}

export const BZ_MENU_KEY: InjectionKey<BzMenuRootContext> = Symbol('bz-menu')
export const BZ_MENU_LEVEL_KEY: InjectionKey<BzMenuLevel> = Symbol('bz-menu-level')

export function provideBzMenuContext(context: BzMenuRootContext): void {
  provide(BZ_MENU_KEY, context)
}

export function useBzMenuContext(): BzMenuRootContext | null {
  return inject(BZ_MENU_KEY, null)
}

/** 提供新的子层（子菜单面板调用），并把它同时暴露给子孙条目 */
export function provideBzMenuLevel(level: BzMenuLevel): BzMenuLevel {
  provide(BZ_MENU_LEVEL_KEY, level)
  return level
}

export function useBzMenuLevel(): BzMenuLevel | null {
  return inject(BZ_MENU_LEVEL_KEY, null)
}
