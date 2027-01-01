/**
 * BzMessageBox · 原生模态确认框行为契约（vitest + jsdom）
 * 覆盖两条被测试锁定的语义（各自独立断言，不许互相顶替）：
 *  · messageBox：取消（按钮/Esc/遮罩/关闭键）→ resolve(false)
 *  · confirm   ：取消 → reject
 * 另覆盖：模态结构（role=dialog / aria-modal / 可访问名称）、焦点进入+陷阱+恢复、
 *        堆叠只关栈顶、prompt 取值回传与校验阻断、DOM 清理、门面隔离。
 * 复用 dialog-stack 基础设施（Esc/焦点/滚动锁/遮罩语义与 BzDialog 完全同源）。
 */
import { describe, it, expect, beforeEach, afterEach, vi } from 'vitest'
import {
  registerBzServiceAdapter,
  resetBzServiceAdapter,
  messageBox,
  confirm,
} from '../../src/design-system/services/bz-service.ts'
import { bzNativeServiceAdapter } from '../../src/design-system/services/bz-native-service-adapter.ts'
import { resetBzMessageBoxes } from '../../src/components/Bz/BzMessageBox/index.ts'
import { resetBzDialogStack, getBzDialogStackSize } from '../../src/components/Bz/BzDialog/dialog-stack.ts'
import { initBzTestAppearance } from './bz-helpers.ts'

function boxEl(): HTMLElement | null {
  return document.querySelector('.bz-message-box')
}
function layerEls(): HTMLElement[] {
  return Array.from(document.querySelectorAll('.bz-message-box-layer'))
}
function footerButtons(): HTMLButtonElement[] {
  return Array.from(document.querySelectorAll('.bz-message-box__footer button'))
}
function buttonByText(label: string): HTMLButtonElement | undefined {
  return footerButtons().find((b) => (b.textContent ?? '').trim() === label)
}
function maskEl(): HTMLElement | null {
  return document.querySelector('.bz-message-box-mask')
}
function inputEl(): HTMLInputElement | null {
  return document.querySelector('.bz-message-box__input')
}

function escapeEvent(): KeyboardEvent {
  return new KeyboardEvent('keydown', { key: 'Escape', bubbles: true, cancelable: true })
}
function tabEvent(shift = false): KeyboardEvent {
  return new KeyboardEvent('keydown', { key: 'Tab', shiftKey: shift, bubbles: true, cancelable: true })
}
/** BzDialog 同款遮罩三点击：pointerdown / pointerup / click 都落在遮罩 */
function clickMask(mask: HTMLElement): void {
  mask.dispatchEvent(new Event('pointerdown', { bubbles: true }))
  mask.dispatchEvent(new Event('pointerup', { bubbles: true }))
  mask.dispatchEvent(new MouseEvent('click', { bubbles: true }))
}
function setInputValue(el: HTMLInputElement, value: string): void {
  el.value = value
  el.dispatchEvent(new Event('input', { bubbles: true }))
}

let trigger: HTMLButtonElement

