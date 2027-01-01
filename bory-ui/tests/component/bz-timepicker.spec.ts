import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { enableAutoUnmount, mount } from '@vue/test-utils'
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import BzTimePicker from '../../src/components/Bz/BzTimePicker/BzTimePicker.vue'
import { flushUi, initBzTestAppearance } from './bz-helpers'

enableAutoUnmount(afterEach)

const ROOT = resolve(__dirname, '../..')
const FAKE_NOW = new Date(2026, 4, 20, 9, 12, 30, 0)

function popper(): HTMLElement | null {
  return document.body.querySelector('.bz-time-popper')
}

function columns(): HTMLElement[] {
  return Array.from(document.body.querySelectorAll<HTMLElement>('.bz-time-picker__column'))
}

function option(col: number, value: string): HTMLElement | null {
  return columns()[col]?.querySelector<HTMLElement>(`[data-bz-time-value="${value}"]`) ?? null
}

function input(wrapper: ReturnType<typeof mount>): HTMLInputElement {
  return wrapper.find('.bz-time-picker__input').element as HTMLInputElement
}

/** 当前活动项（aria-activedescendant 解析），返回 [列名, 值] */
function activeOption(wrapper: ReturnType<typeof mount>): [string | null, string | null] {
  const id = input(wrapper).getAttribute('aria-activedescendant')
  const el = id ? document.getElementById(id) : null
  if (!el) return [null, null]
  return [el.closest('.bz-time-picker__column')?.getAttribute('aria-label') ?? null, el.getAttribute('data-bz-time-value')]
}

function lastEmitted(wrapper: ReturnType<typeof mount>): unknown {
  const events = wrapper.emitted('update:modelValue')
  if (!events) return undefined
  return events[events.length - 1]?.[0]
}

async function open(wrapper: ReturnType<typeof mount>): Promise<void> {
  input(wrapper).dispatchEvent(new MouseEvent('click', { bubbles: true }))
  await flushUi()
}

