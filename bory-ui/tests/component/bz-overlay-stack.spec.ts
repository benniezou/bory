/**
 * dialog-stack · 弹层栈单例契约（EP-10-02B-00 §5）
 * ---------------------------------------------------------------------
 * 只测栈本身，不挂组件，保证"栈是唯一事实来源"：
 *  · 全局 keydown + focusin 惰性挂载：空栈不挂、首层挂一次、末层卸载；
 *  · ESC 只派发给栈顶；closeOnEsc=false 时吞掉但不关闭；合成态不处理；
 *  · Tab/Shift+Tab 只作用于栈顶面板；focusin 逃逸拉回栈顶面板；
 *  · 同 id 重复入栈提升到栈顶；order 单调不复用，栈空归零；
 *  · 出栈同步恢复触发点（preventScroll），校验 connected / disabled / inert /
 *    aria-hidden / body；restoreFocus:false 用于卸载路径。
 */
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import {
  getBzDialogDepth,
  getBzDialogOrder,
  getBzDialogStackSize,
  isTopBzDialog,
  popBzDialog,
  pushBzDialog,
  resetBzDialogStack,
  updateBzDialogEscapePolicy,
  updateBzDialogPanel,
} from '../../src/components/Bz/BzDialog/dialog-stack.ts'
import { scrollLock } from '../../src/components/Bz/BzDialog/scroll-lock.ts'

function escapeEvent(init: { isComposing?: boolean; keyCode?: number } = {}): KeyboardEvent {
  return new KeyboardEvent('keydown', { key: 'Escape', bubbles: true, cancelable: true, ...init })
}

function tabEvent(shiftKey = false): KeyboardEvent {
  return new KeyboardEvent('keydown', { key: 'Tab', shiftKey, bubbles: true, cancelable: true })
}

function makePanel(html: string): HTMLElement {
  const panel = document.createElement('div')
  panel.innerHTML = html
  document.body.appendChild(panel)
  return panel
}

beforeEach(() => {
  resetBzDialogStack()
  document.body.innerHTML = ''
  document.documentElement.style.removeProperty('overflow')
  document.body.removeAttribute('style')
})

afterEach(() => {
  resetBzDialogStack()
  document.body.innerHTML = ''
  document.documentElement.style.removeProperty('overflow')
  document.body.removeAttribute('style')
  vi.restoreAllMocks()
})

describe('dialog-stack · 全局监听惰性挂载', () => {
  it('空栈不挂监听；首层挂一次；三层仍只挂一次；末层出栈后卸载', () => {
    const add = vi.spyOn(document, 'addEventListener')
    const remove = vi.spyOn(document, 'removeEventListener')
    const adds = (type: string) => add.mock.calls.filter((c) => c[0] === type).length
    const removes = (type: string) => remove.mock.calls.filter((c) => c[0] === type).length

    expect(adds('keydown')).toBe(0)
    expect(adds('focusin')).toBe(0)

    pushBzDialog(1)
    expect(adds('keydown')).toBe(1)
    expect(adds('focusin')).toBe(1)
    pushBzDialog(2)
    pushBzDialog(3)
    expect(adds('keydown')).toBe(1)
    expect(adds('focusin')).toBe(1)

    popBzDialog(3)
    popBzDialog(2)
    expect(removes('keydown')).toBe(0)
    expect(removes('focusin')).toBe(0)
    popBzDialog(1)
    expect(removes('keydown')).toBe(1)
    expect(removes('focusin')).toBe(1)

    const keydownFlag = add.mock.calls.find((c) => c[0] === 'keydown')?.[2]
    const focusinFlag = add.mock.calls.find((c) => c[0] === 'focusin')?.[2]
    expect(keydownFlag).toBe(true)
    expect(focusinFlag).toBe(true)
  })
})

