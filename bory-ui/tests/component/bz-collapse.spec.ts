/**
 * BzCollapse / BzCollapseItem · 折叠面板行为契约（vitest + jsdom）
 * ---------------------------------------------------------------------------
 * 契约来源（见 BZ-COMP/collapse-menu.md 普查表）：
 *   EP 实测调用点 2 处（src/views/mes/esop/execution/components/StepExecutionPanel.vue:474、
 *   src/views/mes/esop/match/MatchResultPanel.vue:168），
 *   均为「不传 v-model + title 字符串 + 可选 name」，因此**非受控模式必须开箱可用**；
 *   v-model / accordion / disabled 属 BZ 契约补齐（任务书要求受控语义与互斥语义）。
 *
 * 覆盖：非受控开合、受控不回写、accordion 互斥、多选、disabled 屏蔽、
 *      无障碍（button / aria-expanded / aria-controls / role=region / aria-labelledby）、
 *      收起态移出 Tab 序（inert）、键盘不双触发、slot 保留、属性透传、密度诊断。
 */
import { describe, it, expect, afterEach, vi } from 'vitest'
import { mount, enableAutoUnmount, type VueWrapper } from '@vue/test-utils'
import { defineComponent, h, ref } from 'vue'
import BzCollapse from '../../src/components/Bz/BzCollapse/BzCollapse.vue'
import BzCollapseItem from '../../src/components/Bz/BzCollapseItem/BzCollapseItem.vue'
import { resetBzDiagnosticLog } from '../../src/design-system/runtime/diagnostics.ts'

enableAutoUnmount(afterEach)

/** BZ 无默认密度：默认挂在显式 [data-bz-density] 容器里，避免混入「未初始化」诊断噪声 */
let attached: HTMLElement[] = []
function mountHost(density = 'standard'): HTMLElement {
  const el = document.createElement('div')
  el.setAttribute('data-bz-density', density)
  document.body.appendChild(el)
  attached.push(el)
  return el
}

afterEach(() => {
  attached.forEach((el) => el.remove())
  attached = []
})

const twoItems = () => [
  h(BzCollapseItem, { name: 'a', title: '面板甲' }, { default: () => '内容甲' }),
  h(BzCollapseItem, { name: 'b', title: '面板乙' }, { default: () => '内容乙' }),
]

function mountCollapse(props: Record<string, unknown> = {}) {
  return mount(BzCollapse, { props, slots: { default: twoItems }, attachTo: mountHost() })
}

function headers(w: VueWrapper) {
  return w.findAll('button.bz-collapse-item__header')
}

function wraps(w: VueWrapper) {
  return w.findAll('.bz-collapse-item__wrap')
}

describe('BzCollapse · 非受控（EP 实测用法）', () => {
  it('不传 modelValue 时默认全部收起，收起面板带 inert 移出 Tab 序', () => {
    const w = mountCollapse()
    expect(headers(w)).toHaveLength(2)
    expect(headers(w)[0].attributes('aria-expanded')).toBe('false')
    wraps(w).forEach((el) => expect(el.attributes('inert')).toBeDefined())
  })

  it('点击标题展开对应面板，inert 被移除', async () => {
    const w = mountCollapse()
    await headers(w)[0].trigger('click')
    expect(headers(w)[0].attributes('aria-expanded')).toBe('true')
    expect(wraps(w)[0].attributes('inert')).toBeUndefined()
    expect(wraps(w)[1].attributes('inert')).toBeDefined()
  })

  it('多选模式下两项可同时展开，收起其一不影响另一', async () => {
    const w = mountCollapse()
    await headers(w)[0].trigger('click')
    await headers(w)[1].trigger('click')
    expect(headers(w)[0].attributes('aria-expanded')).toBe('true')
    expect(headers(w)[1].attributes('aria-expanded')).toBe('true')
    await headers(w)[0].trigger('click')
    expect(headers(w)[0].attributes('aria-expanded')).toBe('false')
    expect(headers(w)[1].attributes('aria-expanded')).toBe('true')
  })

  it('未传 name 的条目自动生成标识并可开合（实测 1/2 调用点未传 name）', async () => {
    const w = mount(BzCollapse, {
      slots: { default: () => [h(BzCollapseItem, { title: '无 name 面板' }, { default: () => 'X' })] },
      attachTo: mountHost(),
    })
    const btn = w.find('button.bz-collapse-item__header')
    const panelId = btn.attributes('aria-controls')
    expect(panelId).toBeTruthy()
    expect(w.find(`#${panelId}`).exists()).toBe(true)
    await btn.trigger('click')
    expect(btn.attributes('aria-expanded')).toBe('true')
  })

  it('开合同时抛出 change 与 update:modelValue（与 EP @change 对齐）', async () => {
    const w = mountCollapse()
    await headers(w)[0].trigger('click')
    expect(w.emitted('change')?.at(-1)).toEqual([['a']])
    expect(w.emitted('update:modelValue')?.at(-1)).toEqual([['a']])
  })
})

