/**
 * BzSkeleton · 行为契约（vitest + jsdom，BZ-COMP2-feedback）
 * 覆盖：loading 二选一渲染（不闪双份）、rows/count 边界钳制、animated、template 插槽保留、
 * 无障碍（aria-busy + 骨架 aria-hidden）、密度与降级动效的结构证据。
 * 普查：现网仅 `:rows="6" animated` 1 处；BzSkeletonItem 独立件 0 证据，不做（见报告）。
 */
import { describe, it, expect, afterEach, vi } from 'vitest'
import { readFileSync } from 'node:fs'
import { join } from 'node:path'
import { mount, enableAutoUnmount } from '@vue/test-utils'

import BzSkeleton from '../../src/components/Bz/BzSkeleton/BzSkeleton.vue'
import { BORY_UI_ROOT } from '../bz/helpers.ts'
import { initBzTestAppearance } from './bz-helpers'

enableAutoUnmount(afterEach)

const SOURCE = readFileSync(
  join(BORY_UI_ROOT, 'src/components/Bz/BzSkeleton/BzSkeleton.vue'),
  'utf8',
)

function mountSkeleton(props: Record<string, unknown> = {}, slots: Record<string, string> = {}) {
  initBzTestAppearance()
  return mount(BzSkeleton, { props, slots: { default: '<p class="real">真内容</p>', ...slots } })
}

describe('BzSkeleton · loading 双态互斥', () => {
  it('缺省 loading=true：只渲染骨架，真内容完全不在 DOM（不闪双份）', () => {
    const w = mountSkeleton()
    expect(w.find('.bz-skeleton__placeholder').exists()).toBe(true)
    expect(w.find('.real').exists()).toBe(false)
  })

  it('loading=false：只渲染真内容，骨架节点整体消失', () => {
    const w = mountSkeleton({ loading: false })
    expect(w.find('.bz-skeleton__placeholder').exists()).toBe(false)
    expect(w.find('.real').text()).toBe('真内容')
  })

  it('loading 切换：任一时刻骨架与真内容只存在一份', async () => {
    const w = mountSkeleton({ loading: true })
    const assertSkeletonOnly = () => {
      expect(w.findAll('.bz-skeleton__placeholder')).toHaveLength(1)
      expect(w.findAll('.real')).toHaveLength(0)
    }
    assertSkeletonOnly()
    await w.setProps({ loading: false })
    expect(w.findAll('.bz-skeleton__placeholder')).toHaveLength(0)
    expect(w.findAll('.real')).toHaveLength(1)
    await w.setProps({ loading: true })
    assertSkeletonOnly()
  })
})

describe('BzSkeleton · 无障碍', () => {
  it('加载中：根 aria-busy=true，骨架容器 aria-hidden=true（闪光不读给读屏）', () => {
    const w = mountSkeleton({ loading: true })
    expect(w.attributes('aria-busy')).toBe('true')
    expect(w.find('.bz-skeleton__placeholder').attributes('aria-hidden')).toBe('true')
  })

  it('加载完成：aria-busy 撤下，真内容可达且不再带 busy', () => {
    const w = mountSkeleton({ loading: false })
    expect(w.attributes('aria-busy')).toBeUndefined()
    expect(w.find('.real').exists()).toBe(true)
  })
})

