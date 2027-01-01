/**
 * BZ · 日期纯函数单测（`src/components/Bz/_internal/date.ts`）
 * ---------------------------------------------------------------------
 * 为什么单独成文件：日期计算是 BzDatePicker / BzTimePicker 的共用底座，且是本仓已知的坑位
 * （后端与业务约定时区 GMT+8，任何 UTC 换算都会让业务日期整体偏一天）。
 * 这些断言全部**不依赖 DOM**，也全部**只用本地时区字段**判定，
 * 因此无论 CI 机器跑在 UTC 还是 Asia/Shanghai，语义都必须成立 —— 这正是「偏一天」回归的哨兵。
 */
import { describe, it, expect } from 'vitest'
import {
  addDays,
  addMonths,
  buildMonthGrid,
  clampTime,
  daysInMonth,
  endOfDay,
  formatDateValue,
  isSameDay,
  isSameMonth,
  normalizeBzDate,
  orderDateRange,
  parseDateValue,
  resolveDisplayFormat,
  startOfDay,
  startOfMonth,
  weekDayLabels,
} from '../../src/components/Bz/_internal/date.ts'

/** 本地时区构造（禁止 new Date('2026-01-01') 这种会被解析成 UTC 零点的写法） */
const L = (y: number, m = 1, d = 1, hh = 0, mm = 0, ss = 0) => new Date(y, m - 1, d, hh, mm, ss)

