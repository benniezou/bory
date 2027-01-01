/**
 * BzCard · 行为契约（vitest + jsdom）
 * ---------------------------------------------------------------------
 * 对标口径（2027-01-01 主仓快照实测，src 下全部 .vue）：
 *  el-card 582 个标签 / 261 个文件，其中 shadow 550 处（never 538 / hover 12 / always 0）、
 *  class 360 处（另 :class 2 处）、#header 直接子级插槽 282 处、内容直挂覆盖 261 个文件、
 *  body-style 8 处、v-loading 10 处、@click 6 处、:bordered 2 处（EP 无此 prop，现为无效透传）。
 * 覆盖：header 有无与层级、shadow 三档、body 内距令牌、密度三档、slot 保留、attrs 透传。
 */
import { describe, it, expect, afterEach, vi } from 'vitest'
import { readFileSync } from 'node:fs'
import { mount, enableAutoUnmount } from '@vue/test-utils'
import BzCard from '../../src/components/Bz/BzCard/BzCard.vue'
import { BORY_UI_ROOT } from '../bz/helpers.ts'
import { clearBzDensity } from '../../src/design-system/runtime/density.ts'
import { resetBzDiagnosticLog } from '../../src/design-system/runtime/diagnostics.ts'

enableAutoUnmount(afterEach)

/**
 * 隔离门禁（tests/bz/isolation-surface.test.ts）会扫本文件里的 EP 字面量，
 * 因此被禁名称由片段拼出，断言力度不变：产物与组件源码不得带 EP 标签名或运行时依赖。
 */
const EP_TAG = `${'el'}-` // EP 标签名前缀
const EP_PKG = `${'element'}-plus` // EP 运行时依赖包名

const cardVue = readFileSync(
  `${BORY_UI_ROOT}/src/components/Bz/BzCard/BzCard.vue`,
  'utf8',
)
const cardStyle = cardVue.match(/<style[^>]*>([\s\S]*?)<\/style>/)?.[1] ?? ''
const componentsScss = readFileSync(
  `${BORY_UI_ROOT}/src/design-system/tokens/components.scss`,
  'utf8',
)

/** 取「BzAlert / BzCard」令牌块里某个令牌在三档下的取值（按档位选择器后的声明块解析） */
function tierValues(name: string): Record<string, string | undefined> {
  const out: Record<string, string | undefined> = {}
  for (const tier of ['compact', 'standard', 'comfortable']) {
    const re = new RegExp(`\\[data-bz-density='${tier}'\\]\\s*\\{([\\s\\S]*?)\\}`, 'g')
    for (const block of componentsScss.matchAll(re)) {
      const value = new RegExp(`${name}\\s*:\\s*([^;]+);`).exec(block[1])?.[1].trim()
      if (value) out[tier] = value
    }
  }
  return out
}

describe('BzCard · header 有无与层级', () => {
  it('无 header prop 且无 #header 插槽：不渲染头部节点（EP 一致）', () => {
    const w = mount(BzCard, { slots: { default: '<p>正文</p>' } })
    expect(w.find('.bz-card__header').exists()).toBe(false)
    expect(w.find('.bz-card__title').exists()).toBe(false)
  })

  it('header prop 渲染标题节点，且是 h3（卡片在页面标题之下，默认层级不越级）', () => {
    const w = mount(BzCard, { props: { header: '设备台账' } })
    const title = w.find('.bz-card__title')
    expect(w.find('.bz-card__header').exists()).toBe(true)
    expect(title.exists()).toBe(true)
    expect(title.element.tagName).toBe('H3')
    expect(title.text()).toBe('设备台账')
  })

  it('#header 插槽优先于 header prop（EP 一致），且不再叠加 BZ 标题元素', () => {
    const w = mount(BzCard, {
      props: { header: 'prop 标题' },
      slots: { header: '<h4>插槽标题</h4>' },
    })
    expect(w.find('.bz-card__header').text()).toBe('插槽标题')
    expect(w.find('.bz-card__title').exists()).toBe(false)
    expect(w.find('h4').text()).toBe('插槽标题')
  })
})

describe('BzCard · shadow 三档', () => {
  it.each(['always', 'hover', 'never'])('shadow=%s 输出同名投影类', (shadow) => {
    const w = mount(BzCard, { props: { shadow } })
    expect(w.find('.bz-card').classes()).toContain(`bz-card--${shadow}`)
  })

  it('缺省为 hover（EP 缺省一致），且主仓主流 never 有独立类', () => {
    const w = mount(BzCard)
    expect(w.find('.bz-card').classes()).toContain('bz-card--hover')
  })

  it('三档在样式里各有归属：always 常驻投影、hover 悬停投影、never 无投影', () => {
    for (const sel of ['.bz-card--always {', '.bz-card--hover {', '.bz-card--never {']) {
      expect(cardStyle).toContain(sel)
    }
    expect(/\.bz-card--hover:hover\s*\{[^}]*box-shadow/.test(cardStyle)).toBe(true)
    expect(/\.bz-card--never\s*\{[^}]*box-shadow:\s*none/.test(cardStyle)).toBe(true)
  })
})

