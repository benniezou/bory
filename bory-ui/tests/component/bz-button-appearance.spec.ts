/**
 * BzButton · appearance（solid / plain / link）契约测试
 * 上位依据：EP-10-05A-D17-SIZE-AXIS-AUDIT-20270101 + appearance 契约修订稿 V1.0
 */
import { describe, it, expect } from 'vitest'
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { mount } from '@vue/test-utils'
import { BzButton } from '../../src/components/Bz/BzButton/index.ts'

const SFC = readFileSync(resolve(__dirname, '../../src/components/Bz/BzButton/BzButton.vue'), 'utf8')
const TYPES = readFileSync(resolve(__dirname, '../../src/components/Bz/BzButton/BzButton.types.ts'), 'utf8')

describe('BzButton · appearance', () => {
  it('默认 solid：不加 plain/link 类名（既有调用点 DOM 零变化）', () => {
    const wrapper = mount(BzButton, { slots: { default: '保存' } })
    expect(wrapper.classes()).not.toContain('bz-button--plain')
    expect(wrapper.classes()).not.toContain('bz-button--link')
    expect(wrapper.classes()).toContain('bz-button--secondary')
  })

  it('appearance=plain 落到 bz-button--plain，并与 variant 组合共存', () => {
    const wrapper = mount(BzButton, { props: { appearance: 'plain', variant: 'primary' }, slots: { default: '导出' } })
    expect(wrapper.classes()).toContain('bz-button--plain')
    expect(wrapper.classes()).toContain('bz-button--primary')
    expect(wrapper.text()).toContain('导出')
  })

  it('appearance=link 落到 bz-button--link，danger 组合仍保留 variant 类', () => {
    const wrapper = mount(BzButton, { props: { appearance: 'link', variant: 'danger' }, slots: { default: '删除' } })
    expect(wrapper.classes()).toContain('bz-button--link')
    expect(wrapper.classes()).toContain('bz-button--danger')
  })

  it('link + disabled：原生 disabled 与 aria-disabled 同时成立', () => {
    const wrapper = mount(BzButton, { props: { appearance: 'link', disabled: true }, slots: { default: '删除' } })
    const el = wrapper.element as HTMLButtonElement
    expect(el.disabled).toBe(true)
    expect(el.getAttribute('aria-disabled')).toBe('true')
  })

  it('link 仍渲染 #icon 插槽容器（图标布局不受 appearance 影响）', () => {
    const wrapper = mount(BzButton, { props: { appearance: 'link' }, slots: { default: '刷新', icon: '<svg />' } })
    expect(wrapper.find('.bz-button__icon').exists()).toBe(true)
  })

  it('源码守卫：link 用 height:auto，样式内不存在字面量高度档', () => {
    expect(SFC).toContain('.bz-button--link')
    expect(SFC).toMatch(/\.bz-button--link\s*\{[^}]*height:\s*auto/)
    const style = (SFC.match(/<style[\s\S]*?<\/style>/) || [''])[0]
    expect(style).not.toMatch(/(^|\n)\s*height\s*:\s*\d+px/)
  })

  it('源码守卫：types 不含控件高度成员（D17-b 冻结）', () => {
    expect(TYPES).not.toMatch(/^\s*(size|controlSize|buttonSize|controlHeight)\??\s*:/m)
    expect(TYPES).toContain("appearance?: BzButtonAppearance")
  })
})
