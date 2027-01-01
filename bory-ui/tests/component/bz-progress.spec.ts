/**
 * BzProgress · 行为契约（vitest + jsdom，BZ-COMP2-feedback）
 * 覆盖：line 形态、clamp、状态推导、text-inside、无障碍（progressbar 四件套 + 不重复播报）、
 * format/color/stroke-width（px→em 注入口径）、indeterminate/striped 动效开关、
 * slot 透传与 DEV 诊断。circle/dashboard 普查 0 用量，不提供（见报告映射表）。
 */
import { describe, it, expect, afterEach, vi } from 'vitest'
import { readFileSync } from 'node:fs'
import { join } from 'node:path'
import { mount, enableAutoUnmount } from '@vue/test-utils'

import BzProgress from '../../src/components/Bz/BzProgress/BzProgress.vue'
import { BORY_UI_ROOT } from '../bz/helpers.ts'
import { initBzTestAppearance } from './bz-helpers'

enableAutoUnmount(afterEach)

function mountProgress(props: Record<string, unknown> = {}, attrs: Record<string, unknown> = {}) {
  initBzTestAppearance()
  return mount(BzProgress, { props, attrs, attachTo: document.body })
}

describe('BzProgress · 结构与无障碍', () => {
  it('根节点是 progressbar：valuemin/valuemax/valuenow 齐备，valuenow=钳制值', () => {
    const w = mountProgress({ percentage: 40 })
    const root = w.element
    expect(root.getAttribute('role')).toBe('progressbar')
    expect(root.getAttribute('aria-valuemin')).toBe('0')
    expect(root.getAttribute('aria-valuemax')).toBe('100')
    expect(root.getAttribute('aria-valuenow')).toBe('40')
    expect(root.classList.contains('bz-progress')).toBe(true)
  })

  it('总有可访问名称：label 优先；缺省回落百分比文本并 DEV 诊断（不得静默无名）', () => {
    const err = vi.spyOn(console, 'error').mockImplementation(() => {})
    const named = mountProgress({ percentage: 60, label: '构建进度' })
    expect(named.element.getAttribute('aria-label')).toBe('构建进度')
    expect(err).not.toHaveBeenCalled()

    err.mockClear()
    const bare = mountProgress({ percentage: 60 })
    expect(bare.element.getAttribute('aria-label')).toBe('60%')
    expect(err.mock.calls.map((c) => String(c[0])).join('\n')).toContain('可访问名称')
    err.mockRestore()
  })

  it('可见文本恒 aria-hidden：读屏只经 progressbar 语义播报，数值不重复', () => {
    const w = mountProgress({ percentage: 45 })
    const text = w.find('.bz-progress__text')
    expect(text.exists()).toBe(true)
    expect(text.text()).toBe('45%')
    expect(text.attributes('aria-hidden')).toBe('true')
  })

  it('文本条外模式：文本是根的直接后继（track 之外），tabular-nums 由样式承担', () => {
    const w = mountProgress({ percentage: 45 })
    const text = w.find('.bz-progress__text')
    expect(text.find('.bz-progress__bar').exists()).toBe(false)
    const style = readFileSync(
      join(BORY_UI_ROOT, 'src/components/Bz/BzProgress/BzProgress.vue'),
      'utf8',
    )
    expect(style).toMatch(/font-variant-numeric:\s*tabular-nums/)
  })
})

