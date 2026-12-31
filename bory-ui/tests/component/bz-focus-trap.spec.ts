/**
 * focus-trap · 零依赖焦点陷阱契约（EP-10-02B-00 §5.6）
 * ---------------------------------------------------------------------
 *  · 可聚焦候选：排除 disabled / tabindex=-1 / hidden / display:none /
 *    visibility:hidden / inert / aria-hidden=true 祖先 / type=hidden；
 *  · jsdom 无布局时跳过尺寸过滤；
 *  · 首焦策略：面板内首个可见可交互 [autofocus]（容器声明向下解析）→ 面板自身兜底，
 *    不默认聚焦首个正文控件或标题栏关闭按钮；
 *  · Tab/Shift+Tab 仅在栈顶弹层内循环；无候选时焦点保持在面板；
 *  · 输入法合成态不拦截。
 */
import { afterEach, beforeEach, describe, expect, it } from 'vitest'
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
import { initBzTestAppearance } from './bz-helpers.ts'

function container(html: string): HTMLElement {
  const box = document.createElement('div')
  box.innerHTML = html
  document.body.appendChild(box)
  return box
}

function tabEvent(init: { shiftKey?: boolean; isComposing?: boolean; keyCode?: number } = {}): KeyboardEvent {
  return new KeyboardEvent('keydown', { key: 'Tab', bubbles: true, cancelable: true, ...init })
}

beforeEach(() => {
  resetBzDialogStack()
  document.body.innerHTML = ''
})

afterEach(() => {
  resetBzDialogStack()
})

describe('focus-trap · 可聚焦候选', () => {
  it('排除 disabled / aria-hidden / [inert] 祖先 / hidden / display:none / visibility:hidden / type=hidden / tabindex=-1', () => {
    const box = container(`
      <button id="ok">ok</button>
      <button id="dis" disabled>dis</button>
      <div aria-hidden="true"><button id="aria">aria</button></div>
      <div inert><button id="inert-btn">inert</button></div>
      <div hidden><button id="native-hidden">hidden</button></div>
      <button id="none" style="display:none">none</button>
      <div style="visibility:hidden"><button id="hidden-parent">hidden-parent</button></div>
      <input id="file" type="hidden" />
      <div id="tabneg" tabindex="-1">tabneg</div>
      <button id="negative-btn" tabindex="-1">negative</button>
      <a id="link" href="#x">link</a>
      <div id="editable" contenteditable="true">editable</div>
    `)

    const ids = getFocusableElements(box).map((el) => el.id)
    expect(ids).toEqual(['ok', 'link', 'editable'])
  })

  it('jsdom 无布局时不因 getClientRects 为空而误杀候选', () => {
    const box = container('<button id="a">a</button><button id="b">b</button>')
    expect(box.getClientRects().length).toBe(0)
    expect(getFocusableElements(box).map((el) => el.id)).toEqual(['a', 'b'])
  })

  it('真有布局时零尺寸候选被过滤', () => {
    const prev = Object.getOwnPropertyDescriptor(document.body, 'getClientRects')
    Object.defineProperty(document.body, 'getClientRects', {
      value: () => [{ width: 800, height: 600 } as unknown as DOMRect],
      configurable: true,
    })

    const box = container('<button id="zero">zero</button><button id="real">real</button>')
    const real = box.querySelector('#real') as HTMLElement
    Object.defineProperty(real, 'getClientRects', {
      value: () => [{ width: 80, height: 32 } as unknown as DOMRect],
      configurable: true,
    })

    expect(getFocusableElements(box).map((el) => el.id)).toEqual(['real'])

    if (prev) Object.defineProperty(document.body, 'getClientRects', prev)
    else delete (document.body as unknown as { getClientRects?: unknown }).getClientRects
  })
})

