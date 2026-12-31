/**
 * scroll-lock · html/body inline overflow 滚动锁契约（EP-10-02B-00 §5.7）
 * ---------------------------------------------------------------------
 *  · 模块级引用计数：首层保存 html 与 body 原始 inline overflow 并设 hidden；
 *  · 中间层解锁不改样式；归零才精确还原原始值（空串用 removeProperty，旧值 setProperty）；
 *  · 不写 data-* / class 标记，不做 padding-right 滚动条补偿，不触碰业务原有样式；
 *  · 挂载在 dialog-stack：首层入栈加锁、末层出栈解锁，卸载路径同样解锁。
 */
import { afterEach, beforeEach, describe, expect, it } from 'vitest'
import { scrollLock } from '../../src/components/Bz/BzDialog/scroll-lock.ts'
import {
  popBzDialog,
  pushBzDialog,
  resetBzDialogStack,
} from '../../src/components/Bz/BzDialog/dialog-stack.ts'

function clearInlineOverflow(): void {
  document.documentElement.style.removeProperty('overflow')
  document.body.style.removeProperty('overflow')
  document.body.removeAttribute('style')
  document.documentElement.removeAttribute('style')
}

beforeEach(() => {
  resetBzDialogStack()
  clearInlineOverflow()
})

afterEach(() => {
  resetBzDialogStack()
  clearInlineOverflow()
})

describe('scroll-lock · 引用计数与精确还原', () => {
  it('首层锁定 html 与 body；末层解锁还原 html=auto、body=scroll 原始值', () => {
    document.documentElement.style.overflow = 'auto'
    document.body.style.overflow = 'scroll'

    scrollLock.lock()
    expect(document.documentElement.style.overflow).toBe('hidden')
    expect(document.body.style.overflow).toBe('hidden')
    expect(scrollLock.isLocked).toBe(true)
    expect(scrollLock.lockCount).toBe(1)

    scrollLock.lock()
    expect(scrollLock.lockCount).toBe(2)
    scrollLock.unlock()
    expect(scrollLock.isLocked).toBe(true)
    expect(document.documentElement.style.overflow).toBe('hidden')
    expect(document.body.style.overflow).toBe('hidden')

    scrollLock.unlock()
    expect(scrollLock.isLocked).toBe(false)
    expect(scrollLock.lockCount).toBe(0)
    expect(document.documentElement.style.overflow).toBe('auto')
    expect(document.body.style.overflow).toBe('scroll')
  })

  it('原始 inline overflow 为空时解锁移除属性值，不留下空串声明或额外标记', () => {
    document.body.style.paddingRight = '4px'
    const bodyClass = document.body.className

    scrollLock.lock()
    expect(document.documentElement.style.overflow).toBe('hidden')
    expect(document.body.style.overflow).toBe('hidden')
    expect(document.documentElement.hasAttribute('data-bz-scroll-locked')).toBe(false)
    expect(document.body.hasAttribute('data-bz-scroll-locked')).toBe(false)
    expect(document.body.className).toBe(bodyClass)

    scrollLock.unlock()
    expect(document.documentElement.style.getPropertyValue('overflow')).toBe('')
    expect(document.body.style.getPropertyValue('overflow')).toBe('')
    expect(document.body.style.paddingRight).toBe('4px')
    expect(scrollLock.isLocked).toBe(false)
  })

  it('不做滚动条宽度 padding-right 补偿', () => {
    const docEl = document.documentElement
    const originalClientWidth = Object.getOwnPropertyDescriptor(docEl, 'clientWidth')
    const originalInnerWidth = Object.getOwnPropertyDescriptor(window, 'innerWidth')

    Object.defineProperty(docEl, 'clientWidth', { value: 1000, configurable: true })
    Object.defineProperty(window, 'innerWidth', { value: 1015, configurable: true })
    document.body.style.paddingRight = '4px'

    scrollLock.lock()
    expect(document.body.style.paddingRight).toBe('4px')

    scrollLock.unlock()
    expect(document.body.style.paddingRight).toBe('4px')

    if (originalClientWidth) Object.defineProperty(docEl, 'clientWidth', originalClientWidth)
    else delete (docEl as unknown as { clientWidth?: number }).clientWidth
    if (originalInnerWidth) Object.defineProperty(window, 'innerWidth', originalInnerWidth)
    else delete (window as unknown as { innerWidth?: number }).innerWidth
  })

  it('多余解锁不越界（不会把别人的锁解掉）', () => {
    scrollLock.unlock()
    expect(scrollLock.isLocked).toBe(false)
    scrollLock.lock()
    scrollLock.unlock()
    scrollLock.unlock()
    expect(scrollLock.lockCount).toBe(0)
    expect(scrollLock.isLocked).toBe(false)
  })

  it('reset 强制还原（测试隔离与异常恢复）', () => {
    document.documentElement.style.overflow = 'auto'
    document.body.style.overflow = 'scroll'
    scrollLock.lock()
    scrollLock.lock()
    scrollLock.reset()
    expect(scrollLock.lockCount).toBe(0)
    expect(document.documentElement.style.overflow).toBe('auto')
    expect(document.body.style.overflow).toBe('scroll')
    expect(document.body.hasAttribute('data-bz-scroll-locked')).toBe(false)
  })
})

describe('scroll-lock · 与 dialog-stack 联动', () => {
  it('两个弹层：关掉上层后背景仍锁定，关掉最后一层才解锁还原', () => {
    document.body.style.overflow = 'auto'
    pushBzDialog(1)
    expect(document.documentElement.style.overflow).toBe('hidden')
    expect(document.body.style.overflow).toBe('hidden')
    expect(scrollLock.lockCount).toBe(1)

    pushBzDialog(2)
    expect(scrollLock.lockCount).toBe(1)

    popBzDialog(2)
    expect(document.documentElement.style.overflow).toBe('hidden')
    expect(document.body.style.overflow).toBe('hidden')
    expect(scrollLock.lockCount).toBe(1)

    popBzDialog(1)
    expect(scrollLock.isLocked).toBe(false)
    expect(document.documentElement.style.getPropertyValue('overflow')).toBe('')
    expect(document.body.style.overflow).toBe('auto')
  })

  it('异常卸载路径（restoreFocus:false）同样会解锁', () => {
    pushBzDialog(1)
    expect(scrollLock.isLocked).toBe(true)
    popBzDialog(1, { restoreFocus: false })
    expect(scrollLock.isLocked).toBe(false)
    expect(scrollLock.lockCount).toBe(0)
    expect(document.body.style.getPropertyValue('overflow')).toBe('')
  })
})
