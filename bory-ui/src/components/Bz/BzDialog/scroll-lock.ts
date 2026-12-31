/**
 * BZ · html/body inline overflow 滚动锁（引用计数）
 * ---------------------------------------------------------------------
 * 契约（EP-10-02B-00 §5.7）：
 *  · 模块级引用计数：首次锁定保存 html 与 body 的原始 inline overflow，设置 hidden；
 *    后续叠加只增加计数，不覆盖原始值；
 *  · 归零时精确恢复原始 inline 值（空串用 removeProperty，旧值用 setProperty）；
 *  · 不写 class、不写属性、不补偿 padding-right、不触碰旧弹层锁。
 */

interface SavedOverflow {
  html: string
  body: string
}

function readOverflow(el: HTMLElement): string {
  return el.style.getPropertyValue('overflow')
}

function writeOverflow(el: HTMLElement, value: string): void {
  if (value === '') el.style.removeProperty('overflow')
  else el.style.setProperty('overflow', value)
}

class ScrollLockManager {
  private count = 0
  private saved: SavedOverflow | null = null

  get isLocked(): boolean {
    return this.count > 0
  }

  get lockCount(): number {
    return this.count
  }

  lock(): void {
    if (typeof document === 'undefined' || !document.documentElement || !document.body) return
    if (this.count === 0) {
      this.saved = {
        html: readOverflow(document.documentElement),
        body: readOverflow(document.body),
      }
      document.documentElement.style.overflow = 'hidden'
      document.body.style.overflow = 'hidden'
    }
    this.count += 1
  }

  unlock(): void {
    if (typeof document === 'undefined' || !document.documentElement || !document.body) return
    if (this.count <= 0) return
    this.count -= 1
    if (this.count === 0) this.applySaved()
  }

  /** 测试/异常恢复：无论计数多少都还原 */
  reset(): void {
    this.count = 0
    this.applySaved()
  }

  private applySaved(): void {
    if (typeof document === 'undefined' || !document.documentElement || !document.body) return
    if (!this.saved) return
    writeOverflow(document.documentElement, this.saved.html)
    writeOverflow(document.body, this.saved.body)
    this.saved = null
  }
}

export const scrollLock = new ScrollLockManager()
