/**
 * BZ 组件 · 主题与三档密度（组件层行为契约）
 * ---------------------------------------------------------------------
 * 设计事实：组件本身**不感知**密度，尺寸 100% 由 CSS 令牌驱动
 * （--bz-comp-control-height ← --bz-control-height ← [data-bz-density]）。
 * 因此本文件的断言口径是「结构不随密度变化」：
 *   · 在 light + compact/standard/comfortable 下，组件 DOM 必须完全一致
 *     ——任何一处结构差异都意味着组件在 JS 里私自分档（违反 BZ-R02 契约）；
 *   · 主题/密度只由根节点 data 属性控制，组件不得写死外观。
 */
import { afterEach, beforeEach, describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'
import BzButton from '../../src/components/Bz/BzButton/BzButton.vue'
import BzInput from '../../src/components/Bz/BzInput/BzInput.vue'
import BzDialog from '../../src/components/Bz/BzDialog/BzDialog.vue'
import { setBzDensity, setBzTheme } from '../../src/design-system/runtime/index.ts'
import type { BzDensity } from '../../src/design-system/types/design-system.ts'

const DENSITIES: BzDensity[] = ['compact', 'standard', 'comfortable']

function html(): HTMLElement {
  return document.documentElement
}

beforeEach(() => {
  setBzTheme('light')
})

afterEach(() => {
  html().removeAttribute('data-bz-theme')
  html().removeAttribute('data-bz-density')
  document.body.innerHTML = ''
})

describe('BZ 组件 · 三档密度与 Light 主题', () => {
  it('BzButton 的 DOM 结构在三档密度下完全一致（尺寸只由令牌驱动）', () => {
    const snapshots = DENSITIES.map((density) => {
      setBzDensity(density)
      expect(html().dataset.bzDensity).toBe(density)
      const wrapper = mount(BzButton, { props: { variant: 'primary' }, attachTo: document.body })
      const outer = wrapper.element.outerHTML
      wrapper.unmount()
      return outer
    })
    expect(new Set(snapshots).size).toBe(1)
  })

  it('BzInput 的 DOM 结构在三档密度下完全一致', () => {
    const snapshots = DENSITIES.map((density) => {
      setBzDensity(density)
      const wrapper = mount(BzInput, { props: { modelValue: 'MAT-0001' }, attachTo: document.body })
      const outer = wrapper.element.outerHTML
      wrapper.unmount()
      return outer
    })
    expect(new Set(snapshots).size).toBe(1)
  })

  it('BzDialog 的 DOM 结构在三档密度下完全一致（含 Teleport 后）', async () => {
    const snapshots: string[] = []
    for (const density of DENSITIES) {
      setBzDensity(density)
      const wrapper = mount(BzDialog, {
        props: { modelValue: true, title: '供应商准入确认' },
        slots: { default: '内容' },
        attachTo: document.body,
      })
      await wrapper.vm.$nextTick()
      // titleId 来自模块级自增 ID；data-bz-density/theme 会被继承自当前外观上下文
      // → 两者都要归一化，比较的是「结构是否随密度变化」
      snapshots.push(
        document.body.innerHTML
          .replace(/bz-dialog-title-\d+/g, 'bz-dialog-title-#')
          .replace(/data-bz-density="[a-z]+"/g, 'data-bz-density="#"')
          .replace(/data-bz-theme="[a-z]+"/g, 'data-bz-theme="#"'),
      )
      wrapper.unmount()
    }
    expect(new Set(snapshots).size).toBe(1)
  })

  it('Light 主题只由根节点 data 属性表达，组件不写死主题', () => {
    setBzTheme('light')
    expect(html().dataset.bzTheme).toBe('light')

    const wrapper = mount(BzButton, { props: { variant: 'primary' } })
    const styleAttr = wrapper.element.getAttribute('style') ?? ''
    expect(styleAttr).not.toMatch(/color|background/)
    wrapper.unmount()
  })

  it('密度未初始化时组件仍渲染（不静默塌陷由描红与诊断承担，不是拒绝渲染）', () => {
    html().removeAttribute('data-bz-density')
    const wrapper = mount(BzButton, { props: { variant: 'primary' } })
    expect(wrapper.exists()).toBe(true)
    // 组件不得自行补一个 data-bz-density
    expect(html().hasAttribute('data-bz-density')).toBe(false)
    wrapper.unmount()
  })
})
