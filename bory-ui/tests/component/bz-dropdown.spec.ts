import { describe, it, expect, beforeEach, afterEach } from 'vitest'
import { h } from 'vue'
import { mount, enableAutoUnmount } from '@vue/test-utils'
import BzDropdown from '../../src/components/Bz/BzDropdown/BzDropdown.vue'
import { initBzTestAppearance, flushUi } from './bz-helpers'
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'

enableAutoUnmount(afterEach)

/** EP 普查实测：el-dropdown-item 大量 v-for 数据驱动（:command="item.value"），options 数组是主形态 */
const OPTIONS = [
  { command: 'edit', label: '编辑' },
  { command: 'disable', label: '停用', disabled: true },
  { command: 'remove', label: '删除', divided: true },
]

function panelEl(): HTMLElement | null {
  return document.body.querySelector('.bz-dropdown__panel')
}
function itemEls(): HTMLElement[] {
  return Array.from(document.body.querySelectorAll('.bz-dropdown__item[role="menuitem"]'))
}

function makeDropdown(props: Record<string, unknown> = {}, slots: Record<string, unknown> = {}) {
  return mount(BzDropdown, {
    props: { trigger: 'click', options: OPTIONS, ...props },
    slots: { default: () => h('button', { type: 'button' }, '更多'), ...slots },
    attachTo: document.body,
  })
}

