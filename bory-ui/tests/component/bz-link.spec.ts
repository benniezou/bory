/**
 * BzLink · 行为契约（vitest + jsdom）
 * 覆盖：a/button 双形态、href/external、underline 三档、disabled 键盘可达性、
 * tone 语义色类、attrs 透传、click 事件单发、icon 插槽、无障碍标识。
 */
import { describe, it, expect, afterEach } from 'vitest'
import { mount, enableAutoUnmount } from '@vue/test-utils'
import BzLink from '../../src/components/Bz/BzLink/BzLink.vue'

enableAutoUnmount(afterEach)

describe('BzLink · 链接行为', () => {
  it('无 href 渲染原生 button type=button（可 Tab、Enter/Space 触发），不得是 div', () => {
    const w = mount(BzLink, { slots: { default: '打开详情' } })
    const el = w.find('button.bz-link')
    expect(el.exists()).toBe(true)
    expect(el.attributes('type')).toBe('button')
    expect(w.find('div.bz-link').exists()).toBe(false)
    expect(w.find('a').exists()).toBe(false)
  })

  it('有 href 渲染 a 且 href 原样输出', () => {
    const w = mount(BzLink, { props: { href: '/pm/task/1' }, slots: { default: 'T-1' } })
    const a = w.find('a.bz-link')
    expect(a.exists()).toBe(true)
    expect(a.attributes('href')).toBe('/pm/task/1')
    expect(w.find('button').exists()).toBe(false)
  })

  it('点击（button 与 a 两种形态）都只发一次 click，且携带 MouseEvent', async () => {
    const w1 = mount(BzLink, { slots: { default: 'x' } })
    await w1.find('button').trigger('click')
    expect(w1.emitted('click')).toHaveLength(1)
    expect((w1.emitted('click')![0][0] as MouseEvent).type).toBe('click')

    const w2 = mount(BzLink, { props: { href: 'https://a.example.com' }, slots: { default: 'x' } })
    await w2.find('a').trigger('click')
    expect(w2.emitted('click')).toHaveLength(1)
  })

  it('external：target=_blank + rel=noopener noreferrer + 可访问的新窗口标识', () => {
    const w = mount(BzLink, {
      props: { href: 'https://ext.example.com', external: true },
      slots: { default: '官网' },
    })
    const a = w.find('a')
    expect(a.attributes('target')).toBe('_blank')
    expect(a.attributes('rel')).toBe('noopener noreferrer')
    // 可见文本之外必须有无障碍补充（视觉隐藏文案，不靠图标单独承载）
    const hint = w.find('.bz-link__external-hint')
    expect(hint.exists()).toBe(true)
    expect(hint.text()).toContain('新窗口')
  })

  it('非 external 的 a 不带 target/rel', () => {
    const w = mount(BzLink, { props: { href: '/x' }, slots: { default: 'x' } })
    expect(w.find('a').attributes('target')).toBeUndefined()
    expect(w.find('a').attributes('rel')).toBeUndefined()
    expect(w.find('.bz-link__external-hint').exists()).toBe(false)
  })

  it('tone 语义类：默认 normal，primary/danger 可切换', () => {
    const w = mount(BzLink, { slots: { default: 'x' } })
    expect(w.classes()).toContain('bz-link--normal')
    const w2 = mount(BzLink, { props: { tone: 'primary' }, slots: { default: 'x' } })
    expect(w2.classes()).toContain('bz-link--primary')
    const w3 = mount(BzLink, { props: { tone: 'danger' }, slots: { default: 'x' } })
    expect(w3.classes()).toContain('bz-link--danger')
  })

  it('underline：默认 hover 档不加修饰类；true→always 类；never→never 类；false→hover（等价默认）', () => {
    const def = mount(BzLink, { slots: { default: 'x' } })
    expect(def.classes()).not.toContain('bz-link--underline-always')
    expect(def.classes()).not.toContain('bz-link--underline-never')

    const always = mount(BzLink, { props: { underline: true }, slots: { default: 'x' } })
    expect(always.classes()).toContain('bz-link--underline-always')

    const never = mount(BzLink, { props: { underline: 'never' }, slots: { default: 'x' } })
    expect(never.classes()).toContain('bz-link--underline-never')

    const hover = mount(BzLink, { props: { underline: false }, slots: { default: 'x' } })
    expect(hover.classes()).not.toContain('bz-link--underline-always')
    expect(hover.classes()).not.toContain('bz-link--underline-never')
  })

  it('disabled：aria-disabled=true、移出 Tab 序（tabindex=-1）、click 不冒发', async () => {
    const w = mount(BzLink, { props: { disabled: true }, slots: { default: '删除' } })
    const btn = w.find('button')
    expect(btn.attributes('aria-disabled')).toBe('true')
    expect(btn.attributes('tabindex')).toBe('-1')
    await btn.trigger('click')
    expect(w.emitted('click')).toBeUndefined()
    expect(w.classes()).toContain('bz-link--disabled')
  })

  it('disabled 的 a 形态同样移出 Tab 序且不触发 click', async () => {
    const w = mount(BzLink, { props: { href: '/x', disabled: true }, slots: { default: 'x' } })
    const a = w.find('a')
    expect(a.attributes('tabindex')).toBe('-1')
    expect(a.attributes('aria-disabled')).toBe('true')
    await a.trigger('click')
    expect(w.emitted('click')).toBeUndefined()
  })

  it('$attrs 显式落在可聚焦根元素：aria-label / title / data-*', () => {
    const w = mount(BzLink, {
      attrs: { 'aria-label': '任务详情', title: '提示', 'data-test': 'link-a' },
      slots: { default: 'x' },
    })
    const btn = w.find('button')
    expect(btn.attributes('aria-label')).toBe('任务详情')
    expect(btn.attributes('title')).toBe('提示')
    expect(btn.attributes('data-test')).toBe('link-a')
  })

  it('icon 插槽渲染在文字前，装饰性（aria-hidden）', () => {
    const w = mount(BzLink, {
      props: { tone: 'primary' },
      slots: { default: '下载模板', icon: '<svg />' },
    })
    const icon = w.find('.bz-link__icon')
    expect(icon.exists()).toBe(true)
    expect(icon.attributes('aria-hidden')).toBe('true')
    expect(icon.find('svg').exists()).toBe(true)
  })

  it('无 icon 插槽时不渲染图标容器', () => {
    const w = mount(BzLink, { slots: { default: 'x' } })
    expect(w.find('.bz-link__icon').exists()).toBe(false)
  })

  it('button 形态不额外绑定 keydown 手动触发（防 Enter/Space 双触发，键盘语义交给原生 button）', async () => {
    const w = mount(BzLink, { slots: { default: 'x' } })
    await w.find('button').trigger('keydown.enter')
    // jsdom 不会把 keydown 合成 click；若组件自行在 keydown 上触发 click 说明有双触发风险
    expect(w.emitted('click')).toBeUndefined()
    await w.find('button').trigger('keydown.space')
    expect(w.emitted('click')).toBeUndefined()
  })
})
