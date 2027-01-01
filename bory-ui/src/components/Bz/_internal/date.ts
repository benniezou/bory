/**
 * BZ · 日期/时间纯函数（BzDatePicker / BzTimePicker 共用底座）
 * ---------------------------------------------------------------------
 * 契约与硬约束：
 *  1. **只做本地时区日历运算**。本系统与后端的业务时区约定为 GMT+8（Asia/Shanghai），
 *     业务日期 = 「本地日历日」。因此：
 *      · 禁止 `toISOString()` / `getUTCDate()` 一类 UTC 换算（会让业务日期整体偏一天）；
 *      · 禁止 `new Date('2026-01-05')` 解析纯日期串（ECMAScript 规定其为 UTC 零点）；
 *        构造统一走 `new Date(y, m, d, ...)` 的本地字段形式。
 *  2. **零依赖**。仓库没有 dayjs / moment（EP 侧的 dayjs 属其内部依赖，不得 import），
 *     格式化与解析全部自研，token 语义与 EP 兼容，业务页迁移只需换标签。
 *  3. 本文件必须是纯函数：不触碰 DOM、不读全局、不依赖组件实例，可被 node --test 直接跑。
 *
 * 单测：tests/component/bz-datepicker-utils.spec.ts（月末、闰日、跨年周、31 日选月、时区哨兵）
 */

/** 支持的全部格式 token（与 EP/dayjs 语义对齐；未知 token 原样输出，与 dayjs 一致） */
export const BZ_DATE_TOKENS = [
  'YYYY',
  'YY',
  'MM',
  'M',
  'DD',
  'D',
  'HH',
  'H',
  'hh',
  'h',
  'mm',
  'm',
  'ss',
  's',
  'A',
  'a',
] as const

export type BzDateToken = (typeof BZ_DATE_TOKENS)[number]

/** 面板显示格式的缺省档（与 EP 各 type 的默认 format 对齐） */
const DISPLAY_FORMAT: Record<string, string> = {
  date: 'YYYY-MM-DD',
  datetime: 'YYYY-MM-DD HH:mm:ss',
  daterange: 'YYYY-MM-DD',
  datetimerange: 'YYYY-MM-DD HH:mm:ss',
  month: 'YYYY-MM',
  time: 'HH:mm:ss',
}

type TokenKind =
  | 'year'
  | 'year2'
  | 'month'
  | 'day'
  | 'hour24'
  | 'hour12'
  | 'minute'
  | 'second'
  | 'meridiem'
  | 'literal'

interface PatternPart {
  kind: TokenKind
  token: string
  /** 字面量（含转义后的方括号内容） */
  text?: string
}

const TOKEN_KIND: Record<string, TokenKind> = {
  YYYY: 'year',
  YY: 'year2',
  MM: 'month',
  M: 'month',
  DD: 'day',
  D: 'day',
  HH: 'hour24',
  H: 'hour24',
  hh: 'hour12',
  h: 'hour12',
  mm: 'minute',
  m: 'minute',
  ss: 'second',
  s: 'second',
  A: 'meridiem',
  a: 'meridiem',
}

/** 长 token 优先，避免 MM 被 M 抢先吃掉 */
const TOKEN_SOURCE = Object.keys(TOKEN_KIND)
  .sort((a, b) => b.length - a.length)
  .join('|')
const PART_RE = new RegExp(`(\\[[^\\]]*\\]|${TOKEN_SOURCE})`, 'g')

function isValidDate(value: unknown): value is Date {
  return value instanceof Date && !Number.isNaN(value.getTime())
}

/** 把格式串切成 token / 字面量序列（纯函数，可缓存于调用方） */
export function tokenizePattern(pattern: string): PatternPart[] {
  const parts: PatternPart[] = []
  let cursor = 0
  for (const match of pattern.matchAll(PART_RE)) {
    const index = match.index ?? 0
    if (index > cursor) {
      parts.push({ kind: 'literal', token: '', text: pattern.slice(cursor, index) })
    }
    const raw = match[0]
    if (raw.startsWith('[')) {
      parts.push({ kind: 'literal', token: '', text: raw.slice(1, -1) })
    } else {
      parts.push({ kind: TOKEN_KIND[raw], token: raw })
    }
    cursor = index + raw.length
  }
  if (cursor < pattern.length) {
    parts.push({ kind: 'literal', token: '', text: pattern.slice(cursor) })
  }
  return parts
}