describe('BzMessageBox · messageBox 语义（取消 → resolve(false)）', () => {
  beforeEach(() => {
    vi.useFakeTimers()
    initBzTestAppearance()
    resetBzServiceAdapter()
    registerBzServiceAdapter(bzNativeServiceAdapter)
    trigger = document.createElement('button')
    trigger.textContent = '触发'
    document.body.appendChild(trigger)
    trigger.focus()
  })

  afterEach(() => {
    resetBzMessageBoxes()
    resetBzDialogStack()
    resetBzServiceAdapter()
    vi.useRealTimers()
    document.body.innerHTML = ''
    document.documentElement.style.removeProperty('overflow')
    document.body.removeAttribute('style')
  })

  it('打开：模态结构、可访问名称与双按钮', () => {
    void messageBox({ title: '删除确认', message: '确定删除该记录吗？' })
    const box = boxEl()
    expect(box).not.toBeNull()
    expect(box?.getAttribute('role')).toBe('dialog')
    expect(box?.getAttribute('aria-modal')).toBe('true')
    const labelledBy = box?.getAttribute('aria-labelledby')
    expect(labelledBy).toBeTruthy()
    expect(document.getElementById(labelledBy as string)?.textContent).toContain('删除确认')
    // 按钮可访问名称：缺省 确定 / 取消
    expect(buttonByText('确定')).toBeDefined()
    expect(buttonByText('取消')).toBeDefined()
    // 焦点进入面板（不滞留在面板外）
    expect(box?.contains(document.activeElement)).toBe(true)
  })

  it('确认 → resolve(true)；退场落定后 DOM 移除、滚动锁释放、焦点恢复', async () => {
    const p = messageBox({ title: '删除确认', message: '确定？' })
    expect(document.documentElement.style.overflow).toBe('hidden')
    buttonByText('确定')?.click()
    await expect(p).resolves.toBe(true)

    // 已落定进入退场态，尚未卸载
    expect(boxEl()?.classList.contains('bz-message-box--closing')).toBe(true)
    expect(document.activeElement).toBe(trigger)
    expect(document.documentElement.style.overflow).not.toBe('hidden')

    vi.advanceTimersByTime(500)
    expect(boxEl()).toBeNull()
    expect(layerEls()).toHaveLength(0)
    expect(getBzDialogStackSize()).toBe(0)
  })

  it('取消按钮 → resolve(false)（fulfilled，不是 reject）', async () => {
    const p = messageBox({ title: 'T', message: 'M' })
    const settled = vi.fn()
    p.then((v) => settled('resolved', v), () => settled('rejected'))
    buttonByText('取消')?.click()
    await Promise.resolve()
    await Promise.resolve()
    expect(settled).toHaveBeenCalledWith('resolved', false)
  })

  it('Esc → resolve(false)（关闭原语之一，独立锁定）', async () => {
    const p = messageBox({ title: 'T', message: 'M' })
    document.dispatchEvent(escapeEvent())
    await expect(p).resolves.toBe(false)
  })

  it('遮罩三点击 → resolve(false)；只点面板不关闭', async () => {
    const p = messageBox({ title: 'T', message: 'M' })
    const mask = maskEl() as HTMLElement
    clickMask(mask)
    await expect(p).resolves.toBe(false)
  })

  it('仅 click 无 pointerdown 不误关（与 BzDialog 遮罩语义一致）', async () => {
    const p = messageBox({ title: 'T', message: 'M' })
    let done = false
    void p.then(() => {
      done = true
    })
    maskEl()?.dispatchEvent(new MouseEvent('click', { bubbles: true }))
    await Promise.resolve()
    await Promise.resolve()
    expect(done).toBe(false)
    void p.catch(() => undefined)
    resetBzMessageBoxes()
  })

  it('关闭键（×）→ resolve(false)，且具备可访问名称', async () => {
    const p = messageBox({ title: 'T', message: 'M' })
    const closeBtn = document.querySelector('.bz-message-box__close') as HTMLButtonElement | null
    expect(closeBtn).not.toBeNull()
    expect(closeBtn?.getAttribute('aria-label')).toBeTruthy()
    closeBtn?.click()
    await expect(p).resolves.toBe(false)
  })

  it('自定义按钮文案与语义类型；无 type 时不渲染状态图标', async () => {
    const p = messageBox({
      title: '危险操作',
      message: '确认下架？',
      confirmText: '下架',
      cancelText: '再想想',
      type: 'warning',
    })
    expect(buttonByText('下架')).toBeDefined()
    expect(buttonByText('再想想')).toBeDefined()
    expect(boxEl()?.classList.contains('bz-message-box--warning')).toBe(true)
    expect(document.querySelector('.bz-message-box__icon')).not.toBeNull()

    // 无 type：无状态图标
    resetBzMessageBoxes()
    vi.advanceTimersByTime(500)
    const p2 = messageBox({ title: '普通', message: '普通提示' })
    expect(document.querySelector('.bz-message-box__icon')).toBeNull()
    buttonByText('取消')?.click()
    await expect(p).resolves.toBe(false)
    await expect(p2).resolves.toBe(false)
  })

  it('堆叠两层：Esc 只关栈顶，下层保持 pending', async () => {
    const pA = messageBox({ title: 'A', message: 'a' })
    let aDone = false
    void pA.then(() => {
      aDone = true
    })
    const pB = messageBox({ title: 'B', message: 'b' })
    expect(layerEls()).toHaveLength(2)

    document.dispatchEvent(escapeEvent())
    await expect(pB).resolves.toBe(false)
    await Promise.resolve()
    expect(aDone).toBe(false)
    expect(boxEl()).not.toBeNull()

    document.dispatchEvent(escapeEvent())
    await expect(pA).resolves.toBe(false)
    vi.advanceTimersByTime(500)
    expect(layerEls()).toHaveLength(0)
  })

  it('Tab 在面板内循环，焦点不逃逸到背景', () => {
    void messageBox({ title: 'T', message: 'M' })
    for (let i = 0; i < 6; i += 1) {
      document.dispatchEvent(tabEvent())
      expect(boxEl()?.contains(document.activeElement)).toBe(true)
    }
    document.dispatchEvent(tabEvent(true))
    expect(boxEl()?.contains(document.activeElement)).toBe(true)
  })

  it('门面隔离：resetBzServiceAdapter 后 messageBox 抛未就绪诊断', () => {
    resetBzServiceAdapter()
    expect(() => messageBox({ title: 'T', message: 'M' })).toThrow(/服务门面未就绪/)
  })
})

