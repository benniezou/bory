/**
 * BzTimeline / BzTimelineItem · 行为契约（vitest + jsdom）
 * 覆盖：ul/li 语义、时间戳 placement 的 DOM 顺序（视觉序=读屏序）、tone/hollow/size 修饰类、
 * 未知枚举值 DEV 诊断回落、默认 slot 保留、数据顺序与 DOM 顺序一致、独立使用、attrs 透传。
 */
import { describe, it, expect, afterEach, vi, beforeEach } from 'vitest'
import { defineComponent, h, ref } from 'vue'
import { mount, enableAutoUnmount } from '@vue/test-utils'
import BzTimeline from '../../src/components/Bz/BzTimeline/BzTimeline.vue'
import BzTimelineItem from '../../src/components/Bz/BzTimelineItem/BzTimelineItem.vue'
import { resetBzDiagnosticLog } from '../../src/design-system/runtime/diagnostics.ts'
import { initBzTestAppearance, flushUi } from './bz-helpers'

enableAutoUnmount(afterEach)

function timelineHost(
  items: { value: Array<Record<string, unknown> & { label: string }> },
  props: Record<string, unknown> = {},
) {
  return defineComponent({
    setup() {
      return () =>
        h(BzTimeline, props, () =>
          items.value.map((item) =>
            h(
              BzTimelineItem,
              Object.fromEntries(Object.entries(item).filter(([k]) => k !== 'label')),
              { default: () => h('p', { class: 'payload' }, item.label) },
            ),
          ),
        )
    },
  })
}

/** 返回 li 内 main 区直接子元素的类名序列（读屏顺序 = DOM 顺序） */
function mainOrder(li: HTMLElement): string[] {
  const main = li.querySelector('.bz-timeline-item__main')!
  return Array.from(main.children).map((el) => el.className)
}

