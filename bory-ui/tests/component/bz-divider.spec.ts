/**
 * BzDivider 行为契约（BZ-COMP/tabs 批次）
 * ---------------------------------------------------------------
 * 覆盖：横竖方向、文字位置（left/center/right）、内容插槽、
 *       装饰态 aria-hidden、语义态 role=separator + aria-orientation、dashed。
 */
import { describe, it, expect, beforeEach, afterEach } from 'vitest'
import { h } from 'vue'
import { mount, enableAutoUnmount } from '@vue/test-utils'
import BzDivider from '../../src/components/Bz/BzDivider/BzDivider.vue'
import { initBzTestAppearance } from './bz-helpers'

enableAutoUnmount(afterEach)

function mountDivider(props: Record<string, unknown> = {}, text?: string) {
  return mount(BzDivider, {
    props,
    slots: text === undefined ? {} : { default: () => text },
    attachTo: document.body,
  })
}

beforeEach(() => {
  initBzTestAppearance()
})

afterEach(() => {
  document.body.innerHTML = ''
})

describe('BzDivider', () => {
  it('默认水平：根类 bz-divider，无 vertical 类', () => {
    const wrapper = mountDivider()
    expect(wrapper.classes()).toContain('bz-divider')
    expect(wrapper.classes()).not.toContain('bz-divider--vertical')
  })

  it('纯装饰（无文字插槽）：aria-hidden，不带 role=separator', () => {
    const wrapper = mountDivider()
    expect(wrapper.attributes('aria-hidden')).toBe('true')
    expect(wrapper.attributes('role')).toBeUndefined()
    expect(wrapper.find('.bz-divider__text').exists()).toBe(false)
  })

  it('带文字（语义分隔）：role=separator + aria-orientation=horizontal，文字渲染于 __text', () => {
    const wrapper = mountDivider({}, '基本信息')
    expect(wrapper.attributes('role')).toBe('separator')
    expect(wrapper.attributes('aria-orientation')).toBe('horizontal')
    expect(wrapper.attributes('aria-hidden')).toBeUndefined()
    const text = wrapper.find('.bz-divider__text')
    expect(text.exists()).toBe(true)
    expect(text.text()).toBe('基本信息')
  })

  it('direction=vertical：vertical 类 + aria-orientation=vertical', () => {
    const wrapper = mountDivider({ direction: 'vertical' }, '竖')
    expect(wrapper.classes()).toContain('bz-divider--vertical')
    expect(wrapper.attributes('aria-orientation')).toBe('vertical')
  })

  it('content-position：left/right 产出对应类，默认 center 不加位置类', () => {
    const left = mountDivider({ contentPosition: 'left' }, 'L')
    expect(left.classes()).toContain('bz-divider--left')
    const right = mountDivider({ contentPosition: 'right' }, 'R')
    expect(right.classes()).toContain('bz-divider--right')
    const center = mountDivider({}, 'C')
    expect(center.classes()).not.toContain('bz-divider--left')
    expect(center.classes()).not.toContain('bz-divider--right')
  })

  it('dashed：虚线类（对齐 EP border-style=dashed 的常用形态）', () => {
    const wrapper = mountDivider({ dashed: true })
    expect(wrapper.classes()).toContain('bz-divider--dashed')
  })

  it('内容插槽为节点时正常渲染（不仅字符串）', () => {
    const wrapper = mountDivider({}, undefined)
    const w = mount(BzDivider, {
      slots: { default: () => h('span', { class: 'icon-probe' }, '★ 标题') },
      attachTo: document.body,
    })
    expect(w.find('.icon-probe').exists()).toBe(true)
    expect(wrapper.exists()).toBe(true)
  })

  it('调用方 class 透传到根', () => {
    const wrapper = mount(BzDivider, { props: { class: 'form-divider' }, attachTo: document.body })
    expect(wrapper.classes()).toContain('form-divider')
    expect(wrapper.classes()).toContain('bz-divider')
  })
})
