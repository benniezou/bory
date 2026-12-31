/**
 * BZ Design System · Runtime 出口
 * 一次初始化外观：主题与密度都必须显式传入（BZ 不给默认值）。
 */
import type { BzAppearance, BzDensity, BzRuntimeResult, BzTheme } from '../types/design-system.ts'
import { assertBzDensity, clearBzDensity, getBzDensity, getBzDensityScale, setBzDensity } from './density.ts'
import { assertBzTheme, clearBzTheme, getBzTheme, isBzRuntimeAvailable, setBzTheme } from './theme.ts'

export interface BzRuntimeSnapshot {
  readonly theme: BzTheme | null
  readonly density: BzDensity | null
  readonly available: boolean
}

/**
 * 应用外观。**原子语义**（API V1.0 修订）：
 *  1. 先校验 theme 与 density 全部参数，任一非法立即抛 TypeError，**此时不写任何 DOM**；
 *  2. 再判断运行时可用性，不可用返回 'unsupported'，同样不写 DOM；
 *  3. 最后连续写入两项属性，任一项 changed 即返回 'changed'。
 * 因此不存在「主题已改、密度非法抛错」的部分成功状态。
 */
export function applyBzAppearance(appearance: BzAppearance): BzRuntimeResult {
  if (!appearance || typeof appearance !== 'object') {
    throw new TypeError('[BZ] applyBzAppearance 需要一个 { theme, density } 对象')
  }
  if (appearance.theme === undefined || appearance.density === undefined) {
    throw new TypeError('[BZ] applyBzAppearance 的 theme 与 density 都必须显式给出')
  }

  // 步骤 1：全部参数校验先做完（不触碰 DOM）
  assertBzTheme(appearance.theme)
  assertBzDensity(appearance.density)

  // 步骤 2：运行时不可用则整体放弃
  if (!isBzRuntimeAvailable()) return 'unsupported'

  // 步骤 3：写入（校验已通过，不会中途抛错）
  const themeResult = setBzTheme(appearance.theme)
  const densityResult = setBzDensity(appearance.density)
  return themeResult === 'changed' || densityResult === 'changed' ? 'changed' : 'unchanged'
}

export function getBzSnapshot(): BzRuntimeSnapshot {
  return {
    theme: getBzTheme(),
    density: getBzDensity(),
    available: typeof document !== 'undefined',
  }
}

export {
  clearBzDensity,
  getBzDensity,
  getBzDensityScale,
  setBzDensity,
  BZ_DENSITY_SCALE,
  assertBzDensity,
  getBzDensityStorage,
  readPersistedBzDensity,
  persistBzDensity,
  bootstrapBzDensity,
} from './density.ts'
export { clearBzTheme, getBzTheme, setBzTheme, assertBzTheme, isBzRuntimeAvailable } from './theme.ts'
export { initAppBzRuntime } from './app-bridge.ts'
export type { BzAppRuntimeHandle, BzAppRuntimeSetResult } from './app-bridge.ts'
export { getBzDiagnostics, reportBzDiagnostics, resetBzDiagnosticLog } from './diagnostics.ts'
export type {
  BzAppearance,
  BzDensity,
  BzDiagnostic,
  BzDiagnosticCode,
  BzRuntimeResult,
  BzTheme,
  BzDensityStorage,
  BzDensityStorageRead,
  BzDensityPersistResult,
  BzDensityBootstrapOptions,
  BzDensityBootstrapResult,
} from '../types/design-system.ts'
