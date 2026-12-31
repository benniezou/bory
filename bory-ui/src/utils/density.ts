/**
 * 界面密度档位 —— 与右上角「界面密度」及布局设置联动
 *
 * 写入 html[data-density]，density.scss 据此切换
 * 表格行高 / 表单间距 / 菜单行高 / 页面骨架与状态印章尺寸。
 * 字号不在本档位内，仍由「字体大小」的 --erp-font-* 控制。
 *
 * 自本版起同时驱动 BZ Design System 的密度令牌（html[data-bz-density]）。
 * 值源唯一：主仓 settings 是唯一写入方，BZ 只消费，不建自有持久化（storage: null）。
 */
import { setBzDensity, type BzDensity } from '@/design-system/runtime'

export type Density = 'compact' | 'standard' | 'loose'

export function normalizeDensity(value: string): Density {
  return value === 'compact' || value === 'loose' ? value : 'standard'
}

/**
 * 主仓词表 → BZ 词表映射。
 *
 * 两套词表第三档不同名：主仓 `loose`，BZ `comfortable`。
 * 直接透传会让 `loose` 命中 BZ 的 assertBzDensity 并抛 TypeError，故必须显式映射。
 */
export function toBzDensity(value: Density): BzDensity {
  return value === 'compact' ? 'compact' : value === 'loose' ? 'comfortable' : 'standard'
}

export function applyDensity(value: string): void {
  const density = normalizeDensity(value)
  document.documentElement.dataset.density = density
  // 主仓是唯一值源，BZ 只消费：这里是 BZ 密度属性的唯一写入口（经 runtime.setBzDensity）
  setBzDensity(toBzDensity(density))
}
