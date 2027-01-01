/**
 * BzSlider · 行为契约（vitest + jsdom）
 * 覆盖：slider 语义 aria 全量、clamp/snap、键盘逐键（←/→/↑/↓/PageUp/PageDown/Home/End）、
 * range 双柄独立语义与互钳、指针拖拽（含卸载清理）、marks、禁用态。
 */
import { describe, it, expect, vi, afterEach } from 'vitest'
import { mount, enableAutoUnmount, DOMWrapper } from '@vue/test-utils'
import BzSlider from '../../src/components/Bz/BzSlider/BzSlider.vue'

enableAutoUnmount(afterEach)

/** jsdom 无 PointerEvent 构造，VTU trigger 走通用 Event + 属性合并路径；此处仅注入 clientX */
function runwayRect(el: Element, left = 0, width = 200): void {
  el.getBoundingClientRect = () =>
    ({ left, top: 0, right: left + width, bottom: 20, width, height: 20, x: left, y: 0, toJSON: () => ({}) }) as DOMRect
}

function handles(w: DOMWrapper<Element>) {
  return w.findAll('[role="slider"]')
}

describe('BzSlider · 单值语义', () => {
  it('role=slider + aria-valuemin/max/now/valuetext/orientation + aria-label 完整', () => {
    const w = mount(BzSlider, { props: { modelValue: 50, ariaLabel: '栅格跨度' } })
    const h = handles(w)
    expect(h).toHaveLength(1)
    expect(h[0].attributes('aria-valuemin')).toBe('0')
    expect(h[0].attributes('aria-valuemax')).toBe('100')
    expect(h[0].attributes('aria-valuenow')).toBe('50')
    expect(h[0].attributes('aria-valuetext')).toBe('50')
    expect(h[0].attributes('aria-orientation')).toBe('horizontal')
    expect(h[0].attributes('aria-label')).toBe('栅格跨度')
    expect(h[0].attributes('tabindex')).toBe('0')
  })

  it('越界 modelValue 夹到端点，非整 step 吸附', () => {
    expect(
      mount(BzSlider, { props: { modelValue: 150 } }).find('[role="slider"]').attributes('aria-valuenow'),
    ).toBe('100')
    expect(
      mount(BzSlider, { props: { modelValue: -5 } }).find('[role="slider"]').attributes('aria-valuenow'),
    ).toBe('0')
    expect(
      mount(BzSlider, { props: { modelValue: 4, max: 10, step: 3 } })
        .find('[role="slider"]')
        .attributes('aria-valuenow'),
    ).toBe('3')
  })

  it('min/max 自定义取值（实测 RightPanel 的 1..24）', () => {
    const w = mount(BzSlider, { props: { modelValue: 12, min: 1, max: 24, step: 1 } })
    const h = w.find('[role="slider"]')
    expect(h.attributes('aria-valuemin')).toBe('1')
    expect(h.attributes('aria-valuemax')).toBe('24')
    expect(h.attributes('aria-valuenow')).toBe('12')
    const fill = w.find('.bz-slider__fill').attributes('style') ?? ''
    expect(fill).toContain(`${((12 - 1) / 23) * 100}%`)
  })

  it('填充宽度用百分比注入，不含 px 字面值', () => {
    const w = mount(BzSlider, { props: { modelValue: 50 } })
    const style = w.find('.bz-slider__fill').attributes('style') ?? ''
    expect(style).toContain('50%')
    expect(style).not.toMatch(/\dpx/)
  })

  it('marks 仅渲染刻度点（无标签），位置按百分比', () => {
    const w = mount(BzSlider, { props: { modelValue: 8, min: 1, max: 24, marks: [12] } })
    const marks = w.findAll('.bz-slider__mark')
    expect(marks).toHaveLength(1)
    expect(marks[0].attributes('style') ?? '').toContain(`${((12 - 1) / 23) * 100}%`)
  })

  it('marks 中越界/非法项被过滤', () => {
    const w = mount(BzSlider, {
      props: { modelValue: 5, min: 0, max: 10, marks: [-1, 5, 11, Number.NaN] },
    })
    expect(w.findAll('.bz-slider__mark')).toHaveLength(1)
  })
})

