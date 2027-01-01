/**
 * BzTabs / BzTabPane 行为契约（BZ-COMP/tabs）
 * ---------------------------------------------------------------
 * 覆盖：受控切换与事件 / lazy 首切才挂载 / 激活后保留 DOM（keep-alive 语义）/
 *       closable 与关闭后激活相邻项 / 方向键与 Home-End / roving tabindex /
 *       aria 关联（tab ↔ tabpanel 双向 id）/ 禁用项跳过 / card、border-card 形态 /
 *       动态 label / 非受控兜底。
 */
import { describe, it, expect, beforeEach, afterEach } from 'vitest'
import { defineComponent, h, nextTick } from 'vue'
import { mount, enableAutoUnmount, type VueWrapper } from '@vue/test-utils'
import BzTabs from '../../src/components/Bz/BzTabs/BzTabs.vue'
import BzTabPane from '../../src/components/Bz/BzTabPane/BzTabPane.vue'
import { initBzTestAppearance } from './bz-helpers'

enableAutoUnmount(afterEach)

interface PaneSpec {
  name: string
  label?: string
  lazy?: boolean
  disabled?: boolean
  closable?: boolean
}

interface MountOptions {
  panes?: PaneSpec[]
  active?: string
  /** 非受控模式：不透传 modelValue */
  uncontrolled?: boolean
  closable?: boolean
  variant?: 'line' | 'card' | 'border-card'
  stretch?: boolean
}

function mountTabs(options: MountOptions = {}) {
  const panes = options.panes ?? [
    { name: 'a', label: '基本信息' },
    { name: 'b', label: '明细' },
    { name: 'c', label: '附件' },
  ]
  const events: Array<[string, unknown]> = []
  const Host = defineComponent({
    data() {
      return {
        active: (options.active ?? panes[0]?.name) as string | undefined,
        panes: panes.map((p) => ({ ...p })),
      }
    },
    render() {
      return h(
        BzTabs,
        {
          ...(options.uncontrolled ? {} : { modelValue: this.active }),
          'onUpdate:modelValue': (v: string | number) => {
            events.push(['update:modelValue', v])
            this.active = String(v)
          },
          onTabChange: (v: string | number) => events.push(['tabChange', v]),
          onTabRemove: (v: string | number) => events.push(['tabRemove', v]),
          closable: options.closable,
          variant: options.variant,
          stretch: options.stretch,
        },
        {
          default: () =>
            this.panes.map((p: PaneSpec) =>
              h(BzTabPane, { key: p.name, name: p.name, label: p.label, lazy: p.lazy, disabled: p.disabled, closable: p.closable },
                { default: () => h('span', { class: 'probe' }, `content-${p.name}`) }),
            ),
        },
      )
    },
  })
  const wrapper = mount(Host, { attachTo: document.body })
  return {
    wrapper: wrapper as unknown as VueWrapper,
    events,
    tabs: () => wrapper.findAll('[role="tab"]'),
    panes: () => wrapper.findAll('[role="tabpanel"]'),
  }
}

beforeEach(() => {
  initBzTestAppearance()
})

afterEach(() => {
  document.body.innerHTML = ''
})

