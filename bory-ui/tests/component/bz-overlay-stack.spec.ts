/**
 * dialog-stack · 弹层栈单例契约（评审建议的 overlayStack 口径）
 * ---------------------------------------------------------------------
 * 只测栈本身，不挂组件，保证"栈是唯一事实来源"：
 *  · 全局 keydown 惰性挂载：空栈不挂、首层挂一次、末层卸载（N 层也只挂一次）；
 *  · ESC 只派发给栈顶；非栈顶不触发；closeOnEsc=false 时吞掉但不关闭；
 *  · 输入法合成态（isComposing）按 ESC 取消选词，不得误关；
 *  · 同 id 重复入栈提升到栈顶；order 单调不复用，避免中间层关闭后撞 z-index；
 *  · 焦点恢复前校验 isConnected / disabled / inert / aria-hidden。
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
} from '../../src/components/Bz/BzDialog/dialog-stack.ts'

function escapeEvent(init: { isComposing?: boolean } = {}): KeyboardEvent {
  return new KeyboardEvent('keydown', { key: 'Escape', bubbles: true, cancelable: true, ...init })
}

async function flushFocus(): Promise<void> {
  await new Promise((resolve) => setTimeout(resolve, 0))
}

beforeEach(() => {
  resetBzDialogStack()
  document.body.innerHTML = ''
})

afterEach(() => {
  resetBzDialogStack()
  vi.restoreAllMocks()
})

describe('dialog-stack · 全局监听惰性挂载', () => {
  it('空栈不挂监听；首层挂一次；三层仍只挂一次；末层出栈后卸载', () => {
    const add = vi.spyOn(document, 'addEventListener')
    const remove = vi.spyOn(document, 'removeEventListener')
    const keydownAdds = () => add.mock.calls.filter((c) => c[0] === 'keydown').length
    const keydownRemoves = () => remove.mock.calls.filter((c) => c[0] === 'keydown').length

    expect(keydownAdds()).toBe(0)

    pushBzDialog(1)
    expect(keydownAdds()).toBe(1)
    pushBzDialog(2)
    pushBzDialog(3)
    expect(keydownAdds()).toBe(1)

    popBzDialog(3)
    popBzDialog(2)
    expect(keydownRemoves()).toBe(0)
    popBzDialog(1)
    expect(keydownRemoves()).toBe(1)

    // 捕获阶段挂载：先于面板内的 target/bubble 监听
    const captureFlag = add.mock.calls.find((c) => c[0] === 'keydown')?.[2]
    expect(captureFlag).toBe(true)
  })
})

describe('dialog-stack · ESC 归属', () => {
  it('三层同时打开，一次 ESC 只回调栈顶', () => {
    const hits: string[] = []
    pushBzDialog(1, { onRequestClose: () => hits.push('one') })
    pushBzDialog(2, { onRequestClose: () => hits.push('two') })
    pushBzDialog(3, { onRequestClose: () => hits.push('three') })

    document.dispatchEvent(escapeEvent())
    expect(hits).toEqual(['three'])
    expect(isTopBzDialog(3)).toBe(true)
  })

  it('栈顶 closeOnEsc=false：Esc 被吞掉（不关闭、也不下穿到下层）', () => {
    const hits: string[] = []
    pushBzDialog(1, { onRequestClose: () => hits.push('lower') })
    pushBzDialog(2, { closeOnEsc: false, onRequestClose: () => hits.push('upper') })

    const event = escapeEvent()
    document.dispatchEvent(event)
    expect(hits).toEqual([])
    expect(event.defaultPrevented, '必须 preventDefault，避免背景快捷键响应').toBe(true)

    // 运行时改回 true 后立刻生效（对应 closeOnPressEscape prop 变化）
    updateBzDialogEscapePolicy(2, true)
    document.dispatchEvent(escapeEvent())
    expect(hits).toEqual(['upper'])
  })

  it('输入法合成态（isComposing）按 ESC 取消选词，不关弹层且不吞事件', () => {
    const hits: string[] = []
    pushBzDialog(1, { onRequestClose: () => hits.push('one') })

    const event = escapeEvent({ isComposing: true })
    document.dispatchEvent(event)
    expect(hits).toEqual([])
    expect(event.defaultPrevented).toBe(false)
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

  it('栈空后 order 归零，重新开始计数', () => {
    pushBzDialog(1)
    pushBzDialog(2)
    popBzDialog(2)
    popBzDialog(1)
    pushBzDialog(3)
    expect(getBzDialogOrder(3)).toBe(0)
  })
})

describe('dialog-stack · 健壮性（未知 id / 滚动锁归零）', () => {
  it('出栈一个不存在的 id 是 no-op：不误解锁、不影响栈长度', () => {
    pushBzDialog(1)
    expect(popBzDialog(999), '未注册的 id 直接返回').toBeUndefined()
    expect(getBzDialogStackSize()).toBe(1)
    expect(document.body.getAttribute('data-bz-scroll-locked'), '不得把别人的锁解掉').toBe('true')

    popBzDialog(1)
    expect(document.body.hasAttribute('data-bz-scroll-locked')).toBe(false)
  })

  it('连续开 2 层再关 2 层，data-bz-scroll-locked 归零（与 R06 滚动锁联动）', () => {
    pushBzDialog(1)
    pushBzDialog(2)
    expect(document.body.style.overflow).toBe('hidden')
    expect(document.body.getAttribute('data-bz-scroll-locked')).toBe('true')

    popBzDialog(2)
    expect(document.body.style.overflow, '还有一层时不能放行').toBe('hidden')

    popBzDialog(1)
    expect(document.body.hasAttribute('data-bz-scroll-locked')).toBe(false)
    expect(document.body.style.overflow).toBe('')
  })
})

describe('dialog-stack · 焦点恢复', () => {
  it('正常触发点：出栈后恢复焦点，且带 preventScroll（不打扰滚动位置）', async () => {
    const trigger = document.createElement('button')
    document.body.appendChild(trigger)
    const spy = vi.spyOn(trigger, 'focus')
    trigger.focus() // 触发点先获得焦点（这一调用不计入恢复）

    pushBzDialog(1)
    popBzDialog(1)
    await flushFocus()

    // 恢复那一次必须带 preventScroll，避免关闭弹层时页面跳回顶部
    expect(spy.mock.calls.some((c) => (c[0] as FocusOptions | undefined)?.preventScroll === true)).toBe(true)
    expect(document.activeElement).toBe(trigger)
  })

  it('触发点已被移除（isConnected=false）时不恢复，也不回退到 body', async () => {
    const trigger = document.createElement('button')
    document.body.appendChild(trigger)
    trigger.focus()
    pushBzDialog(1)

    trigger.remove()
    popBzDialog(1)
    await flushFocus()
    expect(document.activeElement).toBe(document.body)
  })

  it('触发点被 disabled 时不恢复', async () => {
    const trigger = document.createElement('button')
    document.body.appendChild(trigger)
    trigger.focus()
    const spy = vi.spyOn(trigger, 'focus')
    pushBzDialog(1)

    trigger.disabled = true
    popBzDialog(1)
    await flushFocus()
    expect(spy).not.toHaveBeenCalled()
  })

  it('触发点位于 [inert] 容器内时不恢复（背景已隔离）', async () => {
    const wrap = document.createElement('div')
    wrap.setAttribute('inert', '')
    const trigger = document.createElement('button')
    wrap.appendChild(trigger)
    document.body.appendChild(wrap)
    const spy = vi.spyOn(trigger, 'focus')

    pushBzDialog(1, { restoreTarget: trigger })
    popBzDialog(1)
    await flushFocus()
    expect(spy).not.toHaveBeenCalled()
  })

  it('restoreFocus:false 时（组件卸载路径）不恢复焦点', async () => {
    const trigger = document.createElement('button')
    document.body.appendChild(trigger)
    trigger.focus()
    const spy = vi.spyOn(trigger, 'focus')

    pushBzDialog(1)
    popBzDialog(1, { restoreFocus: false })
    await flushFocus()
    expect(spy).not.toHaveBeenCalled()
  })
})
