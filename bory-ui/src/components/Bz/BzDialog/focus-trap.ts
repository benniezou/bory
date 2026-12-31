/**
 * BZ · Focus Trap（零依赖，只作用于当前栈顶弹层容器）
 * 契约（EP-10-02B-00 §5.6）：
 *  · 可聚焦候选排除 disabled / tabindex=-1 / hidden / display:none /
 *    visibility:hidden / inert / aria-hidden=true 祖先 / type=hidden；
 *  · 打开首焦：[autofocus] 优先，否则面板自身（tabindex=-1），不默认聚焦危险按钮；
 *  · Tab/Shift+Tab 在候选间按 DOM 顺序循环；无候选时焦点保持在面板；
 *  · jsdom 无布局时跳过尺寸过滤。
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

const AUTOFOCUS_SELECTOR = '[autofocus]'

function hasRealLayout(): boolean {
  if (typeof document === 'undefined' || !document.body) return false
  return document.body.getClientRects().length > 0
}

function isVisibleAndInteractive(el: HTMLElement): boolean {
  if (el.hasAttribute('disabled')) return false
  if (el.getAttribute('tabindex') === '-1') return false
  if ('disabled' in el && (el as HTMLButtonElement).disabled) return false

  let node: HTMLElement | null = el
  while (node) {
    if (
      node.hasAttribute('hidden') ||
      node.hasAttribute('inert') ||
      node.getAttribute('aria-hidden') === 'true'
    ) {
      return false
    }
    if (typeof window !== 'undefined' && typeof window.getComputedStyle === 'function') {
      const style = window.getComputedStyle(node)
      if (style.display === 'none' || style.visibility === 'hidden') return false
    }
    if (node === document.body) break
    node = node.parentElement
  }

  if (hasRealLayout() && el.getClientRects().length === 0) return false
  return true
}

/** 容器内所有可见且可交互的可聚焦元素（文档顺序） */
export function getFocusableElements(container: HTMLElement): HTMLElement[] {
  const candidates = Array.from(container.querySelectorAll<HTMLElement>(FOCUSABLE_SELECTOR))
  return candidates.filter(isVisibleAndInteractive)
}

function resolveAutofocusTarget(el: HTMLElement): HTMLElement | null {
  if (!isVisibleAndInteractive(el)) return null
  if (el.matches(FOCUSABLE_SELECTOR)) return el
  return getFocusableElements(el)[0] ?? null
}

/** 在面板内查找首个可聚焦的 [autofocus] 元素 */
function findAutofocusTarget(container: HTMLElement): HTMLElement | null {
  const candidates = Array.from(container.querySelectorAll<HTMLElement>(AUTOFOCUS_SELECTOR))
  for (const candidate of candidates) {
    const resolved = resolveAutofocusTarget(candidate)
    if (resolved) return resolved
  }
  return null
}

/**
 * 首焦策略：首个可聚焦 `[autofocus]` → 面板自身（tabindex=-1）。
 * 同步聚焦，调用方先 await nextTick 确保 DOM 已挂载。
 */
export function focusFirstInContainer(container: HTMLElement | null): HTMLElement | null {
  if (!container) return null
  const target = findAutofocusTarget(container) ?? container
  if (target === container && !container.hasAttribute('tabindex')) {
    container.setAttribute('tabindex', '-1')
  }
  if (target.isConnected) target.focus({ preventScroll: true })
  return target
}

export function isFocusInside(container: HTMLElement | null): boolean {
  if (!container) return false
  const active = document.activeElement as HTMLElement | null
  return !!active && container.contains(active)
}

/** Tab/Shift+Tab 循环；仅栈顶弹层调用（isTopOverlay 返回 true） */
export function handleFocusTrapKeyDown(
  event: KeyboardEvent,
  container: HTMLElement | null,
  isTopOverlay: () => boolean,
): void {
  if (event.key !== 'Tab' || event.isComposing || event.keyCode === 229 || !container) return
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
  const activeIndex = active ? focusables.indexOf(active) : -1

  if (activeIndex === -1) {
    event.preventDefault()
    ;(event.shiftKey ? last : first).focus({ preventScroll: true })
    return
  }

  if (event.shiftKey && activeIndex === 0) {
    event.preventDefault()
    last.focus({ preventScroll: true })
  } else if (!event.shiftKey && activeIndex === focusables.length - 1) {
    event.preventDefault()
    first.focus({ preventScroll: true })
  }
}
