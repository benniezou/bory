/**
 * BzDialog · EP-10-02B-00 §5 权威契约测试
 * Props / slots / ARIA / attrs / emits 时序 / 关闭路径 / beforeClose / 焦点 / DOM 结构
 */
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { defineComponent, h, nextTick, reactive, ref } from 'vue'
import { config, enableAutoUnmount, flushPromises, mount } from '@vue/test-utils'
import BzDialog from '../../src/components/Bz/BzDialog/BzDialog.vue'
import { resetBzDialogStack, getBzDialogStackSize } from '../../src/components/Bz/BzDialog/dialog-stack.ts'
import { getBzDiagnostics, resetBzDiagnosticLog } from '../../src/design-system/runtime/diagnostics.ts'
import { initBzTestAppearance, flushUi } from './bz-helpers'

config.global.stubs = { transition: false, 'transition-group': false }

enableAutoUnmount(afterEach)

function layer(): HTMLElement | null {
  return document.body.querySelector('.bz-dialog-layer')
}
function panel(): HTMLElement | null {
  return document.body.querySelector('.bz-dialog')
}
function mask(): HTMLElement | null {
  return document.body.querySelector('.bz-dialog-mask')
}
function closeButton(): HTMLButtonElement | null {
  return document.body.querySelector('.bz-dialog__close')
}

function dispatchEscape(extra: Partial<KeyboardEventInit> = {}): KeyboardEvent {
  const event = new KeyboardEvent('keydown', {
    key: 'Escape',
    bubbles: true,
    cancelable: true,
    ...extra,
  })
  document.body.dispatchEvent(event)
  return event
}

async function clickMask(): Promise<void> {
  const el = mask()!
  el.dispatchEvent(new Event('pointerdown', { bubbles: true }))
  el.dispatchEvent(new Event('pointerup', { bubbles: true }))
  el.dispatchEvent(new MouseEvent('click', { bubbles: true }))
  await flushUi()
}

async function closeByButton(): Promise<void> {
  closeButton()!.click()
  await flushUi()
}

async function waitClosed(wrapper: ReturnType<typeof mount>, count = 1): Promise<void> {
  await vi.waitFor(
    () => {
      expect(wrapper.emitted('closed')?.length ?? 0).toBeGreaterThanOrEqual(count)
    },
    { timeout: 1500, interval: 5 },
  )
  await flushUi()
}

async function settle(ms = 60): Promise<void> {
  await new Promise((resolve) => setTimeout(resolve, ms))
  await flushUi()
}

function mountDialog(options: Parameters<typeof mount>[1] = {}, props: Record<string, unknown> = {}) {
  const baseProps = { modelValue: true, ...props }
  return mount(BzDialog, {
    props: baseProps,
    slots: { default: '内容' },
    attachTo: document.body,
    ...options,
  })
}

beforeEach(() => {
  initBzTestAppearance()
  resetBzDialogStack()
  resetBzDiagnosticLog()
})

afterEach(() => {
  vi.restoreAllMocks()
  resetBzDialogStack()
  document.body.innerHTML = ''
})

