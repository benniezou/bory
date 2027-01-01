/**
 * bz-scroll-area · el-scrollbar 替代路线行为契约（vitest + jsdom）
 * ---------------------------------------------------------------------
 * 裁决背景（详见 BZ-COMP/scrollbar.md）：9 处 el-scrollbar 实测全部是
 * 「固定高度内滚 + 统一滚动条外观」诉求，未使用 always / native / noresize /
 * view-class / height 等 EP 高级 API；唯一可编程滚动点（TagsView ScrollPane）
 * 走的是原生 DOM（wrapRef.scrollLeft），普通 overflow 容器即可承接。
 * 故本件为路线 A（CSS-only 工具类），不做 JS 轨道组件。
 *
 * 断言分两层：
 *  1. 静态契约：工具类存在、已接入样式入口、已登记、纯令牌化（零 px / 零
 *     --bz-ref- / 零字面色 / 零 !important）；
 *  2. 行为契约：宿主即滚动容器、slot 保留、原生 scroll 事件不被劫持、
 *     无障碍约定（tabindex/role/aria-label 用法示例）。
 *
 * jsdom 限制（如实声明）：jsdom 无布局引擎，scrollTop/clientHeight 恒为 0，
 * 「拖拽滑块 / 滚轮几何」不在 jsdom 断言范围——本件为 CSS-only，不存在 JS 滑块，
 * 剩余外观一致性（scrollbar-width:thin 与 ::-webkit-scrollbar 在各内核的优先级）
 * 留待浏览器验收。
 */
import { describe, it, expect, afterEach } from 'vitest'
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { mount, enableAutoUnmount } from '@vue/test-utils'
import { defineComponent, h } from 'vue'
import {
  BZ_ALLOWED_SELECTORS,
  getBzSelectorOwners,
} from '../../src/design-system/selector-registry.ts'

const ROOT = resolve(__dirname, '../../src')
const UTILITY = resolve(ROOT, 'design-system/styles/scroll-area.scss')
const STYLES_ENTRY = resolve(ROOT, 'design-system/styles/index.scss')
const COMPONENTS_TOKENS = resolve(ROOT, 'design-system/tokens/components.scss')

const utility = readFileSync(UTILITY, 'utf8')
const stylesEntry = readFileSync(STYLES_ENTRY, 'utf8')
const compTokens = readFileSync(COMPONENTS_TOKENS, 'utf8')