describe('BzSlider · 键盘路径（逐键）', () => {
  it('ArrowRight / ArrowUp 按 step 递增并 emit update + change', async () => {
    const w = mount(BzSlider, { props: { modelValue: 50, ariaLabel: 'a' } })
    const h = w.find('[role="slider"]')
    await h.trigger('keydown', { key: 'ArrowRight' })
    expect(h.attributes('aria-valuenow')).toBe('51')
    expect(w.emitted('update:modelValue')).toEqual([[51]])
    expect(w.emitted('change')).toEqual([[51]])
    await h.trigger('keydown', { key: 'ArrowUp' })
    expect(h.attributes('aria-valuenow')).toBe('52')
  })

  it('ArrowLeft / ArrowDown 按 step 递减', async () => {
    const w = mount(BzSlider, { props: { modelValue: 50, ariaLabel: 'a' } })
    const h = w.find('[role="slider"]')
    await h.trigger('keydown', { key: 'ArrowLeft' })
    expect(h.attributes('aria-valuenow')).toBe('49')
    await h.trigger('keydown', { key: 'ArrowDown' })
    expect(h.attributes('aria-valuenow')).toBe('48')
  })

  it('PageUp / PageDown 以 (max-min)/10 大步进退', async () => {
    const w = mount(BzSlider, { props: { modelValue: 50, ariaLabel: 'a' } })
    const h = w.find('[role="slider"]')
    await h.trigger('keydown', { key: 'PageUp' })
    expect(h.attributes('aria-valuenow')).toBe('60')
    await h.trigger('keydown', { key: 'PageDown' })
    expect(h.attributes('aria-valuenow')).toBe('50')
  })

  it('Home / End 直达极值', async () => {
    const w = mount(BzSlider, { props: { modelValue: 50, min: 1, max: 24, ariaLabel: 'a' } })
    const h = w.find('[role="slider"]')
    await h.trigger('keydown', { key: 'Home' })
    expect(h.attributes('aria-valuenow')).toBe('1')
    await h.trigger('keydown', { key: 'End' })
    expect(h.attributes('aria-valuenow')).toBe('24')
  })

  it('到界后继续按键不再 emit', async () => {
    const w = mount(BzSlider, { props: { modelValue: 100, ariaLabel: 'a' } })
    const h = w.find('[role="slider"]')
    await h.trigger('keydown', { key: 'ArrowRight' })
    expect(h.attributes('aria-valuenow')).toBe('100')
    expect(w.emitted('update:modelValue')).toBeUndefined()
    expect(w.emitted('change')).toBeUndefined()
  })

  it('处理过的按键调用 preventDefault，未处理键不拦截', async () => {
    const w = mount(BzSlider, { props: { modelValue: 50, ariaLabel: 'a' } })
    const h = w.find('[role="slider"]')
    const prevent = vi.fn()
    await h.trigger('keydown', { key: 'ArrowRight', preventDefault: prevent })
    expect(prevent).toHaveBeenCalled()
    const prevent2 = vi.fn()
    await h.trigger('keydown', { key: 'a', preventDefault: prevent2 })
    expect(prevent2).not.toHaveBeenCalled()
  })
})

describe('BzSlider · range 双柄', () => {
  it('两个独立 slider 语义，各自 aria 值与可访问名称', () => {
    const w = mount(BzSlider, {
      props: { modelValue: [20, 80], range: true, ariaLabel: ['下限', '上限'] },
    })
    const h = handles(w)
    expect(h).toHaveLength(2)
    expect(h[0].attributes('aria-valuenow')).toBe('20')
    expect(h[1].attributes('aria-valuenow')).toBe('80')
    expect(h[0].attributes('aria-label')).toBe('下限')
    expect(h[1].attributes('aria-label')).toBe('上限')
    const style = w.find('.bz-slider__fill').attributes('style') ?? ''
    expect(style).toContain('--bz-slider-fill-start: 20%')
    expect(style).toContain('--bz-slider-fill-size: 60%')
  })

  it('下柄键盘不能越过上柄，上柄不能越过下柄', async () => {
    const w1 = mount(BzSlider, {
      props: { modelValue: [40, 42], range: true, ariaLabel: ['下限', '上限'] },
    })
    await handles(w1)[0].trigger('keydown', { key: 'End' })
    expect(handles(w1)[0].attributes('aria-valuenow')).toBe('42')
    const w2 = mount(BzSlider, {
      props: { modelValue: [40, 42], range: true, ariaLabel: ['下限', '上限'] },
    })
    await handles(w2)[1].trigger('keydown', { key: 'Home' })
    expect(handles(w2)[1].attributes('aria-valuenow')).toBe('40')
  })
})

