/**
 * BzButton · 状态色相（success / warning / info）与 shape（圆角轴）契约测试
 * 上位依据：EP-10-05A-D17-SIZE-AXIS-AUDIT-20270101
 *   - 色相属于 variant（色彩轴）扩展，与 D17 尺寸轴无关
 *   - shape 只改圆角半径，绝不参与高度计算
 */
import { describe, it, expect } from 'vitest'
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { mount } from '@vue/test-utils'
import { BzButton } from '../../src/components/Bz/BzButton/index.ts'
import { BzIconButton } from '../../src/components/Bz/BzIconButton/index.ts'

const ROOT = '../../src'
function src(p: string): string {
  return readFileSync(resolve(__dirname, ROOT, p), 'utf8')
}
const SFC = src('components/Bz/BzButton/BzButton.vue')
const TYPES = src('components/Bz/BzButton/BzButton.types.ts')
const LIGHT = src('design-system/themes/light.scss')
const PRIM = src('design-system/tokens/primitives.scss')

describe('BzButton · 状态色相变体', () => {
  it('variant=success / warning / info 各自落到对应类名', () => {
    for (const v of ['success', 'warning', 'info'] as const) {
      const wrapper = mount(BzButton, { props: { variant: v }, slots: { default: '提示' } })
      expect(wrapper.classes()).toContain(`bz-button--${v}`)
    }
  })

  it('色相变体默认仍是 solid 实心：不出现 plain / link 类', () => {
    const wrapper = mount(BzButton, { props: { variant: 'success' }, slots: { default: '通过' } })
    expect(wrapper.classes()).not.toContain('bz-button--plain')
    expect(wrapper.classes()).not.toContain('bz-button--link')
  })

  it('色相 + appearance / shape 正交组合', () => {
    const wrapper = mount(BzButton, {
      props: { variant: 'warning', appearance: 'plain', shape: 'circle' },
      slots: { default: '警告' },
    })
    expect(wrapper.classes()).toEqual(
      expect.arrayContaining(['bz-button--warning', 'bz-button--plain', 'bz-button--circle']),
    )
  })

  it('色相变体 disabled 仍走统一的 disabled 语义', () => {
    const wrapper = mount(BzButton, { props: { variant: 'info', disabled: true }, slots: { default: 'i' } })
    const el = wrapper.element as HTMLButtonElement
    expect(el.disabled).toBe(true)
    expect(el.getAttribute('aria-disabled')).toBe('true')
  })
})

describe('BzButton · shape 圆角轴', () => {
  it('默认 rounded：不加 circle 类（既有调用点 DOM 零变化）', () => {
    const wrapper = mount(BzButton, { slots: { default: '保存' } })
    expect(wrapper.classes()).not.toContain('bz-button--circle')
  })

  it('shape=circle 只改 border-radius，不写死高度或宽度', () => {
    const wrapper = mount(BzButton, { props: { shape: 'circle' }, slots: { default: '确定' } })
    expect(wrapper.classes()).toContain('bz-button--circle')
    const block = (SFC.match(/\.bz-button--circle\s*\{[^}]*\}/) || [''])[0]
    expect(block).toContain('border-radius')
    expect(block).not.toMatch(/height|width/)
  })

  it('BzIconButton 透传 shape=circle（工具栏圆形图标按钮）', () => {
    const wrapper = mount(BzIconButton, { props: { label: '刷新', shape: 'circle' } })
    expect(wrapper.classes()).toContain('bz-button--circle')
    expect(wrapper.attributes('aria-label')).toBe('刷新')
  })
})

describe('BzButton · 色相/形状 源码守卫（D17 尺寸轴）', () => {
  it('types 仍不含任何控件高度成员', () => {
    expect(TYPES).not.toMatch(/^\s*(size|controlSize|buttonSize|controlHeight|controlHeightPx)\??\s*:/m)
    expect(TYPES).toMatch(/shape\?:\s*BzButtonShape/)
  })

  it('variant 联合类型已包含三色相，且不含任何尺寸档取值', () => {
    expect(TYPES).toMatch(/BzButtonVariant\s*=[\s\S]*?'success'[\s\S]*?'warning'[\s\S]*?'info'/)
    const union = (TYPES.match(/BzButtonVariant\s*=[\s\S]*?(?=\n\s*\n)/) || [''])[0]
    expect(union).not.toMatch(/small|large|mini|xs|xl/)
  })

  it('样式层不出现按尺寸派生类（bz-button--small 等）', () => {
    expect(SFC).not.toMatch(/bz-button--(small|large|xs|xl)/)
  })

  it('三色相 solid 的 hover / active 引用的语义令牌在主题层真实存在', () => {
    for (const hue of ['success', 'warning', 'info']) {
      expect(LIGHT).toContain(`--bz-color-status-${hue}:`)
      expect(LIGHT).toContain(`--bz-color-status-${hue}-hover:`)
      expect(LIGHT).toContain(`--bz-color-status-${hue}-active:`)
      expect(SFC).toContain(`var(--bz-color-status-${hue}-hover)`)
      expect(SFC).toContain(`var(--bz-color-status-${hue}-active)`)
    }
  })

  it('主题层新令牌只引用引用层原色，不出现十六进制字面值', () => {
    const seg = (LIGHT.match(/--bz-color-status-success:[\s\S]*?--bz-color-tone-ok-bg/) || [''])[0]
    expect(seg).not.toMatch(/#[0-9a-fA-F]{3,8}/)
    expect(PRIM).toContain('--bz-ref-color-green-700:')
    expect(PRIM).toContain('--bz-ref-color-amber-800:')
    expect(PRIM).toContain('--bz-ref-color-cyan-700:')
  })
})