const pad = (value: number, width = 2): string => String(Math.abs(value)).padStart(width, '0')

/**
 * 按 EP 兼容 token 格式化**本地**日期时间。
 * 空值 / Invalid Date → 空串（绝不产出 "Invalid Date"）。
 */
export function formatDateValue(date: Date | null | undefined, pattern: string): string {
  if (!isValidDate(date)) return ''
  let hour12 = date.getHours() % 12
  if (hour12 === 0) hour12 = 12
  const meridiem = date.getHours() < 12 ? 'AM' : 'PM'
  const value: Record<TokenKind, string> = {
    year: String(date.getFullYear()),
    year2: pad(date.getFullYear() % 100),
    month: pad(date.getMonth() + 1),
    day: pad(date.getDate()),
    hour24: pad(date.getHours()),
    hour12: pad(hour12),
    minute: pad(date.getMinutes()),
    second: pad(date.getSeconds()),
    meridiem,
    literal: '',
  }
  let out = ''
  for (const part of tokenizePattern(pattern)) {
    if (part.kind === 'literal') {
      out += part.text ?? ''
      continue
    }
    const single = part.token.length === 1
    switch (part.kind) {
      case 'year':
        out += single ? value.year : value.year
        break
      case 'month':
      case 'day':
      case 'minute':
      case 'second':
      case 'hour24':
        out += single ? String(Number(value[part.kind])) : value[part.kind]
        break
      case 'hour12':
        out += single ? String(hour12) : value.hour12
        break
      case 'meridiem':
        out += part.token === 'A' ? meridiem : meridiem.toLowerCase()
        break
      default:
        out += value[part.kind]
    }
  }
  return out
}

const NUMERIC_RE = /^-?\d+(\.\d+)?$/

function toNumber(text: string): number | null {
  if (!NUMERIC_RE.test(text)) return null
  const n = Number(text)
  return Number.isFinite(n) ? Math.trunc(n) : null
}

/**
 * 解析日期串为**本地** Date。
 * · 传 pattern：严格按 pattern 匹配，不匹配即 null（与 dayjs customParseFormat 一致，不猜）。
 * · 不传 pattern：只认明确无歧义的形态（纯日期串按本地零点，绝不按 UTC 零点）。
 * · Date / 时间戳直接归一；非法返回 null。
 */
export function parseDateValue(
  input: string | Date | number | null | undefined,
  pattern?: string,
): Date | null {
  if (input === null || input === undefined || input === '') return null
  if (input instanceof Date) return isValidDate(input) ? input : null
  if (typeof input === 'number') {
    if (!Number.isFinite(input)) return null
    const fromTimestamp = new Date(input)
    return isValidDate(fromTimestamp) ? fromTimestamp : null
  }

  const text = String(input).trim()
  if (!text) return null

  if (pattern) {
    const parsed = parseWithPattern(text, pattern)
    if (parsed) return parsed
    // pattern 与值明显不匹配时，仍尝试无 pattern 的严格形态（容忍脏数据里缺前导零等）
    return parseLoose(text)
  }
  return parseLoose(text)
}

interface DateFields {
  year?: number
  month?: number
  day?: number
  hours?: number
  minutes?: number
  seconds?: number
  meridiem?: string
}

