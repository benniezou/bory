/**
 * BzButtonGroup · 组合件契约测试
 * 上位依据：EP-10-05A-D17-SIZE-AXIS-AUDIT-20270101（尺寸轴单一化）
 * 职责边界：组合件只做布局与边框收敛，不复制任何按钮能力，不引入任何高度入口。
 */
import { describe, it, expect } from 'vitest'
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { h } from 'vue'
import { mount } from '@vue/test-utils'
import { BzButtonGroup } from '../../src/components/Bz/BzButtonGroup/index.ts'
import { BzButton } from '../../src/components/Bz/BzButton/index.ts'

const ROOT = '../../src'
const SFC = readFileSync(resolve(__dirname, ROOT, 'components/Bz/BzButtonGroup/BzButtonGroup.vue'), 'utf8')
const TYPES = readFileSync(resolve(__dirname, ROOT, 'components/Bz/BzButtonGroup/BzButtonGroup.types.ts'), 'utf8')

describe('BzButtonGroup · 结构与语义', () => {
  it('根节点是 div[role=group]，不渲染任何可聚焦原语', () => {
    const wrapper = mount(BzButtonGroup, { slots: { default: '<button>x</button>' } })
    expect(wrapper.element.tagName).toBe('DIV')
    expect(wrapper.attributes('role')).toBe('group')
    expect(wrapper.classes()).toContain('bz-button-group')
    // 组合件自身不产出 button：所有按钮都来自组内 BzButton
    expect(SFC).not.toMatch(/<button/)
  })

  it('默认不加 block 类；block=true 时占满宽度', () => {
    const def = mount(BzButtonGroup, { slots: { default: '<i />' } })
    expect(def.classes()).not.toContain('bz-button-group--block')
    const blk = mount(BzButtonGroup, { props: { block: true }, slots: { default: '<i />' } })
    expect(blk.classes()).toContain('bz-button-group--block')
  })

  it('aria-label 等属性透传到根节点（组合件不吞任何属性）', () => {
    const wrapper = mount(BzButtonGroup, { attrs: { 'aria-label': '表格工具栏' }, slots: { default: '<i />' } })
    expect(wrapper.attributes('aria-label')).toBe('表格工具栏')
  })

  it('组内按钮保持各自的 variant / appearance / shape，组合件不改写子级契约', () => {
    const wrapper = mount(BzButtonGroup, {
      slots: {
        default: () => [
          h(BzButton, { variant: 'primary' }, () => '保存'),
          h(BzButton, { variant: 'danger', appearance: 'link' }, () => '删除'),
        ],
      },
    })
    const buttons = wrapper.findAll('.bz-button')
    expect(buttons).toHaveLength(2)
    expect(buttons[0].classes()).toContain('bz-button--primary')
    expect(buttons[1].classes()).toEqual(expect.arrayContaining(['bz-button--danger', 'bz-button--link']))
  })
})

describe('BzButtonGroup · 尺寸轴守卫（D17-b）', () => {
  it('types 只声明 block，不含任何按钮能力或高度成员', () => {
    const declared = [...TYPES.matchAll(/^\s*([A-Za-z][\w]*)\??\s*:/gm)].map((m) => m[1]).sort()
    expect(declared).toEqual(['block'])
    expect(TYPES).not.toMatch(/^\s*(size|controlSize|buttonSize|controlHeight|density)\??\s*:/m)
  })

  it('样式不出现字面值 px，也不写死高度', () => {
    const style = (SFC.match(/<style[\s\S]*?<\/style>/) || [''])[0]
    expect(style).not.toMatch(/-?\d*\.?\d+px\b/)
    expect(style).not.toMatch(/(^|\n)\s*height\s*:/)
  })

  it('边框合并用负一发边框宽度，不用字面值', () => {
    expect(SFC).toMatch(/margin-inline-start:\s*calc\(-1 \* var\(--bz-border-width\)\)/)
  })

  it('圆角只在首尾保留：内部相邻角归零', () => {
    expect(SFC).toMatch(/\.bz-button:first-child\)\s*\{[^}]*border-start-end-radius:\s*0/)
    expect(SFC).toMatch(/\.bz-button:last-child\)\s*\{[^}]*border-start-start-radius:\s*0/)
  })

  it('悬停 / 焦点按钮压在相邻按钮之上（否则焦点环被盖）', () => {
    expect(SFC).toMatch(/\.bz-button:focus-visible\)[\s\S]{0,80}z-index:\s*1/)
  })

  it('不引用 Primitive 层令牌、不使用 !important', () => {
    expect(SFC).not.toMatch(/var\(--bz-ref-/)
    expect(SFC).not.toMatch(/!important/)
  })
})
