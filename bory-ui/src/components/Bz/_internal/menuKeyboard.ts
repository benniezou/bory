/**
 * BzMenu 键盘映射（纯函数 + DOM 取层助手）
 * ------------------------------------------------------------------
 * 拆成纯函数的原因：menubar 与 menu 的箭头语义是**相反的**
 *  - role="menubar"（横向工具条）：左右走同级，上下进子菜单
 *  - role="menu"（纵向列表 / 任意子面板）：上下走同级，右进子菜单，左退回父级
 * 把这套映射写死在组件里很难测，也容易在后续加模式时漏改，故独立成表。
 * 依据：WAI-ARIA Authoring Practices — Menu Bar / Navigation Menubar 与 Popup Menu 键位表。
 */

export type BzMenuAxis = 'horizontal' | 'vertical'

export type BzMenuKeyAction =
  | 'next'
  | 'prev'
  | 'first'
  | 'last'
  | 'open'
  | 'close'
  | 'closeChildren'
  | 'activate'
  | 'none'

export interface BzMenuKeyInput {
  axis: BzMenuAxis
  key: string
  /** 当前条目是否带子菜单 */
  hasPopup?: boolean
  /** 该子菜单是否已展开 */
  popupOpen?: boolean
}

/**
 * 把一次 keydown 解析成菜单动作。
 * Tab / PageUp / 字符键等一律返回 'none'：菜单不得吞掉浏览器的原生按键。
 */
export function resolveBzMenuKeyAction(input: BzMenuKeyInput): BzMenuKeyAction {
  const { axis, key, hasPopup = false, popupOpen = false } = input
  switch (key) {
    case 'Enter':
    case ' ':
      return 'activate'
    case 'Escape':
      return 'close'
    case 'Home':
      return 'first'
    case 'End':
      return 'last'
    default:
      break
  }

  const forward = axis === 'horizontal' ? 'ArrowRight' : 'ArrowDown'
  const backward = axis === 'horizontal' ? 'ArrowLeft' : 'ArrowUp'
  const enterChild = axis === 'horizontal' ? ['ArrowDown', 'ArrowUp'] : ['ArrowRight']
  const leaveChild = axis === 'horizontal' ? [] : ['ArrowLeft']

  if (key === forward) return 'next'
  if (key === backward) return 'prev'
  if (enterChild.includes(key)) {
    if (!hasPopup) return 'none'
    return popupOpen ? (axis === 'vertical' ? 'closeChildren' : 'close') : 'open'
  }
  if (leaveChild.includes(key)) return 'close'
  return 'none'
}

/** 本层条目选择器：可聚焦载体统一挂 role="menuitem" */
export const BZ_MENU_ITEM_SELECTOR = '[role="menuitem"]'

/** 容器自身挂 role="menu" / role="menubar"，据此把嵌套面板的条目排除出本层 */
export function isMenuLevelElement(el: Element | null): boolean {
  const role = el?.getAttribute('role')
  return role === 'menu' || role === 'menubar'
}

/**
 * 取「本层」条目元素（文档顺序）。
 * 不做注册表快照：内联子菜单与弹层的 DOM 就挂在同一棵子树里，
 * 用最近的 menu 祖先判定层级，比维护一份可能与 DOM 脱节的列表更可靠。
 */
export function levelItemElements(container: Element | null): HTMLElement[] {
  if (!container) return []
  return Array.from(container.querySelectorAll<HTMLElement>(BZ_MENU_ITEM_SELECTOR)).filter(
    (el) => el.closest('[role="menu"], [role="menubar"]') === container,
  )
}

/** 禁用判定走 aria-disabled（原生 disabled 会让条目彻底不可聚焦，AT 也读不到原因） */
export function isDisabledMenuItem(el: Element | null): boolean {
  return el?.getAttribute('aria-disabled') === 'true'
}

/** 元素所属条目的注册 uid */
export function menuItemUid(el: Element | null): string | null {
  return el instanceof HTMLElement ? (el.dataset.bzMenuUid ?? null) : null
}

/** 从 index 出发按 delta 环形找下一个非禁用元素；找不到返回 null */
export function nextEnabledItem(items: HTMLElement[], from: number, delta: number): HTMLElement | null {
  const total = items.length
  if (total === 0) return null
  let cursor = from
  for (let step = 0; step < total; step++) {
    cursor = (cursor + delta + total) % total
    const candidate = items[cursor]
    if (!isDisabledMenuItem(candidate)) return candidate
  }
  return null
}

/** 首 / 末个非禁用元素 */
export function edgeEnabledItem(items: HTMLElement[], edge: 'first' | 'last'): HTMLElement | null {
  const list = edge === 'first' ? items : [...items].reverse()
  return list.find((el) => !isDisabledMenuItem(el)) ?? null
}
