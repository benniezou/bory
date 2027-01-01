/**
 * BzProgress · 纯逻辑单测（BZ-COMP2-feedback）
 * clamp / 状态推导 / px→em 换算 / color 解析 / 文本格式化 / duration 归一，逐边界断言。
 * 与行为测试 bz-progress.spec.ts 分开：这里只测 `_internal/progressMath.ts` 的纯函数。
 */
import { describe, it, expect } from 'vitest'
import {
  BZ_PROGRESS_STROKE_BASE_PX,
  bzStrokePxToEm,
  deriveBzProgressStatus,
  formatBzProgressText,
  normalizeBzProgress,
  normalizeBzProgressDuration,
  resolveBzProgressColor,
} from '../../src/components/Bz/_internal/progressMath.ts'

describe('normalizeBzProgress · percentage 归一', () => {
  it('区间内数值原样通过（含小数）', () => {
    expect(normalizeBzProgress(0)).toEqual({ ok: true, percentage: 0 })
    expect(normalizeBzProgress(42)).toEqual({ ok: true, percentage: 42 })
    expect(normalizeBzProgress(99.9)).toEqual({ ok: true, percentage: 99.9 })
    expect(normalizeBzProgress(100)).toEqual({ ok: true, percentage: 100 })
  })

  it('越界钳制到 0..100 且 ok', () => {
    expect(normalizeBzProgress(-5)).toEqual({ ok: true, percentage: 0 })
    expect(normalizeBzProgress(150)).toEqual({ ok: true, percentage: 100 })
    expect(normalizeBzProgress(-0.0001)).toEqual({ ok: true, percentage: 0 })
    expect(normalizeBzProgress(100.0001)).toEqual({ ok: true, percentage: 100 })
  })

  it('非有限数（NaN/Infinity）判 invalid 并回落 0，绝不透传 NaN', () => {
    expect(normalizeBzProgress(Number.NaN)).toEqual({ ok: false, percentage: 0 })
    expect(normalizeBzProgress(Number.POSITIVE_INFINITY)).toEqual({ ok: false, percentage: 0 })
    expect(normalizeBzProgress(Number.NEGATIVE_INFINITY)).toEqual({ ok: false, percentage: 0 })
  })

  it('非 number 类型一律 invalid（EP 契约就是 number，不做字符串暗转换）', () => {
    for (const bad of [undefined, null, '50', {}, [], true, false, () => 1]) {
      expect(normalizeBzProgress(bad)).toEqual({ ok: false, percentage: 0 })
    }
  })
})

describe('deriveBzProgressStatus · 状态推导', () => {
  it('显式 status 优先，且 100% 也不覆盖显式 exception/warning', () => {
    expect(deriveBzProgressStatus(100, 'exception')).toBe('exception')
    expect(deriveBzProgressStatus(100, 'warning')).toBe('warning')
    expect(deriveBzProgressStatus(30, 'success')).toBe('success')
  })

  it('无显式 status 时 >=100 推导 success（EP 等价行为）', () => {
    expect(deriveBzProgressStatus(100)).toBe('success')
    expect(deriveBzProgressStatus(99.9)).toBeUndefined()
    expect(deriveBzProgressStatus(0)).toBeUndefined()
  })

  it('空串 / 非法值等同未传（现网三元表达式回落空串的迁移口径）', () => {
    expect(deriveBzProgressStatus(50, '')).toBeUndefined()
    expect(deriveBzProgressStatus(50, 'nope' as never)).toBeUndefined()
    expect(deriveBzProgressStatus(100, '')).toBe('success')
  })
})