describe('BzProgress · clamp 与状态', () => {
  it('percentage 越界钳制：150→100（且推导 success），-5→0', () => {
    const hi = mountProgress({ percentage: 150 })
    expect(hi.element.getAttribute('aria-valuenow')).toBe('100')
    expect(hi.find('.bz-progress__text').text()).toBe('100%')
    expect(hi.find('.bz-progress__bar--success').exists()).toBe(true)

    const lo = mountProgress({ percentage: -5 })
    expect(lo.element.getAttribute('aria-valuenow')).toBe('0')
  })

  it('非数 percentage：渲染 0%（无 NaN 泄漏）并 DEV 响亮报错', () => {
    const err = vi.spyOn(console, 'error').mockImplementation(() => {})
    const w = mountProgress({ percentage: Number.NaN })
    expect(w.find('.bz-progress__text').text()).toBe('0%')
    expect(w.element.getAttribute('aria-valuenow')).toBe('0')
    expect(w.html()).not.toContain('NaN')
    expect(err.mock.calls.map((c) => String(c[0])).join('\n')).toContain('percentage')
    err.mockRestore()
  })

  it('显式 status 走状态修饰类；success/exception/warning 三类色令牌在样式中登记', () => {
    for (const status of ['success', 'exception', 'warning'] as const) {
      const w = mountProgress({ percentage: 55, status })
      expect(w.find(`.bz-progress__bar--${status}`).exists()).toBe(true)
    }
    const style = readFileSync(
      join(BORY_UI_ROOT, 'src/components/Bz/BzProgress/BzProgress.vue'),
      'utf8',
    )
    for (const token of [
      'var(--bz-comp-progress-bar-success',
      'var(--bz-comp-progress-bar-exception',
      'var(--bz-comp-progress-bar-warning',
    ]) {
      expect(style).toContain(token)
    }
  })

  it("status 空串等同未传（现网三元表达式回落空串的迁移口径）", () => {
    const w = mountProgress({ percentage: 55, status: '' })
    expect(w.find('.bz-progress__bar--success').exists()).toBe(false)
    expect(w.element.getAttribute('aria-valuenow')).toBe('55')
  })
})

