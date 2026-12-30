/**
 * BZ Design System · 初始化诊断（BZ-R02）
 * 契约：BZ Core 不设默认密度；组件在挂载时必须能报告「未初始化」，绝不静默塌陷。
 * 机制：
 *  1. 结构性诊断由 CSS 承担（styles/diagnostic.scss 描红虚线边框）——不依赖任何 JS 是否被调用；
 *  2. 语义性诊断由本模块承担（console.error 一次，给出修复指引）；
 *  3. 同一 code 每进程只报一次，避免日志刷屏。
 */
import type { BzDiagnostic, BzDiagnosticCode } from '../types/design-system.ts'
import { getBzTheme, isBzRuntimeAvailable } from './theme.ts'
import { getBzDensity, resolveBzDensityFromElement } from './density.ts'

const reported = new Set<BzDiagnosticCode>()

interface BzDiagnosticsOptions {
  /** 传入组件根元素时，密度按「该元素向上最近一层」判定（局部密度容器不再被误报） */
  host?: Element | null
}

export function getBzDiagnostics(options: BzDiagnosticsOptions = {}): BzDiagnostic[] {
  const list: BzDiagnostic[] = []
  if (!isBzRuntimeAvailable()) {
    list.push({
      code: 'runtime-unsupported',
      severity: 'warn',
      message: '[BZ] 当前环境没有 document，主题与密度无法应用（SSR 场景属预期）',
    })
    return list
  }
  const resolvedDensity = options.host
    ? resolveBzDensityFromElement(options.host)
    : getBzDensity()
  if (resolvedDensity === null) {
    list.push({
      code: 'missing-density',
      severity: 'error',
      message:
        '[BZ] 密度未初始化（根节点与就近容器均未设置 data-bz-density）：' +
        '控件高度将使用 40px 诊断性兜底并描红虚线边框。' +
        '接入方必须先调用 setBzDensity() 或 applyBzAppearance({ theme, density })，' +
        '或在局部容器上声明 [data-bz-density]。',
    })
  }
  const theme = getBzTheme()
  if (theme === null && typeof document !== 'undefined' && document.documentElement.dataset.bzTheme !== undefined) {
    list.push({
      code: 'unknown-theme',
      severity: 'error',
      message: '[BZ] 根节点 data-bz-theme 的值不是合法主题，已回落到 Light 兜底语义',
    })
  }
  return list
}

interface BzReportOptions extends BzDiagnosticsOptions {
  log?: (message: string) => void
}

/** 上报诊断（默认 console.error）；同一 code 只报一次。兼容旧签名：直接传 log 函数 */
export function reportBzDiagnostics(
  options: BzReportOptions | ((message: string) => void) = {},
): BzDiagnostic[] {
  const opts: BzReportOptions = typeof options === 'function' ? { log: options } : options
  const log = opts.log ?? ((m: string) => console.error(m))
  const diagnostics = getBzDiagnostics({ host: opts.host })
  for (const item of diagnostics) {
    if (reported.has(item.code)) continue
    reported.add(item.code)
    log(item.message)
  }
  return diagnostics
}

/** 上报单条诊断（同一 code 只报一次） */
export function reportBzDiagnosticOnce(code: BzDiagnosticCode, message: string): void {
  if (reported.has(code)) return
  reported.add(code)
  console.error(message)
}

/** 仅测试使用：清空「已上报」记录 */
export function resetBzDiagnosticLog(): void {
  reported.clear()
}