describe('dialog-stack · ESC 归属', () => {
  it('三层同时打开，一次 ESC 只回调栈顶且 preventDefault', () => {
    const hits: string[] = []
    pushBzDialog(1, { onRequestClose: () => hits.push('one') })
    pushBzDialog(2, { onRequestClose: () => hits.push('two') })
    pushBzDialog(3, { onRequestClose: () => hits.push('three') })

    const event = escapeEvent()
    document.dispatchEvent(event)
    expect(hits).toEqual(['three'])
    expect(event.defaultPrevented).toBe(true)
    expect(isTopBzDialog(3)).toBe(true)
  })

  it('栈顶 closeOnEsc=false：Esc 被吞掉（不关闭、也不下穿到下层）', () => {
    const hits: string[] = []
    pushBzDialog(1, { onRequestClose: () => hits.push('lower') })
    pushBzDialog(2, { closeOnEsc: false, onRequestClose: () => hits.push('upper') })

    const event = escapeEvent()
    document.dispatchEvent(event)
    expect(hits).toEqual([])
    expect(event.defaultPrevented).toBe(true)

    updateBzDialogEscapePolicy(2, true)
    document.dispatchEvent(escapeEvent())
    expect(hits).toEqual(['upper'])
  })

  it('输入法合成态（isComposing / keyCode 229）不关弹层也不吞事件', () => {
    const hits: string[] = []
    pushBzDialog(1, { onRequestClose: () => hits.push('one') })

    const composing = escapeEvent({ isComposing: true })
    document.dispatchEvent(composing)
    expect(hits).toEqual([])
    expect(composing.defaultPrevented).toBe(false)

    const ime229 = escapeEvent({ keyCode: 229 })
    document.dispatchEvent(ime229)
    expect(hits).toEqual([])
    expect(ime229.defaultPrevented).toBe(false)
  })

  it('非 Escape 键不拦截（不干扰输入框与宿主快捷键）', () => {
    const hits: string[] = []
    pushBzDialog(1, { onRequestClose: () => hits.push('one') })
    const event = new KeyboardEvent('keydown', { key: 'Enter', bubbles: true, cancelable: true })
    document.dispatchEvent(event)
    expect(hits).toEqual([])
    expect(event.defaultPrevented).toBe(false)
  })
})

describe('dialog-stack · 栈顶 Tab 陷阱与 focusin 拉回', () => {
  it('Tab 循环只作用于栈顶面板，不触碰下层', () => {
    const lower = makePanel('<button id="lower-btn" type="button">下层</button>')
    const upper = makePanel('<button id="upper-first" type="button">甲</button><button id="upper-last" type="button">乙</button>')
    pushBzDialog(1, { panel: lower })
    pushBzDialog(2, { panel: upper })

    const upperFirst = upper.querySelector('#upper-first') as HTMLElement
    const upperLast = upper.querySelector('#upper-last') as HTMLElement
    const lowerBtn = lower.querySelector('#lower-btn') as HTMLElement

    upperLast.focus()
    const forward = tabEvent()
    document.dispatchEvent(forward)
    expect(forward.defaultPrevented).toBe(true)
    expect(document.activeElement).toBe(upperFirst)

    upperFirst.focus()
    const backward = tabEvent(true)
    document.dispatchEvent(backward)
    expect(backward.defaultPrevented).toBe(true)
    expect(document.activeElement).toBe(upperLast)
    expect(document.activeElement).not.toBe(lowerBtn)
  })

  it('updateBzDialogPanel 可补挂栈顶面板，使 Tab 陷阱生效', () => {
    pushBzDialog(1)
    const panel = makePanel('<button id="only" type="button">唯一</button>')
    updateBzDialogPanel(1, panel)
    const only = panel.querySelector('#only') as HTMLElement
    only.focus()

    const event = tabEvent()
    document.dispatchEvent(event)
    expect(event.defaultPrevented).toBe(true)
    expect(document.activeElement).toBe(only)
  })

  it('focusin 逃逸到栈顶面板外时拉回首个可聚焦元素', () => {
    const panel = makePanel('<button id="first" type="button">甲</button><button id="second" type="button">乙</button>')
    const outside = document.createElement('button')
    document.body.appendChild(outside)
    pushBzDialog(1, { panel })

    outside.focus()
    outside.dispatchEvent(new FocusEvent('focusin', { bubbles: true }))
    expect(document.activeElement).toBe(panel.querySelector('#first'))
  })

  it('focusin 在栈顶面板内不抢占焦点', () => {
    const panel = makePanel('<button id="first" type="button">甲</button><button id="second" type="button">乙</button>')
    pushBzDialog(1, { panel })
    const second = panel.querySelector('#second') as HTMLElement
    second.focus()
    second.dispatchEvent(new FocusEvent('focusin', { bubbles: true }))
    expect(document.activeElement).toBe(second)
  })

  it('栈顶面板无可聚焦元素时 focusin 落回面板并补 tabindex=-1', () => {
    const panel = makePanel('<p>纯文本</p>')
    const outside = document.createElement('button')
    document.body.appendChild(outside)
    pushBzDialog(1, { panel })

    outside.focus()
    outside.dispatchEvent(new FocusEvent('focusin', { bubbles: true }))
    expect(panel.getAttribute('tabindex')).toBe('-1')
    expect(document.activeElement).toBe(panel)
  })
})