describe('BzTabs · 受控与事件', () => {
  it('渲染 tablist：每个已注册 pane 一个 role=tab 按钮，激活项 aria-selected=true', async () => {
    const { tabs } = mountTabs()
    await nextTick()
    expect(tabs()).toHaveLength(3)
    expect(tabs().at(0)?.attributes('aria-selected')).toBe('true')
    expect(tabs().at(1)?.attributes('aria-selected')).toBe('false')
    expect(tabs().at(0)?.text()).toBe('基本信息')
  })

  it('点击未激活 tab：emit update:modelValue 与 tabChange，受控后 aria-selected 迁移', async () => {
    const { tabs, events } = mountTabs()
    await nextTick()
    await tabs().at(1)?.trigger('click')
    expect(events).toEqual([
      ['update:modelValue', 'b'],
      ['tabChange', 'b'],
    ])
    expect(tabs().at(1)?.attributes('aria-selected')).toBe('true')
    expect(tabs().at(0)?.attributes('aria-selected')).toBe('false')
  })

  it('点击当前激活 tab 不重复发事件', async () => {
    const { tabs, events } = mountTabs()
    await tabs().at(0)?.trigger('click')
    expect(events).toEqual([])
  })

  it('外部受控改值：激活项与面板可见性随 modelValue 迁移', async () => {
    const { wrapper, tabs } = mountTabs()
    ;(wrapper.vm as unknown as { active: string }).active = 'c'
    await nextTick()
    expect(tabs().at(2)?.attributes('aria-selected')).toBe('true')
    const panel = document.querySelector('[role="tabpanel"][aria-labelledby]:not([style*="display: none"])')
    expect(panel?.textContent).toContain('content-c')
  })

  it('非受控（未绑定 modelValue）：默认激活首个 pane，点击可切换', async () => {
    const { tabs } = mountTabs({ uncontrolled: true })
    await nextTick()
    expect(tabs().at(0)?.attributes('aria-selected')).toBe('true')
    await tabs().at(2)?.trigger('click')
    expect(tabs().at(2)?.attributes('aria-selected')).toBe('true')
  })

  it('modelValue 指向未注册名称时回落首个可用 pane，不抛错', async () => {
    const { tabs } = mountTabs({ active: 'zzz' })
    await nextTick()
    expect(tabs().at(0)?.attributes('aria-selected')).toBe('true')
  })
})

describe('BzTabs · lazy 与 keep-alive 语义', () => {
  it('lazy pane 首切前不渲染 DOM；非 lazy pane 始终在 DOM（未激活为隐藏）', async () => {
    const { wrapper, panes } = mountTabs({
      panes: [
        { name: 'a', label: 'A' },
        { name: 'b', label: 'B', lazy: true },
        { name: 'c', label: 'C' },
      ],
    })
    await nextTick()
    // a、c 已渲染（EP 默认口径），lazy 的 b 未渲染
    expect(panes()).toHaveLength(2)
    expect(document.body.textContent).toContain('content-a')
    expect(document.body.textContent).not.toContain('content-b')
    expect(wrapper.text()).toContain('B')
  })

  it('首次切到 lazy pane 才挂载内容', async () => {
    const { tabs, panes } = mountTabs({
      panes: [
        { name: 'a', label: 'A' },
        { name: 'b', label: 'B', lazy: true },
      ],
    })
    await nextTick()
    expect(panes()).toHaveLength(1)
    await tabs().at(1)?.trigger('click')
    expect(panes()).toHaveLength(2)
    expect(document.body.textContent).toContain('content-b')
  })

  it('激活后再离开：DOM 保留（keep-alive 语义），仅隐藏', async () => {
    const { tabs, wrapper } = mountTabs({
      panes: [
        { name: 'a', label: 'A' },
        { name: 'b', label: 'B', lazy: true },
      ],
    })
    await nextTick()
    await tabs().at(1)?.trigger('click')
    const panelEl = Array.from(document.querySelectorAll('[role="tabpanel"]')).find((el) =>
      el.textContent?.includes('content-b'),
    ) as HTMLElement | undefined
    expect(panelEl).toBeTruthy()
    await tabs().at(0)?.trigger('click')
    const stillThere = Array.from(document.querySelectorAll('[role="tabpanel"]')).find((el) =>
      el.textContent?.includes('content-b'),
    ) as HTMLElement | undefined
    expect(stillThere).toBeTruthy()
    expect(stillThere).toBe(panelEl) // 同一 DOM 节点，未重建
    expect(stillThere?.style.display).toBe('none')
    expect(wrapper).toBeTruthy()
  })
})