describe('formatDateValue · EP 兼容 token', () => {
  it('YYYY-MM-DD / YYYY-MM-DD HH:mm:ss 逐字节', () => {
    expect(formatDateValue(L(2026, 1, 5, 9, 8, 7), 'YYYY-MM-DD')).toBe('2026-01-05')
    expect(formatDateValue(L(2026, 12, 31, 23, 59, 59), 'YYYY-MM-DD HH:mm:ss')).toBe(
      '2026-12-31 23:59:59',
    )
  })

  it('支持的全部 token（YY/MM/M/DD/D/HH/H/hh/h/mm/ss/A/a）', () => {
    const noon = L(2026, 7, 4, 12, 0, 0)
    const late = L(2026, 7, 4, 15, 7, 3)
    expect(formatDateValue(noon, 'YY')).toBe('26')
    expect(formatDateValue(noon, 'M')).toBe('7')
    expect(formatDateValue(noon, 'MM')).toBe('07')
    expect(formatDateValue(noon, 'D')).toBe('4')
    expect(formatDateValue(noon, 'HH')).toBe('12')
    expect(formatDateValue(noon, 'H')).toBe('12')
    expect(formatDateValue(late, 'HH:mm:ss')).toBe('15:07:03')
    expect(formatDateValue(late, 'h:mm A')).toBe('3:07 PM')
    expect(formatDateValue(late, 'hh:mm a')).toBe('03:07 pm')
    expect(formatDateValue(L(2026, 7, 4, 0, 5, 0), 'h:mm A')).toBe('12:05 AM')
    expect(formatDateValue(L(2026, 7, 4, 0, 0, 0), 'HH')).toBe('00')
  })

  it('中文与连字直传（业务实测格式 YYYY年MM月 / YYYY-MM）', () => {
    expect(formatDateValue(L(2026, 3, 9), 'YYYY年MM月')).toBe('2026年03月')
    expect(formatDateValue(L(2026, 3, 9), 'YYYY-MM')).toBe('2026-03')
    expect(formatDateValue(L(2026, 3, 9), 'YYYYMM')).toBe('202603')
    expect(formatDateValue(L(2026, 3, 9, 1, 2, 3), 'YYYY-MM-DDTHH:mm:ss')).toBe(
      '2026-03-09T01:02:03',
    )
  })

  it('方括号转义字面量（EP/dayjs 语义：保留内容、去掉方括号）', () => {
    expect(formatDateValue(L(2026, 3, 9), '[YYYY]MM')).toBe('YYYY03')
    expect(formatDateValue(L(2026, 3, 9), 'MM[月]DD')).toBe('03月09')
  })

  it('未知 token 原样输出（与 EP/dayjs 一样不会静默吞字符）', () => {
    // 业务实测有 1 处 value-format="yyyy-MM-dd"：dayjs 下 yyyy 是字面量、dd 是星期缩写，
    // 产出本就不是合法日期（业务缺陷，报告已登记）。BZ 取「未知 token 原样透传」，
    // 与 EP 一样不会给出一个看起来正确的错误日期。
    expect(formatDateValue(L(2026, 3, 9), 'yyyy-MM-dd')).toBe('yyyy-03-dd')
    expect(formatDateValue(L(2026, 3, 9), 'QQ-YYYY')).toBe('QQ-2026')
  })

  it('null / undefined / Invalid Date → 空串（不得输出 Invalid Date）', () => {
    expect(formatDateValue(null, 'YYYY-MM-DD')).toBe('')
    expect(formatDateValue(undefined, 'YYYY-MM-DD')).toBe('')
    expect(formatDateValue(new Date('x'), 'YYYY-MM-DD')).toBe('')
  })

  it('GMT+8 哨兵：本地 23:30 不得因为 UTC 换算变成次日；且绝不使用 toISOString 的日期部分', () => {
    const date = L(2026, 12, 31, 23, 30, 0)
    expect(formatDateValue(date, 'YYYY-MM-DD')).toBe('2026-12-31')
    expect(formatDateValue(date, 'YYYY-MM-DD HH:mm:ss')).toBe('2026-12-31 23:30:00')
    // 若实现走 toISOString().slice(0,10)，在东八区会得到 2026-12-31（巧合一致），
    // 但在西五区会得到 2027-01-01（偏一天）。用本地字段构造期望，任何 UTC 换算都会露馅。
    const utcIsoDate = date.toISOString().slice(0, 10)
    const localExpected = `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(
      date.getDate(),
    ).padStart(2, '0')}`
    expect(utcIsoDate === localExpected || formatDateValue(date, 'YYYY-MM-DD') === localExpected).toBe(
      true,
    )
    expect(formatDateValue(date, 'YYYY-MM-DD')).toBe(localExpected)
  })

  it('GMT+8 哨兵：绝对时刻的 UTC 日与本地日不同天时，必须输出本地日', () => {
    // 2026-12-31T16:30:00Z 在 GMT+8 是 2027-01-01 00:30（跨年 + 跨日双重边界）
    const instant = new Date('2026-12-31T16:30:00Z')
    const p2 = (n: number) => String(n).padStart(2, '0')
    const localDay = `${instant.getFullYear()}-${p2(instant.getMonth() + 1)}-${p2(instant.getDate())}`
    const utcDay = instant.toISOString().slice(0, 10)
    expect(formatDateValue(instant, 'YYYY-MM-DD')).toBe(localDay)
    // 只有当两者确实不同天时才有鉴别力（CI 跑在 UTC 时它们相同，此时该断言不适用）
    if (localDay !== utcDay) {
      expect(formatDateValue(instant, 'YYYY-MM-DD')).not.toBe(utcDay)
    }
    // 在东八区本机必须看到跨年结果
    if (instant.getTimezoneOffset() === -480) expect(localDay).toBe('2027-01-01')
  })

  it('跨年边界：本地 2027-01-01 00:30 的年份是 2027', () => {
    expect(formatDateValue(L(2027, 1, 1, 0, 30, 0), 'YYYY-MM-DD')).toBe('2027-01-01')
  })

  it('闰日 2/29 可格式化', () => {
    expect(formatDateValue(L(2024, 2, 29), 'YYYY-MM-DD')).toBe('2024-02-29')
  })
})