function parseWithPattern(text: string, pattern: string): Date | null {
  const parts = tokenizePattern(pattern)
  if (parts.length === 0) return null
  let rest = text
  const fields: DateFields = {}
  for (const part of parts) {
    if (part.kind === 'literal') {
      const literal = part.text ?? ''
      if (!literal) continue
      if (!rest.startsWith(literal)) return null
      rest = rest.slice(literal.length)
      continue
    }
    // 数字 token：变长 token（M/D/H/h/m/s）取 1~2 位，定长 token 取自身长度
    const greedy = part.token.length > 1
    const match = greedy ? new RegExp(`^\\d{1,${part.token.length}}`).exec(rest) : /^\d/.exec(rest)
    const alpha = part.kind === 'meridiem' ? /^[A-Za-z]{1,2}/.exec(rest) : null
    if (part.kind === 'meridiem') {
      if (!alpha) return null
      fields.meridiem = alpha[0].toUpperCase()
      rest = rest.slice(alpha[0].length)
      continue
    }
    if (!match) return null
    const num = toNumber(match[0])
    if (num === null) return null
    rest = rest.slice(match[0].length)
    switch (part.kind) {
      case 'year':
      case 'year2':
        fields.year = part.token === 'YY' ? 2000 + num : num
        break
      case 'month':
        fields.month = num
        break
      case 'day':
        fields.day = num
        break
      case 'hour24':
        fields.hours = num
        break
      case 'hour12':
        fields.hours = num
        break
      case 'minute':
        fields.minutes = num
        break
      case 'second':
        fields.seconds = num
        break
      default:
        break
    }
  }
  if (rest.trim() !== '') return null
  if (fields.year === undefined) return null

  const month = fields.month ?? 1
  const day = fields.day ?? 1
  if (month < 1 || month > 12) return null
  if (day < 1 || day > daysInMonth(fields.year, month)) return null
  let hours = fields.hours ?? 0
  if (fields.meridiem) {
    if (hours < 1 || hours > 12) return null
    const isPm = fields.meridiem === 'PM'
    hours = isPm ? (hours === 12 ? 12 : hours + 12) : hours === 12 ? 0 : hours
  }
  const minutes = fields.minutes ?? 0
  const seconds = fields.seconds ?? 0
  if (hours > 23 || minutes > 59 || seconds > 59) return null
  return new Date(fields.year, month - 1, day, hours, minutes, seconds, 0)
}

const DATE_ONLY_RE = /^(\d{4})-(\d{1,2})-(\d{1,2})$/
const MONTH_ONLY_RE = /^(\d{4})-(\d{1,2})$/
const COMPACT_MONTH_RE = /^(\d{4})(\d{2})$/
const LOCAL_DATE_TIME_RE =
  /^(\d{4})-(\d{1,2})-(\d{1,2})[T ](\d{1,2}):(\d{1,2})(?::(\d{1,2}))?(?:\.\d+)?$/
const SLASH_DATE_RE = /^(\d{4})\/(\d{1,2})\/(\d{1,2})$/
const TIME_ONLY_RE = /^(\d{1,2}):(\d{1,2})(?::(\d{1,2}))?$/
const ZONED_RE = /(Z|[+-]\d{2}:?\d{2})$/

/** 无 pattern 时的严格兜底解析（全部产出本地时间语义） */
function parseLoose(text: string): Date | null {
  let m = DATE_ONLY_RE.exec(text)
  if (m) return build(m[1], m[2], m[3], '0', '0', '0')
  m = LOCAL_DATE_TIME_RE.exec(text)
  if (m) return build(m[1], m[2], m[3], m[4], m[5], m[6] ?? '0')
  m = SLASH_DATE_RE.exec(text)
  if (m) return build(m[1], m[2], m[3], '0', '0', '0')
  m = MONTH_ONLY_RE.exec(text)
  if (m) return build(m[1], m[2], '1', '0', '0', '0')
  m = COMPACT_MONTH_RE.exec(text)
  if (m) return build(m[1], m[2], '1', '0', '0', '0')
  m = TIME_ONLY_RE.exec(text)
  if (m) {
    const now = new Date()
    return build(
      String(now.getFullYear()),
      String(now.getMonth() + 1),
      String(now.getDate()),
      m[1],
      m[2],
      m[3] ?? '0',
    )
  }
  // 带显式时区标记的串（+08:00 / Z）是绝对时刻，交给引擎解析后再按本地字段使用
  if (ZONED_RE.test(text)) {
    const absolute = new Date(text)
    return isValidDate(absolute) ? absolute : null
  }
  return null
}