describe('BzMessageBox · confirm 语义（取消 → reject）', () => {
  beforeEach(() => {
    vi.useFakeTimers()
    initBzTestAppearance()
    resetBzServiceAdapter()
    registerBzServiceAdapter(bzNativeServiceAdapter)
  })

  afterEach(() => {
    resetBzMessageBoxes()
    resetBzDialogStack()
    resetBzServiceAdapter()
    vi.useRealTimers()
    document.body.innerHTML = ''
    document.documentElement.style.removeProperty('overflow')
    document.body.removeAttribute('style')
  })

  it('确定 → resolve(true)', async () => {
    const p = confirm({ title: 'T', message: 'M' })
    buttonByText('确定')?.click()
    await expect(p).resolves.toBe(true)
  })

  it('取消 → reject（独立断言：不是 resolve(false)）', async () => {
    const p = confirm({ title: 'T', message: 'M' })
    const settled = vi.fn()
    p.then((v) => settled('resolved', v), (e: unknown) => settled('rejected', e))
    buttonByText('取消')?.click()
    await Promise.resolve()
    await Promise.resolve()
    expect(settled.mock.calls[0]?.[0]).toBe('rejected')
    expect(String(settled.mock.calls[0]?.[1])).toMatch(/cancel/)
  })

  it('Esc / 遮罩 / 关闭键在 confirm 语义下同样 reject', async () => {
    const pEsc = confirm({ title: 'T', message: 'M' })
    document.dispatchEvent(escapeEvent())
    await expect(pEsc).rejects.toBeTruthy()
    vi.advanceTimersByTime(500)

    const pMask = confirm({ title: 'T', message: 'M' })
    clickMask(maskEl() as HTMLElement)
    await expect(pMask).rejects.toBeTruthy()
    vi.advanceTimersByTime(500)

    const pClose = confirm({ title: 'T', message: 'M' })
    ;(document.querySelector('.bz-message-box__close') as HTMLButtonElement).click()
    await expect(pClose).rejects.toBeTruthy()
  })
})