describe('BzDialog §5 API · 渲染与结构', () => {
  it('打开后 Teleport 到 body，根为 .bz-root.bz-dialog-layer，面板 role/aria-modal/tabindex', async () => {
    const wrapper = mountDialog()
    await flushUi()
    const root = layer()!
    expect(root).not.toBeNull()
    expect(root.classList.contains('bz-root')).toBe(true)
    expect(root.parentElement).toBe(document.body)
    expect(root.querySelector('.bz-dialog-mask')).not.toBeNull()
    const p = panel()!
    expect(p.getAttribute('role')).toBe('dialog')
    expect(p.getAttribute('aria-modal')).toBe('true')
    expect(p.getAttribute('tabindex')).toBe('-1')
    expect(p.classList.contains('bz-dialog--md')).toBe(true)
    expect(p.querySelector('.bz-dialog__body')?.textContent).toBe('内容')
    wrapper.unmount()
  })

  it('modelValue=false 初始不渲染、不 emit open/closed', async () => {
    const wrapper = mountDialog({}, { modelValue: false })
    await flushUi()
    expect(layer()).toBeNull()
    expect(wrapper.emitted('open')).toBeUndefined()
    expect(wrapper.emitted('closed')).toBeUndefined()
    wrapper.unmount()
  })

  it('size 默认 md；sm/md/lg 切换类名；不接受 width/height 等旧 props', async () => {
    const wrapper = mountDialog({}, { title: 'T' })
    await flushUi()
    expect(panel()!.classList.contains('bz-dialog--md')).toBe(true)
    await wrapper.setProps({ size: 'sm' })
    expect(panel()!.classList.contains('bz-dialog--sm')).toBe(true)
    await wrapper.setProps({ size: 'lg' })
    expect(panel()!.classList.contains('bz-dialog--lg')).toBe(true)
    wrapper.unmount()
  })

  it('title 渲染在唯一 id 的 .bz-dialog__title，面板 aria-labelledby 指向它', async () => {
    const wrapper = mountDialog({}, { title: '确认' })
    await flushUi()
    const title = document.body.querySelector('.bz-dialog__title') as HTMLElement
    expect(title.textContent).toBe('确认')
    expect(title.id).toBeTruthy()
    expect(panel()!.getAttribute('aria-labelledby')).toBe(title.id)
    wrapper.unmount()
  })

  it('header slot 替换默认标题文本，仍保留标题容器与 aria-labelledby 目标', async () => {
    const wrapper = mountDialog(
      { slots: { header: '<span class="custom-header">自定义</span>', default: '内容' } },
      { title: '原标题' },
    )
    await flushUi()
    const title = document.body.querySelector('.bz-dialog__title') as HTMLElement
    expect(title.querySelector('.custom-header')?.textContent).toBe('自定义')
    expect(title.textContent).not.toContain('原标题')
    expect(panel()!.getAttribute('aria-labelledby')).toBe(title.id)
    wrapper.unmount()
  })

  it('无 title 且无 header slot：不渲染标题容器，无 aria-labelledby；可通过 aria-label 提供可访问名', async () => {
    const warn = vi.spyOn(console, 'warn').mockImplementation(() => {})
    const wrapper = mountDialog({ attrs: { 'aria-label': '无标题对话框' } })
    await flushUi()
    expect(document.body.querySelector('.bz-dialog__title')).toBeNull()
    expect(panel()!.hasAttribute('aria-labelledby')).toBe(false)
    expect(panel()!.getAttribute('aria-label')).toBe('无标题对话框')
    expect(warn).not.toHaveBeenCalled()
    wrapper.unmount()
  })

  it('无 title / header slot / aria-label / aria-labelledby：DEV 仅 warning 一次且不抛错', async () => {
    const warn = vi.spyOn(console, 'warn').mockImplementation(() => {})
    const wrapper = mountDialog()
    await flushUi()
    expect(warn).toHaveBeenCalledTimes(1)
    expect(String(warn.mock.calls[0][0])).toContain('BzDialog')
    expect(panel()).not.toBeNull()
    wrapper.unmount()
  })

  it('消费者 aria-labelledby / aria-describedby / data-* 转发到面板；title 存在时以内部标题 id 为准', async () => {
    const wrapper = mountDialog(
      { attrs: { 'aria-describedby': 'desc-id', 'data-test': 'panel', role: 'alert', 'aria-modal': 'false', tabindex: '0' } },
      { title: '标题' },
    )
    await flushUi()
    const p = panel()!
    expect(p.getAttribute('aria-describedby')).toBe('desc-id')
    expect(p.getAttribute('data-test')).toBe('panel')
    expect(p.getAttribute('role')).toBe('dialog')
    expect(p.getAttribute('aria-modal')).toBe('true')
    expect(p.getAttribute('tabindex')).toBe('-1')
    expect(p.getAttribute('aria-labelledby')).toBe(document.body.querySelector('.bz-dialog__title')!.id)
    wrapper.unmount()
  })

  it('无 title 时消费者 aria-labelledby 转发到面板；层级根节点使用外观属性', async () => {
    const host = document.createElement('div')
    host.setAttribute('data-bz-density', 'compact')
    host.setAttribute('data-bz-theme', 'light')
    document.body.appendChild(host)
    const trigger = document.createElement('button')
    host.appendChild(trigger)
    trigger.focus()
    const wrapper = mountDialog({ attrs: { 'aria-labelledby': 'external-label' } })
    await flushUi()
    expect(panel()!.getAttribute('aria-labelledby')).toBe('external-label')
    expect(layer()!.getAttribute('data-bz-density')).toBe('compact')
    expect(layer()!.getAttribute('data-bz-theme')).toBe('light')
    wrapper.unmount()
  })

  it('showClose=true 默认渲染关闭按钮 type=button / aria-label / 内联 SVG aria-hidden；false 不渲染', async () => {
    const wrapper = mountDialog({}, { title: 'T' })
    await flushUi()
    const btn = closeButton()!
    expect(btn.getAttribute('type')).toBe('button')
    expect(btn.getAttribute('aria-label')).toBe('关闭对话框')
    const svg = btn.querySelector('svg')!
    expect(svg.getAttribute('aria-hidden')).toBe('true')
    expect(btn.textContent?.trim()).toBe('')
    await wrapper.setProps({ showClose: false })
    expect(closeButton()).toBeNull()
    // 无 title 无 header 且 showClose=false 时不渲染 header 容器
    await wrapper.setProps({ title: undefined })
    expect(document.body.querySelector('.bz-dialog__header')).toBeNull()
    // showClose=true 时即使无标题也渲染 header 承载关闭按钮
    await wrapper.setProps({ showClose: true })
    expect(document.body.querySelector('.bz-dialog__header')).not.toBeNull()
    wrapper.unmount()
  })

  it('footer 仅在提供 slot 时渲染，不内置任何按钮', async () => {
    const wrapper = mountDialog({ slots: { default: '内容' } }, { title: 'T' })
    await flushUi()
    expect(document.body.querySelector('.bz-dialog__footer')).toBeNull()
    expect(document.body.querySelectorAll('.bz-dialog button')).toHaveLength(1)
    await wrapper.setProps({})
    // 重新挂载带 footer slot 的实例
    wrapper.unmount()
    const withFooter = mount(BzDialog, {
      props: { modelValue: true, title: 'T' },
      slots: { default: '内容', footer: '<button class="consumer-btn">确定</button>' },
      attachTo: document.body,
    })
    await flushUi()
    const footer = document.body.querySelector('.bz-dialog__footer')!
    expect(footer).not.toBeNull()
    expect(footer.querySelector('.consumer-btn')?.textContent).toBe('确定')
    withFooter.unmount()
  })
})