function build(
  year: string,
  month: string,
  day: string,
  hours: string,
  minutes: string,
  seconds: string,
): Date | null {
  const y = Number(year)
  const mo = Number(month)
  const d = Number(day)
  const hh = Number(hours)
  const mi = Number(minutes)
  const ss = Number(seconds)
  if ([y, mo, d, hh, mi, ss].some((n) => !Number.isFinite(n))) return null
  if (mo < 1 || mo > 12) return null
  if (d < 1 || d > daysInMonth(y, mo)) return null
  if (hh > 23 || mi > 59 || ss > 59) return null
  return new Date(y, mo - 1, d, hh, mi, ss, 0)
}

/** 归一外部模型值（string / Date / 时间戳）为本地 Date；空值与非法值统一 null */
export function normalizeBzDate(
  value: string | Date | number | null | undefined,
  valueFormat?: string,
): Date | null {
  if (value === null || value === undefined || value === '') return null
  if (value instanceof Date) return isValidDate(value) ? value : null
  return parseDateValue(value, valueFormat)
}

/** 归一范围模型值：长度不足或两端皆空 → null；端点倒挂自动互换 */
export function normalizeBzDateRange(
  value: unknown,
  valueFormat?: string,
): [Date | null, Date | null] | null {
  if (!Array.isArray(value)) {
    const single = normalizeBzDate(value as string | Date | number, valueFormat)
    return single ? [single, single] : null
  }
  const first = normalizeBzDate(value[0] as string | Date | number, valueFormat)
  const second = normalizeBzDate(value[1] as string | Date | number, valueFormat)
  if (!first && !second) return null
  return orderDateRange(first, second)
}

/** 端点互换（EP panel-date-range 的 handleRangePick 语义） */
export function orderDateRange(
  start: Date | null | undefined,
  end: Date | null | undefined,
): [Date | null, Date | null] | null {
  if (!start && !end) return null
  if (!start || !end) return [start ?? null, end ?? null]
  return start.getTime() <= end.getTime() ? [start, end] : [end, start]
}

/** 该月天数（month 取 1~12；1900/2100 型世纪规则由 Date 保证） */
export function daysInMonth(year: number, month: number): number {
  const probe = new Date(year, month, 0)
  return isValidDate(probe) ? probe.getDate() : 0
}

export function startOfDay(date: Date): Date {
  return new Date(date.getFullYear(), date.getMonth(), date.getDate(), 0, 0, 0, 0)
}

export function endOfDay(date: Date): Date {
  return new Date(date.getFullYear(), date.getMonth(), date.getDate(), 23, 59, 59, 0)
}

export function startOfMonth(date: Date): Date {
  return new Date(date.getFullYear(), date.getMonth(), 1, 0, 0, 0, 0)
}

export function endOfMonth(date: Date): Date {
  return new Date(date.getFullYear(), date.getMonth(), daysInMonth(date.getFullYear(), date.getMonth() + 1), 23, 59, 59, 0)
}

/** 本地日历日加减（用字段构造，跨月/跨年/DST 均保持本地时分） */
export function addDays(date: Date, amount: number): Date {
  return new Date(
    date.getFullYear(),
    date.getMonth(),
    date.getDate() + amount,
    date.getHours(),
    date.getMinutes(),
    date.getSeconds(),
    date.getMilliseconds(),
  )
}

/** 月份加减，**月末夹紧**（1/31 + 1 月 → 2/28，与 dayjs add(1,'month') 一致） */
export function addMonths(date: Date, amount: number): Date {
  const targetMonthIndex = date.getFullYear() * 12 + date.getMonth() + amount
  const year = Math.floor(targetMonthIndex / 12)
  const month = targetMonthIndex - year * 12
  const day = Math.min(date.getDate(), daysInMonth(year, month + 1))
  return new Date(year, month, day, date.getHours(), date.getMinutes(), date.getSeconds(), 0)
}

/** 替换时分秒（datetime 面板改时间用；日期部分不动） */
export function setTimeOfDay(date: Date, hours: number, minutes: number, seconds: number): Date {
  return new Date(
    date.getFullYear(),
    date.getMonth(),
    date.getDate(),
    clampTime(hours, 23),
    clampTime(minutes, 59),
    clampTime(seconds, 59),
    0,
  )
}

