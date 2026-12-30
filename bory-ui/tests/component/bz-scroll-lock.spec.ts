/**
 * scroll-lock · Body 滚动锁定契约
 * ---------------------------------------------------------------------
 * 关键不是"能不能锁"，而是：
 *  · 多层嵌套用引用计数：关中间层不能把背景放出来；
 *  · 只锁一次样式：每层都写 padding 会把页面横向推歪；
 *  · 解锁要还原原始内联样式，不能假设原值是空串；
 *  · 滚动条补偿只在真有布局且确有滚动条时才写（jsdom 里 innerWidth/clientWidth 常为 0）。
 * 挂载点在 dialog-stack：首层入栈加锁、末层出栈解锁，卸载异常也不会把页面锁死。
 */
import { afterEach, beforeEach, describe, expect, it } from 'vitest'
import { scrollLock } from '../../src/components/Bz/BzDialog/scroll-lock.ts'
import {
  popBzDialog,
  pushBzDialog,
  resetBzDialogStack,
} from '../../src/components/Bz/BzDialog/dialog-stack.ts'

beforeEach(() => {
  resetBzDialogStack()
  document.body.removeAttribute('style')
})

afterEach(() => {
  resetBzDialogStack()
})

describe('scroll-lock · 引用计数', () => {
  it('首层锁定：overflow=hidden + 标记；末层解锁：还原原值与移除标记', () => {
    document.body.style.overflow = 'auto'
    scrollLock.lock()
    expect(document.body.style.overflow).toBe('hidden')
    expect(document.body.getAttribute('data-bz-scroll-locked')).toBe('true')

    scrollLock.lock()
    expect(scrollLock.lockCount).toBe(2)
    scrollLock.unlock()
    expect(scrollLock.isLocked, '仍有一层未关，必须继续锁').toBe(true)
    expect(document.body.style.overflow, '中间层解锁不得改动样式').toBe('hidden')

    scrollLock.unlock()
    expect(scrollLock.isLocked).toBe(false)
    expect(document.body.style.overflow, '还原为原始内联值而不是空串').toBe('auto')
    expect(document.body.hasAttribute('data-bz-scroll-locked')).toBe(false)
  })

  it('多余解锁不越界（不会把别人的锁解掉）', () => {
    scrollLock.unlock()
    expect(scrollLock.isLocked).toBe(false)
    scrollLock.lock()
    scrollLock.unlock()
    scrollLock.unlock()
    expect(scrollLock.lockCount).toBe(0)
  })

  it('滚动条宽度补偿：存在纵向滚动条时补 paddingRight，并在解锁时还原', () => {
    const docEl = document.documentElement
    const originalClientWidth = Object.getOwnPropertyDescriptor(docEl, 'clientWidth')
    const originalInnerWidth = Object.getOwnPropertyDescriptor(window, 'innerWidth')

    Object.defineProperty(docEl, 'clientWidth', { value: 1000, configurable: true })
    Object.defineProperty(window, 'innerWidth', { value: 1015, configurable: true })
    document.body.style.paddingRight = '4px'

    scrollLock.lock()
    expect(document.body.style.paddingRight, '4px + 15px 滚动条').toBe('19px')

    scrollLock.unlock()
    expect(document.body.style.paddingRight).toBe('4px')

    if (originalClientWidth) Object.defineProperty(docEl, 'clientWidth', originalClientWidth)
    else delete (docEl as unknown as { clientWidth?: number }).clientWidth
    if (originalInnerWidth) Object.defineProperty(window, 'innerWidth', originalInnerWidth)
    else delete (window as unknown as { innerWidth?: number }).innerWidth
  })

  it('无布局环境（jsdom 默认 clientWidth 为 0）不做补偿', () => {
    scrollLock.lock()
    expect(document.body.style.paddingRight).toBe('')
    scrollLock.unlock()
  })

  it('reset 强制还原（测试隔离与异常恢复）', () => {
    scrollLock.lock()
    scrollLock.lock()
    scrollLock.reset()
    expect(scrollLock.lockCount).toBe(0)
    expect(document.body.hasAttribute('data-bz-scroll-locked')).toBe(false)
  })
})

describe('scroll-lock · 与 dialog-stack 联动', () => {
  it('两个弹层：关掉上层后背景仍锁定，关掉最后一层才解锁', () => {
    pushBzDialog(1)
    expect(document.body.style.overflow).toBe('hidden')

    pushBzDialog(2)
    expect(scrollLock.lockCount).toBe(1)

    popBzDialog(2)
    expect(document.body.style.overflow, '下层还在，不能被放出来').toBe('hidden')

    popBzDialog(1)
    expect(scrollLock.isLocked).toBe(false)
    expect(document.body.hasAttribute('data-bz-scroll-locked')).toBe(false)
  })

  it('异常卸载路径（restoreFocus:false）同样会解锁', () => {
    pushBzDialog(1)
    popBzDialog(1, { restoreFocus: false })
    expect(scrollLock.isLocked).toBe(false)
  })
})
