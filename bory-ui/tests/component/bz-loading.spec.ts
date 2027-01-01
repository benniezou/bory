/**
 * BzLoading · 原生全屏遮罩行为契约（vitest + jsdom）
 * 覆盖：aria-busy + 不可交互语义（inert 背景）、close 全量资源释放、
 *       setText 同实例就地更新（禁止假实现「关闭再打开」）、无参可选文本、
 *       Esc 不关闭、多实例独立、计时器无泄漏、门面隔离。
 */
import { describe, it, expect, beforeEach, afterEach, vi } from 'vitest'
import {
  registerBzServiceAdapter,
  resetBzServiceAdapter,
  loading,
} from '../../src/design-system/services/bz-service.ts'
import { bzNativeServiceAdapter } from '../../src/design-system/services/bz-native-service-adapter.ts'
import { resetBzLoadings } from '../../src/components/Bz/BzLoading/index.ts'
import { resetBzDialogStack, getBzDialogStackSize } from '../../src/components/Bz/BzDialog/dialog-stack.ts'
import { initBzTestAppearance } from './bz-helpers.ts'

function layerEl(): HTMLElement | null {
  return document.querySelector('.bz-loading-layer')
}
function textEl(): HTMLElement | null {
  return document.querySelector('.bz-loading__text')
}

let content: HTMLDivElement
let trigger: HTMLButtonElement

describe('BzLoading · 原生遮罩', () => {
  beforeEach(() => {
    vi.useFakeTimers()
    initBzTestAppearance()
    resetBzServiceAdapter()
    registerBzServiceAdapter(bzNativeServiceAdapter)
    content = document.createElement('div')
    content.id = 'app-content'
    content.innerHTML = '<button id="inside">内部按钮</button>'
    document.body.appendChild(content)
    trigger = content.querySelector('#inside') as HTMLButtonElement
    trigger.focus()
  })

  afterEach(() => {
    resetBzLoadings()
    resetBzDialogStack()
    resetBzServiceAdapter()
    vi.useRealTimers()
    document.body.innerHTML = ''
    document.documentElement.style.removeProperty('overflow')
    document.body.removeAttribute('style')
  })

  it('打开：aria-busy、文案、背景内容不可交互（inert）且滚动锁生效', () => {
    void loading('处理中，请稍候')
    const el = layerEl()
    expect(el).not.toBeNull()
    expect(el?.getAttribute('aria-busy')).toBe('true')
    expect(textEl()?.textContent).toBe('处理中，请稍候')
    // 非交互语义：复用 dialog-stack 的 inert 守卫，背景容器被置 inert
    expect(content.hasAttribute('inert')).toBe(true)
    expect(document.documentElement.style.overflow).toBe('hidden')
    // 遮罩不抢焦点：焦点保持在触发处（不强行移入面板）
    expect(document.activeElement).toBe(trigger)
  })

  it('close：DOM 卸载、inert 与滚动锁释放、焦点恢复', () => {
    const handle = loading('加载中')
    handle.close()
    expect(layerEl()).toBeNull()
    expect(content.hasAttribute('inert')).toBe(false)
    expect(document.documentElement.style.overflow).not.toBe('hidden')
    expect(document.activeElement).toBe(trigger)
    expect(getBzDialogStackSize()).toBe(0)
  })

  it('setText 同实例就地更新：文本节点不被关闭重建（无假 close-and-reopen）', () => {
    const handle = loading('第一步')
    const layerBefore = layerEl()
    const textBefore = textEl()
    handle.setText?.('第二步')
    expect(layerEl()).toBe(layerBefore)
    expect(textEl()).toBe(textBefore)
    expect(textEl()?.isConnected).toBe(true)
    expect(textEl()?.textContent).toBe('第二步')
    handle.close()
  })

  it('无参 loading()：不渲染文本；setText 后可出现文本且仍为同一实例', () => {
    const handle = loading()
    expect(layerEl()).not.toBeNull()
    expect(textEl()).toBeNull()
    const layerBefore = layerEl()
    handle.setText?.('后补文案')
    expect(layerEl()).toBe(layerBefore)
    expect(textEl()?.textContent).toBe('后补文案')
    handle.close()
  })

  it('句柄幂等：重复 close 无副作用、无异常', () => {
    const handle = loading('一次')
    handle.close()
    expect(() => handle.close()).not.toThrow()
    expect(layerEl()).toBeNull()
    vi.advanceTimersByTime(10000)
    expect(layerEl()).toBeNull()
    expect(getBzDialogStackSize()).toBe(0)
  })

  it('多次 loading() 各自独立：close 一个另一个仍在屏', () => {
    const h1 = loading('A')
    const h2 = loading('B')
    expect(document.querySelectorAll('.bz-loading-layer')).toHaveLength(2)
    h1.close()
    expect(document.querySelectorAll('.bz-loading-layer')).toHaveLength(1)
    expect(textEl()?.textContent).toBe('B')
    h2.close()
    expect(document.querySelectorAll('.bz-loading-layer')).toHaveLength(0)
  })

  it('Esc 不关闭遮罩（closeOnEsc=false，防误触丢失忙态）', () => {
    const handle = loading('执行中')
    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true, cancelable: true }))
    expect(layerEl()).not.toBeNull()
    handle.close()
  })

  it('门面隔离：resetBzServiceAdapter 后 loading 抛未就绪诊断', () => {
    resetBzServiceAdapter()
    expect(() => loading('x')).toThrow(/服务门面未就绪/)
  })
})
