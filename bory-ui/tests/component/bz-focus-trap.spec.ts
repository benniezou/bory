/**
 * focus-trap · 零依赖焦点陷阱契约
 * ---------------------------------------------------------------------
 * 覆盖三个容易"看起来对了其实没生效"的点：
 *  · 候选过滤：disabled / aria-hidden / [inert] / display:none / visibility:hidden /
 *    type=hidden / tabindex=-1 都不能算可聚焦；
 *  · jsdom 无布局：尺寸过滤只在真的有布局时启用，否则会把所有候选误杀；
 *  · 首焦策略：正文优先（跳过标题栏关闭按钮）→ [data-bz-autofocus] → 容器兜底，
 *    并且**同步**聚焦，避免延迟聚焦把用户后一拍设置的焦点抢回来。
 */
import { beforeEach, describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'
import { nextTick } from 'vue'
import {
  focusFirstInContainer,
  getFocusableElements,
  handleFocusTrapKeyDown,
  isFocusInside,
} from '../../src/components/Bz/BzDialog/focus-trap.ts'
import BzDialog from '../../src/components/Bz/BzDialog/BzDialog.vue'
import { resetBzDialogStack } from '../../src/components/Bz/BzDialog/dialog-stack.ts'

function container(html: string): HTMLElement {
  const box = document.createElement('div')
  box.innerHTML = html
  document.body.appendChild(box)
  return box
}

function tabEvent(init: { shiftKey?: boolean; isComposing?: boolean } = {}): KeyboardEvent {
  return new KeyboardEvent('keydown', { key: 'Tab', bubbles: true, cancelable: true, ...init })
}

beforeEach(() => {
  resetBzDialogStack()
  document.body.innerHTML = ''
})

describe('focus-trap · 可聚焦候选', () => {
  it('排除 disabled / aria-hidden / [inert] / display:none / visibility:hidden / type=hidden / tabindex=-1', () => {
    const box = container(`
      <button id="ok">ok</button>
      <button id="dis" disabled>dis</button>
      <button id="aria" aria-hidden="true">aria</button>
      <div inert><button id="inert-btn">inert</button></div>
      <button id="none" style="display:none">none</button>
      <button id="hidden" style="visibility:hidden">hidden</button>
      <input id="file" type="hidden" />
      <div id="tabneg" tabindex="-1">tabneg</div>
      <a id="link" href="#x">link</a>
      <div id="editable" contenteditable="true">editable</div>
    `)

    const ids = getFocusableElements(box).map((el) => el.id)
    expect(ids).toEqual(['ok', 'link', 'editable'])
  })

  it('jsdom 无布局时不因 getClientRects 为空而误杀候选', () => {
    const box = container('<button id="a">a</button><button id="b">b</button>')
    expect(box.getClientRects().length).toBe(0) // jsdom 前提：无布局
    expect(getFocusableElements(box).map((el) => el.id)).toEqual(['a', 'b'])
  })
})

describe('focus-trap · 有布局环境下的尺寸过滤', () => {
  it('真有布局时零尺寸候选被过滤（这解释了为什么 jsdom 用例不必逐个 mock getClientRects）', () => {
    const prev = Object.getOwnPropertyDescriptor(document.body, 'getClientRects')
    Object.defineProperty(document.body, 'getClientRects', {
      value: () => [{ width: 800, height: 600 } as unknown as DOMRect],
      configurable: true,
    })

    const box = container('<button id="zero">zero</button><button id="real">real</button>')
    const zero = box.querySelector('#zero') as HTMLElement
    const real = box.querySelector('#real') as HTMLElement
    Object.defineProperty(real, 'getClientRects', {
      value: () => [{ width: 80, height: 32 } as unknown as DOMRect],
      configurable: true,
    })

    expect(getFocusableElements(box).map((el) => el.id), '只保留有尺寸的那个').toEqual(['real'])

    if (prev) Object.defineProperty(document.body, 'getClientRects', prev)
    else delete (document.body as unknown as { getClientRects?: unknown }).getClientRects
    expect(zero.id).toBe('zero')
  })
})

describe('focus-trap · 首焦策略', () => {
  it('优先正文区首个元素（不落标题栏关闭按钮）', () => {
    const box = container(`
      <button id="close">×</button>
      <section id="body"><button id="save">保存</button><button id="cancel">取消</button></section>
    `)
    const body = box.querySelector('#body') as HTMLElement
    const target = focusFirstInContainer(box, { priorityRoot: body })
    expect(target?.id).toBe('save')
    expect(document.activeElement).toBe(box.querySelector('#save'))
  })

  it('[data-bz-autofocus] 胜过文档顺序（正文无内容时）', () => {
    const box = container(`
      <button id="close">×</button>
      <section id="body"></section>
      <button id="auto" data-bz-autofocus>主输入</button>
    `)
    const body = box.querySelector('#body') as HTMLElement
    focusFirstInContainer(box, { priorityRoot: body })
    expect(document.activeElement).toBe(box.querySelector('#auto'))
  })

  it('没有可聚焦元素时落到容器本身，并补 tabindex=-1', () => {
    const box = container('<p>纯文本</p>')
    focusFirstInContainer(box)
    expect(box.getAttribute('tabindex')).toBe('-1')
    expect(document.activeElement).toBe(box)
    expect(isFocusInside(box)).toBe(true)
  })
})

describe('focus-trap · Tab 循环', () => {
  const html = '<button id="first">first</button><input id="mid" /><button id="last">last</button>'

  it('非栈顶不拦截：下层的循环不能和上层抢焦点', () => {
    const box = container(html)
    const event = tabEvent()
    handleFocusTrapKeyDown(event, box, () => false)
    expect(event.defaultPrevented).toBe(false)
  })

  it('末尾 Tab 回卷到首项；首项 Shift+Tab 回卷到末项', () => {
    const box = container(html)
    const first = box.querySelector('#first') as HTMLElement
    const last = box.querySelector('#last') as HTMLElement

    last.focus()
    const forward = tabEvent()
    handleFocusTrapKeyDown(forward, box, () => true)
    expect(forward.defaultPrevented).toBe(true)
    expect(document.activeElement).toBe(first)

    first.focus()
    const backward = tabEvent({ shiftKey: true })
    handleFocusTrapKeyDown(backward, box, () => true)
    expect(backward.defaultPrevented).toBe(true)
    expect(document.activeElement).toBe(last)
  })

  it('焦点在容器外时先拉回边界（Shift 拉到最后，否则拉到第一）', () => {
    const box = container(html)
    const outside = document.createElement('button')
    document.body.appendChild(outside)
    outside.focus()

    const forward = tabEvent()
    handleFocusTrapKeyDown(forward, box, () => true)
    expect(document.activeElement).toBe(box.querySelector('#first'))

    outside.focus()
    const backward = tabEvent({ shiftKey: true })
    handleFocusTrapKeyDown(backward, box, () => true)
    expect(document.activeElement).toBe(box.querySelector('#last'))
  })

  it('容器内无可用元素时把焦点钉在容器上', () => {
    const box = container('<p>无控件</p>')
    const event = tabEvent()
    handleFocusTrapKeyDown(event, box, () => true)
    expect(event.defaultPrevented).toBe(true)
    expect(box.getAttribute('tabindex')).toBe('-1')
    expect(document.activeElement).toBe(box)
  })

  it('输入法合成态不拦 Tab（选词阶段按 Tab 不应被吃掉）', () => {
    const box = container(html)
    const event = tabEvent({ isComposing: true })
    handleFocusTrapKeyDown(event, box, () => true)
    expect(event.defaultPrevented).toBe(false)
  })
})

describe('focus-trap · 显式声明解析（包装组件）', () => {
  it('data-bz-autofocus 写在包装容器上时向下解析到内部输入框', () => {
    const box = container(`
      <button id="close">×</button>
      <section id="body">
        <div class="wrap" data-bz-autofocus><input id="inner" /></div>
      </section>
    `)
    const body = box.querySelector('#body') as HTMLElement
    focusFirstInContainer(box, { priorityRoot: body })
    expect(document.activeElement).toBe(box.querySelector('#inner'))
  })

  it('隐藏的显式声明被跳过，顺延到下一个候选', () => {
    const box = container(`
      <section id="body">
        <div data-bz-autofocus style="display:none"><input id="hidden" /></div>
        <div data-bz-autofocus><input id="shown" /></div>
      </section>
    `)
    const body = box.querySelector('#body') as HTMLElement
    focusFirstInContainer(box, { priorityRoot: body })
    expect(document.activeElement).toBe(box.querySelector('#shown'))
  })

  it('data-bz-autofocus 压过原生 autofocus（不受文档顺序影响）', () => {
    const box = container(`
      <section id="body">
        <input id="native" autofocus />
        <input id="explicit" data-bz-autofocus />
      </section>
    `)
    const body = box.querySelector('#body') as HTMLElement
    focusFirstInContainer(box, { priorityRoot: body })
    expect(document.activeElement).toBe(box.querySelector('#explicit'))
  })

  it('只有原生 autofocus 时也能生效', () => {
    const box = container(`
      <section id="body">
        <input id="first" />
        <input id="native" autofocus />
      </section>
    `)
    const body = box.querySelector('#body') as HTMLElement
    focusFirstInContainer(box, { priorityRoot: body })
    expect(document.activeElement).toBe(box.querySelector('#native'))
  })
})

describe('focus-trap · 与 BzDialog 集成', () => {
  it('有正文内容时首焦落在正文输入框，而不是标题栏关闭按钮', async () => {
    const wrapper = mount(BzDialog, {
      props: { modelValue: false, title: '表单' },
      slots: { default: '<input class="main-input" /><button class="ok">确定</button>' },
      attachTo: document.body,
    })
    await wrapper.setProps({ modelValue: true })
    await nextTick()
    await nextTick()

    expect((document.activeElement as HTMLElement).className).toContain('main-input')
    wrapper.unmount()
  })

  it('[data-bz-autofocus] 可显式指定首焦目标', async () => {
    const wrapper = mount(BzDialog, {
      props: { modelValue: false, title: '表单' },
      slots: { default: '<input class="a" /><input class="b" data-bz-autofocus />' },
      attachTo: document.body,
    })
    await wrapper.setProps({ modelValue: true })
    await nextTick()
    await nextTick()

    expect((document.activeElement as HTMLElement).className).toBe('b')
    wrapper.unmount()
  })
})
