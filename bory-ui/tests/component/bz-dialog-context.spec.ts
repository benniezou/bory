/**
 * BzDialog · 外观上下文继承与 Teleport 目标（评审意见落地）
 * ---------------------------------------------------------------------
 * 场景：主题/密度挂在**局部业务容器**（不是 html）上时，弹层 Teleport 到 body
 * 会脱离该容器，令牌继承链断掉。契约：
 *  · 打开时读取触发点最近的外观容器，把 data-bz-density / data-bz-theme 复制到弹层根节点；
 *  · 密度令牌的选择器是容器无关的（[data-bz-density='x']），因此复制后立即生效；
 *  · 需要把弹层留在容器内时用 `to` 属性指定挂载点；
 *  · 无局部上下文时不得凭空写入属性（不污染全局态）。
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

beforeEach(() => {
  resetBzDialogStack()
  document.body.innerHTML = ''
})

describe('BzDialog · 外观上下文继承', () => {
  it('局部密度容器内触发的弹层继承 data-bz-density', async () => {
    const host = document.createElement('div')
    host.setAttribute('data-bz-density', 'compact')
    const trigger = document.createElement('button')
    host.appendChild(trigger)
    document.body.appendChild(host)
    trigger.focus()
    expect(document.activeElement).toBe(trigger)

    const wrapper = mount(BzDialog, { props: { modelValue: false, title: '局部密度' }, attachTo: document.body })
    await wrapper.setProps({ modelValue: true })
    await nextTick()

    const root = roots()[0]
    expect(root.dataset.bzDensity).toBe('compact')
    wrapper.unmount()
  })

  it('局部主题容器内触发的弹层继承 data-bz-theme', async () => {
    const host = document.createElement('div')
    host.setAttribute('data-bz-theme', 'light')
    const trigger = document.createElement('button')
    host.appendChild(trigger)
    document.body.appendChild(host)
    trigger.focus()

    const wrapper = mount(BzDialog, { props: { modelValue: false }, attachTo: document.body })
    await wrapper.setProps({ modelValue: true })
    await nextTick()

    expect(roots()[0].dataset.bzTheme).toBe('light')
    wrapper.unmount()
  })

  it('无局部上下文时不写入任何外观属性', async () => {
    const trigger = document.createElement('button')
    document.body.appendChild(trigger)
    trigger.focus()

    const wrapper = mount(BzDialog, { props: { modelValue: false }, attachTo: document.body })
    await wrapper.setProps({ modelValue: true })
    await nextTick()

    const root = roots()[0]
    expect(root.hasAttribute('data-bz-density')).toBe(false)
    expect(root.hasAttribute('data-bz-theme')).toBe(false)
    wrapper.unmount()
  })

  it('to 属性可把弹层挂到指定容器内（不走 body）', async () => {
    const anchor = document.createElement('div')
    anchor.id = 'bz-teleport-anchor'
    document.body.appendChild(anchor)

    const wrapper = mount(BzDialog, {
      props: { modelValue: true, to: '#bz-teleport-anchor', title: '定点挂载' },
      attachTo: document.body,
    })
    await nextTick()

    const root = roots()[0]
    expect(root.parentElement).toBe(anchor)
    expect(document.body.querySelector('#bz-teleport-anchor [data-bz-dialog-root]')).toBeTruthy()

    wrapper.unmount()
    expect(getBzDialogStackSize()).toBe(0)
  })

  it('嵌套时各自继承各自触发点的上下文（内层 compact / 外层 standard）', async () => {
    const outerHost = document.createElement('div')
    outerHost.setAttribute('data-bz-density', 'standard')
    const outerTrigger = document.createElement('button')
    outerHost.appendChild(outerTrigger)
    document.body.appendChild(outerHost)
    outerTrigger.focus()

    const lower = mount(BzDialog, { props: { modelValue: false, title: '外层' }, attachTo: document.body })
    await lower.setProps({ modelValue: true })
    await nextTick()
    expect(roots()[0].dataset.bzDensity).toBe('standard')

    // 内层触发点位于外层弹层内的 compact 容器
    const innerHost = document.createElement('div')
    innerHost.setAttribute('data-bz-density', 'compact')
    const innerTrigger = document.createElement('button')
    innerHost.appendChild(innerTrigger)
    roots()[0].appendChild(innerHost)
    innerTrigger.focus()

    const upper = mount(BzDialog, { props: { modelValue: false, title: '内层' }, attachTo: document.body })
    await upper.setProps({ modelValue: true })
    await nextTick()

    const [lowerRoot, upperRoot] = roots()
    expect(lowerRoot.dataset.bzDensity).toBe('standard')
    expect(upperRoot.dataset.bzDensity).toBe('compact')

    lower.unmount()
    upper.unmount()
  })

  it('多层弹层：Tab 循环只发生在本层内，不会跑到下层或背景页', async () => {
    const trigger = document.createElement('button')
    document.body.appendChild(trigger)
    trigger.focus()

    const outer = mount(BzDialog, {
      props: { modelValue: false, title: '外层' },
      slots: { default: '<button class="outer-btn">外层按钮</button>' },
      attachTo: document.body,
    })
    await outer.setProps({ modelValue: true })
    await nextTick()

    const inner = mount(BzDialog, {
      props: { modelValue: false, title: '内层' },
      slots: { default: '<button class="inner-a">内层甲</button><button class="inner-b">内层乙</button>' },
      attachTo: document.body,
    })
    await inner.setProps({ modelValue: true })
    await nextTick()

    const innerRoot = roots().find((r) => r.textContent?.includes('内层'))!
    const innerLast = innerRoot.querySelector<HTMLElement>('.inner-b')!
    innerLast.focus()
    innerLast.dispatchEvent(new KeyboardEvent('keydown', { key: 'Tab', bubbles: true, cancelable: true }))

    const active = document.activeElement as HTMLElement
    expect(innerRoot.contains(active), '焦点必须仍在栈顶弹层内').toBe(true)
    // 回卷到本层第一个可聚焦元素（关闭按钮，而非下层的元素）
    expect(active.closest('[data-bz-dialog-root]'), '不得回卷到下层弹层').toBe(innerRoot)
    expect(active.classList.contains('outer-btn')).toBe(false)
  })
})
