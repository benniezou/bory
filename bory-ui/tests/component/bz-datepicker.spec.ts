import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { enableAutoUnmount, mount } from '@vue/test-utils'
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import BzDatePicker from '../../src/components/Bz/BzDatePicker/BzDatePicker.vue'
import { formatDateValue } from '../../src/components/Bz/_internal/date.ts'
import { flushUi, initBzTestAppearance } from './bz-helpers'

enableAutoUnmount(afterEach)

const ROOT = resolve(__dirname, '../..')
/** 固定「今天」= 2026-05-20 09:12:30（本地），让面板默认落点与今天态可断言 */
const FAKE_NOW = new Date(2026, 4, 20, 9, 12, 30, 0)

function popperEl(): HTMLElement | null {
  return document.body.querySelector('.bz-date-popper')
}

function panels(): HTMLElement[] {
  return Array.from(document.body.querySelectorAll<HTMLElement>('.bz-date-panel'))
}

function cell(iso: string, index = 0): HTMLElement | null {
  const scope = panels()[index] ?? document.body
  return scope.querySelector<HTMLElement>(`[data-bz-date="${iso}"]`)
}

function allCells(): HTMLElement[] {
  return Array.from(document.body.querySelectorAll<HTMLElement>('.bz-date-table [role="gridcell"]'))
}

function monthCell(ym: string): HTMLElement | null {
  return document.body.querySelector<HTMLElement>(`.bz-month-table [data-bz-month="${ym}"]`)
}

function titles(): string[] {
  return panels()
    .map((el) => el.querySelector<HTMLElement>('.bz-date-panel__title')?.textContent?.trim() ?? '')
    .filter(Boolean)
}

function links(): HTMLElement[] {
  return Array.from(document.body.querySelectorAll<HTMLElement>('.bz-date-panel__link'))
}

function linkByText(text: string): HTMLElement | null {
  return links().find((el) => (el.textContent ?? '').trim() === text) ?? null
}

function pickerInputs(wrapper: ReturnType<typeof mount>): HTMLInputElement[] {
  return wrapper.findAll('.bz-date-picker__input').map((el) => el.element as HTMLInputElement)
}

function lastEmitted(wrapper: ReturnType<typeof mount>): unknown {
  const events = wrapper.emitted('update:modelValue')
  if (!events) return undefined
  return events[events.length - 1]?.[0]
}

async function openPanel(wrapper: ReturnType<typeof mount>): Promise<void> {
  pickerInputs(wrapper)[0]!.dispatchEvent(new MouseEvent('click', { bubbles: true }))
  await flushUi()
}

async function click(el: Element | null): Promise<void> {
  expect(el, '目标元素存在').not.toBeNull()
  el!.dispatchEvent(new MouseEvent('click', { bubbles: true }))
  await flushUi()
}

async function press(el: Element | null, key: string, init: KeyboardEventInit = {}): Promise<void> {
  expect(el, '按键目标存在').not.toBeNull()
  el!.dispatchEvent(new KeyboardEvent('keydown', { key, bubbles: true, cancelable: true, ...init }))
  await flushUi()
}

/** aria-activedescendant 指向的网格单元（焦点始终留在触发框，浮层不设停靠点） */
function activeCell(): string | null {
  const el = document.activeElement as HTMLInputElement | null
  const id = el?.getAttribute('aria-activedescendant')
  if (!id) return null
  return document.getElementById(id)?.getAttribute('data-bz-date') ?? null
}

