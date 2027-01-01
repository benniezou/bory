/**
 * BzSteps 纯逻辑契约（vitest，无需 DOM）
 * 覆盖：active 越界钳制逐边界、状态推导（显式优先/finish-status/边界索引）、space → em 换算。
 */
import { describe, it, expect } from 'vitest'
import {
  BZ_STEP_STATUS_LABEL,
  clampBzStepsActive,
  resolveBzStepStatus,
  bzStepsSpaceToVar,
} from '../../src/components/Bz/_internal/stepsContext.ts'

describe('clampBzStepsActive · 逐边界', () => {
  it('区间内原样取整返回', () => {
    expect(clampBzStepsActive(0, 5)).toBe(0)
    expect(clampBzStepsActive(3, 5)).toBe(3)
    expect(clampBzStepsActive(5, 5)).toBe(5)
    expect(clampBzStepsActive(2.7, 5)).toBe(2)
  })

  it('负数钳到 0', () => {
    expect(clampBzStepsActive(-1, 5)).toBe(0)
    expect(clampBzStepsActive(-0.5, 5)).toBe(0)
  })

  it('超过步骤数钳到 count（全部完成态）', () => {
    expect(clampBzStepsActive(99, 3)).toBe(3)
    expect(clampBzStepsActive(1, 0)).toBe(0)
  })

  it('非有限数（NaN / Infinity）回落到 0', () => {
    expect(clampBzStepsActive(Number.NaN, 4)).toBe(0)
    expect(clampBzStepsActive(Number.POSITIVE_INFINITY, 4)).toBe(0)
    expect(clampBzStepsActive(Number.NEGATIVE_INFINITY, 4)).toBe(0)
  })

  it('count 为负按 0 处理', () => {
    expect(clampBzStepsActive(2, -3)).toBe(0)
  })
})

describe('resolveBzStepStatus · 状态推导', () => {
  it('显式 status 优先于位置推导', () => {
    expect(
      resolveBzStepStatus({ index: 0, active: 1, count: 3, finishStatus: 'finish', explicit: 'error' }),
    ).toBe('error')
  })

  it('index < active → finishStatus', () => {
    expect(
      resolveBzStepStatus({ index: 0, active: 2, count: 3, finishStatus: 'finish' }),
    ).toBe('finish')
    expect(
      resolveBzStepStatus({ index: 0, active: 2, count: 3, finishStatus: 'success' }),
    ).toBe('success')
  })

  it('index === active → process', () => {
    expect(
      resolveBzStepStatus({ index: 1, active: 1, count: 3, finishStatus: 'finish' }),
    ).toBe('process')
  })

  it('index > active → wait', () => {
    expect(
      resolveBzStepStatus({ index: 2, active: 1, count: 3, finishStatus: 'finish' }),
    ).toBe('wait')
  })

  it('active === count（全部完成）：没有 process 步', () => {
    const list = [0, 1, 2].map((i) =>
      resolveBzStepStatus({ index: i, active: 3, count: 3, finishStatus: 'finish' }),
    )
    expect(list).toEqual(['finish', 'finish', 'finish'])
  })

  it('active === 0：首步 process，其余 wait', () => {
    const list = [0, 1, 2].map((i) =>
      resolveBzStepStatus({ index: i, active: 0, count: 3, finishStatus: 'finish' }),
    )
    expect(list).toEqual(['process', 'wait', 'wait'])
  })

  it('未注册索引（index < 0）按 wait 兜底', () => {
    expect(
      resolveBzStepStatus({ index: -1, active: 0, count: 3, finishStatus: 'finish' }),
    ).toBe('wait')
  })
})

describe('BZ_STEP_STATUS_LABEL · 状态不得只靠颜色', () => {
  it('五种状态都有可朗读文案，success/finish 都读「已完成」，error 读「失败」', () => {
    expect(BZ_STEP_STATUS_LABEL.wait).toBe('未开始')
    expect(BZ_STEP_STATUS_LABEL.process).toBe('进行中')
    expect(BZ_STEP_STATUS_LABEL.finish).toBe('已完成')
    expect(BZ_STEP_STATUS_LABEL.success).toBe('已完成')
    expect(BZ_STEP_STATUS_LABEL.error).toBe('失败')
  })
})

describe('bzStepsSpaceToVar · space 数字 API 不得输出 px 字面值', () => {
  it('数字按 16px 基准换算为 em', () => {
    expect(bzStepsSpaceToVar(70)).toBe('4.375em')
    expect(bzStepsSpaceToVar(32)).toBe('2em')
    expect(bzStepsSpaceToVar(0)).toBe('0em')
  })

  it('px 字符串同样换算为 em', () => {
    expect(bzStepsSpaceToVar('70px')).toBe('4.375em')
    expect(bzStepsSpaceToVar('8.5px')).toBe('0.53125em')
  })

  it('其它合法长度字符串原样透传', () => {
    expect(bzStepsSpaceToVar('2em')).toBe('2em')
    expect(bzStepsSpaceToVar(' 100% ')).toBe('100%')
  })

  it('非法值（负数 / NaN / 空串）返回 undefined', () => {
    expect(bzStepsSpaceToVar(-8)).toBeUndefined()
    expect(bzStepsSpaceToVar(Number.NaN)).toBeUndefined()
    expect(bzStepsSpaceToVar('')).toBeUndefined()
    expect(bzStepsSpaceToVar('   ')).toBeUndefined()
  })
})
