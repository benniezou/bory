/**
 * BZ Design System · Density Runtime
 * 职责：把密度落到根节点属性 `data-bz-density`，由 tokens/density.scss 提供三档刻度。
 * 约束：
 *  - **不提供默认密度**：不传参不写值，CSS 中也不存在无属性默认档；
 *    未初始化时 --bz-control-height 等令牌为空，属「必须先显式初始化」的刻意设计。
 *  - 无 document 环境安全（返回 'unsupported'）。
 *  - 非法档位抛 TypeError。
 *  - 重复设置同一档不写 DOM（幂等）。
 */
import {
  BZ_DENSITIES,
  BZ_DENSITY_DATASET_KEY,
  type BzDensity,
  type BzDensityScale,
  type BzRuntimeResult,
} from '../types/design-system.ts'

/**
 * 三档密度的权威刻度表（TS 侧）。
 * 必须与 src/design-system/tokens/density.scss 逐值一致，tests/bz/density-tokens.test.ts 会做交叉校验。
 */
export const BZ_DENSITY_SCALE: Readonly<Record<BzDensity, BzDensityScale>> = {
  compact: { controlHeight: '28px', tableRowHeight: '32px', layoutGap: '8px' },
  standard: { controlHeight: '32px', tableRowHeight: '40px', layoutGap: '12px' },
  comfortable: { controlHeight: '36px', tableRowHeight: '48px', layoutGap: '16px' },
}

function getRootElement(): HTMLElement | null {
  if (typeof document === 'undefined' || !document) return null
  const root = document.documentElement
  return root ?? null
}

export function isBzDensityRuntimeAvailable(): boolean {
  return getRootElement() !== null
}

export function assertBzDensity(value: unknown): asserts value is BzDensity {
  if (typeof value !== 'string' || !BZ_DENSITIES.includes(value as BzDensity)) {
    throw new TypeError(
      `[BZ] 非法密度档 ${String(value)}，允许值：${BZ_DENSITIES.join(' | ')}`,
    )
  }
}

export function getBzDensity(): BzDensity | null {
  const root = getRootElement()
  if (!root) return null
  const current = root.dataset[BZ_DENSITY_DATASET_KEY]
  return BZ_DENSITIES.includes(current as BzDensity) ? (current as BzDensity) : null
}

/** 读取当前档位的刻度表；未初始化返回 null */
export function getBzDensityScale(): BzDensityScale | null {
  const density = getBzDensity()
  return density ? BZ_DENSITY_SCALE[density] : null
}

/**
 * 设置密度档位。返回 changed / unchanged / unsupported。
 */
export function setBzDensity(density: BzDensity): BzRuntimeResult {
  assertBzDensity(density)
  const root = getRootElement()
  if (!root) return 'unsupported'
  if (root.dataset[BZ_DENSITY_DATASET_KEY] === density) return 'unchanged'
  root.dataset[BZ_DENSITY_DATASET_KEY] = density
  return 'changed'
}

/** 清除密度属性（回到「未初始化」状态，令牌为空） */
export function clearBzDensity(): BzRuntimeResult {
  const root = getRootElement()
  if (!root) return 'unsupported'
  if (root.dataset[BZ_DENSITY_DATASET_KEY] === undefined) return 'unchanged'
  delete root.dataset[BZ_DENSITY_DATASET_KEY]
  return 'changed'
}
