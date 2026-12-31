/**
 * BzDialog · 生命周期集成与边界收口（EP-10-02B-00 §5）
 * ---------------------------------------------------------------------
 * 覆盖栈与外部副作用联动：
 *  · 背景 inert 隔离（单层/多层/反复开关/原有 inert 保留）；
 *  · 打开中卸载：栈、滚动锁、inert 全部清理；
 *  · beforeClose 抛错/reject：取消关闭且锁与 inert 保持，诊断恰一次；
 *  · 外部直写 html/body overflow 不影响内部计数，解锁仍还原打开前原始值；
 *  · Transition 未触发 after-leave 时由有界兜底定时器完成清理与 closed。
 */
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { config, flushPromises, mount, type VueWrapper } from '@vue/test-utils'
import { nextTick } from 'vue'
import BzDialog from '../../src/components/Bz/BzDialog/BzDialog.vue'
import {
  getBzDialogStackSize,
  resetBzDialogStack,
} from '../../src/components/Bz/BzDialog/dialog-stack.ts'
import { scrollLock } from '../../src/components/Bz/BzDialog/scroll-lock.ts'
import { resetBzDiagnosticLog } from '../../src/design-system/runtime/diagnostics.ts'
import { initBzTestAppearance } from './bz-helpers.ts'

config.global.stubs = { transition: false, 'transition-group': false }

const mounted: VueWrapper[] = []

function track(wrapper: VueWrapper): VueWrapper {
  mounted.push(wrapper)
  return wrapper
}

async function flushUi(): Promise<void> {
  await flushPromises()
  await nextTick()
}

async function waitClosed(wrapper: VueWrapper, count = 1): Promise<void> {
  await vi.waitFor(
    () => {
      expect(wrapper.emitted('closed')?.length ?? 0).toBeGreaterThanOrEqual(count)
    },
    { timeout: 1500, interval: 5 },
  )
  await flushUi()
}

function rootByTitle(title: string): HTMLElement {
  const root = Array.from(document.querySelectorAll<HTMLElement>('[data-bz-dialog-root]')).find(
    (item) => item.textContent?.includes(title),
  )
  if (!root) throw new Error(`未找到 Dialog root：${title}`)
  return root
}

function panelByTitle(title: string): HTMLElement {
  const panel = rootByTitle(title).querySelector<HTMLElement>('.bz-dialog')
  if (!panel) throw new Error(`未找到 Dialog panel：${title}`)
  return panel
}

function maskByTitle(title: string): HTMLElement {
  const mask = rootByTitle(title).querySelector<HTMLElement>('.bz-dialog-mask')
  if (!mask) throw new Error(`未找到 Dialog mask：${title}`)
  return mask
}

function clickMask(mask: HTMLElement): void {
  mask.dispatchEvent(new Event('pointerdown', { bubbles: true }))
  mask.dispatchEvent(new Event('pointerup', { bubbles: true }))
  mask.dispatchEvent(new MouseEvent('click', { bubbles: true }))
}

function createBackground(): { app: HTMLElement; button: HTMLButtonElement; extra: HTMLElement } {
  const app = document.createElement('div')
  app.id = 'app'
  const button = document.createElement('button')
  button.textContent = '背景按钮'
  app.appendChild(button)
  const extra = document.createElement('aside')
  extra.id = 'extra-bg'
  document.body.appendChild(app)
  document.body.appendChild(extra)
  return { app, button, extra }
}

beforeEach(() => {
  initBzTestAppearance()
  resetBzDialogStack()
  resetBzDiagnosticLog()
  document.body.innerHTML = ''
  document.documentElement.style.removeProperty('overflow')
  document.body.removeAttribute('style')
})

afterEach(() => {
  for (const wrapper of mounted.splice(0).reverse()) {
    try {
      wrapper.unmount()
    } catch {
      // 已卸载不重复处理
    }
  }
  resetBzDialogStack()
  vi.useRealTimers()
  vi.restoreAllMocks()
  document.body.innerHTML = ''
  document.documentElement.style.removeProperty('overflow')
  document.body.removeAttribute('style')
})