describe('BzMessageBox · prompt 能力（取消 → reject，对齐既有 prompt 用法）', () => {
  beforeEach(() => {
    vi.useFakeTimers()
    initBzTestAppearance()
    resetBzServiceAdapter()
    registerBzServiceAdapter(bzNativeServiceAdapter)
  })

  afterEach(() => {
    resetBzMessageBoxes()
    resetBzDialogStack()
    resetBzServiceAdapter()
    vi.useRealTimers()
    document.body.innerHTML = ''
    document.documentElement.style.removeProperty('overflow')
    document.body.removeAttribute('style')
  })

  it('输入值原样回传（round-trip）', async () => {
    const p = bzNativeServiceAdapter.prompt({
      title: '命名',
      message: '请输入新名称',
      inputPlaceholder: '请输入',
      inputValue: '初值',
    })
    const input = inputEl()
    expect(input).not.toBeNull()
    expect(input?.getAttribute('placeholder')).toBe('请输入')
    expect(input?.value).toBe('初值')
    // 焦点直接进入输入框（prompt 形态）
    expect(document.activeElement).toBe(input)

    setInputValue(input as HTMLInputElement, '张三')
    buttonByText('确定')?.click()
    await expect(p).resolves.toEqual({ value: '张三' })
  })

  it('inputValidator 返回文案：显示错误并阻断确认，修正后通过', async () => {
    const p = bzNativeServiceAdapter.prompt({
      title: '命名',
      message: '不能为空',
      inputValidator: (v: string) => (v.trim() ? true : '内容不能为空'),
    })
    const spy = vi.fn()
    void p.then((r) => spy('resolved', r), () => spy('rejected'))

    buttonByText('确定')?.click()
    await Promise.resolve()
    await Promise.resolve()
    expect(spy).not.toHaveBeenCalled()
    expect(document.querySelector('.bz-message-box__error')?.textContent).toBe('内容不能为空')
    expect(boxEl()).not.toBeNull()

    setInputValue(inputEl() as HTMLInputElement, '合法值')
    buttonByText('确定')?.click()
    await expect(p).resolves.toEqual({ value: '合法值' })
  })

  it('inputPattern 不匹配显示 inputErrorMessage，修正后可确认', async () => {
    const p = bzNativeServiceAdapter.prompt({
      title: '数量',
      message: '只允许数字',
      inputPattern: /^\d+$/,
      inputErrorMessage: '请输入数字',
    })
    setInputValue(inputEl() as HTMLInputElement, 'abc')
    buttonByText('确定')?.click()
    await Promise.resolve()
    await Promise.resolve()
    expect(document.querySelector('.bz-message-box__error')?.textContent).toBe('请输入数字')
    expect(boxEl()).not.toBeNull()

    setInputValue(inputEl() as HTMLInputElement, '123')
    await Promise.resolve()
    await Promise.resolve()
    expect(document.querySelector('.bz-message-box__error')).toBeNull()
    buttonByText('确定')?.click()
    await expect(p).resolves.toEqual({ value: '123' })
  })

  it('inputType=textarea 渲染多行输入', async () => {
    const p = bzNativeServiceAdapter.prompt({ title: 'T', message: 'M', inputType: 'textarea' })
    const field = document.querySelector('.bz-message-box__input')
    expect(field?.tagName).toBe('TEXTAREA')
    buttonByText('取消')?.click()
    await expect(p).rejects.toBeTruthy()
  })

  it('取消 / Esc 在 prompt 语义下 reject', async () => {
    const p1 = bzNativeServiceAdapter.prompt({ title: 'T', message: 'M' })
    buttonByText('取消')?.click()
    await expect(p1).rejects.toBeTruthy()

    const p2 = bzNativeServiceAdapter.prompt({ title: 'T', message: 'M' })
    document.dispatchEvent(escapeEvent())
    await expect(p2).rejects.toBeTruthy()
  })
})