describe('dialog-stack · 顺序与层级', () => {
  it('同 id 重复入栈提升到栈顶，不产生重复条目', () => {
    pushBzDialog(1)
    pushBzDialog(2)
    pushBzDialog(1)
    expect(getBzDialogStackSize()).toBe(2)
    expect(isTopBzDialog(1)).toBe(true)
    expect(getBzDialogDepth(1)).toBe(1)
  })

  it('order 单调不复用：关闭中间层后再开一层，不会与仍在显示的层撞 z-index', () => {
    pushBzDialog(1)
    pushBzDialog(2)
    pushBzDialog(3)
    expect([getBzDialogOrder(1), getBzDialogOrder(2), getBzDialogOrder(3)]).toEqual([0, 1, 2])

    popBzDialog(2)
    pushBzDialog(4)
    const orders = [getBzDialogOrder(1), getBzDialogOrder(3), getBzDialogOrder(4)]
    expect(new Set(orders).size).toBe(3)
    expect(orders[2]).toBe(3)
  })

  it('栈空后 order 归零，重新开始计数；未知 id 的 depth/order 返回 0', () => {
    pushBzDialog(1)
    pushBzDialog(2)
    popBzDialog(2)
    popBzDialog(1)
    pushBzDialog(3)
    expect(getBzDialogOrder(3)).toBe(0)
    expect(getBzDialogDepth(999)).toBe(0)
    expect(getBzDialogOrder(999)).toBe(0)
    expect(isTopBzDialog(999)).toBe(false)
  })
})

describe('dialog-stack · 健壮性（未知 id / 滚动锁联动 / 状态复位）', () => {
  it('出栈一个不存在的 id 是 no-op：不误解锁、不影响栈长度', () => {
    pushBzDialog(1)
    expect(popBzDialog(999)).toBeUndefined()
    expect(getBzDialogStackSize()).toBe(1)
    expect(scrollLock.isLocked).toBe(true)
    expect(scrollLock.lockCount).toBe(1)
    expect(document.body.style.overflow).toBe('hidden')

    popBzDialog(1)
    expect(scrollLock.isLocked).toBe(false)
    expect(document.body.style.overflow).toBe('')
  })

  it('连续开 2 层再关 2 层，html/body 滚动锁归零并还原', () => {
    pushBzDialog(1)
    pushBzDialog(2)
    expect(document.documentElement.style.overflow).toBe('hidden')
    expect(document.body.style.overflow).toBe('hidden')
    expect(scrollLock.lockCount).toBe(1)

    popBzDialog(2)
    expect(document.body.style.overflow, '还有一层时不能放行').toBe('hidden')

    popBzDialog(1)
    expect(scrollLock.isLocked).toBe(false)
    expect(document.documentElement.style.getPropertyValue('overflow')).toBe('')
    expect(document.body.style.getPropertyValue('overflow')).toBe('')
    expect(document.body.hasAttribute('data-bz-scroll-locked')).toBe(false)
  })

  it('resetBzDialogStack 清空栈、解除滚动锁并移除全局监听', () => {
    const remove = vi.spyOn(document, 'removeEventListener')
    pushBzDialog(1)
    pushBzDialog(2)
    resetBzDialogStack()
    expect(getBzDialogStackSize()).toBe(0)
    expect(scrollLock.isLocked).toBe(false)
    expect(document.body.style.overflow).toBe('')
    expect(remove.mock.calls.filter((c) => c[0] === 'keydown').length).toBeGreaterThanOrEqual(1)
    expect(remove.mock.calls.filter((c) => c[0] === 'focusin').length).toBeGreaterThanOrEqual(1)
  })
})