describe('BzDialog §5 API · 打开/关闭 emit 时序', () => {
  it('打开顺序：DOM 挂载 + 焦点初始化完成后再 emit open，仅一次', async () => {
    const events: string[] = []
    const wrapper = mountDialog({
      props: {
        modelValue: true,
        title: 'T',
        onOpen: () => {
          events.push('open')
          expect(layer()).not.toBeNull()
          expect(document.activeElement).toBe(panel())
        },
      },
    })
    await flushUi()
    expect(events).toEqual(['open'])
    expect(wrapper.emitted('open')).toHaveLength(1)
    wrapper.unmount()
  })

  it('关闭按钮：emit update:modelValue(false) 后 emit close("close-button")，焦点不跳变', async () => {
    const wrapper = mountDialog({}, { title: 'T' })
    await flushUi()
    const btn = closeButton()!
    const beforeActive = document.activeElement
    btn.click()
    await nextTick()
    expect(wrapper.emitted('update:modelValue')?.[0]).toEqual([false])
    expect(wrapper.emitted('close')?.[0]).toEqual(['close-button'])
    // 受控组件：父级未更新前保持打开且不隐藏
    expect(layer()).not.toBeNull()
    expect(panel()).not.toBeNull()
    expect(document.activeElement).toBe(beforeActive)
    wrapper.unmount()
  })

  it('beforeClose 为 async pending：重复点击/ESC/遮罩均忽略，不改变外观且不重复调用', async () => {
    const resolvers: Array<(value: boolean | void) => void> = []
    const beforeClose = vi.fn(
      () =>
        new Promise<boolean | void>((resolve) => {
          resolvers.push(resolve)
        }),
    )
    const wrapper = mountDialog({ props: { modelValue: true, title: 'T' } })
    await flushUi()
    // 用新实例验证 beforeClose（props 需在挂载时传入）
    wrapper.unmount()
    const wrapper2 = mountDialog({ props: { modelValue: true, title: 'T', beforeClose } })
    await flushUi()
    await closeByButton()
    expect(beforeClose).toHaveBeenCalledTimes(1)
    expect(beforeClose.mock.calls[0]).toEqual(['close-button'])
    expect(wrapper2.emitted('update:modelValue')).toBeUndefined()
    expect(layer()).not.toBeNull()

    const btn = closeButton()!
    btn.click()
    btn.click()
    dispatchEscape()
    await clickMask()
    expect(beforeClose).toHaveBeenCalledTimes(1)
    expect(wrapper2.emitted('update:modelValue')).toBeUndefined()
    expect(wrapper2.emitted('close')).toBeUndefined()

    resolvers[0](true)
    await flushUi()
    expect(wrapper2.emitted('update:modelValue')?.[0]).toEqual([false])
    expect(wrapper2.emitted('close')?.[0]).toEqual(['close-button'])
    wrapper2.unmount()
  })

  it('beforeClose 返回 false / resolve false / reject / throw：取消关闭且保持打开，错误仅上报一次', async () => {
    const diagnostic = vi.spyOn(console, 'error').mockImplementation(() => {})
    const syncFalse = mountDialog({ props: { modelValue: true, title: 'T', beforeClose: () => false } })
    await flushUi()
    await closeByButton()
    expect(syncFalse.emitted('update:modelValue')).toBeUndefined()
    expect(syncFalse.emitted('close')).toBeUndefined()
    expect(layer()).not.toBeNull()
    syncFalse.unmount()

    const asyncFalse = mountDialog({ props: { modelValue: true, title: 'T', beforeClose: () => Promise.resolve(false) } })
    await flushUi()
    await closeByButton()
    await flushPromises()
    expect(asyncFalse.emitted('update:modelValue')).toBeUndefined()
    expect(layer()).not.toBeNull()
    asyncFalse.unmount()

    const throwing = mountDialog({
      props: {
        modelValue: true,
        title: 'T',
        beforeClose: () => {
          throw new Error('boom')
        },
      },
    })
    await flushUi()
    await closeByButton()
    expect(throwing.emitted('update:modelValue')).toBeUndefined()
    expect(throwing.emitted('close')).toBeUndefined()
    expect(layer()).not.toBeNull()
    const rejectCalls = diagnostic.mock.calls.filter((call) => String(call[0]).includes('beforeClose'))
    expect(rejectCalls.length).toBe(1)
    throwing.unmount()

    const rejecting = mountDialog({
      props: { modelValue: true, title: 'T', beforeClose: () => Promise.reject(new Error('nope')) },
    })
    await flushUi()
    await closeByButton()
    await flushPromises()
    expect(rejecting.emitted('update:modelValue')).toBeUndefined()
    expect(rejecting.emitted('close')).toBeUndefined()
    expect(layer()).not.toBeNull()
    const rejectCalls2 = diagnostic.mock.calls.filter((call) => String(call[0]).includes('beforeClose'))
    expect(rejectCalls2.length).toBe(1)
    rejecting.unmount()
  })

  it('beforeClose 同步/异步 resolve undefined 或 true 均允许关闭', async () => {
    const syncUndef = mountDialog({
      props: {
        modelValue: true,
        title: 'T',
        beforeClose: () => {
          return undefined
        },
      },
    })
    await flushUi()
    await closeByButton()
    expect(syncUndef.emitted('update:modelValue')?.[0]).toEqual([false])
    expect(syncUndef.emitted('close')?.[0]).toEqual(['close-button'])
    syncUndef.unmount()

    const asyncUndef = mountDialog({
      props: { modelValue: true, title: 'T', beforeClose: async () => undefined },
    })
    await flushUi()
    await closeByButton()
    await flushPromises()
    expect(asyncUndef.emitted('update:modelValue')?.[0]).toEqual([false])
    expect(asyncUndef.emitted('close')?.[0]).toEqual(['close-button'])
    asyncUndef.unmount()
  })

  it('外部 prop true→false：不调用 beforeClose，emit close("programmatic")，不 emit update', async () => {
    const beforeClose = vi.fn(() => false)
    const wrapper = mountDialog({ props: { modelValue: true, title: 'T', beforeClose } })
    await flushUi()
    await wrapper.setProps({ modelValue: false })
    await flushUi()
    expect(beforeClose).not.toHaveBeenCalled()
    expect(wrapper.emitted('update:modelValue')).toBeUndefined()
    expect(wrapper.emitted('close')?.[0]).toEqual(['programmatic'])
    wrapper.unmount()
  })

  it('受控关闭完整链路：关闭按钮 emit update → 父级置 false → leave/cleanup → closed 且焦点恢复在 closed 之前', async () => {
    const log: string[] = []
    const trigger = document.createElement('button')
    trigger.textContent = '打开'
    document.body.appendChild(trigger)
    trigger.focus()
    expect(document.activeElement).toBe(trigger)

    const Parent = defineComponent({
      setup() {
        const open = ref(true)
        return () =>
          h(BzDialog, {
            modelValue: open.value,
            title: 'T',
            'onUpdate:modelValue': (v: boolean) => {
              log.push(`update:${v}`)
              open.value = v
            },
            onClose: (reason: string) => {
              log.push(`close:${reason}`)
            },
            onClosed: () => {
              log.push(`closed:active=${document.activeElement === trigger}`)
            },
            onOpen: () => log.push('open'),
          }, { default: () => '内容' })
      },
    })
    const wrapper = mount(Parent, { attachTo: document.body })
    await flushUi()
    expect(log).toEqual(['open'])
    const p = panel()!
    expect(document.activeElement).toBe(p)

    closeButton()!.click()
    await flushUi()
    // 父级同步收到 update，但 DOM 需要等待 Vue 更新/Transition 完成
    await vi.waitFor(
      () => expect(log.some((entry) => entry.startsWith('closed:'))).toBe(true),
      { timeout: 1500, interval: 5 },
    )
    await flushUi()
    expect(log[0]).toBe('open')
    expect(log).toContain('update:false')
    expect(log).toContain('close:close-button')
    const closedEntry = log.find((entry) => entry.startsWith('closed:'))
    expect(closedEntry).toBe('closed:active=true')
    expect(document.activeElement).toBe(trigger)
    expect(getBzDialogStackSize()).toBe(0)
    expect(wrapper.emitted('close')).toBeUndefined()
    wrapper.unmount()
  })

  it('外部快速 false→true：取消旧 leave 回调，不产生陈旧 closed，新周期重新 emit open', async () => {
    const log: string[] = []
    const Parent = defineComponent({
      setup() {
        const open = ref(true)
        return {
          open,
          log,
        }
      },
      render() {
        return h(BzDialog, {
          modelValue: this.open,
          title: 'T',
          onClose: (reason: string) => this.log.push(`close:${reason}`),
          onClosed: () => this.log.push('closed'),
          onOpen: () => this.log.push('open'),
        }, { default: () => '内容' })
      },
    })
    const wrapper = mount(Parent, { attachTo: document.body })
    await flushUi()
    expect(log).toEqual(['open'])
    ;(wrapper.vm as unknown as { open: boolean }).open = false
    await nextTick()
    // 立即重新打开（旧 leave 尚未完成）
    ;(wrapper.vm as unknown as { open: boolean }).open = true
    await flushUi()
    await settle()
    expect(log.filter((entry) => entry === 'closed')).toHaveLength(0)
    expect(log.filter((entry) => entry === 'open')).toHaveLength(2)
    expect(layer()).not.toBeNull()
    wrapper.unmount()
  })

  it('外部 prop false 允许取消 pending beforeClose，之后 Promise 结算不再 emit update/close', async () => {
    let resolveFn!: (value: boolean | void) => void
    const beforeClose = vi.fn(
      () =>
        new Promise<boolean | void>((resolve) => {
          resolveFn = resolve
        }),
    )
    const wrapper = mountDialog({ props: { modelValue: true, title: 'T', beforeClose } })
    await flushUi()
    await closeByButton()
    expect(beforeClose).toHaveBeenCalledTimes(1)
    await wrapper.setProps({ modelValue: false })
    await flushUi()
    await waitClosed(wrapper)
    expect(wrapper.emitted('update:modelValue')).toBeUndefined()
    expect(wrapper.emitted('close')?.map((call) => call[0])).toEqual(['programmatic'])
    expect(wrapper.emitted('closed')).toBeDefined()
    resolveFn(true)
    await flushPromises()
    expect(wrapper.emitted('update:modelValue')).toBeUndefined()
    expect(wrapper.emitted('close')).toHaveLength(1)
    wrapper.unmount()
  })

  it('关闭后再打开产生新的 open 周期，open / closed 各一次', async () => {
    const wrapper = mountDialog({ props: { modelValue: true, title: 'T' } })
    await flushUi()
    expect(wrapper.emitted('open')).toHaveLength(1)
    await wrapper.setProps({ modelValue: false })
    await flushUi()
    await waitClosed(wrapper, 1)
    expect(wrapper.emitted('closed')).toHaveLength(1)
    await wrapper.setProps({ modelValue: true })
    await flushUi()
    expect(wrapper.emitted('open')).toHaveLength(2)
    await wrapper.setProps({ modelValue: false })
    await flushUi()
    await waitClosed(wrapper, 2)
    expect(wrapper.emitted('closed')).toHaveLength(2)
    wrapper.unmount()
  })
})

