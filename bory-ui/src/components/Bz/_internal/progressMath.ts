/**
 * BzProgress · 纯逻辑单源（BZ-COMP2-feedback）
 * ---------------------------------------------------------------------
 * 这里只放无 DOM 依赖的归一化/推导函数，供组件与单测共用（TDD 逐边界断言见
 * tests/component/bz-progress-math.spec.ts）。放在 _internal 是为了保持
 * 组件目录「恰好 3 文件」结构（BZ-COMPONENT-RULES §1）。
 *
 * px→em 换算口径：以 EP 基准字号 14px 为 1em。el-progress 的 stroke-width
 * 数字语义是 px，BZ 侧保留数字 API，但渲染时注入 `px / 14` 的 em 自定义属性，
 * 使条厚随字号/密度联动，且组件源码内不出现 px 字面值（硬门禁 §3-2）。
 */
import type { BzProgressColor, BzProgressStatus } from '../BzProgress/BzProgress.types.ts'

export const BZ_PROGRESS_STROKE_BASE_PX = 14

/** percentage 归一：有限数钳制到 [0,100]；非数 invalid 且回落 0（绝不透传 NaN） */
export function normalizeBzProgress(value: unknown): { ok: boolean; percentage: number } {
  if (typeof value !== 'number' || !Number.isFinite(value)) {
    return { ok: false, percentage: 0 }
  }
  return { ok: true, percentage: Math.min(Math.max(value, 0), 100) }
}

/** 状态推导：显式合法值优先；未显式时 >=100 推导 success（EP 等价）。'' 与非法值等同未传 */
export function deriveBzProgressStatus(
  percentage: number,
  explicit?: BzProgressStatus | '',
): BzProgressStatus | undefined {
  if (explicit === 'success' || explicit === 'exception' || explicit === 'warning') {
    return explicit
  }
  return percentage >= 100 ? 'success' : undefined
}

/** stroke-width（px 语义）→ em 字符串；非法返回 undefined 交令牌兜底 */
export function bzStrokePxToEm(px: unknown): string | undefined {
  if (typeof px !== 'number' || !Number.isFinite(px) || px <= 0) return undefined
  const em = Number((px / BZ_PROGRESS_STROKE_BASE_PX).toFixed(4))
  return `${em}em`
}

/** color 归一：字符串直用；函数以钳制后 percentage 调用；渐变对象不支持（普查 0 用量） */
export function resolveBzProgressColor(
  color: BzProgressColor | undefined,
  percentage: number,
): string | undefined {
  if (typeof color === 'string') return color.trim() || undefined
  if (typeof color === 'function') {
    try {
      const out = color(percentage)
      return typeof out === 'string' && out.trim() !== '' ? out : undefined
    } catch {
      return undefined
    }
  }
  return undefined
}

/** 文本：format 优先（坏值回落缺省）；缺省四舍五入整数百分比 */
export function formatBzProgressText(
  percentage: number,
  format?: (percentage: number) => string,
): string {
  const fallback = `${Math.round(percentage)}%`
  if (typeof format !== 'function') return fallback
  try {
    const out = format(percentage)
    return typeof out === 'string' && out !== '' ? out : fallback
  } catch {
    return fallback
  }
}

/** duration（秒）归一：正有限数通过，否则 undefined 走令牌默认 */
export function normalizeBzProgressDuration(seconds: unknown): number | undefined {
  if (typeof seconds !== 'number' || !Number.isFinite(seconds) || seconds <= 0) {
    return undefined
  }
  return seconds
}
