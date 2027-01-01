/**
 * BzDrawer · 契约测试（受控开关 / 四方向 / size 尺寸轴 / beforeClose / close reason /
 * 焦点陷阱与还原 / Esc / 遮罩 / 滚动锁 / 层级栈 / slot / destroy-on-close）
 * 浮层基础设施复用 BzDialog 的 dialog-stack / focus-trap / scroll-lock，本文件同时验证联动。
 */
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { defineComponent, h, nextTick, ref } from 'vue'
import { config, enableAutoUnmount, flushPromises, mount } from '@vue/test-utils'
import BzDrawer from '../../src/components/Bz/BzDrawer/BzDrawer.vue'
import BzDialog from '../../src/components/Bz/BzDialog/BzDialog.vue'
import {
  getBzDialogStackSize,
  resetBzDialogStack,
} from '../../src/components/Bz/BzDialog/dialog-stack.ts'
import { scrollLock } from '../../src/components/Bz/BzDialog/scroll-lock.ts'
import { getFocusableElements } from '../../src/components/Bz/BzDialog/focus-trap.ts'
import { resetBzDiagnosticLog } from '../../src/design-system/runtime/diagnostics.ts'
import { initBzTestAppearance, flushUi } from './bz-helpers'

config.global.stubs = { transition: false, 'transition-group': false }

enableAutoUnmount(afterEach)