describe('BzDialog §5 API · 关闭路径', () => {
  it('closeOnEsc=false：ESC 被吞掉但不触发 beforeClose / close', async () => {
    const beforeClose = vi.fn(() => true)
    const wrapper = mountDialog({ props: { modelValue: true, title: 'T', closeOnEsc: false, beforeClose } })
    await flushUi()
    const event = dispatchEscape()
    await flushUi()
    expect(event.defaultPrevented).toBe(true)
    expect(beforeClose).not.toHaveBeenCalled()
    expect(wrapper.emitted('update:modelValue')).toBeUndefined()
    expect(layer()).not.toBeNull()
    wrapper.unmount()
  })

  it('ESC：栈顶触发 escape reason，preventDefault，输入法合成态 / keyCode 229 不处理', async () => {
    const wrapper = mountDialog({ props: { modelValue: true, title: 'T' } })
    await flushUi()
    const imeEvent = dispatchEscape({ isComposing: true })
    expect(imeEvent.defaultPrevented).toBe(false)
    await flushUi()
    expect(wrapper.emitted('update:modelValue')).toBeUndefined()

    const key229 = new KeyboardEvent('keydown', { key: 'Escape', bubbles: true, cancelable: true })
    Object.defineProperty(key229, 'keyCode', { value: 229 })
    document.body.dispatchEvent(key229)
    await flushUi()
    expect(key229.defaultPrevented).toBe(false)
    expect(wrapper.emitted('update:modelValue')).toBeUndefined()

    const escape = dispatchEscape()
    await flushUi()
    expect(escape.defaultPrevented).toBe(true)
    expect(wrapper.emitted('update:modelValue')?.[0]).toEqual([false])
    expect(wrapper.emitted('close')?.[0]).toEqual(['escape'])
    wrapper.unmount()
  })

  it('ESC 仅栈顶响应：非栈顶 closeOnEsc=false 时顶层仍正常关闭', async () => {
    const outer = mount(BzDialog, {
      props: { modelValue: true, title: '外层', closeOnEsc: false },
      slots: { default: '外层内容' },
      attachTo: document.body,
    })
    const inner = mount(BzDialog, {
      props: { modelValue: true, title: '内层' },
      slots: { default: '内层内容' },
      attachTo: document.body,
    })
    await flushUi()
    dispatchEscape()
    await flushUi()
    expect(outer.emitted('update:modelValue')).toBeUndefined()
    expect(inner.emitted('update:modelValue')?.[0]).toEqual([false])
    expect(inner.emitted('close')?.[0]).toEqual(['escape'])
    outer.unmount()
    inner.unmount()
  })

  it('mask：pointerdown/pointerup/click 均在 mask 才触发 mask 关闭', async () => {
    const wrapper = mountDialog({ props: { modelValue: true, title: 'T' } })
    await flushUi()
    await clickMask()
    expect(wrapper.emitted('update:modelValue')?.[0]).toEqual([false])
    expect(wrapper.emitted('close')?.[0]).toEqual(['mask'])
    wrapper.unmount()
  })

  it('mask：仅 click 无 pointerdown 不关闭（避免键盘/合成点击误关）', async () => {
    const wrapper = mountDialog({ props: { modelValue: true, title: 'T' } })
    await flushUi()
    mask()!.dispatchEvent(new MouseEvent('click', { bubbles: true }))
    await flushUi()
    expect(wrapper.emitted('update:modelValue')).toBeUndefined()
    wrapper.unmount()
  })

  it('mask：从 mask 按下拖到面板/外部释放不关闭', async () => {
    const wrapper = mountDialog({ props: { modelValue: true, title: 'T' } })
    await flushUi()
    const m = mask()!
    m.dispatchEvent(new Event('pointerdown', { bubbles: true }))
    panel()!.dispatchEvent(new Event('pointerup', { bubbles: true }))
    m.dispatchEvent(new MouseEvent('click', { bubbles: true }))
    await flushUi()
    expect(wrapper.emitted('update:modelValue')).toBeUndefined()

    // click 目标为面板（冒泡到 mask）同样不触发
    m.dispatchEvent(new Event('pointerdown', { bubbles: true }))
    m.dispatchEvent(new Event('pointerup', { bubbles: true }))
    panel()!.dispatchEvent(new MouseEvent('click', { bubbles: true }))
    await flushUi()
    expect(wrapper.emitted('update:modelValue')).toBeUndefined()
    wrapper.unmount()
  })

  it('closeOnMask=false：点击 mask 不触发关闭与 beforeClose', async () => {
    const beforeClose = vi.fn(() => true)
    const wrapper = mountDialog({ props: { modelValue: true, title: 'T', closeOnMask: false, beforeClose } })
    await flushUi()
    await clickMask()
    expect(beforeClose).not.toHaveBeenCalled()
    expect(wrapper.emitted('update:modelValue')).toBeUndefined()
    wrapper.unmount()
  })

  it('mask 不可聚焦：无 tabindex / role=button', async () => {
    const wrapper = mountDialog({ props: { modelValue: true, title: 'T' } })
    await flushUi()
    const m = mask()!
    expect(m.hasAttribute('tabindex')).toBe(false)
    expect(m.getAttribute('role')).toBeNull()
    wrapper.unmount()
  })

  it('closeOnMask / closeOnEsc / showClose 动态更新生效', async () => {
    const wrapper = mountDialog({ props: { modelValue: true, title: 'T' } })
    await flushUi()
    await wrapper.setProps({ closeOnMask: false, closeOnEsc: false, showClose: false })
    await flushUi()
    expect(closeButton()).toBeNull()
    await clickMask()
    dispatchEscape()
    await flushUi()
    expect(wrapper.emitted('update:modelValue')).toBeUndefined()

    await wrapper.setProps({ closeOnMask: true, closeOnEsc: true, showClose: true })
    await flushUi()
    dispatchEscape()
    await flushUi()
    expect(wrapper.emitted('update:modelValue')?.[0]).toEqual([false])
    wrapper.unmount()
  })
})

