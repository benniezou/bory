/**
 * BZ · Focus Trap（零依赖，只作用于「当前栈顶」弹层容器）
 * ---------------------------------------------------------------------
 * 与 dialog-stack 的职责分工：
 *  · dialog-stack：顺序（栈顶判定）、z-index、捕获阶段 ESC 派发、出栈后的 restoreFocus；
 *  · focus-trap  ：容器内部的 Tab / Shift+Tab 循环、首焦落点、无焦点元素时的兜底。
 * 为什么 Trap 不放进全局 keydown：业务里存在非模态浮层与自定义快捷键区域，
 * 把 Trap 绑在弹层容器上才能精确拿到边界，也避免与栈的 ESC 逻辑纠缠。
 *
 * 三个易被忽略的点：
 *  1) 可聚焦候选要"可见且可交互"：`display:none` / `visibility:hidden` / 祖先 `[inert]` /
 *     `aria-hidden` / `disabled` 都不算；隐藏的测量节点（有尺寸为 0）也排除。
 *  2) jsdom 不排版：`getClientRects()` 恒为空，尺寸过滤必须只在"环境真有布局"时启用，
 *     否则所有候选都会被误杀（测试里已显式覆盖）。
 *  3) 首焦不落"关闭"按钮：ERP 表单弹窗里回车误关很常见，优先正文内首个可聚焦元素，
 *     再退到 `[data-bz-autofocus]`/`autofocus`，最后才落到容器本身（tabindex=-1）。
 */

const FOCUSABLE_SELECTOR = [
  'a[href]',
  'area[href]',
  'button:not([disabled])',
  'input:not([disabled]):not([type="hidden"])',
  'select:not([disabled])',
  'textarea:not([disabled])',
  'iframe',
  'object',
  'embed',
  '[contenteditable="true"]',
  '[tabindex]:not([tabindex="-1"])',
].join(',')

/** 当前环境是否有真实布局（jsdom 没有，测试与 SSR 场景需要跳过尺寸判断） */
function hasRealLayout(): boolean {
  if (typeof document === 'undefined') return false
  return document.body.getClientRects().length > 0
}

function isVisibleAndInteractive(el: HTMLElement): boolean {
  if (el.hasAttribute('disabled')) return false
  if (el.getAttribute('aria-hidden') === 'true') return false
  if (typeof el.closest === 'function' && el.closest('[inert], [aria-hidden="true"]')) return false

  if (typeof window !== 'undefined' && typeof window.getComputedStyle === 'function') {
    const style = window.getComputedStyle(el)
    if (style.display === 'none' || style.visibility === 'hidden') return false
  }

  // 只在有真实布局的环境里用尺寸过滤（jsdom 会恒为空数组）
  if (hasRealLayout() && el.getClientRects().length === 0) return false
  return true
}

/** 容器内所有"可见且可交互"的可聚焦元素（文档顺序） */
export function getFocusableElements(container: HTMLElement): HTMLElement[] {
  const candidates = Array.from(container.querySelectorAll<HTMLElement>(FOCUSABLE_SELECTOR))
  return candidates.filter(isVisibleAndInteractive)
}

function isAutofocusTarget(el: HTMLElement): boolean {
  return el.hasAttribute('data-bz-autofocus') || el.hasAttribute('autofocus')
}

/**
 * 首焦策略：显式 `[data-bz-autofocus]`/`autofocus`（业务明确指定，优先级最高）→
 * `priorityRoot`（通常是正文区）里的首个可聚焦元素 → 容器内首个 → fallback → 容器自身。
 * 显式意图必须压过文档顺序，否则"我想聚焦哪个"就无法表达。
 */
export function focusFirstInContainer(
  container: HTMLElement | null,
  options: { priorityRoot?: HTMLElement | null; fallback?: HTMLElement | null } = {},
): HTMLElement | null {
  if (!container) return null

  const all = getFocusableElements(container)
  const preferred = options.priorityRoot
    ? getFocusableElements(options.priorityRoot)
    : []
  const autofocus = all.find(isAutofocusTarget)
  const target =
    autofocus ??
    preferred[0] ??
    all[0] ??
    options.fallback ??
    container

  if (target === container && !container.hasAttribute('tabindex')) {
    container.setAttribute('tabindex', '-1')
  }

  // 同步聚焦，不再 queueMicrotask：延迟聚焦会开出一个"过期意图"窗口——
  // 用户在下一拍把焦点放到了别处（例如另一个弹层的控件），旧任务醒来仍会把它抢回来。
  // 调用方（BzDialog）已经先 await nextTick，DOM 就绪后再调用即安全。
  if (target.isConnected) target.focus({ preventScroll: true })
  return target
}

/** 焦点是否已在容器内（异步内容就绪后判断"要不要再抢一次"就靠它） */
export function isFocusInside(container: HTMLElement | null): boolean {
  if (!container) return false
  const active = document.activeElement as HTMLElement | null
  return !!active && container.contains(active)
}

/**
 * Tab / Shift+Tab 循环。`isTopOverlay` 回查弹层栈：多层时只有栈顶拦截，
 * 避免上下层互相抢焦点。
 */
export function handleFocusTrapKeyDown(
  event: KeyboardEvent,
  container: HTMLElement | null,
  isTopOverlay: () => boolean,
): void {
  if (event.key !== 'Tab' || event.isComposing || !container) return
  if (!isTopOverlay()) return

  const focusables = getFocusableElements(container)
  if (focusables.length === 0) {
    event.preventDefault()
    if (!container.hasAttribute('tabindex')) container.setAttribute('tabindex', '-1')
    container.focus({ preventScroll: true })
    return
  }

  const first = focusables[0]
  const last = focusables[focusables.length - 1]
  const active = document.activeElement as HTMLElement | null

  // 焦点跑到容器外（例如刚切回浏览器标签页、或点到了背景）先拉回边界
  if (!active || !container.contains(active)) {
    event.preventDefault()
    ;(event.shiftKey ? last : first).focus({ preventScroll: true })
    return
  }

  if (event.shiftKey && active === first) {
    event.preventDefault()
    last.focus({ preventScroll: true })
  } else if (!event.shiftKey && active === last) {
    event.preventDefault()
    first.focus({ preventScroll: true })
  }
}
