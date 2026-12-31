/**
 * BzDialog · 多层弹层（栈深度 / ESC 归属 / 遮罩 / ID 唯一 / 焦点恢复）
 * ---------------------------------------------------------------------
 * EP-10-02B-00 §5 契约：
 *  · 多层 Dialog 层级正确（z-index 按栈 order 计算，depth 观测栈深度）；
 *  · ESC 只关最上层（一次 ESC 不得连关多层）；
 *  · 遮罩点击（pointerdown/pointerup/click 均落在遮罩）只关被点的那一层；
 *  · aria-labelledby 指向的 title id 全局唯一；
 *  · 打开首焦先 [autofocus] 否则面板自身；关闭后同步回到打开前触发点（可为下层内部元素）。
 */
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { config, flushPromises, mount, type VueWrapper } from '@vue/test-utils'
import { nextTick } from 'vue'
import BzDialog from '../../src/components/Bz/BzDialog/BzDialog.vue'
import {
  getBzDialogStackSize,
  resetBzDialogStack,
} from '../../src/components/Bz/BzDialog/dialog-stack.ts'
import { resetBzDiagnosticLog } from '../../src/design-system/runtime/diagnostics.ts'
import { initBzTestAppearance } from './bz-helpers.ts'

config.global.stubs = { transition: false, 'transition-group': false }

const mounted: VueWrapper[] = []

function roots(): HTMLElement[] {
  return Array.from(document.querySelectorAll('[data-bz-dialog-root]')) as HTMLElement[]
}

async function flushUi(): Promise<void> {
  await flushPromises()
  await nextTick()
}

function track(wrapper: VueWrapper): VueWrapper {
  mounted.push(wrapper)
  return wrapper
}

async function waitClosed(wrapper: VueWrapper): Promise<void> {
  await vi.waitFor(
    () => {
      expect(wrapper.emitted('closed')?.length ?? 0).toBeGreaterThanOrEqual(1)
    },
    { timeout: 1500, interval: 5 },
  )
  await flushUi()
}

function pressEscape(): void {
  document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true, cancelable: true }))
}

function clickMask(mask: HTMLElement): void {
  mask.dispatchEvent(new Event('pointerdown', { bubbles: true }))
  mask.dispatchEvent(new Event('pointerup', { bubbles: true }))
  mask.dispatchEvent(new MouseEvent('click', { bubbles: true }))
}

beforeEach(() => {
  initBzTestAppearance()
  resetBzDialogStack()
  resetBzDiagnosticLog()
  document.body.innerHTML = ''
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
  document.body.innerHTML = ''
})

describe('BzDialog · 多层弹层', () => {
  it('两层弹层：z-index 按栈 order 递增，且都来自令牌计算', async () => {
    const lower = track(mount(BzDialog, { props: { modelValue: true, title: '下层' }, attachTo: document.body }))
    await flushUi()
    const upper = track(mount(BzDialog, { props: { modelValue: true, title: '上层' }, attachTo: document.body }))
    await flushUi()

    expect(getBzDialogStackSize()).toBe(2)
    const [lowerRoot, upperRoot] = roots()
    const lowerZ = (lowerRoot.style.zIndex ?? '').replace(/\s/g, '')
    const upperZ = (upperRoot.style.zIndex ?? '').replace(/\s/g, '')

    expect(lowerZ).toContain('var(--bz-comp-overlay-z)')
    expect(upperZ).toContain('var(--bz-comp-overlay-z-step)')
    expect(upperZ).toContain('*1')
    expect(lowerRoot.dataset.bzDialogDepth).toBe('0')
    expect(upperRoot.dataset.bzDialogDepth).toBe('1')
    expect(lowerRoot.dataset.bzDialogOrder).toBe('0')
    expect(upperRoot.dataset.bzDialogOrder).toBe('1')
    expect(lower.emitted('open')).toHaveLength(1)
    expect(upper.emitted('open')).toHaveLength(1)
  })

  it('一次 ESC 只关闭最上层，下层保持打开；再按一次才关下层', async () => {
    const lower = track(mount(BzDialog, { props: { modelValue: true, title: '下层' }, attachTo: document.body }))
    await flushUi()
    const upper = track(mount(BzDialog, { props: { modelValue: true, title: '上层' }, attachTo: document.body }))
    await flushUi()

    pressEscape()
    await nextTick()

    expect(upper.emitted('update:modelValue')?.[0]).toEqual([false])
    expect(upper.emitted('close')?.[0]).toEqual(['escape'])
    expect(lower.emitted('update:modelValue')).toBeUndefined()

    // 受控组件：父级真正把 modelValue 置 false 后才完成出栈
    await upper.setProps({ modelValue: false })
    await waitClosed(upper)
    expect(getBzDialogStackSize()).toBe(1)

    pressEscape()
    await nextTick()
    expect(lower.emitted('update:modelValue')?.[0]).toEqual([false])
    expect(lower.emitted('close')?.[0]).toEqual(['escape'])
  })

  it('点击上层遮罩只关闭上层', async () => {
    const lower = track(mount(BzDialog, { props: { modelValue: true, title: '下层' }, attachTo: document.body }))
    await flushUi()
    const upper = track(mount(BzDialog, { props: { modelValue: true, title: '上层' }, attachTo: document.body }))
    await flushUi()

    const upperRoot = roots()[1]
    clickMask(upperRoot.querySelector('.bz-dialog-mask') as HTMLElement)
    await nextTick()

    expect(upper.emitted('close')?.[0]).toEqual(['mask'])
    expect(lower.emitted('close')).toBeUndefined()
  })

  it('多层弹层的 title id 全局唯一（aria-labelledby 不撞车）', async () => {
    track(mount(BzDialog, { props: { modelValue: true, title: 'A' }, attachTo: document.body }))
    await flushUi()
    track(mount(BzDialog, { props: { modelValue: true, title: 'B' }, attachTo: document.body }))
    await flushUi()

    const ids = roots().map((root) => {
      const panel = root.querySelector('.bz-dialog') as HTMLElement
      const labelledby = panel.getAttribute('aria-labelledby')
      expect(labelledby).toBeTruthy()
      const titleEl = labelledby ? document.getElementById(labelledby) : null
      expect(titleEl?.textContent).toBeTruthy()
      return labelledby
    })
    expect(new Set(ids).size).toBe(2)
  })

  it('打开后首焦落面板自身；关闭上层后焦点回到上层打开前的持有点（位于下层内部）', async () => {
    track(mount(BzDialog, {
      props: { modelValue: true, title: '下层' },
      slots: { default: '<button class="inner-btn" type="button">下层按钮</button>' },
      attachTo: document.body,
    }))
    await flushUi()
    const innerBtn = document.querySelector('.inner-btn') as HTMLElement
    innerBtn.focus()
    expect(document.activeElement).toBe(innerBtn)

    const upper = track(mount(BzDialog, {
      props: { modelValue: true, title: '上层' },
      slots: { default: '<input class="upper-input" />' },
      attachTo: document.body,
    }))
    await flushUi()
    const upperPanel = roots()[1].querySelector('.bz-dialog') as HTMLElement
    expect(document.activeElement).toBe(upperPanel)
    expect(document.activeElement).not.toBe(document.querySelector('.upper-input'))

    await upper.setProps({ modelValue: false })
    await waitClosed(upper)
    expect(getBzDialogStackSize()).toBe(1)
    expect(document.activeElement).toBe(innerBtn)
  })
})