describe('BzTabs · closable 与关闭后激活相邻项', () => {
  it('closable：每个 tab 出现关闭按钮，点击 emit tabRemove', async () => {
    const { wrapper, events } = mountTabs({ closable: true })
    await nextTick()
    const closes = wrapper.findAll('.bz-tabs__close')
    expect(closes).toHaveLength(3)
    await closes.at(1)?.trigger('click')
    expect(events.filter((e) => e[0] === 'tabRemove')).toEqual([['tabRemove', 'b']])
  })

  it('关闭激活项后（pane 随列表移除）激活相邻项：优先后一个', async () => {
    const { wrapper, events } = mountTabs({ closable: true, active: 'b' })
    await nextTick()
    await wrapper.findAll('.bz-tabs__close').at(1)?.trigger('click')
    // 模拟业务侧 v-for 移除（父端 splice 数据）
    ;(wrapper.vm as unknown as { panes: PaneSpec[] }).panes.splice(1, 1)
    await nextTick()
    expect(events).toContainEqual(['update:modelValue', 'c'])
    expect(events).toContainEqual(['tabChange', 'c'])
    const tabs = wrapper.findAll('[role="tab"]')
    expect(tabs).toHaveLength(2)
    expect(tabs.at(1)?.attributes('aria-selected')).toBe('true')
  })

  it('关闭最后一个且其为激活项：回退到前一个', async () => {
    const { wrapper } = mountTabs({ closable: true, active: 'c' })
    await nextTick()
    await wrapper.findAll('.bz-tabs__close').at(2)?.trigger('click')
    ;(wrapper.vm as unknown as { panes: PaneSpec[] }).panes.splice(2, 1)
    await nextTick()
    const tabs = wrapper.findAll('[role="tab"]')
    expect(tabs.at(1)?.attributes('aria-selected')).toBe('true')
  })

  it('pane 自身 closable=true 也出关闭按钮（tabs 未开 closable）', async () => {
    const { wrapper } = mountTabs({
      panes: [
        { name: 'a', label: 'A', closable: true },
        { name: 'b', label: 'B' },
      ],
    })
    await nextTick()
    expect(wrapper.findAll('.bz-tabs__close')).toHaveLength(1)
  })
})

describe('BzTabs · 键盘交互', () => {
  it('ArrowRight / ArrowLeft 切换并聚焦（循环）', async () => {
    const { tabs } = mountTabs()
    await nextTick()
    await tabs().at(0)?.trigger('keydown', { key: 'ArrowRight' })
    expect(tabs().at(1)?.attributes('aria-selected')).toBe('true')
    expect(document.activeElement).toBe(tabs().at(1)?.element)
    await tabs().at(1)?.trigger('keydown', { key: 'ArrowLeft' })
    expect(tabs().at(0)?.attributes('aria-selected')).toBe('true')
    // 循环：激活项在首位时 ArrowLeft → 末位
    await tabs().at(0)?.trigger('keydown', { key: 'ArrowLeft' })
    expect(tabs().at(2)?.attributes('aria-selected')).toBe('true')
  })

  it('ArrowUp / ArrowDown 同样切换（EP 兼容）', async () => {
    const { tabs } = mountTabs()
    await nextTick()
    await tabs().at(0)?.trigger('keydown', { key: 'ArrowDown' })
    expect(tabs().at(1)?.attributes('aria-selected')).toBe('true')
    await tabs().at(1)?.trigger('keydown', { key: 'ArrowUp' })
    expect(tabs().at(0)?.attributes('aria-selected')).toBe('true')
  })

  it('Home / End 跳首尾', async () => {
    const { tabs } = mountTabs()
    await nextTick()
    await tabs().at(0)?.trigger('keydown', { key: 'End' })
    expect(tabs().at(2)?.attributes('aria-selected')).toBe('true')
    await tabs().at(2)?.trigger('keydown', { key: 'Home' })
    expect(tabs().at(0)?.attributes('aria-selected')).toBe('true')
  })

  it('方向键跳过禁用项；禁用项不可交互、不进 Tab 序', async () => {
    const { tabs, events } = mountTabs({
      panes: [
        { name: 'a', label: 'A' },
        { name: 'b', label: 'B', disabled: true },
        { name: 'c', label: 'C' },
      ],
    })
    await nextTick()
    expect(tabs().at(1)?.attributes('aria-disabled')).toBe('true')
    expect(tabs().at(1)?.attributes('tabindex')).toBe('-1')
    await tabs().at(1)?.trigger('click')
    expect(events).toEqual([])
    await tabs().at(0)?.trigger('keydown', { key: 'ArrowRight' })
    expect(tabs().at(2)?.attributes('aria-selected')).toBe('true')
  })

  it('roving tabindex：仅激活项 tabindex=0，其余 -1，且随切换迁移', async () => {
    const { tabs } = mountTabs()
    await nextTick()
    expect(tabs().at(0)?.attributes('tabindex')).toBe('0')
    expect(tabs().at(1)?.attributes('tabindex')).toBe('-1')
    expect(tabs().at(2)?.attributes('tabindex')).toBe('-1')
    await tabs().at(1)?.trigger('click')
    expect(tabs().at(0)?.attributes('tabindex')).toBe('-1')
    expect(tabs().at(1)?.attributes('tabindex')).toBe('0')
  })
})