async function close(wrapper: ReturnType<typeof mount>): Promise<void> {
  await press(input(wrapper), 'Escape')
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

describe('BzTimePicker', () => {
  beforeEach(() => {
    initBzTestAppearance()
    vi.useFakeTimers()
    vi.setSystemTime(FAKE_NOW)
  })

  afterEach(() => {
    document.body.innerHTML = ''
    vi.useRealTimers()
  })

  it('触发框：默认占位、格式化显示、aria 与原生 aria-label 透传', () => {
    const wrapper = mount(BzTimePicker, {
      props: { modelValue: '08:30:15', valueFormat: 'HH:mm:ss', ariaLabel: '计划时间' },
      attachTo: document.body,
    })
    expect(input(wrapper).value).toBe('08:30:15')
    expect(input(wrapper).placeholder).toBe('请选择时间')
    expect(input(wrapper).getAttribute('aria-label')).toBe('计划时间')
    expect(input(wrapper).getAttribute('aria-haspopup')).toBe('dialog')
    expect(input(wrapper).getAttribute('aria-expanded')).toBe('false')
    expect(wrapper.find('.bz-time-picker').exists()).toBe(true)
    expect(wrapper.html()).not.toMatch(/style="[^"]*\d+px/)
  })

  it('面板：三列 24/60/60，format 不含 ss 时隐藏秒列', async () => {
    const wrapper = mount(BzTimePicker, {
      props: { modelValue: '08:30:15', valueFormat: 'HH:mm:ss' },
      attachTo: document.body,
    })
    await open(wrapper)
    expect(popper()?.getAttribute('role')).toBe('dialog')
    expect(input(wrapper).getAttribute('aria-controls')).toBe(popper()?.id)
    expect(columns().map((col) => col.querySelectorAll('[role="option"]').length)).toEqual([24, 60, 60])
    expect(columns().map((col) => col.getAttribute('aria-label'))).toEqual(['小时', '分钟', '秒'])
    expect(option(0, '08')?.getAttribute('aria-selected')).toBe('true')
    expect(option(2, '15')?.getAttribute('aria-selected')).toBe('true')
    // 打开时活动项落在模型值上，且浮层内不设 Tab 停靠点
    expect(activeOption(wrapper)).toEqual(['小时', '08'])
    expect(popper()!.querySelectorAll('[tabindex="0"]').length).toBe(0)

    await close(wrapper)
    await wrapper.setProps({ format: 'HH:mm', valueFormat: 'HH:mm', modelValue: '08:30' })
    await open(wrapper)
    expect(columns().map((col) => col.getAttribute('aria-label'))).toEqual(['小时', '分钟'])
  })

  it('点击分量即时提交（EP 语义）：value-format 逐字节，面板保持打开', async () => {
    const wrapper = mount(BzTimePicker, {
      props: { modelValue: '08:30:15', valueFormat: 'HH:mm:ss' },
      attachTo: document.body,
    })
    await open(wrapper)
    await click(option(0, '09'))
    expect(lastEmitted(wrapper)).toBe('09:30:15')
    expect(input(wrapper).value).toBe('09:30:15')
    expect(popper()).not.toBeNull()
    await click(option(1, '05'))
    expect(lastEmitted(wrapper)).toBe('09:05:15')
    await click(option(2, '07'))
    expect(lastEmitted(wrapper)).toBe('09:05:07')
    expect(wrapper.emitted('change')).toHaveLength(3)
    expect(wrapper.emitted('close')).toBeUndefined()
  })

  it('format=HH:mm 时秒列隐藏且模型不含秒', async () => {
    const wrapper = mount(BzTimePicker, {
      props: { modelValue: '08:30', valueFormat: 'HH:mm', format: 'HH:mm' },
      attachTo: document.body,
    })
    await open(wrapper)
    await click(option(1, '45'))
    const value = lastEmitted(wrapper)
    expect(value).toBe('08:45')
    expect(String(value)).not.toContain(':00:00')
  })

  it('无 value-format 时输出 Date（日期为今天，时分秒取自面板）', async () => {
    const wrapper = mount(BzTimePicker, { props: { modelValue: '08:30:15' }, attachTo: document.body })
    await open(wrapper)
    await click(option(0, '23'))
    const value = lastEmitted(wrapper)
    expect(value).toBeInstanceOf(Date)
    const date = value as Date
    const now = new Date()
    expect([date.getFullYear(), date.getMonth(), date.getDate()]).toEqual([
      now.getFullYear(),
      now.getMonth(),
      now.getDate(),
    ])
    expect([date.getHours(), date.getMinutes(), date.getSeconds()]).toEqual([23, 30, 15])
  })

  it('键盘：上下调分量、左右换列、Home/End 端点、PageDown 十步进、Enter 提交、Esc 不提交', async () => {
    const wrapper = mount(BzTimePicker, {
      props: { modelValue: '08:30:15', valueFormat: 'HH:mm:ss' },
      attachTo: document.body,
    })
    const box = input(wrapper)
    await open(wrapper)
    await press(box, 'ArrowDown')
    expect(activeOption(wrapper)).toEqual(['小时', '09'])
    await press(box, 'ArrowUp')
    expect(activeOption(wrapper)).toEqual(['小时', '08'])
    await press(box, 'ArrowRight')
    expect(activeOption(wrapper)).toEqual(['分钟', '30'])
    await press(box, 'PageDown')
    expect(activeOption(wrapper)).toEqual(['分钟', '40'])
    await press(box, 'End')
    expect(activeOption(wrapper)).toEqual(['分钟', '59'])
    await press(box, 'Home')
    expect(activeOption(wrapper)).toEqual(['分钟', '00'])
    await press(box, 'ArrowLeft')
    expect(activeOption(wrapper)).toEqual(['小时', '08'])
    await press(box, 'ArrowDown')
    await press(box, 'Enter')
    expect(lastEmitted(wrapper)).toBe('09:00:15')
    expect(popper()).toBeNull()

    await open(wrapper)
    await press(box, 'ArrowDown')
    await press(box, 'Escape')
    expect(popper()).toBeNull()
    expect(wrapper.emitted('close')).toHaveLength(2)
    expect(lastEmitted(wrapper)).toBe('09:00:15')
    expect(box.value).toBe('09:00:15')
  })

  it('Tab 不泄漏到页面其他元素：拦截后焦点留在触发框并关闭面板', async () => {
    const wrapper = mount(BzTimePicker, {
      props: { modelValue: '08:30:15', valueFormat: 'HH:mm:ss' },
      attachTo: document.body,
    })
    const box = input(wrapper)
    box.focus()
    await open(wrapper)
    await press(box, 'Tab')
    expect(document.activeElement).toBe(box)
    expect(popper()).toBeNull()
  })

  it('清空与禁用：clearable 清空 emit null + clear，clearable=false 无按钮，disabled 不展开', async () => {
    const wrapper = mount(BzTimePicker, {
      props: { modelValue: '08:30:15', valueFormat: 'HH:mm:ss', clearable: true },
      attachTo: document.body,
    })
    await click(wrapper.find('.bz-time-picker__clear').element)
    expect(lastEmitted(wrapper)).toBeNull()
    expect(wrapper.emitted('clear')).toHaveLength(1)
    expect(input(wrapper).value).toBe('')

    await wrapper.setProps({ clearable: false, modelValue: '08:30:15' })
    expect(wrapper.find('.bz-time-picker__clear').exists()).toBe(false)

    await wrapper.setProps({ clearable: true, disabled: true })
    await open(wrapper)
    expect(popper()).toBeNull()
    expect(wrapper.find('.bz-time-picker').classes()).toContain('bz-time-picker--disabled')
  })

  it('外部 mousedown 关闭，focus/blur 事件透传', async () => {
    const wrapper = mount(BzTimePicker, {
      props: { modelValue: '08:30:15', valueFormat: 'HH:mm:ss' },
      attachTo: document.body,
    })
    input(wrapper).dispatchEvent(new FocusEvent('focusin', { bubbles: true }))
    expect(wrapper.emitted('focus')).toHaveLength(1)
    await open(wrapper)
    const box = popper()!
    box.dispatchEvent(new MouseEvent('mousedown', { bubbles: true }))
    await flushUi()
    expect(popper()).not.toBeNull()
    document.body.dispatchEvent(new MouseEvent('mousedown', { bubbles: true }))
    await flushUi()
    expect(popper()).toBeNull()
    expect(wrapper.emitted('close')).toHaveLength(1)
    input(wrapper).dispatchEvent(new FocusEvent('focusout', { bubbles: true, relatedTarget: document.body }))
    expect(wrapper.emitted('blur')).toHaveLength(1)
  })

  it('手输解析：合法串提交，非法串回落原值', async () => {
    const wrapper = mount(BzTimePicker, {
      props: { modelValue: '08:30:15', valueFormat: 'HH:mm:ss' },
      attachTo: document.body,
    })
    const box = input(wrapper)
    box.value = '23:59:58'
    box.dispatchEvent(new Event('input', { bubbles: true }))
    await flushUi()
    box.dispatchEvent(new Event('change', { bubbles: true }))
    await flushUi()
    expect(lastEmitted(wrapper)).toBe('23:59:58')

    box.value = '99:99:99'
    box.dispatchEvent(new Event('input', { bubbles: true }))
    await flushUi()
    box.dispatchEvent(new Event('change', { bubbles: true }))
    await flushUi()
    expect(lastEmitted(wrapper)).toBe('23:59:58')
    expect(box.value).toBe('23:59:58')
  })

  it('密度与令牌：列高/项高令牌随三档重声明，触发框消费控件层令牌', () => {
    const styles = readFileSync(resolve(ROOT, 'src/components/Bz/BzTimePicker/BzTimePicker.vue'), 'utf8')
    const tokens = readFileSync(resolve(ROOT, 'src/design-system/tokens/components.scss'), 'utf8')
    const tail = tokens.slice(tokens.indexOf('==== BzTimePicker'))
    for (const tier of ['compact', 'standard', 'comfortable']) {
      expect(tail.slice(tail.indexOf(`[data-bz-density='${tier}']`))).toMatch(
        /--bz-comp-timepicker-column-height:/,
      )
    }
    expect(styles).toMatch(/--bz-comp-control-height/)
    expect(styles).toMatch(/--bz-comp-timepicker-column-height/)
    expect(styles).toMatch(/--bz-comp-timepicker-item-height/)
  })
})