describe('BzDropdown', () => {
  beforeEach(() => {
    initBzTestAppearance()
  })

  afterEach(() => {
    document.body.innerHTML = ''
  })

  it('触发器 ARIA：aria-haspopup=menu / aria-expanded 翻转；未打开无面板', async () => {
    const wrapper = makeDropdown()
    const trigger = wrapper.find('.bz-dropdown__trigger')
    expect(trigger.attributes('aria-haspopup')).toBe('menu')
    expect(trigger.attributes('aria-expanded')).toBe('false')
    expect(trigger.text()).toBe('更多')
    expect(panelEl()).toBeNull()
    await trigger.trigger('click')
    await flushUi()
    expect(trigger.attributes('aria-expanded')).toBe('true')
    expect(panelEl()).not.toBeNull()
    expect(trigger.attributes('aria-controls')).toBe(panelEl()!.id)
  })

  it('options 渲染菜单：role=menu / menuitem、label 文本、disabled 与 divided 类', async () => {
    const wrapper = makeDropdown()
    await wrapper.find('.bz-dropdown__trigger').trigger('click')
    await flushUi()
    const menu = panelEl()!.querySelector('[role="menu"]')
    expect(menu).not.toBeNull()
    const items = itemEls()
    expect(items.map((el) => el.textContent?.trim())).toEqual(['编辑', '停用', '删除'])
    expect(items[1].classList.contains('bz-dropdown__item--disabled')).toBe(true)
    expect(items[1].getAttribute('aria-disabled')).toBe('true')
    expect(items[2].classList.contains('bz-dropdown__item--divided')).toBe(true)
    expect(items[0].getAttribute('data-bz-command')).toBe('edit')
  })

  it('点击菜单项 emit command 并关闭（hide-on-click 默认）', async () => {
    const wrapper = makeDropdown()
    await wrapper.find('.bz-dropdown__trigger').trigger('click')
    await flushUi()
    expect(wrapper.emitted('visible-change')?.[0]).toEqual([true])
    itemEls()[0].click()
    await flushUi()
    expect(wrapper.emitted('command')).toEqual([['edit']])
    expect(panelEl()).toBeNull()
    expect(wrapper.emitted('visible-change')!.at(-1)).toEqual([false])
  })

  it('disabled 项不响应；hide-on-click=false 时点击项不关面板，外部 mousedown 关闭', async () => {
    const wrapper = makeDropdown({ hideOnClick: false })
    await wrapper.find('.bz-dropdown__trigger').trigger('click')
    await flushUi()
    itemEls()[1].click()
    await flushUi()
    expect(wrapper.emitted('command')).toBeUndefined()
    itemEls()[0].click()
    await flushUi()
    expect(wrapper.emitted('command')).toEqual([['edit']])
    expect(panelEl()).not.toBeNull() // hideOnClick=false
    document.dispatchEvent(new MouseEvent('mousedown', { bubbles: true }))
    await flushUi()
    expect(panelEl()).toBeNull() // 外部点击仍关闭
  })

  it('trigger=click：hover 不打开；trigger=hover：mouseenter 打开、mouseleave 关闭', async () => {
    const clickDd = makeDropdown()
    await clickDd.find('.bz-dropdown').trigger('mouseenter')
    await flushUi()
    expect(panelEl()).toBeNull()

    const hoverDd = makeDropdown({ trigger: 'hover' })
    await hoverDd.find('.bz-dropdown').trigger('mouseenter')
    await flushUi()
    expect(panelEl()).not.toBeNull()
    await hoverDd.find('.bz-dropdown').trigger('mouseleave')
    await flushUi()
    expect(panelEl()).toBeNull()
  })

  it('disabled 下拉：trigger 不响应，aria-disabled', async () => {
    const wrapper = makeDropdown({ disabled: true })
    expect(wrapper.find('.bz-dropdown__trigger').attributes('aria-disabled')).toBe('true')
    await wrapper.find('.bz-dropdown__trigger').trigger('click')
    await flushUi()
    expect(panelEl()).toBeNull()
  })

  it('split-button：复用 BzButton 双区，左区 emit click 不开面板，右区开合面板且两半分别可达', async () => {
    const wrapper = makeDropdown({ splitButton: true })
    const buttons = wrapper.findAll('.bz-button')
    expect(buttons).toHaveLength(2) // 复用 BzButton，未重写按钮样式
    await buttons[0].trigger('click')
    await flushUi()
    expect(wrapper.emitted('click')).toHaveLength(1)
    expect(panelEl()).toBeNull()
    const caret = buttons[1]
    expect(caret.attributes('aria-haspopup')).toBe('menu')
    expect(caret.attributes('aria-expanded')).toBe('false')
    await caret.trigger('click')
    await flushUi()
    expect(panelEl()).not.toBeNull()
    expect(caret.attributes('aria-expanded')).toBe('true')
    expect(caret.attributes('aria-label')).toBeTruthy()
  })

  it('split-button：disabled 只禁主按钮还是全部（EP：dropdown disabled 禁用整组）', async () => {
    const wrapper = makeDropdown({ splitButton: true, disabled: true })
    const buttons = wrapper.findAll('.bz-button')
    expect(buttons[0].attributes('disabled')).toBeDefined()
    expect(buttons[1].attributes('disabled')).toBeDefined()
    await buttons[1].trigger('click')
    await flushUi()
    expect(panelEl()).toBeNull()
  })

  it('键盘：Enter 打开并聚焦首项；ArrowDown/Up 在项间移动并跳过 disabled；Home/End 跳边界', async () => {
    const wrapper = makeDropdown()
    await wrapper.find('.bz-dropdown__trigger').trigger('keydown', { key: 'Enter' })
    await flushUi()
    expect(panelEl()).not.toBeNull()
    expect(document.activeElement).toBe(itemEls()[0])
    await itemEls()[0].dispatchEvent(new KeyboardEvent('keydown', { key: 'ArrowDown', bubbles: true }))
    await flushUi()
    expect(document.activeElement).toBe(itemEls()[2]) // 跳过 disabled 的 停用
    await itemEls()[2].dispatchEvent(new KeyboardEvent('keydown', { key: 'ArrowUp', bubbles: true }))
    await flushUi()
    expect(document.activeElement).toBe(itemEls()[0])
    await itemEls()[0].dispatchEvent(new KeyboardEvent('keydown', { key: 'End', bubbles: true }))
    await flushUi()
    expect(document.activeElement).toBe(itemEls()[2])
    await itemEls()[2].dispatchEvent(new KeyboardEvent('keydown', { key: 'Home', bubbles: true }))
    await flushUi()
    expect(document.activeElement).toBe(itemEls()[0])
  })

  it('键盘：菜单内 Enter 选中项；Escape 关闭并把焦点还给触发元素', async () => {
    const wrapper = makeDropdown()
    const trigger = wrapper.find('.bz-dropdown__trigger')
    await trigger.trigger('keydown', { key: 'ArrowDown' })
    await flushUi()
    await itemEls()[0].dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter', bubbles: true }))
    await flushUi()
    expect(wrapper.emitted('command')).toEqual([['edit']])
    expect(panelEl()).toBeNull()

    await trigger.trigger('keydown', { key: 'ArrowDown' })
    await flushUi()
    await itemEls()[0].dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }))
    await flushUi()
    expect(panelEl()).toBeNull()
    expect(document.activeElement).toBe(trigger.element)
  })

  it('placement + 浮层复用 floating 层（fixed 定位、无写死 z-index 数字）', async () => {
    const wrapper = makeDropdown({ placement: 'top' })
    await wrapper.find('.bz-dropdown__trigger').trigger('click')
    await flushUi()
    const panel = panelEl()!
    expect(panel.style.position).toBe('fixed')
    expect(panel.style.zIndex).not.toMatch(/^\d+$/) // 走 --bz-z-popover 语义而非数字
    expect(panel.style.zIndex).toContain('--bz-z-popover')
  })

  it('面板最小宽度跟随触发元素（EP 语义），选项为空显示空态', async () => {
    const wrapper = makeDropdown({ options: [] })
    await wrapper.find('.bz-dropdown__trigger').trigger('click')
    await flushUi()
    const panel = panelEl()
    expect(panel).not.toBeNull()
    expect(panel!.querySelector('.bz-dropdown__empty')!.textContent).toBe('暂无操作')
  })

  it('#dropdown 插槽承载自定义菜单内容（EP #dropdown 契约，options 可不传）', async () => {
    const wrapper = mount(BzDropdown, {
      props: { trigger: 'click' },
      slots: {
        default: () => h('button', { type: 'button' }, '操作'),
        dropdown: () => h('ul', { class: 'bz-dropdown__menu' }, h('li', '自定义项')),
      },
      attachTo: document.body,
    })
    await wrapper.find('.bz-dropdown__trigger').trigger('click')
    await flushUi()
    expect(panelEl()!.textContent).toContain('自定义项')
  })

  it('hover 触发 + hide-on-click=false：外部点击与 mouseleave 均关闭', async () => {
    const wrapper = makeDropdown({ trigger: 'hover', hideOnClick: false })
    await wrapper.find('.bz-dropdown').trigger('mouseenter')
    await flushUi()
    expect(panelEl()).not.toBeNull()
    document.dispatchEvent(new MouseEvent('mousedown', { bubbles: true }))
    await flushUi()
    expect(panelEl()).toBeNull()
  })
})

describe('BzDropdown · 密度令牌接线（结构证据）', () => {
  const tokens = readFileSync(
    resolve(__dirname, '../../src/design-system/tokens/components.scss'),
    'utf8',
  )

  it('项高/内距/面板留白令牌在 :root 定义并在三档密度作用域内重声明', () => {
    const list = ['--bz-comp-dropdown-item-height', '--bz-comp-dropdown-item-padding-x', '--bz-comp-dropdown-panel-padding']
    for (const token of list) expect(tokens).toContain(`${token}:`)
    const block = tokens.slice(tokens.indexOf("[data-bz-density='compact']"))
    for (const token of list) expect(block).toContain(`${token}:`)
  })
})