describe('BzCollapse · 受控（v-model）', () => {
  it('modelValue 为空数组时点击只抛事件，自身不偷偷展开', async () => {
    const w = mountCollapse({ modelValue: [] })
    await headers(w)[0].trigger('click')
    expect(headers(w)[0].attributes('aria-expanded')).toBe('false')
    expect(wraps(w)[0].attributes('inert')).toBeDefined()
    expect(w.emitted('update:modelValue')?.at(-1)).toEqual([['a']])
  })

  it('modelValue 传数组时按数组内容展开', () => {
    const w = mountCollapse({ modelValue: ['b'] })
    expect(headers(w)[0].attributes('aria-expanded')).toBe('false')
    expect(headers(w)[1].attributes('aria-expanded')).toBe('true')
  })

  it('父组件回写后展开态跟随；再点收起时数组同步移除该项', async () => {
    const active = ref<(string | number)[]>([])
    const Host = defineComponent({
      setup: () => () =>
        h(
          BzCollapse,
          {
            modelValue: active.value,
            'onUpdate:modelValue': (v: (string | number)[] | string | number | null) => {
              active.value = Array.isArray(v) ? v : v == null ? [] : [v]
            },
          },
          { default: twoItems },
        ),
    })
    const w = mount(Host, { attachTo: mountHost() })
    await w.findAll('button.bz-collapse-item__header')[0].trigger('click')
    expect(active.value).toEqual(['a'])
    expect(w.findAll('button.bz-collapse-item__header')[0].attributes('aria-expanded')).toBe('true')
    await w.findAll('button.bz-collapse-item__header')[1].trigger('click')
    expect(active.value).toEqual(['a', 'b'])
    await w.findAll('button.bz-collapse-item__header')[0].trigger('click')
    expect(active.value).toEqual(['b'])
  })

  it('modelValue=null 属于受控空值（点击不展开）', async () => {
    const w = mountCollapse({ modelValue: null })
    expect(headers(w)[0].attributes('aria-expanded')).toBe('false')
    await headers(w)[0].trigger('click')
    expect(headers(w)[0].attributes('aria-expanded')).toBe('false')
  })

  it('非 accordion 传标量也可用（归一为单元素数组，不报错）', () => {
    const w = mountCollapse({ modelValue: 'b' })
    expect(headers(w)[1].attributes('aria-expanded')).toBe('true')
  })
})

describe('BzCollapse · accordion 互斥语义', () => {
  it('accordion 非受控：开乙时甲自动收起，抛出标量而非数组', async () => {
    const w = mountCollapse({ accordion: true })
    await headers(w)[0].trigger('click')
    expect(w.emitted('update:modelValue')?.at(-1)).toEqual(['a'])
    await headers(w)[1].trigger('click')
    expect(headers(w)[0].attributes('aria-expanded')).toBe('false')
    expect(headers(w)[1].attributes('aria-expanded')).toBe('true')
    expect(w.emitted('update:modelValue')?.at(-1)).toEqual(['b'])
  })

  it('accordion 下再点已展开项 → 收起并抛出 null', async () => {
    const w = mountCollapse({ accordion: true, modelValue: 'a' })
    await headers(w)[0].trigger('click')
    expect(w.emitted('update:modelValue')?.at(-1)).toEqual([null])
  })

  it('accordion 受控传多项：只认第一项并抛 DEV 诊断，不静默多项展开', () => {
    resetBzDiagnosticLog()
    const spy = vi.spyOn(console, 'error').mockImplementation(() => {})
    const w = mountCollapse({ accordion: true, modelValue: ['a', 'b'] })
    expect(headers(w)[0].attributes('aria-expanded')).toBe('true')
    expect(headers(w)[1].attributes('aria-expanded')).toBe('false')
    expect(spy).toHaveBeenCalled()
    spy.mockRestore()
  })

  it('多选模式传多项是合法的（与 accordion 互斥）', () => {
    const w = mountCollapse({ modelValue: ['a', 'b'] })
    expect(headers(w)[0].attributes('aria-expanded')).toBe('true')
    expect(headers(w)[1].attributes('aria-expanded')).toBe('true')
  })
})

