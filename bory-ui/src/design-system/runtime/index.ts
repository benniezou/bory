/**
 * BZ Design System · Runtime 出口
 * 一次初始化外观：主题与密度都必须显式传入（BZ 不给默认值）。
 */
import type { BzAppearance, BzRuntimeResult } from '../types/design-system.ts'
import { clearBzTheme, getBzTheme, setBzTheme } from './theme.ts'
import { clearBzDensity, getBzDensity, getBzDensityScale, setBzDensity } from './density.ts'

export interface BzRuntimeSnapshot {
  readonly theme: ReturnType<typeof getBzTheme>
  readonly density: ReturnType<typeof getBzDensity>
  readonly available: boolean
}

/** 应用外观：两项必填，缺一即抛 TypeError（不做默认密度兜底） */
export function applyBzAppearance(appearance: BzAppearance): BzRuntimeResult {
  if (!appearance || typeof appearance !== 'object') {
    throw new TypeError('[BZ] applyBzAppearance 需要一个 { theme, density } 对象')
  }
  if (appearance.theme === undefined || appearance.density === undefined) {
    throw new TypeError('[BZ] applyBzAppearance 的 theme 与 density 都必须显式给出')
  }
  const themeResult = setBzTheme(appearance.theme)
  const densityResult = setBzDensity(appearance.density)
  if (themeResult === 'unsupported' || densityResult === 'unsupported') return 'unsupported'
  return themeResult === 'changed' || densityResult === 'changed' ? 'changed' : 'unchanged'
}

export function getBzSnapshot(): BzRuntimeSnapshot {
  return {
    theme: getBzTheme(),
    density: getBzDensity(),
    available: typeof document !== 'undefined',
  }
}

export { clearBzDensity, getBzDensity, getBzDensityScale, setBzDensity, BZ_DENSITY_SCALE } from './density.ts'
export { clearBzTheme, getBzTheme, setBzTheme } from './theme.ts'
export type { BzAppearance, BzDensity, BzRuntimeResult, BzTheme } from '../types/design-system.ts'
