/**
 * BzDialog · 外观上下文继承与 Teleport 宿主义务（EP-10-02B-00 §5）
 * ---------------------------------------------------------------------
 * 场景：主题/密度挂在**局部业务容器**（不是 html）上时，弹层 Teleport 到 body
 * 会脱离该容器，令牌继承链断掉。契约：
 *  · 打开时读取触发点最近的外观容器，把 data-bz-density / data-bz-theme 复制到弹层根节点；
 *  · 密度令牌的选择器是容器无关的（[data-bz-density='x']），因此复制后立即生效；
 *  · 弹层固定 Teleport 到 body（不再通过 to 指定挂载点）；
 *  · 无局部上下文时不得凭空写入属性（不污染全局态）。
 */
import { afterEach, beforeEach, describe, expect, it } from 'vitest'
import { config, flushPromises, mount, type VueWrapper } from '@vue/test-utils'
import { nextTick } from 'vue'
import BzDialog from '../../src/components/Bz/BzDialog/BzDialog.vue'
import {
  getBzDialogStackSize,
  resetBzDialogStack,
} from '../../src/components/Bz/BzDialog/dialog-stack.ts'
import { resetBzDiagnosticLog } from '../../src/design-system/runtime/diagnostics.ts'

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

beforeEach(() => {
  resetBzDialogStack()
  resetBzDiagnosticLog()
  document.body.innerHTML = ''
})

afterEach(() => {
  for (const wrapper of mounted.splice(0).reverse()) {
    try {
      wrapper.unmount()
    } catch {
      // 已卸载的不重复处理
    }
  }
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

    const wrapper = track(mount(BzDialog, { props: { modelValue: false, title: '局部密度' }, attachTo: document.body }))
    await wrapper.setProps({ modelValue: true })
    await flushUi()

    const root = roots()[0]
    expect(root.dataset.bzDensity).toBe('compact')
  })

  it('局部主题容器内触发的弹层继承 data-bz-theme', async () => {
    const host = document.createElement('div')
    host.setAttribute('data-bz-theme', 'light')
    const trigger = document.createElement('button')
    host.appendChild(trigger)
    document.body.appendChild(host)
    trigger.focus()

    const wrapper = track(mount(BzDialog, { props: { modelValue: false, title: '局部主题' }, attachTo: document.body }))
    await wrapper.setProps({ modelValue: true })
    await flushUi()

    expect(roots()[0].dataset.bzTheme).toBe('light')
  })

  it('无局部上下文时不写入任何外观属性', async () => {
    const trigger = document.createElement('button')
    document.body.appendChild(trigger)
    trigger.focus()

    const wrapper = track(mount(BzDialog, { props: { modelValue: false, title: '无上下文' }, attachTo: document.body }))
    await wrapper.setProps({ modelValue: true })
    await flushUi()

    const root = roots()[0]
    expect(root.hasAttribute('data-bz-density')).toBe(false)
    expect(root.hasAttribute('data-bz-theme')).toBe(false)
  })

  it('Teleport 固定挂载到 body，不依赖任何 to 属性或容器', async () => {
    const anchor = document.createElement('div')
    anchor.id = 'bz-teleport-anchor'
    document.body.appendChild(anchor)

    const wrapper = track(mount(BzDialog, {
      props: { modelValue: true, title: '固定挂载' },
      attachTo: document.body,
    }))
    await flushUi()

    const root = roots()[0]
    expect(root.parentElement).toBe(document.body)
    expect(anchor.querySelector('[data-bz-dialog-root]')).toBeNull()
    expect(document.body.querySelector('[data-bz-dialog-root]')).toBeTruthy()
  })

  it('嵌套时各自继承各自触发点的上下文（内层 compact / 外层 standard）', async () => {
    const outerHost = document.createElement('div')
    outerHost.setAttribute('data-bz-density', 'standard')
    const outerTrigger = document.createElement('button')
    outerHost.appendChild(outerTrigger)
    document.body.appendChild(outerHost)
    outerTrigger.focus()

    const lower = track(mount(BzDialog, { props: { modelValue: false, title: '外层' }, attachTo: document.body }))
    await lower.setProps({ modelValue: true })
    await flushUi()
    expect(roots()[0].dataset.bzDensity).toBe('standard')

    const innerHost = document.createElement('div')
    innerHost.setAttribute('data-bz-density', 'compact')
    const innerTrigger = document.createElement('button')
    innerHost.appendChild(innerTrigger)
    roots()[0].querySelector('.bz-dialog')!.appendChild(innerHost)
    innerTrigger.focus()
    expect(document.activeElement).toBe(innerTrigger)

    const upper = track(mount(BzDialog, { props: { modelValue: false, title: '内层' }, attachTo: document.body }))
    await upper.setProps({ modelValue: true })
    await flushUi()

    const [lowerRoot, upperRoot] = roots()
    expect(lowerRoot.dataset.bzDensity).toBe('standard')
    expect(upperRoot.dataset.bzDensity).toBe('compact')
  })

  it('多层弹层：Tab 循环只发生在本层内，不会跑到下层或背景页', async () => {
    const trigger = document.createElement('button')
    document.body.appendChild(trigger)
    trigger.focus()

    const outer = track(mount(BzDialog, {
      props: { modelValue: false, title: '外层' },
      slots: { default: '<button class="outer-btn" type="button">外层按钮</button>' },
      attachTo: document.body,
    }))
    await outer.setProps({ modelValue: true })
    await flushUi()

    const inner = track(mount(BzDialog, {
      props: { modelValue: false, title: '内层' },
      slots: { default: '<button class="inner-a" type="button">内层甲</button><button class="inner-b" type="button">内层乙</button>' },
      attachTo: document.body,
    }))
    await inner.setProps({ modelValue: true })
    await flushUi()

    const innerRoot = roots().find((r) => r.textContent?.includes('内层'))!
    const innerLast = innerRoot.querySelector<HTMLElement>('.inner-b')!
    innerLast.focus()
    const event = new KeyboardEvent('keydown', { key: 'Tab', bubbles: true, cancelable: true })
    innerLast.dispatchEvent(event)

    expect(event.defaultPrevented).toBe(true)
    const active = document.activeElement as HTMLElement
    expect(innerRoot.contains(active), '焦点必须仍在栈顶弹层内').toBe(true)
    expect(active.closest('[data-bz-dialog-root]'), '不得回卷到下层弹层').toBe(innerRoot)
    expect(active.classList.contains('outer-btn')).toBe(false)
    expect(active.classList.contains('bz-dialog__close')).toBe(true)
    expect(getBzDialogStackSize()).toBe(2)
  })
})