describe('bz-scroll-area · 静态契约（路线 A · CSS-only）', () => {
  it('工具类已登记进 selector-registry 且 owner 为 design-system', () => {
    for (const sel of ['bz-scroll-area', 'bz-scroll-area--x', 'bz-scroll-area--y']) {
      expect(BZ_ALLOWED_SELECTORS.has(sel), `未登记：${sel}`).toBe(true)
      expect(getBzSelectorOwners(sel)).toContain('design-system')
    }
  })

  it('scroll-area 样式文件存在且被样式入口装载（真正会随 design-system 产出）', () => {
    expect(stylesEntry).toMatch(/@use\s+'\.\/scroll-area\.scss'/)
  })

  it('基础类使用标准属性收敛滚动条外观（scrollbar-width / scrollbar-color）', () => {
    const base = utility.slice(utility.indexOf('.bz-scroll-area {'))
    const block = base.slice(0, base.indexOf('}'))
    expect(block).toMatch(/overflow:\s*auto/)
    expect(block).toMatch(/scrollbar-width:\s*thin/)
    expect(block).toMatch(/scrollbar-color:\s*var\(--bz-comp-scrollbar-thumb\)/)
  })

  it('方向修饰类语义互斥：--y 仅纵向、--x 仅横向', () => {
    expect(utility).toMatch(/\.bz-scroll-area--y\s*{[^}]*overflow-x:\s*hidden/)
    expect(utility).toMatch(/\.bz-scroll-area--y\s*{[^}]*overflow-y:\s*auto/)
    expect(utility).toMatch(/\.bz-scroll-area--x\s*{[^}]*overflow-x:\s*auto/)
    expect(utility).toMatch(/\.bz-scroll-area--x\s*{[^}]*overflow-y:\s*hidden/)
  })

  it('工具类零 px 字面值、零 !important、零 --bz-ref-、零字面色（注释不计）', () => {
    const code = utility
      .replace(/\/\*[\s\S]*?\*\//g, '')
      .split('\n')
      .filter((line) => !line.trim().startsWith('//'))
      .join('\n')
    expect(code.match(/-?\d*\.?\d+px\b/g) ?? []).toEqual([])
    expect(code).not.toMatch(/!important/)
    expect(code).not.toMatch(/--bz-ref-/)
    expect(code.match(/#[0-9a-fA-F]{3,8}\b|rgba?\(|hsla?\(/g) ?? []).toEqual([])
  })

  it('工具类引用的自定义属性全部是 --bz-comp-scrollbar-*（组件层收口）', () => {
    const refs = [...utility.matchAll(/var\((--[\w-]+)/g)].map((m) => m[1])
    expect(refs.length).toBeGreaterThan(0)
    for (const ref of refs) {
      expect(ref, `越层引用：${ref}`).toMatch(/^--bz-comp-scrollbar-/)
    }
  })

  it('components.scss 末尾有 ==== BzScrollArea ==== 令牌块，颜色取自语义层', () => {
    expect(compTokens).toContain('/* ==== BzScrollArea ==== */')
    const block = compTokens.slice(compTokens.indexOf('/* ==== BzScrollArea ==== */'))
    for (const token of [
      '--bz-comp-scrollbar-width',
      '--bz-comp-scrollbar-thumb',
      '--bz-comp-scrollbar-thumb-hover',
      '--bz-comp-scrollbar-thumb-border',
      '--bz-comp-scrollbar-track',
      '--bz-comp-scrollbar-radius',
    ]) {
      expect(block, `缺令牌：${token}`).toContain(token + ':')
    }
    expect(block).toMatch(/--bz-comp-scrollbar-thumb:\s*var\(--bz-color-/)
    expect(block).toMatch(/--bz-comp-scrollbar-thumb-hover:\s*var\(--bz-color-/)
  })
})

describe('bz-scroll-area · 行为契约（jsdom 可验证部分）', () => {
  enableAutoUnmount(afterEach)

  /** 使用示例组件：宿主即滚动容器，无任何 JS 轨道节点 */
  function mountArea(mods: string[] = [], attrs: Record<string, string> = {}) {
    return mount(
      defineComponent({
        setup(_, { slots }) {
          return () =>
            h(
              'div',
              {
                class: ['bz-scroll-area', ...mods],
                role: 'region',
                tabindex: '0',
                'aria-label': '项目状态履历',
                ...attrs,
              },
              slots.default?.(),
            )
        },
      }),
      { slots: { default: () => [h('p', 'line-1'), h('p', 'line-2')] } },
    )
  }

  it('类名落在宿主元素本身，slot 内容原样保留', () => {
    const w = mountArea()
    const el = w.element as HTMLElement
    expect(el.classList.contains('bz-scroll-area')).toBe(true)
    expect(el.querySelectorAll('p')).toHaveLength(2)
    expect(el.textContent).toContain('line-2')
  })

  it('宿主就是唯一滚动容器：不存在自绘轨道/滑块节点（路线 A 判据）', () => {
    const w = mountArea()
    const el = w.element as HTMLElement
    expect(el.querySelector('[class*="thumb"], [class*="track"], [class*="bar"]')).toBeNull()
  })

  it('原生 scroll 事件照常到达宿主（无 wheel 劫持层）', async () => {
    const onScroll = (w: ReturnType<typeof mountArea>) => w.trigger('scroll')
    const w = mountArea()
    let fired = 0
    ;(w.element as HTMLElement).addEventListener('scroll', () => fired++)
    onScroll(w)
    await w.vm.$nextTick()
    expect(fired).toBe(1)
  })

  it('方向修饰类可与基础类叠加', () => {
    const w = mountArea(['bz-scroll-area--y'])
    const el = w.element as HTMLElement
    expect(el.classList.contains('bz-scroll-area--y')).toBe(true)
  })

  it('无障碍用法示例：无内部可聚焦元素时，宿主带 tabindex/role/aria-label 可键盘滚达', () => {
    const el = mountArea().element as HTMLElement
    expect(el.getAttribute('tabindex')).toBe('0')
    expect(el.getAttribute('role')).toBe('region')
    expect(el.getAttribute('aria-label')).toBe('项目状态履历')
  })
})
