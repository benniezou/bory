/**
 * BzSteps / BzStep · 行为契约（vitest + jsdom）
 * 覆盖：ol/li 有序语义、状态推导、显式 status、aria-current、v-for 重排 / v-if 增删后的
 * 索引稳定（异步注册）、active 越界钳制与 DEV 诊断、direction/align-center/space、
 * slot 保留、独立使用、调用点 attrs 透传。
 */
import { describe, it, expect, afterEach, vi, beforeEach } from 'vitest'
import { defineComponent, h, nextTick, ref } from 'vue'
import { mount, enableAutoUnmount } from '@vue/test-utils'
import BzSteps from '../../src/components/Bz/BzSteps/BzSteps.vue'
import BzStep from '../../src/components/Bz/BzStep/BzStep.vue'
import { resetBzDiagnosticLog } from '../../src/design-system/runtime/diagnostics.ts'
import { initBzTestAppearance, flushUi } from './bz-helpers'

enableAutoUnmount(afterEach)

function stepsHost(options: {
  titles: ReturnType<typeof ref<string[]>> | { value: string[] }
  active?: { value: number } | number
  props?: Record<string, unknown>
  stepFactories?: (title: string, index: number) => Record<string, unknown>
  extras?: () => unknown[]
}) {
  return defineComponent({
    setup() {
      const titles = options.titles
      const active = typeof options.active === 'number' ? { value: options.active } : options.active
      return () =>
        h(
          BzSteps,
          { ...(options.props ?? {}), active: active?.value ?? 0 },
          () => [
            ...(titles.value as string[]).map((title, index) =>
              h(BzStep, { key: title, title, ...(options.stepFactories?.(title, index) ?? {}) }),
            ),
            ...(options.extras?.() ?? []),
          ],
        )
    },
  })
}

