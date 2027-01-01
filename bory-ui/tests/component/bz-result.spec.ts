/**
 * BzResult · 行为契约（vitest + jsdom，BZ-COMP2-feedback）
 * 覆盖：icon 预设（success/warning/info/error）、title/sub-title/extra 的 prop 与插槽双通道、
 * role 语义（错误/警告 alert，成功/信息 status）、图标装饰性（aria-hidden，语义靠文字）、
 * 插槽原样保留与 attrs 透传。
 * 普查：icon 分布 success×2 / warning×3 / error×1（动态）；info 为 EP 预设补全，0 现网证据从简实现。
 */
import { describe, it, expect, afterEach } from 'vitest'
import { readFileSync } from 'node:fs'
import { join } from 'node:path'
import { mount, enableAutoUnmount } from '@vue/test-utils'

import BzResult from '../../src/components/Bz/BzResult/BzResult.vue'
import { BORY_UI_ROOT } from '../bz/helpers.ts'
import { initBzTestAppearance } from './bz-helpers'

enableAutoUnmount(afterEach)

const SOURCE = readFileSync(
  join(BORY_UI_ROOT, 'src/components/Bz/BzResult/BzResult.vue'),
  'utf8',
)

function mountResult(props: Record<string, unknown> = {}, slots: Record<string, string> = {}) {
  initBzTestAppearance()
  return mount(BzResult, { props, slots, attachTo: document.body })
}

describe('BzResult · 图标预设与 role 语义', () => {
  it('success / info → role=status；warning / error → role=alert（错误语义必须强播报）', () => {
    expect(mountResult({ icon: 'success' }).attributes('role')).toBe('status')
    expect(mountResult({ icon: 'info' }).attributes('role')).toBe('status')
    expect(mountResult({ icon: 'warning' }).attributes('role')).toBe('alert')
    expect(mountResult({ icon: 'error' }).attributes('role')).toBe('alert')
  })

  it('缺省 icon=info，root 落 bz-result--<icon> 修饰与 data 属性', () => {
    const w = mountResult()
    expect(w.classes()).toContain('bz-result--info')
    expect(w.attributes('data-bz-result-icon')).toBe('info')
  })

  it('四种图标 SVG 形状互不相同（不只靠颜色表义）', () => {
    const paths = (['success', 'warning', 'info', 'error'] as const).map((icon) => {
      const svg = mountResult({ icon }).find('.bz-result__glyph').element.innerHTML
      expect(svg).not.toBe('')
      return svg
    })
    expect(new Set(paths).size).toBe(4)
  })

  it('图标容器 aria-hidden：装饰图形不读给读屏，语义由 title 文字承载', () => {
    const w = mountResult({ icon: 'error', title: '导入失败' })
    expect(w.find('.bz-result__figure').attributes('aria-hidden')).toBe('true')
    expect(w.find('.bz-result__title').text()).toBe('导入失败')
  })
})

describe('BzResult · title / sub-title 双通道', () => {
  it('prop 通道：title / sub-title 文本渲染，副标题缺省不渲染节点', () => {
    const w = mountResult({ icon: 'success', title: '导入成功', subTitle: '共 12 行明细' })
    expect(w.find('.bz-result__title').text()).toBe('导入成功')
    expect(w.find('.bz-result__sub-title').text()).toBe('共 12 行明细')

    const bare = mountResult({ title: '只有标题' })
    expect(bare.find('.bz-result__sub-title').exists()).toBe(false)
  })

  it('插槽通道优先于 prop（现网 pmc kit 用 #sub-title 组装富文本）', () => {
    const w = mountResult(
      { title: 'prop 标题', subTitle: 'prop 副题' },
      {
        title: '<b class="t">插槽标题</b>',
        'sub-title': '<span class="s">插槽 <em>副题</em></span>',
      },
    )
    expect(w.find('.bz-result__title').text()).toBe('插槽标题')
    expect(w.find('.t').exists()).toBe(true)
    expect(w.find('.bz-result__sub-title .s em').exists()).toBe(true)
  })

  it('icon 插槽覆盖缺省图形，容器与装饰语义保持', () => {
    const w = mountResult({ icon: 'success' }, { icon: '<svg class="my-glyph" viewBox="0 0 1 1"></svg>' })
    expect(w.find('.bz-result__figure .my-glyph').exists()).toBe(true)
    expect(w.find('.bz-result__figure').attributes('aria-hidden')).toBe('true')
  })
})

describe('BzResult · extra 操作区', () => {
  it('extra 插槽存在才渲染容器，内容原样保留（返回按钮场景）', () => {
    const bare = mountResult({ title: 'x' })
    expect(bare.find('.bz-result__extra').exists()).toBe(false)

    const w = mountResult({ title: '项目不存在' }, { extra: '<button>返回列表</button>' })
    const extra = w.find('.bz-result__extra')
    expect(extra.exists()).toBe(true)
    expect(extra.find('button').text()).toBe('返回列表')
  })
})

describe('BzResult · 样式与令牌结构证据', () => {
  it('状态色全部走 --bz-comp-result-*（内部映射 --bz-color-status-*），零字面色/px', () => {
    expect(SOURCE).toMatch(/var\(--bz-comp-result-success-color/)
    expect(SOURCE).toMatch(/var\(--bz-comp-result-error-color/)
    expect(SOURCE).toMatch(/var\(--bz-comp-result-info-color/)
    expect(SOURCE).not.toMatch(/#[0-9a-fA-F]{3,8}\b|rgba?\(|hsla?\(/)
    expect(SOURCE).not.toMatch(/-?\d*\.?\d+px/)
  })

  it('图标为组件内联 SVG 形状（字形裁决前自持），零 EP 图标引用', () => {
    // 组件层不得引用 EP 由 tests/bz/isolation-surface.test.ts 对 src/components/Bz/** 集中拦截；
    // 本例只断言 BzResult 自身的图标来源，不重复写 EP 字样（重复会让隔离面扫到本文件）。
    expect(SOURCE).toMatch(/<svg/)
    expect(SOURCE).not.toMatch(/<el-icon|<ElIcon/)
  })

  it('attrs 透传落根', () => {
    initBzTestAppearance()
    const w = mount(BzResult, { props: { title: 'x' }, attrs: { 'data-mark': 'r1' } })
    expect(w.attributes('data-mark')).toBe('r1')
  })
})