describe('BzTabs · ARIA 关联', () => {
  it('tab 与 tabpanel 双向 id 对应：aria-controls ↔ aria-labelledby', async () => {
    const { wrapper, tabs } = mountTabs()
    await nextTick()
    const header = wrapper.find('[role="tablist"]')
    expect(header.exists()).toBe(true)
    for (const tab of tabs()) {
      const controls = tab.attributes('aria-controls')
      expect(controls).toBeTruthy()
      const panel = document.getElementById(controls as string)
      expect(panel).toBeTruthy()
      expect(panel?.getAttribute('role')).toBe('tabpanel')
      expect(panel?.getAttribute('aria-labelledby')).toBe(tab.attributes('id'))
    }
    expect(wrapper.html()).toBeTruthy()
  })
})

describe('BzTabs · 形态与细节', () => {
  it('variant=card / border-card 产出对应根类；默认 line 无变体类', async () => {
    const card = mountTabs({ variant: 'card' })
    expect(card.wrapper.find('.bz-tabs--card').exists()).toBe(true)
    const border = mountTabs({ variant: 'border-card' })
    expect(border.wrapper.find('.bz-tabs--border-card').exists()).toBe(true)
    const plain = mountTabs()
    expect(plain.wrapper.find('.bz-tabs').classes()).not.toContain('bz-tabs--card')
    expect(plain.wrapper.find('.bz-tabs').classes()).not.toContain('bz-tabs--border-card')
  })

  it('stretch 产出根类', async () => {
    const { wrapper } = mountTabs({ stretch: true })
    expect(wrapper.find('.bz-tabs--stretch').exists()).toBe(true)
  })

  it('label 动态变更跟随（受控 :label）', async () => {
    const { wrapper, tabs } = mountTabs()
    ;(wrapper.vm as unknown as { panes: PaneSpec[] }).panes[0].label = '改名了'
    await nextTick()
    expect(tabs().at(0)?.text()).toBe('改名了')
  })

  it('pane 以 v-if 移除后，tab 按钮同步消失；未激活项移除不影响激活', async () => {
    const { wrapper, tabs } = mountTabs({ active: 'a' })
    ;(wrapper.vm as unknown as { panes: PaneSpec[] }).panes.splice(2, 1)
    await nextTick()
    expect(tabs()).toHaveLength(2)
    expect(tabs().at(0)?.attributes('aria-selected')).toBe('true')
  })

  it('调用方 class 透传到根（inheritAttrs 转发）', () => {
    const Host = defineComponent({
      render: () => h(BzTabs, { class: 'crm-tabs', modelValue: 'a' }, { default: () => [] }),
    })
    const wrapper = mount(Host, { attachTo: document.body })
    expect(wrapper.find('.bz-tabs').classes()).toContain('crm-tabs')
  })
})