describe('BzSteps / BzStep', () => {
  beforeEach(() => {
    initBzTestAppearance()
    resetBzDiagnosticLog()
  })

  afterEach(() => {
    vi.restoreAllMocks()
  })

  it('有序语义：根是 ol，子件是 li，数量与步骤一致', async () => {
    const w = mount(stepsHost({ titles: ref(['A', 'B', 'C']), active: 1 }), {
      attachTo: document.body,
    })
    await flushUi()
    expect(w.element.tagName).toBe('OL')
    expect(w.classes()).toContain('bz-steps')
    const items = w.findAll('li.bz-step')
    expect(items).toHaveLength(3)
  })

  it('默认推导：active 前为 finish、当前为 process、其后为 wait', async () => {
    const w = mount(stepsHost({ titles: ref(['A', 'B', 'C']), active: 1 }), {
      attachTo: document.body,
    })
    await flushUi()
    const items = w.findAll('li.bz-step')
    expect(items[0].classes()).toContain('bz-step--finish')
    expect(items[1].classes()).toContain('bz-step--process')
    expect(items[2].classes()).toContain('bz-step--wait')
    expect(items[1].attributes('aria-current')).toBe('step')
    expect(items[0].attributes('aria-current')).toBeUndefined()
  })

  it('状态不只靠颜色：隐藏文案随状态变化（未开始/进行中/已完成）', async () => {
    const w = mount(stepsHost({ titles: ref(['A', 'B', 'C']), active: 1 }), {
      attachTo: document.body,
    })
    await flushUi()
    const states = w.findAll('.bz-step__state').map((s) => s.text())
    expect(states).toEqual(['已完成', '进行中', '未开始'])
  })

  it('finish-status=success：完成步读 success 态并显示勾', async () => {
    const w = mount(
      stepsHost({ titles: ref(['A', 'B']), active: 1, props: { finishStatus: 'success' } }),
      { attachTo: document.body },
    )
    await flushUi()
    const first = w.findAll('li.bz-step')[0]
    expect(first.classes()).toContain('bz-step--success')
    expect(first.find('.bz-step__node').text()).toBe('✓')
    expect(first.find('.bz-step__state').text()).toBe('已完成')
  })

  it('active===count：全部完成、无 aria-current；不算越界、零诊断', async () => {
    const spy = vi.spyOn(console, 'error').mockImplementation(() => {})
    const w = mount(stepsHost({ titles: ref(['A', 'B', 'C']), active: 3 }), {
      attachTo: document.body,
    })
    await flushUi()
    expect(w.findAll('li.bz-step--finish')).toHaveLength(3)
    expect(w.findAll('[aria-current="step"]')).toHaveLength(0)
    expect(spy.mock.calls.filter((c) => String(c[0]).includes('越界'))).toEqual([])
  })

  it('显式 status 覆盖位置推导（error 态读「失败」）', async () => {
    const w = mount(
      stepsHost({
        titles: ref(['A', 'B', 'C']),
        active: 2,
        stepFactories: (title) => (title === 'A' ? { status: 'error' as const } : {}),
      }),
      { attachTo: document.body },
    )
    await flushUi()
    const first = w.findAll('li.bz-step')[0]
    expect(first.classes()).toContain('bz-step--error')
    expect(first.find('.bz-step__state').text()).toBe('失败')
    expect(first.find('.bz-step__node').text()).toBe('✕')
    const second = w.findAll('li.bz-step')[1]
    expect(second.classes()).toContain('bz-step--finish')
  })

  it('v-for 重排后索引跟随 DOM 顺序（active=1 时 process 落在新的中间项）', async () => {
    const titles = ref(['A', 'B', 'C'])
    const w = mount(stepsHost({ titles, active: 1 }), { attachTo: document.body })
    await flushUi()
    titles.value = ['C', 'B', 'A']
    await flushUi()
    const items = w.findAll('li.bz-step')
    expect(items.map((li) => li.find('.bz-step__title').text())).toEqual(['C', 'B', 'A'])
    expect(items.map((li) => li.classes().includes('bz-step--process'))).toEqual([
      false,
      true,
      false,
    ])
    expect(items.map((li) => li.classes().includes('bz-step--finish'))).toEqual([
      true,
      false,
      false,
    ])
    expect(items[1].attributes('aria-current')).toBe('step')
  })

  it('v-if 移除步骤后计数与末位连接轴随之更新', async () => {
    const showB = ref(true)
    const Host = defineComponent({
      setup() {
        return () =>
          h(BzSteps, { active: 1 }, () => [
            h(BzStep, { key: 'A', title: 'A' }),
            showB.value && h(BzStep, { key: 'B', title: 'B' }),
            h(BzStep, { key: 'C', title: 'C' }),
          ])
      },
    })
    const w = mount(Host, { attachTo: document.body })
    await flushUi()
    expect(w.findAll('li.bz-step')).toHaveLength(3)
    showB.value = false
    await flushUi()
    const items = w.findAll('li.bz-step')
    expect(items).toHaveLength(2)
    expect(items[0].classes()).toContain('bz-step--finish')
    expect(items[1].classes()).toContain('bz-step--process')
    expect(items[1].classes()).toContain('bz-step--last')
    expect(items[1].attributes('aria-current')).toBe('step')
  })

  it('异步数据（先空后填）：挂载完成后索引与状态正确', async () => {
    const titles = ref<string[]>([])
    const w = mount(stepsHost({ titles, active: 1 }), { attachTo: document.body })
    await flushUi()
    titles.value = ['X', 'Y', 'Z']
    await flushUi()
    const items = w.findAll('li.bz-step')
    expect(items.map((li) => li.find('.bz-step__title').text())).toEqual(['X', 'Y', 'Z'])
    expect(items[1].classes()).toContain('bz-step--process')
  })

  it('active 越上界：钳到 count 并输出 DEV 诊断', async () => {
    const spy = vi.spyOn(console, 'error').mockImplementation(() => {})
    const w = mount(stepsHost({ titles: ref(['A', 'B', 'C']), active: 99 }), {
      attachTo: document.body,
    })
    await flushUi()
    expect(w.findAll('li.bz-step--finish')).toHaveLength(3)
    expect(spy.mock.calls.some((c) => String(c[0]).includes('越界'))).toBe(true)
  })

  it('active 越下界（负数）：钳到 0 并输出 DEV 诊断', async () => {
    const spy = vi.spyOn(console, 'error').mockImplementation(() => {})
    const w = mount(stepsHost({ titles: ref(['A', 'B', 'C']), active: -2 }), {
      attachTo: document.body,
    })
    await flushUi()
    const items = w.findAll('li.bz-step')
    expect(items[0].classes()).toContain('bz-step--process')
    expect(items[1].classes()).toContain('bz-step--wait')
    expect(spy.mock.calls.some((c) => String(c[0]).includes('越界'))).toBe(true)
  })

  it('direction=vertical：父子容器各落 vertical 修饰类', async () => {
    const w = mount(
      stepsHost({ titles: ref(['A', 'B']), active: 0, props: { direction: 'vertical' } }),
      { attachTo: document.body },
    )
    await flushUi()
    expect(w.classes()).toContain('bz-steps--vertical')
    expect(w.findAll('li.bz-step')[0].classes()).toContain('bz-step--vertical')
  })

  it('align-center：父件与子件各落修饰类', async () => {
    const w = mount(
      stepsHost({ titles: ref(['A', 'B']), active: 0, props: { alignCenter: true } }),
      { attachTo: document.body },
    )
    await flushUi()
    expect(w.classes()).toContain('bz-steps--align-center')
    expect(w.findAll('li.bz-step')[0].classes()).toContain('bz-step--center')
  })

  it('space=70（数字，EP 语义 px）换算为 em 落到 --bz-comp-steps-space，零 px 字面值', async () => {
    const w = mount(
      stepsHost({ titles: ref(['A', 'B']), active: 0, props: { space: 70 } }),
      { attachTo: document.body },
    )
    await flushUi()
    const style = (w.element as HTMLElement).getAttribute('style') ?? ''
    expect(style).toContain('--bz-comp-steps-space')
    expect((w.element as HTMLElement).style.getPropertyValue('--bz-comp-steps-space')).toBe('4.375em')
    expect(style).not.toContain('px')
  })

  it('space="70px" 字符串同样换算 em；"2em" 原样透传；不传则不写变量', async () => {
    const px = mount(
      stepsHost({ titles: ref(['A']), active: 0, props: { space: '70px' } }),
      { attachTo: document.body },
    )
    await flushUi()
    expect((px.element as HTMLElement).style.getPropertyValue('--bz-comp-steps-space')).toBe('4.375em')

    const em = mount(
      stepsHost({ titles: ref(['A']), active: 0, props: { space: '2em' } }),
      { attachTo: document.body },
    )
    await flushUi()
    expect((em.element as HTMLElement).style.getPropertyValue('--bz-comp-steps-space')).toBe('2em')

    const plain = mount(stepsHost({ titles: ref(['A']), active: 0 }), { attachTo: document.body })
    await flushUi()
    expect(plain.element.getAttribute('style') ?? '').not.toContain('--bz-comp-steps-space')
  })

  it('末位步骤带 --last（隐藏连接轴），非末位不带', async () => {
    const w = mount(stepsHost({ titles: ref(['A', 'B', 'C']), active: 0 }), {
      attachTo: document.body,
    })
    await flushUi()
    const items = w.findAll('li.bz-step')
    expect(items[0].classes()).not.toContain('bz-step--last')
    expect(items[2].classes()).toContain('bz-step--last')
  })

  it('title/description 插槽优先于同名 prop，且保留默认内容', async () => {
    const Host = defineComponent({
      setup() {
        return () =>
          h(BzSteps, { active: 0 }, () => [
            h(BzStep, { title: 'prop标题', description: 'prop描述' }, {
              title: () => h('span', { class: 'custom-title' }, '插槽标题'),
              description: () => h('span', { class: 'custom-desc' }, '插槽描述'),
            }),
          ])
      },
    })
    const w = mount(Host, { attachTo: document.body })
    await flushUi()
    expect(w.find('.bz-step__title .custom-title').exists()).toBe(true)
    expect(w.find('.bz-step__title').text()).toBe('插槽标题')
    expect(w.find('.bz-step__description .custom-desc').text()).toBe('插槽描述')
  })

  it('description prop 为空且无插槽时不渲染描述节点', async () => {
    const w = mount(stepsHost({ titles: ref(['A']), active: 0 }), { attachTo: document.body })
    await flushUi()
    expect(w.find('.bz-step__description').exists()).toBe(false)
  })

  it('BzStep 独立使用（无父件）：显式 status 生效，默认 wait，不崩不报错', async () => {
    const w = mount(BzStep, { props: { title: '独立', status: 'success' } })
    expect(w.element.tagName).toBe('LI')
    expect(w.classes()).toContain('bz-step--success')
    const plain = mount(BzStep, { props: { title: '独立' } })
    expect(plain.classes()).toContain('bz-step--wait')
    expect(plain.attributes('aria-current')).toBeUndefined()
  })

  it('空步骤列表：ol 正常渲染', async () => {
    const Host = defineComponent({
      setup() {
        return () => h(BzSteps, { active: 0 }, () => [])
      },
    })
    const w = mount(Host, { attachTo: document.body })
    await flushUi()
    expect(w.findAll('li')).toHaveLength(0)
  })

  it('attrs 透传：调用点 class/style 原样合流到根节点', async () => {
    const Host = defineComponent({
      setup() {
        return () =>
          h(
            BzSteps,
            { active: 0, class: 'mb16', style: { margin: '1em' } },
            () => [h(BzStep, { title: 'A' })],
          )
      },
    })
    const w = mount(Host, { attachTo: document.body })
    await flushUi()
    expect(w.classes()).toContain('mb16')
    expect((w.element as HTMLElement).style.margin).toBe('1em')
  })
})