describe('focus-trap · 首焦策略', () => {
  it('无 [autofocus] 时聚焦面板自身并补 tabindex=-1，不落到正文首个控件或关闭按钮', () => {
    const box = container(`
      <button id="close">×</button>
      <section id="body"><button id="save">保存</button><button id="cancel">取消</button></section>
    `)
    const target = focusFirstInContainer(box)
    expect(target).toBe(box)
    expect(box.getAttribute('tabindex')).toBe('-1')
    expect(document.activeElement).toBe(box)
    expect(isFocusInside(box)).toBe(true)
  })

  it('[autofocus] 胜过文档顺序', () => {
    const box = container(`
      <button id="first">first</button>
      <input id="native" autofocus />
      <button id="last">last</button>
    `)
    focusFirstInContainer(box)
    expect(document.activeElement).toBe(box.querySelector('#native'))
  })

  it('[autofocus] 写在包装容器上时向下解析到内部首个可聚焦元素', () => {
    const box = container(`
      <button id="first">first</button>
      <div class="wrap" autofocus><input id="inner" /><button id="inner-btn">按钮</button></div>
    `)
    focusFirstInContainer(box)
    expect(document.activeElement).toBe(box.querySelector('#inner'))
  })

  it('隐藏或 disabled 的 [autofocus] 被跳过，顺延到下一个可见的 [autofocus]', () => {
    const box = container(`
      <div autofocus style="display:none"><input id="hidden" /></div>
      <input id="disabled-auto" autofocus disabled />
      <div autofocus><input id="shown" /></div>
    `)
    focusFirstInContainer(box)
    expect(document.activeElement).toBe(box.querySelector('#shown'))
  })

  it('仅存在不可用 [autofocus] 时回退到面板自身', () => {
    const box = container(`
      <div autofocus style="display:none"><input id="hidden" /></div>
      <button id="normal">normal</button>
    `)
    focusFirstInContainer(box)
    expect(box.getAttribute('tabindex')).toBe('-1')
    expect(document.activeElement).toBe(box)
  })

  it('容器本身已带 tabindex 时不覆盖其值', () => {
    const box = container('<p>纯文本</p>')
    box.setAttribute('tabindex', '-1')
    focusFirstInContainer(box)
    expect(box.getAttribute('tabindex')).toBe('-1')
    expect(document.activeElement).toBe(box)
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

  it('中间元素 Tab / Shift+Tab 不拦截，交给浏览器顺序移动', () => {
    const box = container(html)
    const mid = box.querySelector('#mid') as HTMLElement
    mid.focus()

    const forward = tabEvent()
    handleFocusTrapKeyDown(forward, box, () => true)
    expect(forward.defaultPrevented).toBe(false)

    const backward = tabEvent({ shiftKey: true })
    handleFocusTrapKeyDown(backward, box, () => true)
    expect(backward.defaultPrevented).toBe(false)
  })

  it('焦点在容器外时先拉回边界（Shift 拉到最后，否则拉到第一）', () => {
    const box = container(html)
    const outside = document.createElement('button')
    document.body.appendChild(outside)
    outside.focus()

    const forward = tabEvent()
    handleFocusTrapKeyDown(forward, box, () => true)
    expect(forward.defaultPrevented).toBe(true)
    expect(document.activeElement).toBe(box.querySelector('#first'))

    outside.focus()
    const backward = tabEvent({ shiftKey: true })
    handleFocusTrapKeyDown(backward, box, () => true)
    expect(backward.defaultPrevented).toBe(true)
    expect(document.activeElement).toBe(box.querySelector('#last'))
  })

  it('容器内无可用元素时把焦点钉在面板上', () => {
    const box = container('<p>无控件</p>')
    const event = tabEvent()
    handleFocusTrapKeyDown(event, box, () => true)
    expect(event.defaultPrevented).toBe(true)
    expect(box.getAttribute('tabindex')).toBe('-1')
    expect(document.activeElement).toBe(box)
  })

  it('输入法合成态（isComposing / keyCode 229）不拦 Tab', () => {
    const box = container(html)
    const composing = tabEvent({ isComposing: true })
    handleFocusTrapKeyDown(composing, box, () => true)
    expect(composing.defaultPrevented).toBe(false)

    const ime = tabEvent({ keyCode: 229 })
    handleFocusTrapKeyDown(ime, box, () => true)
    expect(ime.defaultPrevented).toBe(false)
  })
})

describe('focus-trap · 与 BzDialog 集成', () => {
  it.beforeEach(() => {
    initBzTestAppearance()
  })

  it('无 [autofocus] 时首焦落在面板自身，不落到正文输入框或关闭按钮', async () => {
    const wrapper = mount(BzDialog, {
      props: { modelValue: false, title: '表单' },
      slots: { default: '<input class="main-input" /><button class="ok" type="button">确定</button>' },
      attachTo: document.body,
    })
    await wrapper.setProps({ modelValue: true })
    await nextTick()
    await nextTick()

    expect(document.activeElement).toBe(document.querySelector('.bz-dialog'))
    expect((document.activeElement as HTMLElement).className).not.toContain('main-input')
    expect((document.activeElement as HTMLElement).className).not.toContain('bz-dialog__close')
    wrapper.unmount()
  })

  it('原生 autofocus 可显式指定首焦目标', async () => {
    const wrapper = mount(BzDialog, {
      props: { modelValue: false, title: '表单' },
      slots: { default: '<input class="a" /><input class="b" autofocus />' },
      attachTo: document.body,
    })
    await wrapper.setProps({ modelValue: true })
    await nextTick()
    await nextTick()

    expect((document.activeElement as HTMLElement).className).toBe('b')
    wrapper.unmount()
  })
})