describe('dialog-stack · 焦点恢复', () => {
  it('正常触发点：出栈同步恢复焦点，且带 preventScroll', () => {
    const trigger = document.createElement('button')
    document.body.appendChild(trigger)
    trigger.focus()
    const spy = vi.spyOn(trigger, 'focus')

    pushBzDialog(1)
    popBzDialog(1)

    expect(spy).toHaveBeenCalledTimes(1)
    expect((spy.mock.calls[0]?.[0] as FocusOptions | undefined)?.preventScroll).toBe(true)
    expect(document.activeElement).toBe(trigger)
  })

  it('显式 restoreTarget 覆盖触发点', () => {
    const active = document.createElement('button')
    const target = document.createElement('button')
    document.body.appendChild(active)
    document.body.appendChild(target)
    active.focus()

    pushBzDialog(1, { restoreTarget: target })
    popBzDialog(1)
    expect(document.activeElement).toBe(target)
  })

  it('触发点已被移除（isConnected=false）时不恢复，也不回退到 body focus', () => {
    const trigger = document.createElement('button')
    document.body.appendChild(trigger)
    trigger.focus()
    const bodySpy = vi.spyOn(document.body, 'focus')
    pushBzDialog(1)

    trigger.remove()
    popBzDialog(1)
    expect(bodySpy).not.toHaveBeenCalled()
    expect(document.activeElement).toBe(document.body)
  })

  it('触发点被 disabled 时不恢复', () => {
    const trigger = document.createElement('button')
    document.body.appendChild(trigger)
    trigger.focus()
    const spy = vi.spyOn(trigger, 'focus')
    pushBzDialog(1)

    trigger.disabled = true
    popBzDialog(1)
    expect(spy).not.toHaveBeenCalled()
  })

  it('触发点位于 [inert] 容器内时不恢复', () => {
    const wrap = document.createElement('div')
    wrap.setAttribute('inert', '')
    const trigger = document.createElement('button')
    wrap.appendChild(trigger)
    document.body.appendChild(wrap)
    const spy = vi.spyOn(trigger, 'focus')

    pushBzDialog(1, { restoreTarget: trigger })
    popBzDialog(1)
    expect(spy).not.toHaveBeenCalled()
  })

  it('触发点位于 aria-hidden=true 祖先内或自身 hidden 时不恢复', () => {
    const wrap = document.createElement('div')
    wrap.setAttribute('aria-hidden', 'true')
    const hiddenTrigger = document.createElement('button')
    wrap.appendChild(hiddenTrigger)
    document.body.appendChild(wrap)
    const hiddenSpy = vi.spyOn(hiddenTrigger, 'focus')

    pushBzDialog(1, { restoreTarget: hiddenTrigger })
    popBzDialog(1)
    expect(hiddenSpy).not.toHaveBeenCalled()

    const nativeHidden = document.createElement('button')
    nativeHidden.setAttribute('hidden', '')
    document.body.appendChild(nativeHidden)
    const hiddenAttrSpy = vi.spyOn(nativeHidden, 'focus')
    pushBzDialog(2, { restoreTarget: nativeHidden })
    popBzDialog(2)
    expect(hiddenAttrSpy).not.toHaveBeenCalled()
  })

  it('restoreTarget 为 body 时不强制聚焦 body', () => {
    const bodySpy = vi.spyOn(document.body, 'focus')
    pushBzDialog(1, { restoreTarget: document.body })
    popBzDialog(1)
    expect(bodySpy).not.toHaveBeenCalled()
  })

  it('restoreFocus:false 时（组件卸载路径）不恢复焦点', () => {
    const trigger = document.createElement('button')
    document.body.appendChild(trigger)
    trigger.focus()
    const spy = vi.spyOn(trigger, 'focus')

    pushBzDialog(1)
    popBzDialog(1, { restoreFocus: false })
    expect(spy).not.toHaveBeenCalled()
  })
})