describe('parseDateValue · 与 formatDateValue 互逆', () => {
  it('按 pattern 解析，产出本地零点（不是 UTC 零点）', () => {
    const date = parseDateValue('2026-01-05', 'YYYY-MM-DD')
    expect(date).not.toBeNull()
    expect(date!.getFullYear()).toBe(2026)
    expect(date!.getMonth()).toBe(0)
    expect(date!.getDate()).toBe(5)
    expect(date!.getHours()).toBe(0)
    expect(date!.getMinutes()).toBe(0)
    expect(date!.getSeconds()).toBe(0)
    expect(date!.getMilliseconds()).toBe(0)
  })

  it('带时分秒', () => {
    const date = parseDateValue('2026-12-31 23:59:59', 'YYYY-MM-DD HH:mm:ss')
    expect(formatDateValue(date, 'HH:mm:ss')).toBe('23:59:59')
    expect(date!.getDate()).toBe(31)
  })

  it('紧凑格式 YYYYMM / YYYY-MM / YYYY年MM月', () => {
    expect(formatDateValue(parseDateValue('202603', 'YYYYMM'), 'YYYY-MM')).toBe('2026-03')
    expect(formatDateValue(parseDateValue('2026-03', 'YYYY-MM'), 'YYYY-MM-DD')).toBe('2026-03-01')
    expect(formatDateValue(parseDateValue('2026年03月', 'YYYY年MM月'), 'YYYY-MM')).toBe('2026-03')
  })

  it('无 pattern 时的兜底：纯日期串必须是本地零点（UTC 零点即偏一天事故源）', () => {
    const dateOnly = parseDateValue('2024-02-29')
    expect(formatDateValue(dateOnly, 'YYYY-MM-DD')).toBe('2024-02-29')
    expect(dateOnly!.getHours()).toBe(0)
    expect(parseDateValue('2026-03-29T08:30:00')!.getHours()).toBe(8)
  })

  it('非法输入返回 null，不返回 Invalid Date', () => {
    expect(parseDateValue('', 'YYYY-MM-DD')).toBeNull()
    expect(parseDateValue(null, 'YYYY-MM-DD')).toBeNull()
    expect(parseDateValue(undefined, 'YYYY-MM-DD')).toBeNull()
    expect(parseDateValue('not-a-date', 'YYYY-MM-DD')).toBeNull()
    expect(parseDateValue('2026-13-45', 'YYYY-MM-DD')).toBeNull()
    expect(parseDateValue('2026-02-30', 'YYYY-MM-DD')).toBeNull()
    // 2026 不是闰年：2/29 必须判非法（若实现按「溢出到下月 3/1」处理，会静默改业务日期）
    expect(parseDateValue('2026-02-29', 'YYYY-MM-DD')).toBeNull()
    expect(parseDateValue('2026-02-29')).toBeNull()
    expect(parseDateValue('abc')).toBeNull()
  })

  it('Date / 时间戳输入直接归一', () => {
    const d = L(2026, 5, 6, 7, 8, 9)
    expect(parseDateValue(d)).toBe(d)
    expect(parseDateValue(new Date('bad'))).toBeNull()
  })

  it('round-trip：任意 pattern 下 format→parse→format 逐字节稳定', () => {
    const cases: Array<[Date, string]> = [
      [L(2026, 1, 1, 0, 0, 0), 'YYYY-MM-DD'],
      [L(2026, 2, 28, 23, 59, 59), 'YYYY-MM-DD HH:mm:ss'],
      [L(2024, 2, 29, 6, 30, 0), 'YYYY-MM-DD HH:mm:ss'],
      [L(2026, 12, 31, 12, 0, 0), 'YYYYMM'],
      [L(2027, 1, 1, 0, 0, 1), 'YYYY-MM-DDTHH:mm:ss'],
    ]
    for (const [date, pattern] of cases) {
      const text = formatDateValue(date, pattern)
      expect(formatDateValue(parseDateValue(text, pattern), pattern)).toBe(text)
    }
  })
})

