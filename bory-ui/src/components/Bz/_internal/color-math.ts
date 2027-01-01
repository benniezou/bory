/**
 * BzColorPicker 纯数学：色值归一化（零依赖，无第三方颜色库）
 * ---------------------------------------------------------------------
 * 口径：本批实测 4 处调用全部把颜色存为 hex 字符串（主题色 / 开关色 / 打印元素色），
 * 无 show-alpha、无 rgb/hsl 回传需求，因此只实现「任意输入 → #rrggbb 或 null」的
 * 归一化，不做 hex/rgb/hsl 互转（0 用量特性，见批次报告映射表）。
 */

const HEX6 = /^#?([0-9a-f]{6})$/i
const HEX3 = /^#?([0-9a-f]{3})$/i

/**
 * 归一化为小写 6 位 hex（带 #）。
 * 接受：'#abc' / 'abc' / '#aabbcc' / 'AABBCC'（首尾空白容忍）；缩写自动展开。
 * 拒绝并返回 null：空串、非字符串、颜色名、rgb()/hsl()、4 位缩写带 alpha、8 位带 alpha、含非法字符。
 */
export function normalizeHexColor(input: unknown): string | null {
  if (typeof input !== 'string') return null
  const text = input.trim()
  const six = HEX6.exec(text)
  if (six) return `#${six[1].toLowerCase()}`
  const three = HEX3.exec(text)
  if (three) {
    const [r, g, b] = three[1].split('')
    return `#${(r + r + g + g + b + b).toLowerCase()}`
  }
  return null
}

/** 原生 <input type="color"> 的合法取值兜底：null 时给纯黑（原生控件不接受空值） */
export const NATIVE_FALLBACK_COLOR = '#000000'

export function resolveNativeColor(hex: string | null): string {
  return hex ?? NATIVE_FALLBACK_COLOR
}