describe('BzDialog §5 API · 焦点与 destroyOnClose', () => {
  it('打开首焦：存在 [autofocus] 时聚焦首个可聚焦 autofocus 元素', async () => {
    const wrapper = mount(BzDialog, {
      props: { modelValue: true, title: 'T' },
      slots: {
        default: () => [
          h('button', { class: 'other' }, '其他'),
          h('input', { autofocus: true, class: 'auto-input' }),
        ],
      },
      attachTo: document.body,
    })
    await flushUi()
    expect(document.activeElement).toBe(document.body.querySelector('.auto-input'))
    wrapper.unmount()
  })

  it('打开首焦：无 [autofocus] 时聚焦面板自身，不默认聚焦关闭按钮', async () => {
    const wrapper = mount(BzDialog, {
      props: { modelValue: true, title: 'T' },
      slots: { default: () => h('button', { class: 'danger' }, '危险操作') },
      attachTo: document.body,
    })
    await flushUi()
    expect(document.activeElement).toBe(panel())
    expect(document.activeElement).not.toBe(closeButton())
    expect(document.activeElement).not.toBe(document.body.querySelector('.danger'))
    wrapper.unmount()
  })

  it('打开的 [autofocus] 不可聚焦（disabled / tabindex=-1 / hidden）时回退面板', async () => {
    const wrapper = mount(BzDialog, {
      props: { modelValue: true, title: 'T' },
      slots: {
        default: () => [
          h('input', { autofocus: true, disabled: true, class: 'disabled-auto' }),
          h('input', { autofocus: true, tabindex: -1, class: 'neg-auto' }),
          h('span', { autofocus: true, hidden: true, class: 'hidden-auto' }),
        ],
      },
      attachTo: document.body,
    })
    await flushUi()
    expect(document.activeElement).toBe(panel())
    wrapper.unmount()
  })

  it('destroyOnClose=false（默认）：关闭后层保留在 DOM 并隐藏，重新打开复用', async () => {
    const wrapper = mountDialog({}, { title: 'T' })
    await flushUi()
    const firstLayer = layer()!
    const firstPanel = panel()!
    await wrapper.setProps({ modelValue: false })
    await flushUi()
    await waitClosed(wrapper, 1)
    expect(layer()).not.toBeNull()
    expect((layer() as HTMLElement).style.display).toBe('none')
    expect(wrapper.emitted('closed')).toHaveLength(1)

    await wrapper.setProps({ modelValue: true })
    await flushUi()
    expect(layer()).toBe(firstLayer)
    expect(panel()).toBe(firstPanel)
    expect(layer()!.style.display).not.toBe('none')
    wrapper.unmount()
  })

  it('destroyOnClose=true：关闭后层从 DOM 移除；重新打开重新挂载', async () => {
    const wrapper = mountDialog({}, { title: 'T', destroyOnClose: true })
    await flushUi()
    const firstLayer = layer()!
    await wrapper.setProps({ modelValue: false })
    await flushUi()
    await waitClosed(wrapper, 1)
    expect(layer()).toBeNull()
    expect(wrapper.emitted('closed')).toHaveLength(1)

    await wrapper.setProps({ modelValue: true })
    await flushUi()
    expect(layer()).not.toBeNull()
    expect(layer()).not.toBe(firstLayer)
    wrapper.unmount()
  })

  it('关闭时恢复打开前焦点；触发元素已移除/不可聚焦时不抛错', async () => {
    const trigger = document.createElement('button')
    document.body.appendChild(trigger)
    trigger.focus()
    const wrapper = mountDialog({ props: { modelValue: true, title: 'T' } })
    await flushUi()
    expect(document.activeElement).toBe(panel())
    await wrapper.setProps({ modelValue: false })
    await flushUi()
    await waitClosed(wrapper, 1)
    expect(document.activeElement).toBe(trigger)

    trigger.remove()
    await wrapper.setProps({ modelValue: true })
    await flushUi()
    expect(() => wrapper.setProps({ modelValue: false })).not.toThrow()
    await flushUi()
    await waitClosed(wrapper, 2)
    expect(wrapper.emitted('closed')).toHaveLength(2)
    wrapper.unmount()
  })
})