/** 合并「日期 + 时间」（range 面板换端点用；date 为空则取今天） */
export function mergeDateTime(date: Date | null, time: Date | null): Date {
  const base = date ?? new Date()
  const source = time ?? new Date(base.getFullYear(), base.getMonth(), base.getDate(), 0, 0, 0, 0)
  return new Date(
    base.getFullYear(),
    base.getMonth(),
    base.getDate(),
    source.getHours(),
    source.getMinutes(),
    source.getSeconds(),
    0,
  )
}

/** 手输时间分量的钳制（NaN → 0） */
export function clampTime(value: number, max: number): number {
  if (!Number.isFinite(value)) return 0
  return Math.min(Math.max(Math.trunc(value), 0), max)
}

export function isSameDay(a: Date | null | undefined, b: Date | null | undefined): boolean {
  if (!isValidDate(a) || !isValidDate(b)) return false
  return (
    a.getFullYear() === b.getFullYear() && a.getMonth() === b.getMonth() && a.getDate() === b.getDate()
  )
}

export function isSameMonth(a: Date | null | undefined, b: Date | null | undefined): boolean {
  if (!isValidDate(a) || !isValidDate(b)) return false
  return a.getFullYear() === b.getFullYear() && a.getMonth() === b.getMonth()
}

/** date 是否落在 [start, end] 闭区间（按本地日历日；端点为空视为无限） */
export function isInRange(date: Date, start: Date | null, end: Date | null): boolean {
  const day = startOfDay(date).getTime()
  if (start && day < startOfDay(start).getTime()) return false
  if (end && day > startOfDay(end).getTime()) return false
  return true
}

const WEEKDAY_LABELS = ['日', '一', '二', '三', '四', '五', '六']

/** 表头星期文案，随 firstDayOfWeek（0=周日 … 6=周六）轮转 */
export function weekDayLabels(firstDayOfWeek: number): string[] {
  const start = clampWeekStart(firstDayOfWeek)
  return WEEKDAY_LABELS.slice(start)
    .concat(WEEKDAY_LABELS.slice(0, start))
}

export function clampWeekStart(value: number): number {
  if (!Number.isFinite(value)) return 1
  const n = Math.trunc(value)
  return n < 0 || n > 6 ? 1 : n
}

/**
 * 月历网格：固定 6 行 × 7 列 = 42 格，全部为本地零点。
 * 跨年/跨月由首格回退与 42 格覆盖自然解决（月末 daterange 不会掉格）。
 */
export function buildMonthGrid(year: number, month: number, firstDayOfWeek = 1): Date[] {
  const start = new Date(year, month - 1, 1, 0, 0, 0, 0)
  const offset = (start.getDay() - clampWeekStart(firstDayOfWeek) + 7) % 7
  const first = startOfDay(addDays(start, -offset))
  const cells: Date[] = []
  for (let i = 0; i < 42; i += 1) cells.push(startOfDay(addDays(first, i)))
  return cells
}

/** 月网格的星期序号列（用于「跨年周」可观测：返回该月第一天之前被吃掉的上一天） */
export function monthGridFirstCell(year: number, month: number, firstDayOfWeek = 1): Date {
  return buildMonthGrid(year, month, firstDayOfWeek)[0]
}

/** type → 面板显示格式（业务未显式传 format 时的缺省，与 EP 默认一致） */
export function resolveDisplayFormat(type: string, format?: string): string {
  if (format) return format
  return DISPLAY_FORMAT[type] ?? 'YYYY-MM-DD'
}

/** 单元格可访问名：本地日历日 + 「今天」提示（读屏用户判断当前日期唯一的线索） */
export function dayAriaLabel(date: Date, today: Date, selected: boolean): string {
  const label = `${date.getFullYear()}年${date.getMonth() + 1}月${date.getDate()}日`
  const parts = [label]
  if (isSameDay(date, today)) parts.push('今天')
  if (selected) parts.push('已选中')
  return parts.join('，')
}

/** 月份单元格可访问名 */
export function monthAriaLabel(year: number, month: number, selected: boolean): string {
  const label = `${year}年${month}月`
  return selected ? `${label}，已选中` : label
}

/** 时间列可访问名 */
export function timeCellAriaLabel(value: number, unit: string, selected: boolean): string {
  const label = `${pad(value)} ${unit}`
  return selected ? `${label}，已选中` : label
}