describe('BzDialog · 背景 inert 与滚动锁联动', () => {
  it('单层与多层：背景兄弟 inert、面板可交互；逐层关闭按栈顶重算并最终还原', async () => {
    const { app, extra } = createBackground()
    const outer = track(mount(BzDialog, {
      props: { modelValue: true, title: '外层' },
      slots: { default: '<button class="outer-btn" type="button">外层按钮</button>' },
      attachTo: document.body,
    }))
    await flushUi()

    const outerRoot = rootByTitle('外层')
    expect(outerRoot.parentElement).toBe(document.body)
    expect(outerRoot.hasAttribute('inert')).toBe(false)
    expect(panelByTitle('外层').closest('[inert]')).toBeNull()
    expect(maskByTitle('外层').closest('[inert]')).toBeNull()
    expect(app.hasAttribute('inert')).toBe(true)
    expect(app.hasAttribute('data-bz-inert-applied')).toBe(true)
    expect(extra.hasAttribute('inert')).toBe(true)
    expect(getBzDialogStackSize()).toBe(1)
    expect(scrollLock.lockCount).toBe(1)
    expect(document.documentElement.style.overflow).toBe('hidden')
    expect(document.body.style.overflow).toBe('hidden')

    const inner = track(mount(BzDialog, {
      props: { modelValue: true, title: '内层' },
      slots: { default: '<button class="inner-btn" type="button">内层按钮</button>' },
      attachTo: document.body,
    }))
    await flushUi()

    expect(getBzDialogStackSize()).toBe(2)
    expect(scrollLock.lockCount).toBe(1)
    expect(outerRoot.hasAttribute('inert')).toBe(true)
    expect(outerRoot.hasAttribute('data-bz-inert-applied')).toBe(true)
    expect(panelByTitle('内层').closest('[inert]')).toBeNull()
    expect(maskByTitle('内层').closest('[inert]')).toBeNull()
    expect(app.hasAttribute('inert')).toBe(true)

    await inner.setProps({ modelValue: false })
    await waitClosed(inner)
    expect(getBzDialogStackSize()).toBe(1)
    expect(scrollLock.lockCount).toBe(1)
    expect(document.body.style.overflow).toBe('hidden')
    expect(outerRoot.hasAttribute('inert')).toBe(false)
    expect(outerRoot.hasAttribute('data-bz-inert-applied')).toBe(false)
    expect(app.hasAttribute('inert')).toBe(true)
    expect(panelByTitle('外层').closest('[inert]')).toBeNull()

    await outer.setProps({ modelValue: false })
    await waitClosed(outer)
    expect(getBzDialogStackSize()).toBe(0)
    expect(scrollLock.lockCount).toBe(0)
    expect(scrollLock.isLocked).toBe(false)
    expect(document.documentElement.style.getPropertyValue('overflow')).toBe('')
    expect(document.body.style.getPropertyValue('overflow')).toBe('')
    expect(app.hasAttribute('inert')).toBe(false)
    expect(extra.hasAttribute('inert')).toBe(false)
    expect(document.querySelectorAll('[data-bz-inert-applied]')).toHaveLength(0)
  })

  it('反复开关 5 次：不残留 inert 标记、栈条目与滚动锁计数', async () => {
    const { app } = createBackground()
    const dialog = track(mount(BzDialog, {
      props: { modelValue: false, title: '反复开关' },
      attachTo: document.body,
    }))
    await flushUi()

    for (let i = 0; i < 5; i += 1) {
      await dialog.setProps({ modelValue: true })
      await flushUi()

      expect(panelByTitle('反复开关').closest('[inert]')).toBeNull()
      expect(maskByTitle('反复开关').closest('[inert]')).toBeNull()
      expect(app.hasAttribute('inert')).toBe(true)
      expect(app.hasAttribute('data-bz-inert-applied')).toBe(true)
      expect(getBzDialogStackSize()).toBe(1)
      expect(scrollLock.lockCount).toBe(1)

      await dialog.setProps({ modelValue: false })
      await waitClosed(dialog, i + 1)

      expect(app.hasAttribute('inert')).toBe(false)
      expect(app.hasAttribute('data-bz-inert-applied')).toBe(false)
      expect(document.querySelectorAll('[data-bz-inert-applied]')).toHaveLength(0)
      expect(getBzDialogStackSize()).toBe(0)
      expect(scrollLock.lockCount).toBe(0)
    }
  })

  it('业务页原有 inert 节点字面值保留且不记录，关闭后仍保持原值', async () => {
    const preset = document.createElement('div')
    preset.setAttribute('inert', 'true')
    const presetEmpty = document.createElement('div')
    presetEmpty.setAttribute('inert', '')
    const normal = document.createElement('div')
    document.body.appendChild(preset)
    document.body.appendChild(presetEmpty)
    document.body.appendChild(normal)

    const dialog = track(mount(BzDialog, { props: { modelValue: true, title: '保留原有 inert' }, attachTo: document.body }))
    await flushUi()

    expect(preset.getAttribute('inert')).toBe('true')
    expect(preset.hasAttribute('data-bz-inert-applied')).toBe(false)
    expect(presetEmpty.getAttribute('inert')).toBe('')
    expect(presetEmpty.hasAttribute('data-bz-inert-applied')).toBe(false)
    expect(normal.hasAttribute('inert')).toBe(true)
    expect(normal.hasAttribute('data-bz-inert-applied')).toBe(true)
    expect(panelByTitle('保留原有 inert').closest('[inert]')).toBeNull()

    await dialog.setProps({ modelValue: false })
    await waitClosed(dialog)

    expect(preset.getAttribute('inert')).toBe('true')
    expect(preset.hasAttribute('data-bz-inert-applied')).toBe(false)
    expect(presetEmpty.getAttribute('inert')).toBe('')
    expect(presetEmpty.hasAttribute('data-bz-inert-applied')).toBe(false)
    expect(normal.hasAttribute('inert')).toBe(false)
    expect(normal.hasAttribute('data-bz-inert-applied')).toBe(false)
  })

  it('打开中卸载：栈 0、滚动锁 0、overflow 还原且无 inert 残留', async () => {
    const { app } = createBackground()
    const wrapper = mount(BzDialog, { props: { modelValue: true, title: '打开中卸载' }, attachTo: document.body })
    await flushUi()

    expect(getBzDialogStackSize()).toBe(1)
    expect(scrollLock.isLocked).toBe(true)
    expect(document.body.style.overflow).toBe('hidden')
    expect(app.hasAttribute('inert')).toBe(true)

    wrapper.unmount()
    await flushUi()

    expect(getBzDialogStackSize()).toBe(0)
    expect(scrollLock.isLocked).toBe(false)
    expect(scrollLock.lockCount).toBe(0)
    expect(document.body.style.getPropertyValue('overflow')).toBe('')
    expect(app.hasAttribute('inert')).toBe(false)
    expect(document.querySelectorAll('[data-bz-inert-applied]')).toHaveLength(0)
  })
})

