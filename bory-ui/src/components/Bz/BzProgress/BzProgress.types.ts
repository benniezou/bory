/**
 * BzProgress · 进度条契约（BZ-COMP2-feedback）
 *
 * 边界（普查驱动，明细见 docs/11-前端工程治理/BZ-COMP/feedback.md 映射表）：
 *  · 仅支持 line 形态：现网 29 处 `<el-progress>` 全部为默认 line，
 *    `type="circle" / "dashboard"`、`width` 实测 0 用量 → 不提供（硬门禁 §0-2，不为凑 API 造代码）。
 *  · `percentage` 必填 number；越界钳制 0..100；非数回落 0 并在 DEV 响亮诊断。
 *  · `strokeWidth` 保留 EP 数字轴（实测 3/4/6/8/10/12/14），语义为 px，
 *    渲染时按基准 14px 换算成 em 注入自定义属性（换算口径见 _internal/progressMath.ts）。
 *  · `color` 支持字符串与函数（实测 3 处函数返回色值）；EP 渐变对象不支持（0 用量）。
 *    注入走 `--bz-progress-color` 自定义属性，不落内联字面色。
 *  · 动效 API 收 `indeterminate / striped / stripedFlow / duration`（实测各 2 处，dispatch 批次页）；
 *    `prefers-reduced-motion: reduce` 下全部降级为静态。
 *  · 不设 `size` prop（硬门禁 §3-8：形态轴不与尺寸轴混用）。
 */
export type BzProgressStatus = 'success' | 'exception' | 'warning'
export type BzProgressColor = string | ((percentage: number) => string)

export interface BzProgressProps {
  /** 进度百分比；越界钳制 0..100，非数回落 0 并 DEV 诊断 */
  percentage: number
  /** 显式状态；未传时 >=100 自动 success（EP 等价） */
  status?: BzProgressStatus
  /** 可访问名称；缺省回落百分比文本并 DEV 诊断 */
  label?: string
  /** 条厚（px 语义数字轴），渲染按 14px=1em 换算注入 */
  strokeWidth?: number
  /** 是否显示百分比文本，默认 true */
  showText?: boolean
  /** 文本置于条内（实测 3 处） */
  textInside?: boolean
  /** 文本格式化钩子（实测 3 处：toFixed(1) 场景） */
  format?: (percentage: number) => string
  /** 条色：字符串（建议传 var(--bz-*)）或以钳制后百分比为参的函数 */
  color?: BzProgressColor
  /** 不确定进度（条往返流动，实测 2 处配合 striped-flow） */
  indeterminate?: boolean
  /** 条纹底纹 */
  striped?: boolean
  /** 条纹流动动画（需 striped=true） */
  stripedFlow?: boolean
  /** 动效周期（秒），缺省走令牌 --bz-comp-progress-duration */
  duration?: number
}
