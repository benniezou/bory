/**
 * BzSlider 纯数学：clamp / 步进取整 / 比例换算（零依赖，逐边界单测见
 * tests/bz/slider-color-math.test.ts）
 */

/** 夹紧到 [min, max]；非有限值回落 min；max<min 退化返回 min */
export function clampNumber(value: number, min: number, max: number): number {
  if (!Number.isFinite(value)) return min
  if (max < min) return min
  return Math.min(Math.max(value, min), max)
}

/** step 的小数位数（含浮点容差），非法 step 返回 0 */
function decimalsOf(step: number): number {
  const text = String(step)
  const dot = text.indexOf('.')
  return dot === -1 ? 0 : text.length - dot - 1
}

/**
 * 以 min 为锚点吸附到 step 网格；就近取整并消除 0.30000000000000004 类浮点毛刺。
 * step<=0 或非有限时不吸附，原值返回（视为连续取值）。
 */
export function snapToStep(value: number, min: number, step: number): number {
  if (!Number.isFinite(value)) return min
  if (!Number.isFinite(step) || step <= 0) return value
  const units = (value - min) / step
  const snapped = min + Math.round(units) * step
  const digits = Math.min(decimalsOf(step) + 6, 12)
  const factor = 10 ** digits
  return Math.round(snapped * factor) / factor
}

/** clamp + snap 的归一入口；非有限回落 min */
export function normalizeSliderValue(value: number, min: number, max: number, step: number): number {
  return snapToStep(clampNumber(value, min, max), min, step)
}

/** 值 → 轨道百分比（0..100）；max===min 退化 0 */
export function percentOfValue(value: number, min: number, max: number): number {
  if (max === min) return 0
  return ((clampNumber(value, min, max) - min) / (max - min)) * 100
}

/** 轨道位置比例（0..1，可越界）→ 归一值 */
export function valueFromRatio(ratio: number, min: number, max: number, step: number): number {
  const safe = Number.isFinite(ratio) ? Math.min(Math.max(ratio, 0), 1) : 0
  return normalizeSliderValue(min + safe * (max - min), min, max, step)
}
