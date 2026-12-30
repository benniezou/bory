/**
 * BZ-R02 诊断契约 · 组件层测试
 * 目标：密度未初始化时「必须有明确诊断」，不允许静默
 */
import { describe, it, expect, vi, afterEach } from 'vitest'
import { mount } from '@vue/test-utils'
import { BzButton } from '../../src/components/Bz/BzButton/index.ts'
import { BzInput } from '../../src/components/Bz/BzInput/index.ts'
import { getBzDiagnostics, reportBzDiagnostics, resetBzDiagnosticLog } from '../../src/design-system/runtime/diagnostics.ts'
import { setBzDensity } from '../../src/design-system/runtime/density.ts'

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
