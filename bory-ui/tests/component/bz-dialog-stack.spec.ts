/**
 * BzDialog · 多层弹层（栈深度 / ESC 归属 / 遮罩 / ID 唯一 / 焦点恢复）
 * ---------------------------------------------------------------------
 * 对应任务书 Dialog 专项：
 *  · 多层 Dialog 层级正确（z-index 按栈深度递增）
 *  · ESC 只关最上层（一次 ESC 不得连关多层）
 *  · 遮罩点击只关被点的那一层
 *  · aria-labelledby 指向的 title id 全局唯一
 *  · 关闭上层后焦点回到上层打开前的持有点（即下层内元素）
 */
import { beforeEach, describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'
import { nextTick } from 'vue'
import BzDialog from '../../src/components/Bz/BzDialog/BzDialog.vue'
import {
  getBzDialogStackSize,
  resetBzDialogStack,
} from '../../src/components/Bz/BzDialog/dialog-stack.ts'

function roots(): HTMLElement[] {
  return Array.from(document.querySelectorAll('[data-bz-dialog-root]')) as HTMLElement[]
}

/** 焦点恢复在微任务里执行（消抖），断言前需要让它跑完 */
async function flushFocus(): Promise<void> {
  await new Promise((resolve) => setTimeout(resolve, 0))
}

function pressEscape(): void {
  document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }))
}

beforeEach(() => {
  resetBzDialogStack()
  document.body.innerHTML = ''
})

describe('BzDialog · 多层弹层', () => {
  it('两层弹层：z-index 按栈深度递增，且都来自令牌计算', async () => {
    const lower = mount(BzDialog, { props: { modelValue: true, title: '下层' }, attachTo: document.body })
    await nextTick()
    const upper = mount(BzDialog, { props: { modelValue: true, title: '上层' }, attachTo: document.body })
    await nextTick()

    expect(getBzDialogStackSize()).toBe(2)
    const [lowerRoot, upperRoot] = roots()
    const lowerZ = (lowerRoot.style.zIndex ?? '').replace(/\s/g, '')
    const upperZ = (upperRoot.style.zIndex ?? '').replace(/\s/g, '')

    expect(lowerZ).toContain('var(--bz-comp-overlay-z)')
    // jsdom 会去掉 calc 内的运算符空格，断言按紧凑形态校验
    expect(upperZ).toContain('var(--bz-comp-overlay-z-step)')
    expect(upperZ).toContain('*1')
    expect(lowerRoot.dataset.bzDialogDepth).toBe('0')
    expect(upperRoot.dataset.bzDialogDepth).toBe('1')

    lower.unmount()
    upper.unmount()
  })

  it('一次 ESC 只关闭最上层，下层保持打开；再按一次才关下层', async () => {
    const lower = mount(BzDialog, { props: { modelValue: true, title: '下层' }, attachTo: document.body })
    await nextTick()
    const upper = mount(BzDialog, { props: { modelValue: true, title: '上层' }, attachTo: document.body })
    await nextTick()

    pressEscape()
    await nextTick()

    expect(upper.emitted('update:modelValue')?.[0]).toEqual([false])
    expect(upper.emitted('close')?.[0]).toEqual(['escape'])
    expect(lower.emitted('update:modelValue')).toBeUndefined()
    // 受控组件：父级真正把 modelValue 置 false 后才会出栈
    await upper.setProps({ modelValue: false })
    expect(getBzDialogStackSize()).toBe(1)

    pressEscape()
    await nextTick()
    expect(lower.emitted('update:modelValue')?.[0]).toEqual([false])

    lower.unmount()
    upper.unmount()
    expect(getBzDialogStackSize()).toBe(0)
  })

  it('点击上层遮罩只关闭上层', async () => {
    const lower = mount(BzDialog, { props: { modelValue: true, title: '下层' }, attachTo: document.body })
    await nextTick()
    const upper = mount(BzDialog, { props: { modelValue: true, title: '上层' }, attachTo: document.body })
    await nextTick()

    const upperRoot = roots()[1]
    ;(upperRoot.querySelector('.bz-dialog__mask') as HTMLElement).click()
    await nextTick()

    expect(upper.emitted('close')?.[0]).toEqual(['mask'])
    expect(lower.emitted('close')).toBeUndefined()

    lower.unmount()
    upper.unmount()
  })

  it('多层弹层的 title id 全局唯一（aria-labelledby 不撞车）', async () => {
    const first = mount(BzDialog, { props: { modelValue: true, title: 'A' }, attachTo: document.body })
    await nextTick()
    const second = mount(BzDialog, { props: { modelValue: true, title: 'B' }, attachTo: document.body })
    await nextTick()

    const ids = roots().map((root) => {
      const panel = root.querySelector('.bz-dialog') as HTMLElement
      const labelledby = panel.getAttribute('aria-labelledby')
      const titleEl = root.querySelector(`#${labelledby}`)
      expect(titleEl?.textContent).toBeTruthy()
      return labelledby
    })
    expect(new Set(ids).size).toBe(2)

    first.unmount()
    second.unmount()
  })

  it('关闭上层后焦点回到上层打开前的持有点（位于下层内部）', async () => {
    const lower = mount(BzDialog, {
      props: { modelValue: true, title: '下层' },
      slots: { default: '<button class="inner-btn" type="button">下层按钮</button>' },
      attachTo: document.body,
    })
    await nextTick()
    const innerBtn = document.querySelector('.inner-btn') as HTMLElement
    innerBtn.focus()
    expect(document.activeElement).toBe(innerBtn)

    // 不传 title → 不渲染 header，首个可聚焦项就是 body 内的 input
    const upper = mount(BzDialog, {
      props: { modelValue: true },
      slots: { default: '<input class="upper-input" />' },
      attachTo: document.body,
    })
    await nextTick()
    await nextTick()
    // 打开后焦点进入上层
    expect(document.activeElement).toBe(document.querySelector('.upper-input'))

    await upper.setProps({ modelValue: false })
    await nextTick()
    await flushFocus()
    expect(document.activeElement).toBe(innerBtn)

    lower.unmount()
    upper.unmount()
  })
})