describe('BzDialog · beforeClose 异常与外部样式干扰', () => {
  it('beforeClose 同步抛错：取消关闭、栈与锁与 inert 保持、诊断恰一次', async () => {
    const { app } = createBackground()
    const errorSpy = vi.spyOn(console, 'error').mockImplementation(() => {})
    const beforeClose = vi.fn(() => {
      throw new Error('sync boom')
    })
    const dialog = track(mount(BzDialog, {
      props: { modelValue: true, title: 'beforeClose 抛错', beforeClose },
      attachTo: document.body,
    }))
    await flushUi()

    resetBzDiagnosticLog()
    clickMask(maskByTitle('beforeClose 抛错'))
    await flushUi()

    expect(beforeClose).toHaveBeenCalledWith('mask')
    expect(dialog.emitted('update:modelValue')).toBeUndefined()
    expect(dialog.emitted('close')).toBeUndefined()
    expect(getBzDialogStackSize()).toBe(1)
    expect(scrollLock.lockCount).toBe(1)
    expect(document.body.style.overflow).toBe('hidden')
    expect(app.hasAttribute('inert')).toBe(true)
    expect(panelByTitle('beforeClose 抛错').closest('[inert]')).toBeNull()
    expect(errorSpy).toHaveBeenCalledTimes(1)
    expect(errorSpy.mock.calls[0]?.[0]).toBe(
      '[BZ] beforeClose(mask) 抛出异常或 reject，已按拒绝关闭处理',
    )

    await dialog.setProps({ modelValue: false })
    await waitClosed(dialog)
    expect(getBzDialogStackSize()).toBe(0)
    expect(scrollLock.isLocked).toBe(false)
    expect(app.hasAttribute('inert')).toBe(false)
    expect(errorSpy).toHaveBeenCalledTimes(1)
  })

  it('外部直写 html/body overflow 不改变内部计数，解锁仍还原打开前原始值', async () => {
    document.documentElement.style.overflow = 'auto'
    document.body.style.overflow = 'auto'
    const dialog = track(mount(BzDialog, { props: { modelValue: true, title: '外部样式干扰' }, attachTo: document.body }))
    await flushUi()

    expect(scrollLock.isLocked).toBe(true)
    expect(scrollLock.lockCount).toBe(1)
    expect(document.body.style.overflow).toBe('hidden')
    expect(document.documentElement.style.overflow).toBe('hidden')

    // 模拟外部脚本直写内联样式：不改变锁的内部计数与已保存原始值
    document.body.style.overflow = 'scroll'
    document.documentElement.style.overflow = 'visible'
    expect(scrollLock.isLocked).toBe(true)
    expect(scrollLock.lockCount).toBe(1)

    await dialog.setProps({ modelValue: false })
    await waitClosed(dialog)

    expect(scrollLock.isLocked).toBe(false)
    expect(scrollLock.lockCount).toBe(0)
    expect(document.documentElement.style.overflow).toBe('auto')
    expect(document.body.style.overflow).toBe('auto')
    expect(document.body.hasAttribute('data-bz-scroll-locked')).toBe(false)
  })
})