describe('BzDialog §5 API · 诊断与 z-index 令牌', () => {
  it('层 z-index 使用 calc(var(--bz-comp-overlay-z) + var(--bz-comp-overlay-z-step) * order)', async () => {
    const wrapper = mountDialog({}, { title: 'T' })
    await flushUi()
    expect(layer()!.style.zIndex).toContain('var(--bz-comp-overlay-z)')
    expect(layer()!.style.zIndex).toContain('var(--bz-comp-overlay-z-step)')
    expect(layer()!.getAttribute('data-bz-dialog-order')).toBe('0')
    expect(layer()!.getAttribute('data-bz-dialog-depth')).toBe('0')
    wrapper.unmount()
  })

  it('密度未初始化时打开会触发 missing-density 诊断，不静默', async () => {
    delete document.documentElement.dataset.bzDensity
    delete document.documentElement.dataset.bzTheme
    resetBzDiagnosticLog()
    const spy = vi.spyOn(console, 'error').mockImplementation(() => {})
    const wrapper = mountDialog({}, { title: 'T' })
    await flushUi()
    expect(getBzDiagnostics({ host: layer() }).map((d) => d.code)).toContain('missing-density')
    expect(spy.mock.calls.some((call) => String(call[0]).includes('密度未初始化'))).toBe(true)
    wrapper.unmount()
  })
})