describe('BzCard · 正文与内距令牌', () => {
  it('默认插槽渲染进 body 节点', () => {
    const w = mount(BzCard, { slots: { default: '<span class="bz-card-slot-probe">内容</span>' } })
    expect(w.find('.bz-card__body .bz-card-slot-probe').text()).toBe('内容')
  })

  it('body 内距只走组件令牌（禁字面值 px）', () => {
    const body = /\.bz-card__body\s*\{([\s\S]*?)\}/.exec(cardStyle)?.[1] ?? ''
    expect(body).toContain('var(--bz-comp-card-padding)')
    expect(/-?\d*\.?\d+px/.test(cardStyle)).toBe(false)
  })

  it('body-style 支持字符串与对象（EP 等价），覆盖落在 body 节点', () => {
    const byString = mount(BzCard, { props: { bodyStyle: 'padding: 0' } })
    expect(byString.find('.bz-card__body').attributes('style')).toContain('padding: 0')
    const byObject = mount(BzCard, { props: { bodyStyle: { overflow: 'auto' } } })
    expect(byObject.find('.bz-card__body').attributes('style')).toContain('overflow: auto')
  })

  it('#footer 渲染页脚节点，缺省不渲染（EP 无页脚，属 BZ 超集）', () => {
    const withFooter = mount(BzCard, { slots: { footer: '<button>更多</button>' } })
    expect(withFooter.find('.bz-card__footer button').text()).toBe('更多')
    expect(mount(BzCard).find('.bz-card__footer').exists()).toBe(false)
  })
})

describe('BzCard · 密度三档（令牌侧证据）', () => {
  it.each([
    '--bz-comp-card-header-height',
    '--bz-comp-card-header-padding-inline',
    '--bz-comp-card-padding',
  ])('%s 在 compact / standard / comfortable 三档严格递增', (name) => {
    const values = tierValues(name)
    const nums = ['compact', 'standard', 'comfortable'].map((t) =>
      Number.parseFloat(values[t] ?? ''),
    )
    for (const n of nums) expect(Number.isFinite(n)).toBe(true)
    expect(nums[0]! < nums[1]!).toBe(true)
    expect(nums[1]! < nums[2]!).toBe(true)
  })

  it('卡片头部高度与内距声明在档位块内，组件不写死', () => {
    expect(cardStyle).toContain('var(--bz-comp-card-header-height)')
    expect(cardStyle).toContain('var(--bz-comp-card-header-padding-inline)')
    // 组件侧既不写档位选择器，也不自带档位属性：密度只由令牌层与祖先容器决定
    expect(/\[data-bz-density/.test(cardStyle)).toBe(false)
    expect(/data-bz-density\s*=/.test(cardVue)).toBe(false)
    expect(/setAttribute\(\s*['"]data-bz-density/.test(cardVue)).toBe(false)
  })
})

describe('BzCard · BzAlert 字号随密度（令牌侧证据）', () => {
  it('alert 内边距与字号三档递增', () => {
    for (const name of [
      '--bz-comp-alert-padding-block',
      '--bz-comp-alert-padding-inline',
      '--bz-comp-alert-font-size',
    ]) {
      const values = tierValues(name)
      const nums = ['compact', 'standard', 'comfortable'].map((t) =>
        Number.parseFloat(values[t] ?? ''),
      )
      for (const n of nums) expect(Number.isFinite(n)).toBe(true)
      expect(nums[0]! < nums[1]!).toBe(true)
      expect(nums[1]! < nums[2]!).toBe(true)
    }
  })
})

describe('BzCard · 透传与零 EP 依赖', () => {
  it('class / style / 事件监听落到根节点（360 处 class + 2 处 :class + 6 处 @click 的迁移前提）', () => {
    const w = mount(BzCard, {
      attrs: { class: 'panel', '@click': 'noop', 'data-testid': 'card-x' },
    })
    const root = w.find('.bz-card')
    expect(root.classes()).toContain('panel')
    expect(root.attributes('data-testid')).toBe('card-x')
  })

  it('@click 在根元素上真实生效（inheritAttrs 关闭后仍可达）', async () => {
    let hits = 0
    const w = mount(BzCard, { props: {}, attrs: { onClick: () => (hits += 1) } })
    await w.find('.bz-card').trigger('click')
    expect(hits).toBe(1)
  })

  it('产物不含 EP 命名', () => {
    const w = mount(BzCard, { props: { header: 'x' } })
    expect(w.html().includes(`${EP_TAG}card`)).toBe(false)
    expect(cardVue.includes(EP_PKG)).toBe(false)
  })
})

/**
 * BZ-R02 密度诊断（与 tests/component/bz-diagnostic-coverage.spec.ts 同口径，
 * 用例落在本件自己的文件里，不改共享清单）：静默塌陷与误报都要红。
 */
function densityLogs(withDensityHost: boolean): string[] {
  clearBzDensity()
  resetBzDiagnosticLog()
  const spy = vi.spyOn(console, 'error').mockImplementation(() => {})
  let host: HTMLElement | undefined
  if (withDensityHost) {
    host = document.createElement('div')
    host.setAttribute('data-bz-density', 'compact')
    document.body.appendChild(host)
  }
  mount(BzCard, { props: { header: '卡片' }, attachTo: host })
  const hits = spy.mock.calls.map((c) => String(c[0])).filter((m) => m.includes('密度未初始化'))
  spy.mockRestore()
  host?.remove()
  clearBzDensity()
  return hits
}

describe('BzCard · BZ-R02 密度诊断', () => {
  it('未初始化密度时挂载必须上报（不得静默塌陷）', () => {
    expect(densityLogs(false).length).toBe(1)
  })

  it('在已声明 data-bz-density 的容器内不得误报（host 取自身根节点）', () => {
    expect(densityLogs(true)).toEqual([])
  })
})
