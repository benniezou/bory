/**
 * BzCheckTag · 行为契约（vitest + jsdom）
 * 覆盖：button 语义防表单提交、受控/非受控双模式、aria-pressed、
 * 选中非颜色线索（勾选图标）、disabled 行为、slot 保留。
 */
import { describe, it, expect, afterEach } from 'vitest'
import { mount, enableAutoUnmount } from '@vue/test-utils'
import { nextTick } from 'vue'
import BzCheckTag from '../../src/components/Bz/BzCheckTag/BzCheckTag.vue'

enableAutoUnmount(afterEach)

describe('BzCheckTag · 语义与状态', () => {
  it('渲染为 type=button 的 button（点击不触发原生表单提交）', () => {
    const w = mount(BzCheckTag, { slots: { default: '设备异常' } })
    const btn = w.find('button.bz-check-tag')
    expect(btn.exists()).toBe(true)
    expect(btn.attributes('type')).toBe('button')
    expect(btn.text()).toContain('设备异常')
  })

  it('非受控：aria-pressed 初始 false，点击后 true，且 emit update:checked / change', async () => {
    const w = mount(BzCheckTag, { props: {}, slots: { default: '质量异常' } })
    const btn = w.find('button')
    expect(btn.attributes('aria-pressed')).toBe('false')
    expect(btn.classes()).not.toContain('bz-check-tag--checked')
    await btn.trigger('click')
    expect(btn.attributes('aria-pressed')).toBe('true')
    expect(btn.classes()).toContain('bz-check-tag--checked')
    expect(w.emitted('update:checked')).toEqual([[true]])
    expect(w.emitted('change')).toEqual([[true]])
    // 再点取消选中
    await btn.trigger('click')
    expect(btn.attributes('aria-pressed')).toBe('false')
    expect(w.emitted('update:checked')).toEqual([[true], [false]])
    expect(w.emitted('change')).toEqual([[true], [false]])
  })

  it('受控：外部不更新 checked 时视图不自变，但仍上报事件', async () => {
    const w = mount(BzCheckTag, { props: { checked: true } })
    const btn = w.find('button')
    expect(btn.attributes('aria-pressed')).toBe('true')
    await btn.trigger('click')
    expect(w.emitted('update:checked')).toEqual([[false]])
    expect(w.emitted('change')).toEqual([[false]])
    expect(btn.attributes('aria-pressed')).toBe('true')
    expect(btn.classes()).toContain('bz-check-tag--checked')
  })

  it('受控：父级回写 checked prop 后状态跟随（v-model:checked 路径）', async () => {
    const w = mount(BzCheckTag, { props: { checked: false } })
    await w.setProps({ checked: true })
    expect(w.find('button').attributes('aria-pressed')).toBe('true')
    await nextTick()
  })

  it('选中态带勾选图标（非颜色视觉线索），未选中时无图标', () => {
    const checked = mount(BzCheckTag, { props: { checked: true } })
    const icon = checked.find('.bz-check-tag__icon')
    expect(icon.exists()).toBe(true)
    expect(icon.attributes('aria-hidden')).toBe('true')
    const unchecked = mount(BzCheckTag, { props: { checked: false } })
    expect(unchecked.find('.bz-check-tag__icon').exists()).toBe(false)
  })

  it('disabled：不可点、不发事件、原生 disabled 属性', async () => {
    const w = mount(BzCheckTag, { props: { disabled: true } })
    const btn = w.find('button')
    expect(btn.attributes('disabled')).toBeDefined()
    await btn.trigger('click')
    expect(w.emitted('update:checked')).toBeUndefined()
    expect(w.emitted('change')).toBeUndefined()
    expect(btn.classes()).toContain('bz-check-tag--disabled')
  })

  it('attrs 透传与 slot 内容保留', () => {
    const w = mount(BzCheckTag, {
      props: { 'data-testid': 'family-chip' },
      slots: { default: '<span class="inner">安全异常</span>' },
    })
    expect(w.find('button').attributes('data-testid')).toBe('family-chip')
    expect(w.find('.inner').exists()).toBe(true)
  })
})