function layer(): HTMLElement | null {
  return document.body.querySelector('.bz-drawer-layer')
}
function panel(): HTMLElement | null {
  return document.body.querySelector('.bz-drawer')
}
function mask(): HTMLElement | null {
  return document.body.querySelector('.bz-drawer-mask')
}
function closeButton(): HTMLButtonElement | null {
  return document.body.querySelector('.bz-drawer__close')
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

function mountDrawer(
  options: { slots?: Record<string, unknown>; attrs?: Record<string, unknown> } = {},
  props: Record<string, unknown> = {},
) {
  return mount(BzDrawer, {
    props: { modelValue: true, ...props },
    slots: { default: '<button id="drawer-ok" type="button">内容</button>', ...options.slots },
    attrs: options.attrs,
    attachTo: document.body,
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

describe('BzDrawer · 受控开关与结构', () => {
  it('modelValue=false 初始不渲染、不 emit open/closed', async () => {
    const wrapper = mountDrawer({}, { modelValue: false })
    await flushUi()
    expect(layer()).toBeNull()
    expect(wrapper.emitted('open')).toBeUndefined()
    expect(wrapper.emitted('closed')).toBeUndefined()
    wrapper.unmount()
  })

  it('打开后 Teleport 到 body：根 .bz-root.bz-drawer-layer，面板 role/aria-modal/tabindex，emit open', async () => {
    const wrapper = mountDrawer({}, { title: '详情' })
    await flushUi()
    const root = layer()!
    expect(root).not.toBeNull()
    expect(root.classList.contains('bz-root')).toBe(true)
    expect(root.parentElement).toBe(document.body)
    const p = panel()!
    expect(p.getAttribute('role')).toBe('dialog')
    expect(p.getAttribute('aria-modal')).toBe('true')
    expect(p.getAttribute('tabindex')).toBe('-1')
    expect(wrapper.emitted('open')).toHaveLength(1)
    wrapper.unmount()
  })

  it('外部置 false：emit close("programmatic") 与 closed；非 destroyOnClose 时保留节点并隐藏', async () => {
    const wrapper = mountDrawer()
    await flushUi()
    await wrapper.setProps({ modelValue: false })
    await waitClosed(wrapper)
    expect(wrapper.emitted('close')?.[0]).toEqual(['programmatic'])
    expect(layer()).not.toBeNull()
    expect(layer()!.style.display).toBe('none')
    wrapper.unmount()
  })

  it('destroy-on-close：关闭后层级节点从 DOM 移除', async () => {
    const wrapper = mountDrawer({}, { destroyOnClose: true })
    await flushUi()
    await wrapper.setProps({ modelValue: false })
    await waitClosed(wrapper)
    expect(layer()).toBeNull()
    wrapper.unmount()
  })

  it('重新打开：受控 false→true 再次渲染并再次 emit open', async () => {
    const wrapper = mountDrawer({}, { destroyOnClose: true })
    await flushUi()
    await wrapper.setProps({ modelValue: false })
    await waitClosed(wrapper)
    await wrapper.setProps({ modelValue: true })
    await flushUi()
    expect(layer()).not.toBeNull()
    expect(wrapper.emitted('open')).toHaveLength(2)
    wrapper.unmount()
  })
})

describe('BzDrawer · 四方向（尺寸轴落位）', () => {
  it('direction 默认 rtl；ltr/ttb/bttb 切换方向类名', async () => {
    const wrapper = mountDrawer({}, { size: '640px' })
    await flushUi()
    expect(panel()!.classList.contains('bz-drawer--rtl')).toBe(true)
    await wrapper.setProps({ direction: 'ltr' })
    expect(panel()!.classList.contains('bz-drawer--ltr')).toBe(true)
    await wrapper.setProps({ direction: 'ttb' })
    expect(panel()!.classList.contains('bz-drawer--ttb')).toBe(true)
    await wrapper.setProps({ direction: 'bttb' })
    expect(panel()!.classList.contains('bz-drawer--bttb')).toBe(true)
    wrapper.unmount()
  })

  it('size 形态：px 字符串 / 百分比 / 数字（视为 px）分别映射到 width 或 height', async () => {
    const wrapper = mountDrawer({}, { size: '640px' })
    await flushUi()
    expect(panel()!.style.width).toBe('640px')
    await wrapper.setProps({ size: '72%' })
    expect(panel()!.style.width).toBe('72%')
    await wrapper.setProps({ size: 600 })
    expect(panel()!.style.width).toBe('600px')
    await wrapper.setProps({ direction: 'ttb', size: '30%' })
    expect(panel()!.style.height).toBe('30%')
    expect(panel()!.style.width).toBe('')
    wrapper.unmount()
  })

  it('未传 size：不写内联尺寸，由 --bz-comp-drawer-size-default 令牌兜底', async () => {
    const wrapper = mountDrawer()
    await flushUi()
    expect(panel()!.style.width).toBe('')
    wrapper.unmount()
  })

  it('class / data-* attrs 合入面板；style 轴由组件持有', async () => {
    const wrapper = mountDrawer({ attrs: { class: 'my-drawer', 'data-test': 'x' } }, { size: '820px' })
    await flushUi()
    const p = panel()!
    expect(p.classList.contains('my-drawer')).toBe(true)
    expect(p.getAttribute('data-test')).toBe('x')
    expect(p.style.width).toBe('820px')
    wrapper.unmount()
  })
})

describe('BzDrawer · 关闭路径与 reason', () => {
  it('关闭按钮：emit update:modelValue(false) 与 close("close-button")', async () => {
    const wrapper = mountDrawer({}, { title: 'T' })
    await flushUi()
    await closeByButton()
    expect(wrapper.emitted('update:modelValue')?.[0]).toEqual([false])
    expect(wrapper.emitted('close')?.[0]).toEqual(['close-button'])
    wrapper.unmount()
  })

  it('遮罩点击：close("mask")；pointerdown 不在遮罩（面板内按下）不关闭', async () => {
    const wrapper = mountDrawer({}, { title: 'T' })
    await flushUi()
    const p = panel()!
    p.dispatchEvent(new Event('pointerdown', { bubbles: true }))
    mask()!.dispatchEvent(new MouseEvent('click', { bubbles: true }))
    await flushUi()
    expect(wrapper.emitted('close')).toBeUndefined()
    await clickMask()
    expect(wrapper.emitted('close')?.[0]).toEqual(['mask'])
    wrapper.unmount()
  })

  it('closeOnMask=false：遮罩点击不关闭', async () => {
    const wrapper = mountDrawer({}, { title: 'T', closeOnMask: false })
    await flushUi()
    await clickMask()
    expect(wrapper.emitted('close')).toBeUndefined()
    wrapper.unmount()
  })

  it('Esc：close("escape")；closeOnEsc=false 时吞掉不关闭', async () => {
    const wrapper = mountDrawer({}, { title: 'T' })
    await flushUi()
    dispatchEscape()
    await flushUi()
    expect(wrapper.emitted('close')?.[0]).toEqual(['escape'])
    wrapper.unmount()

    const kept = mountDrawer({}, { title: 'T', closeOnEsc: false })
    await flushUi()
    const event = dispatchEscape()
    await flushUi()
    expect(kept.emitted('close')).toBeUndefined()
    expect(event.defaultPrevented).toBe(true)
    kept.unmount()
  })

  it('beforeClose 返回 false：拦截关闭，不 emit update:modelValue / close', async () => {
    const beforeClose = vi.fn(() => false as const)
    const wrapper = mountDrawer({}, { title: 'T', beforeClose })
    await flushUi()
    await closeByButton()
    expect(beforeClose).toHaveBeenCalledWith('close-button')
    expect(wrapper.emitted('update:modelValue')).toBeUndefined()
    expect(wrapper.emitted('close')).toBeUndefined()
    expect(layer()).not.toBeNull()
    wrapper.unmount()
  })

  it('beforeClose 异步：resolve(true) 后按原 reason 关闭；期间重复请求不重复触发', async () => {
    const beforeClose = vi.fn(
      () => new Promise<boolean>((resolve) => setTimeout(() => resolve(true), 10)),
    )
    const wrapper = mountDrawer({}, { title: 'T', beforeClose })
    await flushUi()
    closeButton()!.click()
    closeButton()!.click()
    await flushUi()
    expect(beforeClose).toHaveBeenCalledTimes(1)
    expect(wrapper.emitted('close')).toBeUndefined()
    await vi.waitFor(() => expect(wrapper.emitted('close')?.[0]).toEqual(['close-button']), {
      timeout: 1500,
      interval: 5,
    })
    expect(wrapper.emitted('update:modelValue')?.[0]).toEqual([false])
    wrapper.unmount()
  })

  it('beforeClose 异步 reject / 同步抛错：均视为拒绝关闭，不抛未捕获错误', async () => {
    const rejecter = vi.fn(() => Promise.reject(new Error('nope')))
    const wrapper = mountDrawer({}, { title: 'T', beforeClose: rejecter })
    await flushUi()
    await closeByButton()
    await flushUi()
    expect(wrapper.emitted('close')).toBeUndefined()
    wrapper.unmount()

    const thrower = vi.fn(() => {
      throw new Error('boom')
    })
    const wrapper2 = mountDrawer({}, { title: 'T', beforeClose: thrower })
    await flushUi()
    closeButton()!.click()
    await flushUi()
    expect(thrower).toHaveBeenCalledTimes(1)
    expect(wrapper2.emitted('close')).toBeUndefined()
    wrapper2.unmount()
  })

  it('programmatic（外部置 false）不经过 beforeClose', async () => {
    const beforeClose = vi.fn(() => true as const)
    const wrapper = mountDrawer({}, { title: 'T', beforeClose })
    await flushUi()
    await wrapper.setProps({ modelValue: false })
    await waitClosed(wrapper)
    expect(beforeClose).not.toHaveBeenCalled()
    expect(wrapper.emitted('close')?.[0]).toEqual(['programmatic'])
    wrapper.unmount()
  })
})

describe('BzDrawer · 焦点与可访问性', () => {
  it('打开首焦进入面板；Tab 在抽屉内循环；遮罩不可 Tab', async () => {
    const wrapper = mountDrawer({
      slots: {
        default: '<button id="a" type="button">甲</button><button id="b" type="button">乙</button>',
        footer: '<button id="f" type="button">确定</button>',
      },
    }, { title: 'T' })
    await flushUi()
    expect(document.activeElement).toBe(panel())
    const focusables = getFocusableElements(panel()!)
    // DOM 顺序：header 关闭按钮（无 id）→ 内容按钮 → footer 按钮
    expect(focusables.map((el) => el.id)).toEqual(['', 'a', 'b', 'f'])
    expect(mask()!.getAttribute('tabindex')).toBeNull()

    const last = focusables[focusables.length - 1]
    last.focus()
    const event = new KeyboardEvent('keydown', { key: 'Tab', bubbles: true, cancelable: true })
    document.dispatchEvent(event)
    expect(event.defaultPrevented).toBe(true)
    expect(document.activeElement).toBe(focusables[0])
    wrapper.unmount()
  })

  it('焦点逃逸到抽屉外被拉回面板内首个可聚焦元素', async () => {
    const wrapper = mountDrawer({
      slots: { default: '<button id="inside" type="button">内</button>' },
    }, { title: 'T' })
    await flushUi()
    const outside = document.createElement('button')
    document.body.appendChild(outside)
    outside.focus()
    outside.dispatchEvent(new FocusEvent('focusin', { bubbles: true }))
    expect(panel()!.contains(document.activeElement)).toBe(true)
    wrapper.unmount()
  })

  it('关闭后焦点还原到触发元素', async () => {
    const trigger = document.createElement('button')
    document.body.appendChild(trigger)
    trigger.focus()
    const wrapper = mountDrawer({}, { title: 'T', destroyOnClose: true })
    await flushUi()
    expect(document.activeElement).toBe(panel())
    await closeByButton()
    await wrapper.setProps({ modelValue: false })
    await waitClosed(wrapper)
    expect(document.activeElement).toBe(trigger)
    wrapper.unmount()
  })

  it('title 渲染唯一 id 且面板 aria-labelledby 指向它；header slot 替换标题文本', async () => {
    const wrapper = mountDrawer({}, { title: '订单详情' })
    await flushUi()
    const title = document.body.querySelector('.bz-drawer__title') as HTMLElement
    expect(title.textContent).toBe('订单详情')
    expect(title.id).toBeTruthy()
    expect(panel()!.getAttribute('aria-labelledby')).toBe(title.id)
    await wrapper.setProps({ title: undefined })
    await wrapper.vm.$nextTick()
    wrapper.unmount()
  })

  it('header slot 优先于 title 文本，仍保留 aria-labelledby 目标', async () => {
    const wrapper = mountDrawer(
      { slots: { header: '<span class="hd">自定义头</span>' } },
      { title: '原标题' },
    )
    await flushUi()
    const title = document.body.querySelector('.bz-drawer__title') as HTMLElement
    expect(title.querySelector('.hd')?.textContent).toBe('自定义头')
    expect(panel()!.getAttribute('aria-labelledby')).toBe(title.id)
    wrapper.unmount()
  })

  it('aria-label 直接提供可访问名；全缺时 DEV 仅 warning 一次', async () => {
    const warn = vi.spyOn(console, 'warn').mockImplementation(() => {})
    const wrapper = mountDrawer({ attrs: { 'aria-label': '侧边详情' } })
    await flushUi()
    expect(panel()!.getAttribute('aria-label')).toBe('侧边详情')
    expect(warn).not.toHaveBeenCalled()
    wrapper.unmount()

    warn.mockClear()
    const bare = mountDrawer()
    await flushUi()
    expect(warn).toHaveBeenCalledTimes(1)
    expect(String(warn.mock.calls[0][0])).toContain('BzDrawer')
    bare.unmount()
  })

  it('关闭按钮：type=button + aria-label；showClose=false 且无标题时不渲染 header', async () => {
    const wrapper = mountDrawer({}, { title: 'T' })
    await flushUi()
    const btn = closeButton()!
    expect(btn.getAttribute('type')).toBe('button')
    expect(btn.getAttribute('aria-label')).toContain('抽屉')
    await wrapper.setProps({ title: undefined, showClose: false })
    expect(document.body.querySelector('.bz-drawer__header')).toBeNull()
    wrapper.unmount()
  })
})

describe('BzDrawer · slot 内容保留', () => {
  it('default / footer slot 渲染；无 footer slot 不渲染 footer 容器', async () => {
    const wrapper = mountDrawer({
      slots: { default: '<p class="keep">长内容保留</p>', footer: '<span class="ft">操作</span>' },
    }, { title: 'T' })
    await flushUi()
    expect(document.body.querySelector('.bz-drawer__body .keep')?.textContent).toBe('长内容保留')
    expect(document.body.querySelector('.bz-drawer__footer .ft')?.textContent).toBe('操作')
    wrapper.unmount()

    const bare = mountDrawer({ slots: { default: '<p>只有内容</p>' } }, { title: 'T' })
    await flushUi()
    expect(document.body.querySelector('.bz-drawer__footer')).toBeNull()
    bare.unmount()
  })
})

describe('BzDrawer · 复用浮层基础设施（滚动锁 / 层级栈）', () => {
  it('打开期间滚动锁生效，closed 后精确还原', async () => {
    const wrapper = mountDrawer({}, { title: 'T', destroyOnClose: true })
    await flushUi()
    expect(scrollLock.isLocked).toBe(true)
    expect(document.body.style.overflow).toBe('hidden')
    await closeByButton()
    await wrapper.setProps({ modelValue: false })
    await waitClosed(wrapper)
    expect(scrollLock.isLocked).toBe(false)
    expect(document.body.style.overflow).toBe('')
    wrapper.unmount()
  })

  it('Dialog 之上开 Drawer：共享同一栈，order 递增且 z-index 由令牌计算；抽屉关闭后 dialog 仍持有滚动锁', async () => {
    const dialog = mount(BzDialog, {
      props: { modelValue: true, title: '对话框' },
      attachTo: document.body,
    })
    await flushUi()
    const wrapper = mountDrawer({}, { title: '抽屉' })
    await flushUi()
    expect(getBzDialogStackSize()).toBe(2)
    const root = layer()!
    expect(root.getAttribute('data-bz-drawer-order')).toBe('1')
    expect(root.style.zIndex).toContain('--bz-comp-overlay-z')
    expect(root.style.zIndex).toContain('--bz-comp-overlay-z-step')

    await wrapper.setProps({ modelValue: false })
    await waitClosed(wrapper)
    expect(getBzDialogStackSize()).toBe(1)
    expect(scrollLock.isLocked).toBe(true)
    expect(document.body.style.overflow).toBe('hidden')

    await dialog.setProps({ modelValue: false })
    dialog.unmount()
    wrapper.unmount()
  })

  it('Esc 只关闭栈顶（抽屉盖上对话框时一次 Esc 仅关抽屉）', async () => {
    const dialog = mount(BzDialog, {
      props: { modelValue: true, title: '对话框' },
      attachTo: document.body,
    })
    await flushUi()
    const wrapper = mountDrawer({}, { title: '抽屉', destroyOnClose: true })
    await flushUi()
    dispatchEscape()
    await flushUi()
    expect(wrapper.emitted('close')?.[0]).toEqual(['escape'])
    expect(dialog.emitted('close')).toBeUndefined()
    await wrapper.setProps({ modelValue: false })
    await waitClosed(wrapper)
    await dialog.setProps({ modelValue: false })
    dialog.unmount()
    wrapper.unmount()
  })
})

describe('BzDrawer · 受控模型联动宿主状态', () => {
  it('v-model 语义：用户关闭只 emit update:modelValue(false)，显示状态仍由宿主决定', async () => {
    const open = ref(false)
    const Host = defineComponent({
      setup() {
        return () =>
          h(BzDrawer, {
            modelValue: open.value,
            title: 'T',
            'onUpdate:modelValue': (v: boolean) => {
              open.value = v
            },
          })
      },
    })
    const wrapper = mount(Host, { attachTo: document.body })
    await flushUi()
    expect(layer()).toBeNull()
    open.value = true
    await nextTick()
    await flushUi()
    expect(layer()).not.toBeNull()
    await closeByButton()
    expect(open.value).toBe(false)
    await vi.waitFor(
      () => {
        const el = layer()
        expect(el).not.toBeNull()
        expect(el!.style.display).toBe('none')
      },
      { timeout: 1500, interval: 5 },
    )
    wrapper.unmount()
  })
})
