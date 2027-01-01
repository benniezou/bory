/**
 * BzColorPicker · 行为契约（vitest + jsdom）
 * 覆盖：可访问名称含具体色值、hex 归一化（缩写/非法）、弹层开合与 Esc/外点/焦点还原、
 * predefine 预设按钮、原生 <input type=color> 受控、change 确认语义、disabled、全局监听清理。
 */
import { describe, it, expect, vi, afterEach } from 'vitest'
import { mount, enableAutoUnmount } from '@vue/test-utils'
import BzColorPicker from '../../src/components/Bz/BzColorPicker/BzColorPicker.vue'

enableAutoUnmount(afterEach)

const PRESETS = ['#1D4ED8', '#1E40AF', '#3B82F6', '#059669']

describe('BzColorPicker · 触发器与可访问名称', () => {
  it('触发器是可聚焦 button，含 aria-haspopup / aria-expanded', () => {
    const w = mount(BzColorPicker, { props: { modelValue: '#3b82f6' } })
    const btn = w.find('button.bz-color-picker__trigger')
    expect(btn.exists()).toBe(true)
    expect(btn.attributes('type')).toBe('button')
    expect(btn.attributes('aria-haspopup')).toBe('dialog')
    expect(btn.attributes('aria-expanded')).toBe('false')
  })

  it('aria-label 含当前色值具体文本；空值时为未选择', () => {
    const filled = mount(BzColorPicker, { props: { modelValue: '#3B82F6' } })
    expect(filled.find('button').attributes('aria-label')).toContain('#3b82f6')
    const empty = mount(BzColorPicker, {})
    expect(empty.find('button').attributes('aria-label')).toContain('未选择')
  })

  it('缩写 hex 归一为 6 位小写并展示', () => {
    const w = mount(BzColorPicker, { props: { modelValue: '#abc' } })
    expect(w.find('button').attributes('aria-label')).toContain('#aabbcc')
    expect(w.find('.bz-color-picker__label').text()).toBe('#aabbcc')
  })

  it('非法色值按未选择处理', () => {
    const w = mount(BzColorPicker, { props: { modelValue: 'not-a-color' } })
    expect(w.find('.bz-color-picker__label').text()).toBe('未选择')
    expect(w.find('button').attributes('aria-label')).toContain('未选择')
  })

  it('色值经 CSS 自定义属性注入色块，不写死在样式里', () => {
    const w = mount(BzColorPicker, { props: { modelValue: '#3b82f6' } })
    const style = w.find('button.bz-color-picker__trigger').attributes('style') ?? ''
    expect(style).toContain('--bz-color-picker-value: #3b82f6')
    const empty = mount(BzColorPicker, {})
    expect(empty.find('button').attributes('style') ?? '').toContain(
      '--bz-color-picker-value: var(--bz-comp-color-picker-empty-bg)',
    )
  })
})

describe('BzColorPicker · 弹层开合', () => {
  it('点击触发器打开面板：role=dialog，含原生 color 输入；再点或 Esc 关闭', async () => {
    const w = mount(BzColorPicker, { props: { modelValue: '#3b82f6' } })
    const btn = w.find('button.bz-color-picker__trigger')
    await btn.trigger('click')
    expect(btn.attributes('aria-expanded')).toBe('true')
    const panel = w.find('.bz-color-picker__panel')
    expect(panel.exists()).toBe(true)
    expect(panel.attributes('role')).toBe('dialog')
    expect(w.find('input[type="color"]').exists()).toBe(true)
    await w.trigger('keydown', { key: 'Escape' })
    expect(w.find('.bz-color-picker__panel').exists()).toBe(false)
    expect(btn.attributes('aria-expanded')).toBe('false')
  })

  it('Esc 关闭后焦点还原到触发器', async () => {
    const w = mount(BzColorPicker, {
      props: { modelValue: '#3b82f6', predefine: PRESETS },
      attachTo: document.body,
    })
    const btn = w.find('button.bz-color-picker__trigger')
    await btn.trigger('click')
    // jsdom 中 input[type=color] 不可聚焦，改聚焦面板内预设按钮验证还原
    const preset = w.findAll('.bz-color-picker__preset')[0]
    preset.element.focus()
    expect(document.activeElement).toBe(preset.element)
    await w.trigger('keydown', { key: 'Escape' })
    expect(document.activeElement).toBe(btn.element)
  })

  it('外部 mousedown 关闭面板；面板内不关闭', async () => {
    const w = mount(BzColorPicker, { props: { modelValue: null, predefine: PRESETS } })
    await w.find('button.bz-color-picker__trigger').trigger('click')
    const preset = w.findAll('.bz-color-picker__preset')[1]
    preset.element.dispatchEvent(new Event('mousedown', { bubbles: true }))
    expect(w.find('.bz-color-picker__panel').exists()).toBe(true)
    document.body.dispatchEvent(new Event('mousedown', { bubbles: true }))
    await w.vm.$nextTick()
    expect(w.find('.bz-color-picker__panel').exists()).toBe(false)
  })

  it('打开状态下卸载，document mousedown 监听被清理', async () => {
    const removeSpy = vi.spyOn(document, 'removeEventListener')
    const w = mount(BzColorPicker, { props: { modelValue: '#3b82f6' } })
    await w.find('button.bz-color-picker__trigger').trigger('click')
    w.unmount()
    const removed = removeSpy.mock.calls.filter(([type]) => type === 'mousedown')
    expect(removed.length).toBeGreaterThanOrEqual(1)
    removeSpy.mockRestore()
  })
})