describe('BzCollapseItem · 无障碍结构', () => {
  it('标题是原生 button[type=button]，可 Tab 聚焦', () => {
    const w = mountCollapse()
    const btn = headers(w)[0]
    expect(btn.element.tagName).toBe('BUTTON')
    expect(btn.attributes('type')).toBe('button')
    btn.element.focus()
    expect(document.activeElement).toBe(btn.element)
  })

  it('aria-controls 指向面板 id；面板 role=region 且 aria-labelledby 指回按钮', () => {
    const w = mountCollapse()
    const btn = headers(w)[0]
    const panelId = btn.attributes('aria-controls')!
    const btnId = btn.attributes('id')!
    const panel = w.find(`#${panelId}`)
    expect(panel.exists()).toBe(true)
    expect(panel.attributes('role')).toBe('region')
    expect(panel.attributes('aria-labelledby')).toBe(btnId)
  })

  it('不自绑 keydown：Enter / Space 单独派发不会双触发', async () => {
    const w = mountCollapse()
    const btn = headers(w)[0]
    await btn.trigger('keydown', { key: 'Enter' })
    expect(btn.attributes('aria-expanded')).toBe('false')
    await btn.trigger('keydown', { key: ' ' })
    expect(btn.attributes('aria-expanded')).toBe('false')
    // 原生激活路径（浏览器把 Enter/Space 翻译成 click）生效
    await btn.trigger('click')
    expect(btn.attributes('aria-expanded')).toBe('true')
  })

  it('disabled：原生 disabled + aria-disabled，点击不展开也不抛事件', async () => {
    const w = mount(BzCollapse, {
      slots: {
        default: () => [h(BzCollapseItem, { name: 'a', title: '禁用面板', disabled: true }, { default: () => 'A' })],
      },
      attachTo: mountHost(),
    })
    const btn = w.find('button.bz-collapse-item__header')
    expect(btn.attributes('disabled')).toBeDefined()
    expect(btn.attributes('aria-disabled')).toBe('true')
    expect(btn.attributes('aria-expanded')).toBe('false')
    await btn.trigger('click')
    expect(btn.attributes('aria-expanded')).toBe('false')
    expect(w.emitted('change')).toBeUndefined()
    expect(w.find('.bz-collapse-item--disabled').exists()).toBe(true)
  })

  it('disabled 的条目即使在 modelValue 里也不展开', () => {
    const w = mount(BzCollapse, {
      props: { modelValue: ['a'] },
      slots: {
        default: () => [h(BzCollapseItem, { name: 'a', title: '禁用面板', disabled: true }, { default: () => 'A' })],
      },
      attachTo: mountHost(),
    })
    expect(w.find('button.bz-collapse-item__header').attributes('aria-expanded')).toBe('false')
  })

  it('收起态的默认内容仍在 DOM 中（不销毁），仅靠 inert 移出 Tab 序', () => {
    const w = mountCollapse()
    expect(w.text()).toContain('内容甲')
    expect(wraps(w)[0].attributes('inert')).toBeDefined()
  })
})

describe('BzCollapseItem · 插槽与属性透传', () => {
  it('#title 插槽优先于 title prop', () => {
    const w = mount(BzCollapse, {
      slots: {
        default: () => [
          h(BzCollapseItem, { name: 'a', title: 'prop 标题' }, { default: () => 'A', title: () => '插槽标题' }),
        ],
      },
      attachTo: mountHost(),
    })
    expect(w.find('.bz-collapse-item__title').text()).toBe('插槽标题')
  })

  it('title prop 作为兜底渲染', () => {
    const w = mountCollapse()
    expect(w.findAll('.bz-collapse-item__title').map((n) => n.text())).toEqual(['面板甲', '面板乙'])
  })

  it('箭头为装饰（aria-hidden）', () => {
    const w = mountCollapse()
    expect(w.find('.bz-collapse-item__arrow').attributes('aria-hidden')).toBe('true')
  })

  it('展开条目加 bz-collapse-item--open', async () => {
    const w = mountCollapse()
    expect(w.find('.bz-collapse').exists()).toBe(true)
    expect(w.findAll('.bz-collapse-item')).toHaveLength(2)
    await headers(w)[1].trigger('click')
    const items = w.findAll('.bz-collapse-item')
    expect(items[0].classes()).not.toContain('bz-collapse-item--open')
    expect(items[1].classes()).toContain('bz-collapse-item--open')
  })

  it('class 透传到根节点（inheritAttrs: false + v-bind）', () => {
    const w = mount(BzCollapse, {
      props: { class: 'my-collapse' },
      slots: { default: twoItems },
      attachTo: mountHost(),
    })
    expect(w.find('.bz-collapse').classes()).toContain('my-collapse')
  })
})

describe('BzCollapse · 挂载诊断（BZ-R02）', () => {
  it('无密度上下文时响亮上报，不静默塌陷', () => {
    resetBzDiagnosticLog()
    const spy = vi.spyOn(console, 'error').mockImplementation(() => {})
    mount(BzCollapse, {
      slots: { default: () => [h(BzCollapseItem, { name: 'a', title: '甲' }, { default: () => 'A' })] },
    })
    expect(spy).toHaveBeenCalled()
    spy.mockRestore()
  })

  it('局部 [data-bz-density] 容器内不误报', () => {
    resetBzDiagnosticLog()
    const spy = vi.spyOn(console, 'error').mockImplementation(() => {})
    mountCollapse()
    expect(spy).not.toHaveBeenCalled()
    spy.mockRestore()
  })
})