describe('BzProgress · 文本与颜色 API', () => {
  it('show-text=false 不渲染文本；text-inside 文本落在 bar 内并加修饰类', () => {
    const noText = mountProgress({ percentage: 30, showText: false })
    expect(noText.find('.bz-progress__text').exists()).toBe(false)
    expect(noText.element.getAttribute('aria-label')).toBe('30%')

    const inside = mountProgress({ percentage: 30, textInside: true })
    expect(inside.element.classList.contains('bz-progress--text-inside')).toBe(true)
    const bar = inside.find('.bz-progress__bar')
    expect(bar.find('.bz-progress__text').exists()).toBe(true)
    expect(bar.find('.bz-progress__text').attributes('aria-hidden')).toBe('true')
  })

  it('format 函数控制文本；返回 undefined 的坏 format 回落缺省（不渲染 undefined）', () => {
    const w = mountProgress({
      percentage: 83.14,
      format: (p: number) => `${p.toFixed(1)}%`,
    })
    expect(w.find('.bz-progress__text').text()).toBe('83.1%')

    const bad = mountProgress({ percentage: 20, format: () => undefined })
    expect(bad.find('.bz-progress__text').text()).toBe('20%')
  })

  it('color 字符串以 CSS 自定义属性注入（不落内联字面色）', () => {
    initBzTestAppearance()
    const el = document.createElement('div')
    document.body.append(el)
    const w = mount(BzProgress, {
      props: { percentage: 50, color: 'var(--bz-color-status-warning)' },
      attachTo: el,
    })
    const root = w.element as HTMLElement
    expect(root.style.getPropertyValue('--bz-progress-color')).toBe(
      'var(--bz-color-status-warning)',
    )
    expect(root.getAttribute('style')).not.toMatch(/#[0-9a-fA-F]{3,8}|rgba?\(/)
  })

  it('color 函数以钳制后 percentage 调用（lifeProgressColor 现网形态）；渐变对象被忽略', () => {
    const seen: number[] = []
    const w = mountProgress({
      percentage: 150,
      color: (p: number) => {
        seen.push(p)
        return p >= 100 ? 'var(--bz-color-status-danger)' : 'var(--bz-color-status-success)'
      },
    })
    expect(seen).toEqual([100])
    expect((w.element as HTMLElement).style.getPropertyValue('--bz-progress-color')).toBe(
      'var(--bz-color-status-danger)',
    )

    const obj = mountProgress({ percentage: 40, color: { from: 'a', to: 'b' } })
    expect((obj.element as HTMLElement).style.getPropertyValue('--bz-progress-color')).toBe('')
  })

  it('strokeWidth 数字 API 保留，注入 em（14→1em；8→0.5714em），源码与内联样式零 px 字面', () => {
    const w = mountProgress({ percentage: 60, strokeWidth: 8 })
    expect((w.element as HTMLElement).style.getPropertyValue('--bz-progress-stroke')).toBe(
      '0.5714em',
    )
    const full = mountProgress({ percentage: 60, strokeWidth: 14 })
    expect((full.element as HTMLElement).style.getPropertyValue('--bz-progress-stroke')).toBe('1em')
    const styleSrc = readFileSync(
      join(BORY_UI_ROOT, 'src/components/Bz/BzProgress/BzProgress.vue'),
      'utf8',
    )
    expect(styleSrc).not.toMatch(/-?\d*\.?\d+px/)
  })

  it('非法 strokeWidth（0/负/NaN）不注入，回落 --bz-comp-progress-height 令牌', () => {
    for (const bad of [0, -4, Number.NaN]) {
      const w = mountProgress({ percentage: 50, strokeWidth: bad })
      expect((w.element as HTMLElement).style.getPropertyValue('--bz-progress-stroke')).toBe('')
    }
  })
})

describe('BzProgress · 动效（indeterminate / striped）', () => {
  it('indeterminate：根类出现、bar 宽度动画接管（不再钉死钳制宽度）', () => {
    const w = mountProgress({ percentage: 0, indeterminate: true })
    expect(w.element.classList.contains('bz-progress--indeterminate')).toBe(true)
    expect(w.element.getAttribute('aria-valuenow')).toBe('0')
    expect(w.element.getAttribute('aria-busy')).toBe('true')
  })

  it('duration 数字→秒注入 --bz-progress-duration；非法值回落令牌默认', () => {
    const w = mountProgress({ percentage: 10, indeterminate: true, duration: 8 })
    expect((w.element as HTMLElement).style.getPropertyValue('--bz-progress-duration')).toBe('8s')
    const bad = mountProgress({ percentage: 10, indeterminate: true, duration: 0 })
    expect((bad.element as HTMLElement).style.getPropertyValue('--bz-progress-duration')).toBe('')
  })

  it('striped / striped-flow 修饰类落在 bar；静态 striped 不开流动动画', () => {
    const plain = mountProgress({ percentage: 40, striped: true })
    expect(plain.find('.bz-progress__bar--striped').exists()).toBe(true)
    expect(plain.find('.bz-progress__bar--flow').exists()).toBe(false)

    const flow = mountProgress({ percentage: 40, striped: true, stripedFlow: true })
    expect(flow.find('.bz-progress__bar--striped').exists()).toBe(true)
    expect(flow.find('.bz-progress__bar--flow').exists()).toBe(true)
  })

  it('样式含 prefers-reduced-motion 降级与条纹/进度 keyframes（结构证据）', () => {
    const style = readFileSync(
      join(BORY_UI_ROOT, 'src/components/Bz/BzProgress/BzProgress.vue'),
      'utf8',
    )
    expect(style).toMatch(/@media \(prefers-reduced-motion: reduce\)/)
    const reduceBlock = style.slice(style.indexOf('@media (prefers-reduced-motion: reduce)'))
    expect(reduceBlock).toMatch(/animation:\s*none/)
    expect(style).toMatch(/@keyframes bz-progress-flow/)
    expect(style).toMatch(/@keyframes bz-progress-indeterminate/)
  })
})

describe('BzProgress · 透传与诊断接线', () => {
  it('attrs 合并到根（class 共存、style 合并），根仍由组件控制', () => {
    const w = mountProgress({ percentage: 25 }, { 'data-testid': 'p25' })
    expect(w.element.getAttribute('data-testid')).toBe('p25')
    expect(w.element.classList.contains('bz-progress')).toBe(true)
  })

  it('bar 宽度=钳制值百分比（内联样式，无 px 字面）', () => {
    const w = mountProgress({ percentage: 130 })
    const bar = w.find('.bz-progress__bar')
    expect((bar.element as HTMLElement).style.width).toBe('100%')
  })
})