describe('BzColorPicker · 取值与 change 语义', () => {
  it('predefine 渲染为带可访问名称的按钮，点击后 emit update:modelValue + change 并关闭', async () => {
    const w = mount(BzColorPicker, { props: { modelValue: null, predefine: PRESETS } })
    await w.find('button.bz-color-picker__trigger').trigger('click')
    const presets = w.findAll('.bz-color-picker__preset')
    expect(presets).toHaveLength(4)
    expect(presets[0].attributes('aria-label')).toContain('#1d4ed8')
    expect(presets[0].attributes('type')).toBe('button')
    await presets[2].trigger('click')
    expect(w.emitted('update:modelValue')).toEqual([['#3b82f6']])
    expect(w.emitted('change')).toEqual([['#3b82f6']])
    expect(w.find('.bz-color-picker__panel').exists()).toBe(false)
  })

  it('非法 predefine 项被过滤', async () => {
    const w = mount(BzColorPicker, {
      props: { modelValue: null, predefine: ['#fff', 'oops', 42] },
    })
    await w.find('button.bz-color-picker__trigger').trigger('click')
    const presets = w.findAll('.bz-color-picker__preset')
    expect(presets).toHaveLength(1)
    expect(presets[0].attributes('aria-label')).toContain('#ffffff')
  })

  it('原生输入：input 实时同步 modelValue，change 时才 emit change（确认语义）', async () => {
    const w = mount(BzColorPicker, { props: { modelValue: '#3b82f6' } })
    await w.find('button.bz-color-picker__trigger').trigger('click')
    const native = w.find('input[type="color"]')
    native.element.value = '#059669'
    await native.trigger('input')
    expect(w.emitted('update:modelValue')).toEqual([['#059669']])
    expect(w.emitted('change')).toBeUndefined()
    await native.trigger('change')
    expect(w.emitted('change')).toEqual([['#059669']])
    expect(w.find('.bz-color-picker__panel').exists()).toBe(false)
  })

  it('v-model 受控：外部回写后展示跟随，且带 name 时渲染隐藏域供原生表单提交', async () => {
    const w = mount(BzColorPicker, { props: { modelValue: '#3b82f6', name: 'accent' } })
    const hidden = w.find('input[type="hidden"]')
    expect(hidden.exists()).toBe(true)
    expect(hidden.attributes('name')).toBe('accent')
    expect(hidden.attributes('value')).toBe('#3b82f6')
    await w.setProps({ modelValue: '#059669' })
    expect(w.find('.bz-color-picker__label').text()).toBe('#059669')
  })
})

describe('BzColorPicker · 禁用态', () => {
  it('disabled：原生 disabled + aria-disabled，点击不弹层', async () => {
    const w = mount(BzColorPicker, { props: { modelValue: '#3b82f6', disabled: true } })
    const btn = w.find('button.bz-color-picker__trigger')
    expect(btn.attributes('disabled')).toBeDefined()
    expect(btn.attributes('aria-disabled')).toBe('true')
    await btn.trigger('click')
    expect(w.find('.bz-color-picker__panel').exists()).toBe(false)
    expect(w.classes()).toContain('bz-color-picker--disabled')
  })
})