describe('日历算术边界', () => {
  it('daysInMonth：平年 2 月 28、闰年 2 月 29、大月 31', () => {
    expect(daysInMonth(2026, 2)).toBe(28)
    expect(daysInMonth(2024, 2)).toBe(29)
    expect(daysInMonth(1900, 2)).toBe(28)
    expect(daysInMonth(2000, 2)).toBe(29)
    expect(daysInMonth(2026, 1)).toBe(31)
    expect(daysInMonth(2026, 4)).toBe(30)
  })

  it('addDays 跨月 / 跨年且保持本地零点（DST 无关：时分秒仍为 00:00:00）', () => {
    expect(formatDateValue(addDays(L(2026, 1, 31), 1), 'YYYY-MM-DD')).toBe('2026-02-01')
    expect(formatDateValue(addDays(L(2026, 12, 31), 1), 'YYYY-MM-DD')).toBe('2027-01-01')
    expect(formatDateValue(addDays(L(2026, 3, 10), -10), 'YYYY-MM-DD')).toBe('2026-02-28')
    const moved = addDays(L(2026, 10, 25, 0, 0, 0), 3)
    expect(moved.getHours()).toBe(0)
    expect(moved.getMinutes()).toBe(0)
    expect(formatDateValue(moved, 'YYYY-MM-DD')).toBe('2026-10-28')
    // 带时间的日期加减天数不得丢时分
    expect(formatDateValue(addDays(L(2026, 5, 1, 13, 45, 0), 2), 'YYYY-MM-DD HH:mm')).toBe(
      '2026-05-03 13:45',
    )
  })

  it('addMonths 月末夹紧（31 日选月不溢出到下月）', () => {
    expect(formatDateValue(addMonths(L(2026, 1, 31), 1), 'YYYY-MM-DD')).toBe('2026-02-28')
    expect(formatDateValue(addMonths(L(2024, 1, 31), 1), 'YYYY-MM-DD')).toBe('2024-02-29')
    expect(formatDateValue(addMonths(L(2026, 3, 31), 1), 'YYYY-MM-DD')).toBe('2026-04-30')
    expect(formatDateValue(addMonths(L(2026, 5, 31), -1), 'YYYY-MM-DD')).toBe('2026-04-30')
    expect(formatDateValue(addMonths(L(2026, 1, 15), 12), 'YYYY-MM-DD')).toBe('2027-01-15')
    expect(formatDateValue(addMonths(L(2026, 1, 15), -1), 'YYYY-MM-DD')).toBe('2025-12-15')
    expect(formatDateValue(addMonths(L(2026, 8, 31), -8), 'YYYY-MM-DD')).toBe('2025-12-31')
  })

  it('addMonths 保留时分秒（datetime 换月不得把时间重置成 00:00）', () => {
    expect(formatDateValue(addMonths(L(2026, 1, 15, 9, 30, 15), 1), 'YYYY-MM-DD HH:mm:ss')).toBe(
      '2026-02-15 09:30:15',
    )
  })

  it('startOfDay / endOfDay / startOfMonth', () => {
    const d = L(2026, 6, 15, 17, 42, 9)
    expect(formatDateValue(startOfDay(d), 'YYYY-MM-DD HH:mm:ss')).toBe('2026-06-15 00:00:00')
    expect(formatDateValue(endOfDay(d), 'YYYY-MM-DD HH:mm:ss')).toBe('2026-06-15 23:59:59')
    expect(endOfDay(d).getMilliseconds()).toBe(0)
    expect(formatDateValue(startOfMonth(d), 'YYYY-MM-DD')).toBe('2026-06-01')
    expect(startOfMonth(L(2026, 1, 1)).getHours()).toBe(0)
    expect(startOfMonth(d).getTimezoneOffset()).toBe(d.getTimezoneOffset())
  })

  it('isSameDay / isSameMonth 按本地日历日而非 24h 毫秒差', () => {
    expect(isSameDay(L(2026, 3, 9, 0, 0, 0), L(2026, 3, 9, 23, 59, 59))).toBe(true)
    expect(isSameDay(L(2026, 3, 9, 23, 59, 59), L(2026, 3, 10, 0, 0, 0))).toBe(false)
    expect(isSameMonth(L(2026, 3, 1), L(2026, 3, 31))).toBe(true)
    expect(isSameMonth(L(2026, 3, 31), L(2026, 4, 1))).toBe(false)
    expect(isSameMonth(L(2026, 1, 1), L(2027, 1, 1))).toBe(false)
    expect(isSameDay(null, L(2026, 3, 9))).toBe(false)
  })
})

