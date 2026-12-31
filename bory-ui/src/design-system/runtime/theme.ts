/**
 * BZ Design System · Theme Runtime
 * 职责：把主题落到根节点属性 `data-bz-theme`，供 CSS 选择器切换语义令牌。
 * 约束：
 *  - 无 document 环境（SSR / 单测 node 环境）安全：一律返回 'unsupported'，不抛错。
 *  - 非法参数抛 TypeError，不做静默兜底（避免把错误值写进 DOM）。
 *  - 重复设置同一值不写 DOM，返回 'unchanged'（幂等）。
 */
import {
  BZ_THEMES,
  BZ_THEME_DATASET_KEY,
  type BzRuntimeResult,
  type BzTheme,
} from '../types/design-system.ts'

function getRootElement(): HTMLElement | null {
  if (typeof document === 'undefined' || !document) return null
  const root = document.documentElement
  return root ?? null
}

export function isBzRuntimeAvailable(): boolean {
  return getRootElement() !== null
}

export function assertBzTheme(value: unknown): asserts value is BzTheme {
  if (typeof value !== 'string' || !BZ_THEMES.includes(value as BzTheme)) {
    throw new TypeError(
      `[BZ] 非法主题 ${String(value)}，允许值：${BZ_THEMES.join(' | ')}`,
    )
  }
}

export function getBzTheme(): BzTheme | null {
  const root = getRootElement()
  if (!root) return null
  const current = root.dataset[BZ_THEME_DATASET_KEY]
  return BZ_THEMES.includes(current as BzTheme) ? (current as BzTheme) : null
}

/**
 * 设置主题。返回 changed / unchanged / unsupported。
 */
export function setBzTheme(theme: BzTheme): BzRuntimeResult {
  assertBzTheme(theme)
  const root = getRootElement()
  if (!root) return 'unsupported'
  if (root.dataset[BZ_THEME_DATASET_KEY] === theme) return 'unchanged'
  root.dataset[BZ_THEME_DATASET_KEY] = theme
  return 'changed'
}

/** 清除主题属性（回到 CSS 的 `:root` 默认：Light） */
export function clearBzTheme(): BzRuntimeResult {
  const root = getRootElement()
  if (!root) return 'unsupported'
  if (root.dataset[BZ_THEME_DATASET_KEY] === undefined) return 'unchanged'
  delete root.dataset[BZ_THEME_DATASET_KEY]
  return 'changed'
}