describe('BzSlider · 指针拖拽', () => {
  /** 组件把 move/up 监听挂在 window（指针捕获后事件仍会到达 window；jsdom 合成事件不冒泡至 window，需直接派发） */
  function windowPointerEvent(type: string, clientX?: number): void {
    const event = new Event(type) as Event & { clientX: number }
    if (clientX !== undefined) Object.assign(event, { clientX })
    window.dispatchEvent(event)
  }

  it('轨道按下即定位，pointermove 连续更新，pointerup 提交 change 一次', async () => {
    const w = mount(BzSlider, { props: { modelValue: 0, ariaLabel: 'a' } })
    const runway = w.find('.bz-slider__runway')
    runwayRect(runway.element, 0, 200)
    await runway.trigger('pointerdown', { clientX: 50, pointerId: 1 })
    // 50/200 → 25%
    const handle = w.find('[role="slider"]').element
    expect(handle.getAttribute('aria-valuenow')).toBe('25')
    windowPointerEvent('pointermove', 150)
    await w.vm.$nextTick()
    const updates = w.emitted('update:modelValue') ?? []
    expect(updates[updates.length - 1]).toEqual([75])
    // 拖拽中 aria-valuenow 已同步
    expect(handle.getAttribute('aria-valuenow')).toBe('75')
    windowPointerEvent('pointerup')
    await w.vm.$nextTick()
    const changes = w.emitted('change') ?? []
    expect(changes).toEqual([[75]])
  })

  it('拖拽起始的 pointerdown 也发生在柄上时同样生效', async () => {
    const w = mount(BzSlider, { props: { modelValue: 30, ariaLabel: 'a' } })
    const handle = w.find('[role="slider"]')
    const runway = w.find('.bz-slider__runway')
    runwayRect(runway.element, 0, 100)
    const down = new Event('pointerdown', { bubbles: true })
    Object.assign(down, { clientX: 80, pointerId: 2 })
    handle.element.dispatchEvent(down)
    await w.vm.$nextTick()
    expect(handle.attributes('aria-valuenow')).toBe('80')
    windowPointerEvent('pointerup')
    await w.vm.$nextTick()
    expect((w.emitted('change') ?? []).length).toBe(1)
  })

  it('卸载后拖拽监听被清理（再派发 pointermove 不再更新值）', async () => {
    const w = mount(BzSlider, { props: { modelValue: 0, ariaLabel: 'a' } })
    const runway = w.find('.bz-slider__runway')
    runwayRect(runway.element, 0, 100)
    await runway.trigger('pointerdown', { clientX: 50, pointerId: 3 })
    const removeSpy = vi.spyOn(window, 'removeEventListener')
    w.unmount()
    const removed = removeSpy.mock.calls.filter(([type]) => type === 'pointermove')
    expect(removed.length).toBeGreaterThanOrEqual(1)
    removeSpy.mockRestore()
    // 卸载后残留派发不得再触发任何监听
    expect(() => windowPointerEvent('pointermove', 90)).not.toThrow()
  })

  it('pointercancel 同样结束拖拽并只提交一次 change', async () => {
    const w = mount(BzSlider, { props: { modelValue: 0, ariaLabel: 'a' } })
    const runway = w.find('.bz-slider__runway')
    runwayRect(runway.element, 0, 100)
    await runway.trigger('pointerdown', { clientX: 20, pointerId: 4 })
    windowPointerEvent('pointercancel')
    await w.vm.$nextTick()
    expect(w.emitted('change')).toEqual([[20]])
    windowPointerEvent('pointerup')
    await w.vm.$nextTick()
    expect((w.emitted('change') ?? []).length).toBe(1)
  })
})

describe('BzSlider · 禁用态', () => {
  it('aria-disabled 生效、不可聚焦、键盘与拖拽均无 emit', async () => {
    const w = mount(BzSlider, { props: { modelValue: 50, disabled: true, ariaLabel: 'a' } })
    const h = w.find('[role="slider"]')
    expect(h.attributes('aria-disabled')).toBe('true')
    expect(h.attributes('tabindex')).toBe('-1')
    await h.trigger('keydown', { key: 'ArrowRight' })
    expect(w.emitted('update:modelValue')).toBeUndefined()
    const runway = w.find('.bz-slider__runway')
    runwayRect(runway.element, 0, 100)
    await runway.trigger('pointerdown', { clientX: 90, pointerId: 4 })
    expect(w.emitted('update:modelValue')).toBeUndefined()
    expect(w.classes()).toContain('bz-slider--disabled')
  })
})