describe('BzTimeline / BzTimelineItem', () => {
  beforeEach(() => {
    initBzTestAppearance()
    resetBzDiagnosticLog()
  })

  afterEach(() => {
    vi.restoreAllMocks()
  })

  it('语义结构：根 ul、条目 li，逐条数量一致', async () => {
    const items = ref([
      { label: 'L1', timestamp: '2026-01-01 10:00' },
      { label: 'L2', timestamp: '2026-01-02 11:00' },
      { label: 'L3' },
    ])
    const w = mount(timelineHost(items), { attachTo: document.body })
    await flushUi()
    expect(w.element.tagName).toBe('UL')
    expect(w.classes()).toContain('bz-timeline')
    const lis = w.findAll('li.bz-timeline-item')
    expect(lis).toHaveLength(3)
    expect(lis[0].find('p.payload').text()).toBe('L1')
  })

  it('placement=top：时间戳在内容之前（DOM 顺序与视觉一致）', async () => {
    const items = ref([{ label: 'L1', timestamp: '2026-01-01', placement: 'top' }])
    const w = mount(timelineHost(items), { attachTo: document.body })
    await flushUi()
    const li = w.element as HTMLElement
    expect(mainOrder(li)).toEqual([
      'bz-timeline-item__timestamp',
      'bz-timeline-item__content',
    ])
    expect(li.textContent).toContain('2026-01-01')
  })

  it('默认 placement：时间戳排在内容之后（EP 同序）', async () => {
    const items = ref([{ label: 'L1', timestamp: '2026-01-01' }])
    const w = mount(timelineHost(items), { attachTo: document.body })
    await flushUi()
    expect(mainOrder(w.element as HTMLElement)).toEqual([
      'bz-timeline-item__content',
      'bz-timeline-item__timestamp',
    ])
  })

  it('placement=bottom 显式：时间戳在内容之后，且带 bottom 语义顺序', async () => {
    const items = ref([{ label: 'L1', timestamp: 'T', placement: 'bottom' }])
    const w = mount(timelineHost(items), { attachTo: document.body })
    await flushUi()
    expect(mainOrder(w.element as HTMLElement)).toEqual([
      'bz-timeline-item__content',
      'bz-timeline-item__timestamp',
    ])
  })

  it('无时间戳：不渲染 timestamp 节点', async () => {
    const items = ref([{ label: 'L1' }])
    const w = mount(timelineHost(items), { attachTo: document.body })
    await flushUi()
    expect(w.find('.bz-timeline-item__timestamp').exists()).toBe(false)
  })

  it('tone 五档落修饰类；节点着色走令牌类而非内联字面色', async () => {
    const items = ref([
      { label: 'a', tone: 'primary' },
      { label: 'b', tone: 'success' },
      { label: 'c', tone: 'warning' },
      { label: 'd', tone: 'danger' },
      { label: 'e', tone: 'info' },
    ])
    const w = mount(timelineHost(items), { attachTo: document.body })
    await flushUi()
    const lis = w.findAll('li.bz-timeline-item')
    expect(lis.map((li) => li.classes())).toEqual([
      expect.arrayContaining(['bz-timeline-item--primary']),
      expect.arrayContaining(['bz-timeline-item--success']),
      expect.arrayContaining(['bz-timeline-item--warning']),
      expect.arrayContaining(['bz-timeline-item--danger']),
      expect.arrayContaining(['bz-timeline-item--info']),
    ])
    for (const li of lis) {
      expect(li.find('.bz-timeline-item__node').attributes('style') ?? '').not.toMatch(/#|rgb|hsl/)
    }
  })

  it('hollow=true 落空心修饰类，默认不带', async () => {
    const items = ref([{ label: 'a', tone: 'primary', hollow: true }, { label: 'b', tone: 'primary' }])
    const w = mount(timelineHost(items), { attachTo: document.body })
    await flushUi()
    const lis = w.findAll('li.bz-timeline-item')
    expect(lis[0].classes()).toContain('bz-timeline-item--hollow')
    expect(lis[1].classes()).not.toContain('bz-timeline-item--hollow')
  })

  it('size=large 落大号节点类；normal/缺省不落修饰类', async () => {
    const items = ref([{ label: 'a', size: 'large' }, { label: 'b', size: 'normal' }, { label: 'c' }])
    const w = mount(timelineHost(items), { attachTo: document.body })
    await flushUi()
    const lis = w.findAll('li.bz-timeline-item')
    expect(lis[0].classes()).toContain('bz-timeline-item--large')
    expect(lis[1].classes()).not.toContain('bz-timeline-item--large')
    expect(lis[2].classes()).not.toContain('bz-timeline-item--large')
  })

  it('未知枚举值：按默认渲染并输出 DEV 诊断（不产出未登记修饰类）', async () => {
    const spy = vi.spyOn(console, 'error').mockImplementation(() => {})
    const items = ref([
      { label: 'a', timestamp: 'T', tone: 'weird', size: 'small', placement: 'left' },
    ])
    const w = mount(timelineHost(items), { attachTo: document.body })
    await flushUi()
    const li = w.findAll('li.bz-timeline-item')[0]
    expect(li.classes().some((c) => c.includes('weird') || c.includes('small') || c.includes('left'))).toBe(false)
    expect(mainOrder(w.element.querySelector('li') as HTMLElement)).toEqual([
      'bz-timeline-item__content',
      'bz-timeline-item__timestamp',
    ])
    expect(spy.mock.calls.filter((c) => String(c[0]).includes('BzTimelineItem')).length).toBeGreaterThanOrEqual(1)
  })

  it('数据顺序即 DOM 顺序（reverse 语义必须走数据反转，视觉反轴不改变读屏序）', async () => {
    const items = ref([
      { label: '1', timestamp: 't1' },
      { label: '2', timestamp: 't2' },
      { label: '3', timestamp: 't3' },
    ])
    const w = mount(timelineHost(items), { attachTo: document.body })
    await flushUi()
    expect(w.findAll('p.payload').map((p) => p.text())).toEqual(['1', '2', '3'])
    items.value = [...items.value].reverse()
    await flushUi()
    expect(w.findAll('p.payload').map((p) => p.text())).toEqual(['3', '2', '1'])
  })

  it('节点与轴线对读屏隐藏（装饰），内容可读', async () => {
    const items = ref([{ label: '内容正文', timestamp: 'T' }])
    const w = mount(timelineHost(items), { attachTo: document.body })
    await flushUi()
    expect(w.find('.bz-timeline-item__rail').attributes('aria-hidden')).toBe('true')
    expect(w.find('.bz-timeline-item__node').exists()).toBe(true)
    expect(w.find('.bz-timeline-item__content').text()).toBe('内容正文')
  })

  it('空时间轴：ul 正常渲染，无 li', async () => {
    const Host = defineComponent({
      setup() {
        return () => h(BzTimeline, {}, { default: () => [] })
      },
    })
    const w = mount(Host, { attachTo: document.body })
    await flushUi()
    expect(w.element.tagName).toBe('UL')
    expect(w.findAll('li')).toHaveLength(0)
  })

  it('BzTimelineItem 独立使用（不在 BzTimeline 内）也能渲染 li', async () => {
    const w = mount(BzTimelineItem, {
      props: { timestamp: 'T', tone: 'success' },
      slots: { default: () => h('span', '正文') },
    })
    expect(w.element.tagName).toBe('LI')
    expect(w.classes()).toContain('bz-timeline-item--success')
    expect(w.text()).toContain('正文')
  })

  it('attrs 透传：调用点 class 合流到根节点', async () => {
    const items = ref([{ label: 'a', timestamp: 'T' }])
    const w = mount(timelineHost(items, { class: 'trace' }), { attachTo: document.body })
    await flushUi()
    expect(w.classes()).toContain('trace')
    expect(w.classes()).toContain('bz-timeline')
  })
})
