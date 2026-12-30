/**
 * BZ-R02 诊断契约 · 组件层测试
 * 目标：密度未初始化时「必须有明确诊断」，不允许静默
 */
import { describe, it, expect, vi, afterEach } from 'vitest'
import { mount } from '@vue/test-utils'
import { BzButton } from '../../src/components/Bz/BzButton/index.ts'
import { BzInput } from '../../src/components/Bz/BzInput/index.ts'
import { getBzDiagnostics, reportBzDiagnostics, resetBzDiagnosticLog } from '../../src/design-system/runtime/diagnostics.ts'
import { setBzDensity, clearBzDensity, resolveBzDensityFromElement } from '../../src/design-system/runtime/density.ts'

afterEach(() => {
  vi.restoreAllMocks()
})

describe('BZ 初始化诊断（BZ-R02）', () => {
  it('密度未设置时，诊断列表包含 missing-density（severity=error）', () => {
    const list = getBzDiagnostics()
    expect(list.map((d) => d.code)).toContain('missing-density')
    expect(list.find((d) => d.code === 'missing-density')?.severity).toBe('error')
  })

  it('组件挂载即上报：console.error 一次，提示修复方式', () => {
    const spy = vi.spyOn(console, 'error').mockImplementation(() => {})
    mount(BzButton, { slots: { default: '按钮' } })
    mount(BzInput)
    const messages = spy.mock.calls.map((c) => String(c[0]))
    expect(messages.some((m) => m.includes('密度未初始化'))).toBe(true)
    // 同一 code 只报一次，两个组件不会刷两条
    expect(messages.filter((m) => m.includes('密度未初始化')).length).toBe(1)
  })

  it('设置密度后不再产生 missing-density 诊断', () => {
    setBzDensity('standard')
    resetBzDiagnosticLog()
    const list = getBzDiagnostics()
    expect(list.map((d) => d.code)).not.toContain('missing-density')
  })

  it('report 可注入日志函数，便于宿主接管', () => {
    const lines: string[] = []
    reportBzDiagnostics((m) => lines.push(m))
    expect(lines.length).toBe(1)
    expect(lines[0]).toContain('密度未初始化')
  })

  it('未知主题值触发 unknown-theme 诊断', () => {
    document.documentElement.dataset.bzTheme = 'dark'
    resetBzDiagnosticLog()
    const list = getBzDiagnostics()
    expect(list.map((d) => d.code)).toContain('unknown-theme')
    delete document.documentElement.dataset.bzTheme
  })
})


describe('BZ 密度作用域 · 诊断不得把「容器已声明」误报为未初始化', () => {
  function makeHost(density: string): HTMLDivElement {
    const host = document.createElement('div')
    host.setAttribute('data-bz-density', density)
    document.body.appendChild(host)
    return host
  }

  it('根节点未声明、局部容器声明 compact：挂载不产生「密度未初始化」日志', () => {
    clearBzDensity()
    resetBzDiagnosticLog()
    const spy = vi.spyOn(console, 'error').mockImplementation(() => {})
    const host = makeHost('compact')

    const wrapper = mount(BzButton, { attachTo: host, slots: { default: '按钮' } })

    // attachTo 会在宿主内再套一层 data-v-app 容器，因此按「包含」判定而非直接父子
    expect(host.contains(wrapper.element)).toBe(true)
    expect(resolveBzDensityFromElement(wrapper.element)).toBe('compact')
    const missing = spy.mock.calls
      .map((c) => String(c[0]))
      .filter((m) => m.includes('密度未初始化'))
    expect(missing, '容器已声明密度时不应报缺失').toEqual([])
    expect(getBzDiagnostics({ host: wrapper.element }).map((d) => d.code)).not.toContain('missing-density')
    wrapper.unmount()
  })

  it('容器值非法（tiny）不算已初始化：仍然报缺失，不静默塌陷', () => {
    clearBzDensity()
    resetBzDiagnosticLog()
    const spy = vi.spyOn(console, 'error').mockImplementation(() => {})
    const host = makeHost('tiny')

    mount(BzInput, { attachTo: host })

    const messages = spy.mock.calls.map((c) => String(c[0]))
    expect(messages.some((m) => m.includes('密度未初始化'))).toBe(true)
  })

  it('resolveBzDensityFromElement 取最近一层，非法层跳过后再回落到根', () => {
    clearBzDensity()
    const outer = makeHost('comfortable')
    const inner = document.createElement('div')
    inner.setAttribute('data-bz-density', 'compact')
    outer.appendChild(inner)
    const leaf = document.createElement('span')
    inner.appendChild(leaf)

    expect(resolveBzDensityFromElement(leaf), '最近的合法层优先').toBe('compact')
    expect(resolveBzDensityFromElement(inner)).toBe('compact')
    expect(resolveBzDensityFromElement(outer)).toBe('comfortable')

    inner.setAttribute('data-bz-density', 'tiny')
    expect(resolveBzDensityFromElement(leaf), '非法层不算数，继续向上').toBe('comfortable')

    outer.removeAttribute('data-bz-density')
    clearBzDensity()
    expect(resolveBzDensityFromElement(leaf), '一级都没有才是 null').toBe(null)

    setBzDensity('standard')
    expect(resolveBzDensityFromElement(leaf), '容器都没有时回落根节点').toBe('standard')
    clearBzDensity()
  })
})