describe('bzStrokePxToEm · px→em 换算口径（基准 14px）', () => {
  it('基准常量登记为 14（EP 默认字号口径，报告说明换算依据）', () => {
    expect(BZ_PROGRESS_STROKE_BASE_PX).toBe(14)
  })

  it('整除值输出最简 em', () => {
    expect(bzStrokePxToEm(14)).toBe('1em')
    expect(bzStrokePxToEm(7)).toBe('0.5em')
  })

  it('普查全部档位（3/4/6/8/10/12/14）都得到 4 位内有效 em，无 px 字面', () => {
    for (const px of [3, 4, 6, 8, 10, 12, 14]) {
      const em = bzStrokePxToEm(px)
      expect(em).toMatch(/^[0-9.]+em$/)
      expect(em).not.toContain('px')
    }
    expect(bzStrokePxToEm(8)).toBe('0.5714em')
    expect(bzStrokePxToEm(6)).toBe('0.4286em')
  })

  it('非法值（0/负数/NaN/非 number）返回 undefined，交由令牌兜底', () => {
    expect(bzStrokePxToEm(0)).toBeUndefined()
    expect(bzStrokePxToEm(-2)).toBeUndefined()
    expect(bzStrokePxToEm(Number.NaN)).toBeUndefined()
    expect(bzStrokePxToEm('8')).toBeUndefined()
    expect(bzStrokePxToEm(undefined)).toBeUndefined()
  })
})

describe('resolveBzProgressColor · color 归一（字符串 / 函数 / 不支持对象）', () => {
  it('字符串直接使用', () => {
    expect(resolveBzProgressColor('var(--bz-color-status-warning)', 40)).toBe(
      'var(--bz-color-status-warning)',
    )
  })

  it('函数以钳制后的 percentage 调用并取返回值', () => {
    const spy = (p: number) => (p >= 85 ? 'warn' : 'ok')
    expect(resolveBzProgressColor(spy, 92)).toBe('warn')
    expect(resolveBzProgressColor(spy, 10)).toBe('ok')
  })

  it('函数抛错 / 返回空 / 非字符串 → undefined（回落令牌色，不带病注入）', () => {
    expect(resolveBzProgressColor(() => { throw new Error('boom') }, 50)).toBeUndefined()
    expect(resolveBzProgressColor(() => '', 50)).toBeUndefined()
    expect(resolveBzProgressColor(() => 123 as unknown as string, 50)).toBeUndefined()
  })

  it('EP 的渐变对象形态不支持（普查 0 用量），返回 undefined', () => {
    expect(resolveBzProgressColor({ from: '#fff', to: '#000' }, 50)).toBeUndefined()
  })

  it('未传 color → undefined', () => {
    expect(resolveBzProgressColor(undefined, 50)).toBeUndefined()
  })
})

describe('formatBzProgressText · 文本格式化', () => {
  it('缺省四舍五入到整数百分比（现网 format 均自行 toFixed，缺省对齐 EP）', () => {
    expect(formatBzProgressText(0)).toBe('0%')
    expect(formatBzProgressText(42.4)).toBe('42%')
    expect(formatBzProgressText(42.5)).toBe('43%')
    expect(formatBzProgressText(100)).toBe('100%')
  })

  it('format 函数以（钳制后）percentage 调用并作为最终文本', () => {
    expect(formatBzProgressText(83.14, (p) => `${p.toFixed(1)}%`)).toBe('83.1%')
  })

  it('format 抛错或非字符串 → 回落缺省文本，不得渲染 undefined', () => {
    expect(formatBzProgressText(30, () => { throw new Error('x') })).toBe('30%')
    expect(formatBzProgressText(30, (() => undefined) as never)).toBe('30%')
  })
})

describe('normalizeBzProgressDuration · 动效周期归一（秒）', () => {
  it('正有限数通过', () => {
    expect(normalizeBzProgressDuration(8)).toBe(8)
    expect(normalizeBzProgressDuration(0.5)).toBe(0.5)
  })

  it('0 / 负数 / NaN / 非 number → undefined（用令牌默认 3s）', () => {
    expect(normalizeBzProgressDuration(0)).toBeUndefined()
    expect(normalizeBzProgressDuration(-1)).toBeUndefined()
    expect(normalizeBzProgressDuration(Number.NaN)).toBeUndefined()
    expect(normalizeBzProgressDuration('3')).toBeUndefined()
    expect(normalizeBzProgressDuration(undefined)).toBeUndefined()
  })
})