describe('BzDialog · leave 兜底', () => {
  it('Transition 未触发 after-leave 时，有界兜底定时器完成清理并 emit closed 一次', async () => {
    vi.useFakeTimers()
    const wrapper = track(mount(BzDialog, {
      props: { modelValue: false, title: 'leave 兜底' },
      global: { stubs: { transition: true, 'transition-group': false } },
      attachTo: document.body,
    }))
    await flushUi()

    await wrapper.setProps({ modelValue: true })
    await flushUi()
    expect(getBzDialogStackSize()).toBe(1)
    expect(scrollLock.isLocked).toBe(true)

    await wrapper.setProps({ modelValue: false })
    await flushUi()
    expect(wrapper.emitted('closed')).toBeUndefined()
    expect(getBzDialogStackSize()).toBe(1)

    await vi.advanceTimersByTimeAsync(499)
    await flushUi()
    expect(wrapper.emitted('closed')).toBeUndefined()

    await vi.advanceTimersByTimeAsync(1)
    await flushUi()
    expect(wrapper.emitted('closed')).toHaveLength(1)
    expect(getBzDialogStackSize()).toBe(0)
    expect(scrollLock.isLocked).toBe(false)
    expect(document.body.style.getPropertyValue('overflow')).toBe('')

    await vi.advanceTimersByTimeAsync(600)
    await flushUi()
    expect(wrapper.emitted('closed')).toHaveLength(1)
  })
})
