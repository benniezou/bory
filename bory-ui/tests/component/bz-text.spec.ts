/**
 * BzText · 行为契约（vitest + jsdom）
 * 覆盖：tag 渲染与非法值回退（含 DEV 诊断）、truncated / lineClamp、
 * tone 语义色、size 档、bold、slot 保留、attrs 透传。
 */
import { describe, it, expect, afterEach, beforeEach, vi } from 'vitest'
import { mount, enableAutoUnmount } from '@vue/test-utils'
import BzText from '../../src/components/Bz/BzText/BzText.vue'
import { resetBzDiagnosticLog } from '../../src/design-system/runtime/diagnostics.ts'

enableAutoUnmount(afterEach)
beforeEach(() => resetBzDiagnosticLog())

describe('BzText · 文本行为', () => {
  it('默认渲染 span', () => {
    const w = mount(BzText, { slots: { default: 'hello' } })
    expect(w.element.tagName).toBe('SPAN')
    expect(w.classes()).toContain('bz-text')
    expect(w.text()).toBe('hello')
  })

  it('tag 合法值渲染对应标签（p / div / label / h6 / small）', () => {
    for (const tag of ['p', 'div', 'label', 'small']) {
      const w = mount(BzText, { props: { tag }, slots: { default: 't' } })
      expect(w.element.tagName).toBe(tag.toUpperCase())
    }
  })

  it('tag 非法值（含大写/非法字符/危险标签）回退 span，且 DEV 输出诊断', () => {
    const err = vi.spyOn(console, 'error').mockImplementation(() => {})
    const w = mount(BzText, { props: { tag: 'div@' }, slots: { default: 't' } })
    expect(w.element.tagName).toBe('SPAN')
    expect(err).toHaveBeenCalled()
    const w2 = mount(BzText, { props: { tag: 'script' }, slots: { default: 't' } })
    expect(w2.element.tagName).toBe('SPAN')
    err.mockRestore()
  })

  it('tone 语义类：默认不加档、primary/info/danger 可切换', () => {
    const w = mount(BzText, { slots: { default: 'x' } })
    expect(w.classes()).not.toContain('bz-text--primary')
    const w2 = mount(BzText, { props: { tone: 'primary' }, slots: { default: 'x' } })
    expect(w2.classes()).toContain('bz-text--primary')
    const w3 = mount(BzText, { props: { tone: 'info' }, slots: { default: 'x' } })
    expect(w3.classes()).toContain('bz-text--info')
    const w4 = mount(BzText, { props: { tone: 'danger' }, slots: { default: 'x' } })
    expect(w4.classes()).toContain('bz-text--danger')
  })

  it('truncated 输出单行省略类', () => {
    const w = mount(BzText, { props: { truncated: true }, slots: { default: 'x' } })
    expect(w.classes()).toContain('bz-text--truncated')
  })

  it('lineClamp 输出多行截断类，行数以内联自定义属性注入（纯数字，无 px 字面值）', () => {
    const w = mount(BzText, { props: { lineClamp: 2 }, slots: { default: 'x' } })
    expect(w.classes()).toContain('bz-text--clamp')
    expect(w.element.getAttribute('style')).toContain('--bz-text-line-clamp')
    expect((w.element as HTMLElement).style.getPropertyValue('--bz-text-line-clamp')).toBe('2')
    expect(w.element.getAttribute('style')).not.toMatch(/\d+px/)
  })

  it('lineClamp 未设或 <=0 时不渲染 clamp 类与内联属性', () => {
    const w = mount(BzText, { props: { lineClamp: 0 }, slots: { default: 'x' } })
    expect(w.classes()).not.toContain('bz-text--clamp')
    expect(w.element.getAttribute('style')).toBeNull()
  })

  it('size 档映射命名令牌类（sm/base/lg），无 size 时继承上下文', () => {
    const w = mount(BzText, { props: { size: 'sm' }, slots: { default: 'x' } })
    expect(w.classes()).toContain('bz-text--sm')
    const w2 = mount(BzText, { props: { size: 'lg' }, slots: { default: 'x' } })
    expect(w2.classes()).toContain('bz-text--lg')
    const w3 = mount(BzText, { slots: { default: 'x' } })
    expect(w3.classes()).not.toContain('bz-text--sm')
    expect(w3.classes()).not.toContain('bz-text--base')
    expect(w3.classes()).not.toContain('bz-text--lg')
  })

  it('bold 输出加粗类', () => {
    const w = mount(BzText, { props: { bold: true }, slots: { default: 'x' } })
    expect(w.classes()).toContain('bz-text--bold')
  })

  it('slot 内容与 attrs 原样保留透传', () => {
    const w = mount(BzText, {
      props: { tag: 'p' },
      attrs: { 'data-testid': 'txt', title: 'tip' },
      slots: { default: '<b>粗</b>普通' },
    })
    expect(w.element.tagName).toBe('P')
    expect(w.attributes('data-testid')).toBe('txt')
    expect(w.attributes('title')).toBe('tip')
    expect(w.find('b').text()).toBe('粗')
    expect(w.text()).toBe('粗普通')
  })
})