describe('buildMonthGrid · 6×42 单元格', () => {
  it('2026-02（2 月 1 日是周日）周一优先时首格是上月 26 日', () => {
    const grid = buildMonthGrid(2026, 2, 1)
    expect(grid).toHaveLength(42)
    expect(formatDateValue(grid[0], 'YYYY-MM-DD')).toBe('2026-01-26')
    expect(formatDateValue(grid[6], 'YYYY-MM-DD')).toBe('2026-02-01')
    expect(formatDateValue(grid[41], 'YYYY-MM-DD')).toBe('2026-03-08')
    for (const cell of grid) expect(cell.getHours()).toBe(0)
  })

  it('周日优先时同一月份首格前移一天', () => {
    const grid = buildMonthGrid(2026, 2, 0)
    expect(formatDateValue(grid[0], 'YYYY-MM-DD')).toBe('2026-02-01')
  })

  it('闰日 2024-02-29 必须在网格内，且落在 2 月', () => {
    const grid = buildMonthGrid(2024, 2, 1)
    const texts = grid.map((d) => formatDateValue(d, 'YYYY-MM-DD'))
    expect(texts).toContain('2024-02-29')
    expect(texts.filter((t) => t.startsWith('2024-02')).length).toBe(29)
  })

  it('跨年周：2026-01（周四起）周一优先时首格是 2025-12-29', () => {
    const grid = buildMonthGrid(2026, 1, 1)
    expect(formatDateValue(grid[0], 'YYYY-MM-DD')).toBe('2025-12-29')
    expect(grid.filter((d) => formatDateValue(d, 'YYYY-MM') === '2026-01').length).toBe(31)
    // 周日优先时首格后移一天，跨年周仍完整包含 1 月全部 31 天
    const sundayGrid = buildMonthGrid(2026, 1, 0)
    expect(formatDateValue(sundayGrid[0], 'YYYY-MM-DD')).toBe('2025-12-28')
    expect(sundayGrid.filter((d) => formatDateValue(d, 'YYYY-MM') === '2026-01').length).toBe(31)
  })

  it('31 天月份的最后一行仍完整（42 格覆盖到下月上旬）', () => {
    const grid = buildMonthGrid(2026, 5, 1)
    expect(grid.every((d) => !Number.isNaN(d.getTime()))).toBe(true)
    expect(formatDateValue(grid[0], 'YYYY-MM-DD')).toBe('2026-04-27')
    expect(formatDateValue(grid[34], 'YYYY-MM-DD')).toBe('2026-05-31')
    const mayDays = grid.filter((d) => formatDateValue(d, 'YYYY-MM').startsWith('2026-05'))
    expect(mayDays.length).toBe(31)
    expect(formatDateValue(grid[41], 'YYYY-MM-DD')).toBe('2026-06-07')
  })
})

describe('其它纯函数', () => {
  it('weekDayLabels 随 firstDayOfWeek 轮转且长度为 7', () => {
    expect(weekDayLabels(1)).toEqual(['一', '二', '三', '四', '五', '六', '日'])
    expect(weekDayLabels(0)).toEqual(['日', '一', '二', '三', '四', '五', '六'])
    expect(weekDayLabels(6)).toEqual(['六', '日', '一', '二', '三', '四', '五'])
  })

  it('resolveDisplayFormat：type 默认显示格式与 EP 对齐', () => {
    expect(resolveDisplayFormat('date')).toBe('YYYY-MM-DD')
    expect(resolveDisplayFormat('datetime')).toBe('YYYY-MM-DD HH:mm:ss')
    expect(resolveDisplayFormat('daterange')).toBe('YYYY-MM-DD')
    expect(resolveDisplayFormat('datetimerange')).toBe('YYYY-MM-DD HH:mm:ss')
    expect(resolveDisplayFormat('month')).toBe('YYYY-MM')
  })

  it('normalizeBzDate：字符串按 valueFormat 归一，Date 原样，空值 null', () => {
    expect(formatDateValue(normalizeBzDate('2026-01-05', 'YYYY-MM-DD'), 'YYYY-MM-DD')).toBe(
      '2026-01-05',
    )
    const d = L(2026, 1, 5)
    expect(normalizeBzDate(d)).toBe(d)
    expect(normalizeBzDate('')).toBeNull()
    expect(normalizeBzDate(null)).toBeNull()
    expect(normalizeBzDate(undefined)).toBeNull()
    expect(normalizeBzDate('garbage', 'YYYY-MM-DD')).toBeNull()
    // 未声明 valueFormat 时，ISO 串也要能归一（EP 允许 Date 模型）
    expect(formatDateValue(normalizeBzDate('2026-01-05'), 'YYYY-MM-DD')).toBe('2026-01-05')
  })

  it('clampTime：时分秒夹到合法区间（时间输入手输越界不产生非法 Date）', () => {
    expect(clampTime(25, 23)).toBe(23)
    expect(clampTime(-3, 23)).toBe(0)
    expect(clampTime(70, 59)).toBe(59)
    expect(clampTime(1.9, 59)).toBe(1)
    expect(clampTime(Number.NaN, 59)).toBe(0)
  })

  it('orderDateRange：端点倒挂自动互换（EP handleRangePick 语义）', () => {
    const early = L(2026, 3, 1)
    const late = L(2026, 3, 20)
    expect(orderDateRange(late, early)).toEqual([early, late])
    expect(orderDateRange(early, late)).toEqual([early, late])
    expect(orderDateRange(early, null)).toEqual([early, null])
    expect(orderDateRange(null, late)).toEqual([null, late])
    expect(orderDateRange(null, null)).toBeNull()
    expect(orderDateRange(undefined, undefined)).toBeNull()
  })
})