describe('BzSkeleton · rows / count 边界', () => {
  it('rows 缺省 4（EP 同值），行数=占位线条数', () => {
    const w = mountSkeleton()
    expect(w.findAll('.bz-skeleton__line')).toHaveLength(4)
    expect(w.findAll('.bz-skeleton__title')).toHaveLength(1)
  })

  it('rows=6（现网唯一取值）如实渲染 6 条', () => {
    const w = mountSkeleton({ rows: 6 })
    expect(w.findAll('.bz-skeleton__line')).toHaveLength(6)
  })

  it('rows=0：只剩标题条，没有线条（合法空骨架）', () => {
    const w = mountSkeleton({ rows: 0 })
    expect(w.findAll('.bz-skeleton__line')).toHaveLength(0)
    expect(w.findAll('.bz-skeleton__title')).toHaveLength(1)
  })

  it('rows 负数：钳到 0 并 DEV 诊断，不得渲染负循环', () => {
    const err = vi.spyOn(console, 'error').mockImplementation(() => {})
    const w = mountSkeleton({ rows: -3 })
    expect(w.findAll('.bz-skeleton__line')).toHaveLength(0)
    expect(err.mock.calls.map((c) => String(c[0])).join('\n')).toContain('rows')
    err.mockRestore()
  })

  it('rows=NaN：钳到 0 并 DEV 诊断（诊断去重按 code，单独成例）', () => {
    const err = vi.spyOn(console, 'error').mockImplementation(() => {})
    const w = mountSkeleton({ rows: Number.NaN })
    expect(w.findAll('.bz-skeleton__line')).toHaveLength(0)
    expect(err.mock.calls.map((c) => String(c[0])).join('\n')).toContain('rows')
    err.mockRestore()
  })

  it('rows 超大：钳到上限 64 并 DEV 诊断（防止打爆 DOM）', () => {
    const err = vi.spyOn(console, 'error').mockImplementation(() => {})
    const w = mountSkeleton({ rows: 1000 })
    expect(w.findAll('.bz-skeleton__line')).toHaveLength(64)
    expect(err.mock.calls.map((c) => String(c[0])).join('\n')).toContain('rows')
    err.mockRestore()
  })

  it('rows 小数向下取整（2.7 → 2）', () => {
    const w = mountSkeleton({ rows: 2.7 })
    expect(w.findAll('.bz-skeleton__line')).toHaveLength(2)
  })

  it('count=2：重复两组骨架（title+lines 各双份）', () => {
    const w = mountSkeleton({ rows: 3, count: 2 })
    expect(w.findAll('.bz-skeleton__title')).toHaveLength(2)
    expect(w.findAll('.bz-skeleton__line')).toHaveLength(6)
  })

  it('count 非法（0/负/NaN）回落 1，不渲染空集合', () => {
    for (const bad of [0, -2, Number.NaN]) {
      const w = mountSkeleton({ count: bad, rows: 2 })
      expect(w.findAll('.bz-skeleton__title')).toHaveLength(1)
      expect(w.findAll('.bz-skeleton__line')).toHaveLength(2)
    }
  })
})

describe('BzSkeleton · 插槽与动效开关', () => {
  it('template 插槽保留自定义结构：整体替换缺省骨架，且仍在 aria-hidden 容器内', () => {
    const w = mountSkeleton({}, { template: '<div class="mine"><span class="row"/></div>' })
    expect(w.find('.bz-skeleton__line').exists()).toBe(false)
    expect(w.find('.bz-skeleton__title').exists()).toBe(false)
    const mine = w.find('.mine')
    expect(mine.exists()).toBe(true)
    expect(mine.element.closest('.bz-skeleton__placeholder')).not.toBeNull()
    expect(w.find('.bz-skeleton__placeholder').attributes('aria-hidden')).toBe('true')
  })

  it('animated 开关注入修饰类；缺省不带动效类', () => {
    expect(mountSkeleton().find('.bz-skeleton--animated').exists()).toBe(false)
    expect(mountSkeleton({ animated: true }).find('.bz-skeleton--animated').exists()).toBe(true)
  })

  it('样式证据：闪烁只走 --bz-comp-skeleton-* 令牌、零 px 字面、reduce 降级动画', () => {
    expect(SOURCE).toMatch(/var\(--bz-comp-skeleton-/)
    expect(SOURCE).not.toMatch(/-?\d*\.?\d+px/)
    const reduce = SOURCE.slice(SOURCE.indexOf('@media (prefers-reduced-motion: reduce)'))
    expect(reduce).toMatch(/animation:\s*none/)
  })

  it('密度结构证据：线条高度消费 --bz-comp-skeleton-line-height（令牌文件按三档重声明）', () => {
    expect(SOURCE).toMatch(/var\(--bz-comp-skeleton-line-height\)/)
    const tokens = readFileSync(
      join(BORY_UI_ROOT, 'src/design-system/tokens/components.scss'),
      'utf8',
    )
    const skel = tokens.slice(tokens.indexOf('==== BzSkeleton ===='))
    for (const tier of ['compact', 'standard', 'comfortable']) {
      expect(skel).toContain(`[data-bz-density='${tier}']`)
    }
    expect(skel).toMatch(/--bz-comp-skeleton-line-height/)
  })
})