describe('BzDatePicker', () => {
  beforeEach(() => {
    initBzTestAppearance()
    vi.useFakeTimers()
    vi.setSystemTime(FAKE_NOW)
  })

  afterEach(() => {
    document.body.innerHTML = ''
    vi.useRealTimers()
  })

  // ---------------------------------------------------------------- 触发框

  it('触发框：单值显示格式化、range 双输入与分隔符、原生 aria-label 透传到 input', async () => {
    const wrapper = mount(BzDatePicker, {
      props: {
        modelValue: '2026-05-20',
        valueFormat: 'YYYY-MM-DD',
        format: 'YYYY年MM月DD日',
        ariaLabel: '生产日期',
      },
      attachTo: document.body,
    })
    const [input] = pickerInputs(wrapper)
    expect(input!.value).toBe('2026年05月20日')
    expect(input!.getAttribute('aria-label')).toBe('生产日期')
    expect(input!.getAttribute('aria-haspopup')).toBe('dialog')
    expect(input!.getAttribute('aria-expanded')).toBe('false')
    expect(wrapper.find('.bz-date-picker').exists()).toBe(true)
    // 控制层令牌对齐 BzInput：尺寸由 --bz-comp-* 提供，模板不写死 px
    expect(wrapper.html()).not.toMatch(/style="[^"]*\d+px/)

    await wrapper.setProps({
      type: 'daterange',
      modelValue: ['2026-05-01', '2026-05-31'],
      format: 'YYYY-MM-DD',
      rangeSeparator: '至',
    })
    expect(pickerInputs(wrapper).map((el) => el.value)).toEqual(['2026-05-01', '2026-05-31'])
    expect(wrapper.find('.bz-date-picker__separator').text()).toBe('至')
    expect(wrapper.find('.bz-date-picker').classes()).toContain('bz-date-picker--range')
  })

  it('占位符与可输入性：start/end 覆盖、editable=false 只读、disabled 不展开面板', async () => {
    const wrapper = mount(BzDatePicker, {
      props: { type: 'daterange', startPlaceholder: '计划开始', endPlaceholder: '计划结束' },
      attachTo: document.body,
    })
    expect(pickerInputs(wrapper).map((el) => el.placeholder)).toEqual(['计划开始', '计划结束'])

    await wrapper.setProps({ editable: false })
    // HTMLInputElement 的 IDL 名是 readOnly（全小写 readonly 不存在）
    expect(pickerInputs(wrapper)[0]?.readOnly).toBe(true)

    await wrapper.setProps({ editable: true, disabled: true })
    await openPanel(wrapper)
    expect(popperEl()).toBeNull()
    expect(wrapper.find('.bz-date-picker').classes()).toContain('bz-date-picker--disabled')
  })

  // ---------------------------------------------------------------- 单值选择

  it('date 面板：42 格月历 + 周一起始表头 + 今天/选中态 ARIA', async () => {
    const wrapper = mount(BzDatePicker, {
      props: { modelValue: '2026-05-20', valueFormat: 'YYYY-MM-DD' },
      attachTo: document.body,
    })
    await openPanel(wrapper)
    expect(wrapper.emitted('open')).toHaveLength(1)
    const popper = popperEl()!
    expect(popper.getAttribute('role')).toBe('dialog')
    expect(popper.querySelector('[role="grid"]')).not.toBeNull()
    expect(popper.id).toBe(pickerInputs(wrapper)[0]!.getAttribute('aria-controls'))

    expect(allCells()).toHaveLength(42)
    expect(
      Array.from(popper.querySelectorAll<HTMLElement>('[role="columnheader"]')).map((el) => el.textContent?.trim()),
    ).toEqual(['一', '二', '三', '四', '五', '六', '日'])

    const today = cell('2026-05-20')!
    expect(today.getAttribute('aria-current')).toBe('date')
    expect(today.getAttribute('aria-selected')).toBe('true')
    expect(today.getAttribute('aria-label')).toContain('今天')
    expect(today.classList.contains('bz-date-table__cell--today')).toBe(true)
    expect(today.classList.contains('bz-date-table__cell--selected')).toBe(true)
    // 2026-05-01 是周五，周一起始时首格回落到上月
    expect(allCells()[0]?.getAttribute('data-bz-date')).toBe('2026-04-27')
    expect(allCells()[0]?.classList.contains('bz-date-table__cell--muted')).toBe(true)
  })

  it('date 点击格子：value-format 逐字节输出、Date 模式返回本地零点、跨月格自动翻月', async () => {
    const wrapper = mount(BzDatePicker, {
      props: { modelValue: '', valueFormat: 'YYYY-MM-DD' },
      attachTo: document.body,
    })
    await openPanel(wrapper)
    await click(cell('2026-05-09'))
    expect(lastEmitted(wrapper)).toBe('2026-05-09')
    expect(wrapper.emitted('change')?.[0]?.[0]).toBe('2026-05-09')
    expect(wrapper.emitted('close')).toHaveLength(1)
    expect(popperEl()).toBeNull()

    await wrapper.setProps({ modelValue: '2026-05-09', valueFormat: undefined, format: undefined })
    await openPanel(wrapper)
    await click(cell('2026-05-11'))
    const value = lastEmitted(wrapper)
    expect(value).toBeInstanceOf(Date)
    const date = value as Date
    expect([date.getFullYear(), date.getMonth() + 1, date.getDate()]).toEqual([2026, 5, 11])
    expect([date.getHours(), date.getMinutes(), date.getSeconds(), date.getMilliseconds()]).toEqual([0, 0, 0, 0])

    // 跨月：上月尾巴格子点击后翻月并提交
    await wrapper.setProps({ modelValue: '2026-05-09', valueFormat: 'YYYY-MM-DD' })
    await openPanel(wrapper)
    await click(cell('2026-04-30'))
    expect(lastEmitted(wrapper)).toBe('2026-04-30')
    // 单选型点击即收起面板，翻页结果重开后校验
    expect(popperEl()).toBeNull()
    await openPanel(wrapper)
    expect(titles()).toEqual(['2026年4月'])
    expect(cell('2026-04-30')?.classList.contains('bz-date-table__cell--selected')).toBe(true)
  })

  it('datetime：时间行三输入 + 确定/此刻，输出 YYYY-MM-DD HH:mm:ss', async () => {
    const wrapper = mount(BzDatePicker, {
      props: { type: 'datetime', modelValue: '2026-05-20 08:30:00', valueFormat: 'YYYY-MM-DD HH:mm:ss' },
      attachTo: document.body,
    })
    expect(pickerInputs(wrapper)[0]!.value).toBe('2026-05-20 08:30:00')
    await openPanel(wrapper)
    const timeInputs = Array.from(document.body.querySelectorAll<HTMLInputElement>('.bz-date-picker__time-input'))
    expect(timeInputs.map((el) => el.value)).toEqual(['08', '30', '00'])

    await click(cell('2026-05-22'))
    timeInputs[1]!.value = '45'
    timeInputs[1]!.dispatchEvent(new Event('input', { bubbles: true }))
    await flushUi()
    await click(linkByText('确定'))
    expect(lastEmitted(wrapper)).toBe('2026-05-22 08:45:00')
    expect(popperEl()).toBeNull()

    await openPanel(wrapper)
    await click(linkByText('此刻'))
    expect(lastEmitted(wrapper)).toBe(formatDateValue(new Date(), 'YYYY-MM-DD HH:mm:ss'))
    expect(popperEl()).toBeNull()
  })

  it('month：12 格月份面板，输出 YYYY-MM，标题按年翻页', async () => {
    const wrapper = mount(BzDatePicker, {
      props: { type: 'month', modelValue: '2026-07', valueFormat: 'YYYY-MM' },
      attachTo: document.body,
    })
    await openPanel(wrapper)
    expect(document.body.querySelectorAll('.bz-month-table [role="gridcell"]')).toHaveLength(12)
    expect(titles()).toEqual(['2026年'])
    await click(monthCell('2026-03'))
    expect(lastEmitted(wrapper)).toBe('2026-03')

    await openPanel(wrapper)
    await click(panels()[0]!.querySelector('.bz-date-panel__nav--next'))
    expect(titles()).toEqual(['2027年'])
    await click(panels()[0]!.querySelector('.bz-date-panel__nav--prev'))
    await click(panels()[0]!.querySelector('.bz-date-panel__nav--prev'))
    expect(titles()).toEqual(['2025年'])
  })

  // ---------------------------------------------------------------- 禁用与清空

  it('disabled-date：回调入参为 Date 实例，禁用格不可点击且不冒泡值', async () => {
    const seen: unknown[] = []
    const disabledDate = (date: Date) => {
      seen.push(date)
      return date.getDate() % 7 === 0
    }
    const wrapper = mount(BzDatePicker, {
      props: { modelValue: '2026-05-20', valueFormat: 'YYYY-MM-DD', disabledDate },
      attachTo: document.body,
    })
    await openPanel(wrapper)
    expect(seen.length).toBeGreaterThan(0)
    expect(seen.every((d) => d instanceof Date)).toBe(true)

    const blocked = cell('2026-05-07')!
    expect(blocked.getAttribute('aria-disabled')).toBe('true')
    expect(blocked.classList.contains('bz-date-table__cell--disabled')).toBe(true)
    await click(blocked)
    // 禁用格不可点击：既不冒泡模型值也不冒泡 change，面板保持打开
    expect(wrapper.emitted('update:modelValue')).toBeUndefined()
    expect(wrapper.emitted('change')).toBeUndefined()
    expect(popperEl()).not.toBeNull()

    await click(cell('2026-05-22'))
    expect(lastEmitted(wrapper)).toBe('2026-05-22')
  })

  it('clearable：默认不渲染清空按钮，开启后有值可清空并 emit clear', async () => {
    const wrapper = mount(BzDatePicker, {
      props: { modelValue: '2026-05-20', valueFormat: 'YYYY-MM-DD' },
      attachTo: document.body,
    })
    expect(wrapper.find('.bz-date-picker__clear').exists()).toBe(false)

    await wrapper.setProps({ clearable: true })
    expect(wrapper.find('.bz-date-picker__clear').exists()).toBe(true)
    await click(wrapper.find('.bz-date-picker__clear').element)
    expect(lastEmitted(wrapper)).toBeNull()
    expect(wrapper.emitted('clear')).toHaveLength(1)
    expect(wrapper.emitted('change')?.[0]?.[0]).toBeNull()

    await wrapper.setProps({ type: 'daterange', modelValue: ['2026-05-01', '2026-05-31'] })
    await click(wrapper.find('.bz-date-picker__clear').element)
    expect(lastEmitted(wrapper)).toBeNull()
  })

  // ---------------------------------------------------------------- 范围选择

  it('daterange：两次点击提交，端点倒挂自动互换，区间态可见', async () => {
    const wrapper = mount(BzDatePicker, {
      props: { type: 'daterange', modelValue: null, valueFormat: 'YYYY-MM-DD' },
      attachTo: document.body,
    })
    await openPanel(wrapper)
    expect(panels()).toHaveLength(2)

    await click(cell('2026-05-12'))
    expect(lastEmitted(wrapper)).toBeUndefined()
    await click(cell('2026-05-05'))
    expect(lastEmitted(wrapper)).toEqual(['2026-05-05', '2026-05-12'])
    expect(popperEl()).toBeNull()

    // 重开面板校验区间态（提交即关闭，区间类名来自模型值回显）
    await openPanel(wrapper)
    expect(cell('2026-05-05')?.classList.contains('bz-date-table__cell--start')).toBe(true)
    expect(cell('2026-05-12')?.classList.contains('bz-date-table__cell--end')).toBe(true)
    expect(cell('2026-05-08')?.classList.contains('bz-date-table__cell--in-range')).toBe(true)
    expect(cell('2026-05-06')?.getAttribute('aria-selected')).toBe('true')
    expect(cell('2026-05-02')?.classList.contains('bz-date-table__cell--in-range')).toBe(false)
  })

  it('datetimerange：草稿态需点确定才写值，清空立即生效，Esc 丢弃草稿', async () => {
    const wrapper = mount(BzDatePicker, {
      props: {
        type: 'datetimerange',
        modelValue: ['2026-05-10 08:00:00', '2026-05-20 18:30:00'],
        valueFormat: 'YYYY-MM-DD HH:mm:ss',
        clearable: true,
      },
      attachTo: document.body,
    })
    await openPanel(wrapper)
    expect(titles()).toEqual(['2026年5月', '2026年6月'])
    await click(cell('2026-05-11'))
    await click(cell('2026-06-25', 1))
    expect(lastEmitted(wrapper)).toBeUndefined()
    await click(linkByText('确定'))
    expect(lastEmitted(wrapper)).toEqual(['2026-05-11 08:00:00', '2026-06-25 18:30:00'])
    expect(pickerInputs(wrapper).map((el) => el.value)).toEqual([
      '2026-05-11 08:00:00',
      '2026-06-25 18:30:00',
    ])

    await openPanel(wrapper)
    await click(cell('2026-05-15'))
    await press(pickerInputs(wrapper)[0]!, 'Escape')
    expect(popperEl()).toBeNull()
    // 两次收起：确定提交一次 + Esc 丢弃草稿一次
    expect(wrapper.emitted('close')).toHaveLength(2)
    expect(lastEmitted(wrapper)).toEqual(['2026-05-11 08:00:00', '2026-06-25 18:30:00'])

    await click(wrapper.find('.bz-date-picker__clear').element)
    expect(lastEmitted(wrapper)).toBeNull()
    expect(wrapper.emitted('clear')).toHaveLength(1)
  })

  it('unlink-panels：默认左右联动，开启后各自独立翻页', async () => {
    const wrapper = mount(BzDatePicker, {
      props: { type: 'daterange', modelValue: ['2026-05-01', '2026-05-31'], valueFormat: 'YYYY-MM-DD' },
      attachTo: document.body,
    })
    await openPanel(wrapper)
    expect(titles()).toEqual(['2026年5月', '2026年6月'])
    await click(panels()[0]!.querySelector('.bz-date-panel__nav--next'))
    expect(titles()).toEqual(['2026年6月', '2026年7月'])
    await click(panels()[1]!.querySelector('.bz-date-panel__nav--prev'))
    expect(titles()).toEqual(['2026年5月', '2026年6月'])

    await wrapper.setProps({ unlinkPanels: true })
    await flushUi()
    expect(titles()).toEqual(['2026年5月', '2026年6月'])
    await click(panels()[0]!.querySelector('.bz-date-panel__nav--next'))
    expect(titles()).toEqual(['2026年6月', '2026年6月'])
    await click(panels()[1]!.querySelector('.bz-date-panel__nav--next'))
    expect(titles()).toEqual(['2026年6月', '2026年7月'])
  })

  it('default-value：无值时面板定位到默认月份并聚焦默认日', async () => {
    const wrapper = mount(BzDatePicker, {
      props: { modelValue: null, defaultValue: '2025-11-15' },
      attachTo: document.body,
    })
    await openPanel(wrapper)
    expect(titles()).toEqual(['2025年11月'])
    expect(cell('2025-11-15')?.classList.contains('bz-date-table__cell--active')).toBe(true)
  })

  // ---------------------------------------------------------------- 键盘 / 焦点

  it('键盘导航：方向键移动、Home/End 换周、PageUp/PageDown 换月且月末夹紧', async () => {
    vi.setSystemTime(new Date(2026, 0, 15, 10, 0, 0, 0))
    const wrapper = mount(BzDatePicker, {
      props: { modelValue: '2026-01-15', valueFormat: 'YYYY-MM-DD' },
      attachTo: document.body,
    })
    await openPanel(wrapper)
    const box = pickerInputs(wrapper)[0]!
    await press(box, 'ArrowRight')
    expect(activeCell()).toBe('2026-01-16')
    await press(box, 'ArrowDown')
    expect(activeCell()).toBe('2026-01-23')
    await press(box, 'ArrowUp')
    await press(box, 'ArrowLeft')
    expect(activeCell()).toBe('2026-01-15')
    await press(box, 'Home')
    expect(activeCell()).toBe('2026-01-12')
    await press(box, 'End')
    expect(activeCell()).toBe('2026-01-18')
    await press(box, 'PageDown')
    expect(activeCell()).toBe('2026-02-18')
    expect(titles()).toEqual(['2026年2月'])
    await press(box, 'PageDown')
    expect(activeCell()).toBe('2026-03-18')
    await press(box, 'PageUp')
    await press(box, 'PageUp')
    expect(activeCell()).toBe('2026-01-18')
    // Shift+PageDown 翻年：活动日 2026-01-18 → 2027-01-18（同日同月，年 +1）
    await press(box, 'PageDown', { shiftKey: true })
    expect(titles()).toEqual(['2027年1月'])
    expect(activeCell()).toBe('2027-01-18')
    await press(box, 'PageUp', { shiftKey: true })
    expect(activeCell()).toBe('2026-01-18')
    // 月末夹紧：1/31 翻月落到 2/28（2026 非闰年），再翻回 3 月保持 28
    await press(box, 'Escape')
    await wrapper.setProps({ modelValue: '2026-01-31' })
    await openPanel(wrapper)
    expect(activeCell()).toBe('2026-01-31')
    await press(box, 'PageDown')
    expect(titles()).toEqual(['2026年2月'])
    expect(activeCell()).toBe('2026-02-28')
    await press(box, 'PageDown')
    expect(titles()).toEqual(['2026年3月'])
    expect(activeCell()).toBe('2026-03-28')
    await press(box, 'Enter')
    expect(lastEmitted(wrapper)).toBe('2026-03-28')
  })

  it('键盘翻页跨年：12 月 PageDown 落到次年 1 月，Enter 提交', async () => {
    const wrapper = mount(BzDatePicker, {
      props: { modelValue: '2026-12-15', valueFormat: 'YYYY-MM-DD' },
      attachTo: document.body,
    })
    await openPanel(wrapper)
    await press(pickerInputs(wrapper)[0]!, 'PageDown')
    expect(titles()).toEqual(['2027年1月'])
    expect(cell('2027-01-15')?.classList.contains('bz-date-table__cell--active')).toBe(true)
    await press(pickerInputs(wrapper)[0]!, 'Enter')
    expect(lastEmitted(wrapper)).toBe('2027-01-15')
    expect(popperEl()).toBeNull()
  })

  it('Esc 关闭且不写值；Tab 焦点保持在面板内', async () => {
    const wrapper = mount(BzDatePicker, {
      props: { modelValue: '2026-05-20', valueFormat: 'YYYY-MM-DD' },
      attachTo: document.body,
    })
    await openPanel(wrapper)
    await press(pickerInputs(wrapper)[0]!, 'ArrowRight')
    await press(pickerInputs(wrapper)[0]!, 'Escape')
    expect(popperEl()).toBeNull()
    expect(wrapper.emitted('close')).toHaveLength(1)
    // Esc 只收起，绝不写值：无 update:modelValue，显示回落模型值
    expect(wrapper.emitted('update:modelValue')).toBeUndefined()
    expect(pickerInputs(wrapper)[0]!.value).toBe('2026-05-20')

    await openPanel(wrapper)
    const popper = popperEl()!
    // 浮层不设 Tab 停靠点：焦点始终留在触发框，键盘导航走 aria-activedescendant
    expect(popper.querySelectorAll('[tabindex="0"]').length).toBe(0)
    const box = pickerInputs(wrapper)[0]!
    box.focus()
    await press(box, 'Tab')
    expect(document.activeElement).toBe(box)
    expect(popperEl()).toBeNull()
  })

  it('外部 mousedown 关闭且不写值；面板内 mousedown 不关闭', async () => {
    const wrapper = mount(BzDatePicker, {
      props: { modelValue: '2026-05-20', valueFormat: 'YYYY-MM-DD' },
      attachTo: document.body,
    })
    await openPanel(wrapper)
    const popper = popperEl()!
    popper.dispatchEvent(new MouseEvent('mousedown', { bubbles: true }))
    await flushUi()
    expect(popperEl()).not.toBeNull()

    document.body.dispatchEvent(new MouseEvent('mousedown', { bubbles: true }))
    await flushUi()
    expect(popperEl()).toBeNull()
    expect(wrapper.emitted('close')).toHaveLength(1)
    expect(wrapper.emitted('update:modelValue')).toBeUndefined()
  })

  it('手输解析：合法串按 value-format 提交，非法串回落原值', async () => {
    const wrapper = mount(BzDatePicker, {
      props: { modelValue: '2026-05-20', valueFormat: 'YYYY-MM-DD' },
      attachTo: document.body,
    })
    const input = pickerInputs(wrapper)[0]!
    input.value = '2026-06-01'
    input.dispatchEvent(new Event('input', { bubbles: true }))
    await flushUi()
    input.dispatchEvent(new Event('change', { bubbles: true }))
    await flushUi()
    expect(lastEmitted(wrapper)).toBe('2026-06-01')

    input.value = '2026-13-45'
    input.dispatchEvent(new Event('input', { bubbles: true }))
    await flushUi()
    input.dispatchEvent(new Event('change', { bubbles: true }))
    await flushUi()
    expect(lastEmitted(wrapper)).toBe('2026-06-01')
    expect(input.value).toBe('2026-06-01')
  })

  // ---------------------------------------------------------------- 时区边界

  it('GMT+8 时区偏移回归：UTC 日与本地日不同天时，显示与模型值都取本地日，绝不用 toISOString', async () => {
    const instant = new Date('2026-12-31T16:30:00Z')
    const localDay = formatDateValue(instant, 'YYYY-MM-DD')
    const utcDay = instant.toISOString().slice(0, 10)
    const wrapper = mount(BzDatePicker, {
      props: { type: 'datetime', modelValue: instant, valueFormat: 'YYYY-MM-DD HH:mm:ss' },
      attachTo: document.body,
    })
    const display = pickerInputs(wrapper)[0]!.value
    expect(display).toBe(formatDateValue(instant, 'YYYY-MM-DD HH:mm:ss'))
    expect(display.slice(0, 10)).toBe(localDay)
    expect(display).not.toBe(`${utcDay} 16:30:00`)

    await openPanel(wrapper)
    expect(titles()).toEqual([`${instant.getFullYear()}年${instant.getMonth() + 1}月`])
    await click(cell(localDay))
    expect(lastEmitted(wrapper)).toBe(display)
    if (instant.getTimezoneOffset() === -480) {
      expect(localDay).toBe('2027-01-01')
      expect(display.slice(0, 10)).toBe('2027-01-01')
    }
  })

  it('月末 daterange 边界：非闰年 2/29 不存在，1/31 → 3/01 区间连续', async () => {
    const wrapper = mount(BzDatePicker, {
      props: { type: 'daterange', modelValue: ['2026-01-31', '2026-03-01'], valueFormat: 'YYYY-MM-DD' },
      attachTo: document.body,
    })
    await openPanel(wrapper)
    expect(titles()).toEqual(['2026年1月', '2026年3月'])
    const rendered = Array.from(document.body.querySelectorAll<HTMLElement>('[data-bz-date]')).map((el) =>
      el.getAttribute('data-bz-date'),
    )
    expect(rendered).not.toContain('2026-02-29')
    expect(rendered).toContain('2026-02-28')
    expect(cell('2026-01-31')?.className).toContain('--start')
    expect(cell('2026-03-01', 1)?.className).toContain('--end')
    // 右面板（3 月）首格回落到 2/23，取其中一天校验跨月区间连续
    expect(cell('2026-02-25', 1)?.classList.contains('bz-date-table__cell--in-range')).toBe(true)
  })

  it('三档密度：面板令牌随 data-bz-density 重声明，触发框消费控件层令牌', () => {
    const tokens = readFileSync(resolve(ROOT, 'src/design-system/tokens/components.scss'), 'utf8')
    const styles = readFileSync(resolve(ROOT, 'src/components/Bz/BzDatePicker/BzDatePicker.vue'), 'utf8')
    const tail = tokens.slice(tokens.indexOf('==== BzDatePicker'))
    for (const tier of ['compact', 'standard', 'comfortable']) {
      const block = tail.slice(tail.indexOf(`[data-bz-density='${tier}']`))
      expect(block, `${tier} 档重声明格子尺寸`).toMatch(/--bz-comp-datepicker-cell-size:/)
      expect(block).toMatch(/--bz-comp-datepicker-panel-width:/)
    }
    expect(tail).toMatch(/--bz-comp-datepicker-cell-size:\s*calc\(var\(--bz-comp-control-height\)/)
    expect(styles).toMatch(/--bz-comp-control-height/)
    expect(styles).toMatch(/--bz-comp-control-padding-x/)
    expect(styles).toMatch(/--bz-comp-control-radius/)
    expect(styles).toMatch(/--bz-comp-control-font-size/)
    expect(styles).toMatch(/--bz-comp-datepicker-cell-size/)
  })
})
