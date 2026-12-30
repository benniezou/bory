/**
 * BZ · Body 滚动锁定（引用计数 + 滚动条宽度补偿）
 * ---------------------------------------------------------------------
 * 为什么不是每个弹层各自 `overflow:hidden`：
 *  · 多层嵌套时，第一层关闭就会把锁解开，背景在上层仍显示时被放出来；
 *  · 每层都写一次 padding，叠加起来会把页面横向推歪。
 * 因此用引用计数：首层锁定、中间层只加计数、末层解锁并还原原始内联样式。
 *
 * 其它约定：
 *  · 锁定标记 `data-bz-scroll-locked="true"` 挂在 body，便于 CSS 处理固定顶栏补偿；
 *  · 滚动条宽度 = innerWidth - documentElement.clientWidth；无布局环境（jsdom）两边
 *    至少一个为 0 时跳过补偿，避免写入巨大的假 padding；
 *  · iOS Safari 的背景橡皮筋需要额外 `touch-action`，属于应用接入层的事，不在基础组件里做。
 */

const LOCK_ATTR = 'data-bz-scroll-locked'

interface SavedBodyStyle {
  overflow: string
  paddingRight: string
}

class ScrollLockManager {
  private count = 0
  private savedStyle: SavedBodyStyle | null = null

  get isLocked(): boolean {
    return this.count > 0
  }

  get lockCount(): number {
    return this.count
  }

  lock(): void {
    if (typeof document === 'undefined' || !document.body) return

    if (this.count === 0) {
      const body = document.body
      const docEl = document.documentElement
      const innerWidth = typeof window !== 'undefined' ? window.innerWidth : 0
      const clientWidth = docEl ? docEl.clientWidth : 0
      // 有真实布局才可能有滚动条；jsdom 里两者常为 0，直接跳过补偿
      const scrollbarWidth = innerWidth > 0 && clientWidth > 0 ? Math.max(0, innerWidth - clientWidth) : 0

      this.savedStyle = {
        overflow: body.style.overflow,
        paddingRight: body.style.paddingRight,
      }

      body.style.overflow = 'hidden'
      body.setAttribute(LOCK_ATTR, 'true')

      if (scrollbarWidth > 0) {
        const current = parseFloat(
          (typeof window !== 'undefined' ? window.getComputedStyle(body).paddingRight : '') || '0',
        )
        body.style.paddingRight = `${(Number.isFinite(current) ? current : 0) + scrollbarWidth}px`
      }
    }

    this.count += 1
  }

  unlock(): void {
    if (typeof document === 'undefined' || !document.body) return
    if (this.count === 0) return

    this.count -= 1
    if (this.count > 0) return

    this.applySaved()
  }

  /** 测试/异常恢复：无论计数多少都还原（避免用例之间互相污染或页面被永久锁死） */
  reset(): void {
    this.count = 0
    this.applySaved()
  }

  private applySaved(): void {
    if (typeof document === 'undefined' || !document.body) return
    const body = document.body
    if (this.savedStyle) {
      body.style.overflow = this.savedStyle.overflow
      body.style.paddingRight = this.savedStyle.paddingRight
      this.savedStyle = null
    }
    body.removeAttribute(LOCK_ATTR)
  }
}

export const scrollLock = new ScrollLockManager()
