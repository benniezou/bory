/**
 * T-15 / T-18 薄壳 · 行为契约（vitest + jsdom）
 * 覆盖：Popover 开合与关闭条件、受控/非受控、TreeSelect 层级渲染与单选/多选/清空/键盘。
 */
import { describe, it, expect, afterEach } from 'vitest'
import { mount, enableAutoUnmount, TeleportStub } from '@vue/test-utils'
import BzPopover from '../../src/components/Bz/BzPopover/BzPopover.vue'
import BzTreeSelect from '../../src/components/Bz/BzTreeSelect/BzTreeSelect.vue'

enableAutoUnmount(afterEach)

/**
 * 桩必须用 TeleportStub，不能用 `teleport: true`：后者是 VTU 的通用占位桩，父组件每次
 * 重渲染都会把槽内子组件卸载重挂（VTU 对 TeleportStub 的注释明确指出了这一差异），
 * 「打开面板 → 焦点交给树」这类断言就会被无关的重挂抹成假红。
 * TeleportStub 同样原地渲染（查询仍走 wrapper.find），但保留子组件实例与 DOM 节点身份。
 */
const teleportStub = { Teleport: TeleportStub }

describe('BzPopover · T-15 开合与关闭条件', () => {
  it('默认关闭；点击触发元素打开，aria-expanded 同步', async () => {
    const wrapper = mount(BzPopover, {
      slots: { reference: '<button type="button">更多</button>', default: '<p class="probe">内容</p>' },
      global: { stubs: teleportStub },
    })
    const trigger = wrapper.find('.bz-popover__trigger')
    expect(trigger.attributes('aria-expanded')).toBe('false')
    expect(wrapper.find('.bz-popover__panel').exists()).toBe(false)

    await trigger.trigger('click')
    expect(trigger.attributes('aria-expanded')).toBe('true')
    expect(wrapper.find('.bz-popover__panel').attributes('role')).toBe('dialog')
    expect(wrapper.find('.probe').exists()).toBe(true)
    expect(wrapper.emitted('update:modelValue')!.at(-1)).toEqual([true])
  })

  it('再次点击关闭；Esc 关闭', async () => {
    const wrapper = mount(BzPopover, {
      slots: { reference: '<button type="button">x</button>' },
      global: { stubs: teleportStub },
    })
    const trigger = wrapper.find('.bz-popover__trigger')
    await trigger.trigger('click')
    await trigger.trigger('click')
    expect(wrapper.find('.bz-popover__panel').exists()).toBe(false)

    await trigger.trigger('click')
    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }))
    await wrapper.vm.$nextTick()
    expect(wrapper.find('.bz-popover__panel').exists()).toBe(false)
  })

  it('点击外部关闭，点击内部不关闭', async () => {
    const wrapper = mount(BzPopover, {
      slots: { reference: '<button type="button">x</button>', default: '<p class="probe">内</p>' },
      global: { stubs: teleportStub },
    })
    const trigger = wrapper.find('.bz-popover__trigger')
    await trigger.trigger('click')

    const inside = wrapper.find('.probe').element as HTMLElement
    inside.dispatchEvent(new Event('pointerdown', { bubbles: true }))
    await wrapper.vm.$nextTick()
    expect(wrapper.find('.bz-popover__panel').exists()).toBe(true)

    document.body.dispatchEvent(new Event('pointerdown', { bubbles: true }))
    await wrapper.vm.$nextTick()
    expect(wrapper.find('.bz-popover__panel').exists()).toBe(false)
  })

  it('受控模式：只发事件，不自行开合', async () => {
    const wrapper = mount(BzPopover, {
      props: { modelValue: false },
      slots: { reference: '<button type="button">x</button>' },
      global: { stubs: teleportStub },
    })
    await wrapper.find('.bz-popover__trigger').trigger('click')
    expect(wrapper.emitted('update:modelValue')!.at(-1)).toEqual([true])
    expect(wrapper.find('.bz-popover__panel').exists()).toBe(false)

    await wrapper.setProps({ modelValue: true })
    expect(wrapper.find('.bz-popover__panel').exists()).toBe(true)
  })

  it('disabled 时不打开', async () => {
    const wrapper = mount(BzPopover, {
      props: { disabled: true },
      slots: { reference: '<button type="button">x</button>' },
      global: { stubs: teleportStub },
    })
    await wrapper.find('.bz-popover__trigger').trigger('click')
    expect(wrapper.find('.bz-popover__panel').exists()).toBe(false)
    expect(wrapper.emitted('update:modelValue')).toBeUndefined()
  })

  it('hover 触发：mouseenter 打开、mouseleave 关闭', async () => {
    const wrapper = mount(BzPopover, {
      props: { trigger: 'hover' },
      slots: { reference: '<button type="button">x</button>', default: '<p class="probe">内</p>' },
      global: { stubs: teleportStub },
    })
    const trigger = wrapper.find('.bz-popover__trigger')
    await trigger.trigger('mouseenter')
    expect(wrapper.find('.bz-popover__panel').exists()).toBe(true)
    await trigger.trigger('mouseleave')
    expect(wrapper.find('.bz-popover__panel').exists()).toBe(false)
  })

  it('focus 触发：focusin 打开；blur 进入面板内不关闭', async () => {
    const wrapper = mount(BzPopover, {
      props: { trigger: 'focus' },
      slots: { reference: '<button type="button">x</button>', default: '<p class="probe">内</p>' },
      global: { stubs: teleportStub },
    })
    const trigger = wrapper.find('.bz-popover__trigger')
    await trigger.trigger('focusin')
    expect(wrapper.find('.bz-popover__panel').exists()).toBe(true)
    const panel = wrapper.find('.bz-popover__panel').element
    await trigger.trigger('focusout', { relatedTarget: panel })
    expect(wrapper.find('.bz-popover__panel').exists()).toBe(true)
  })

  it('click 触发下 Enter 打开、Esc 关闭', async () => {
    const wrapper = mount(BzPopover, {
      slots: { reference: '<button type="button">x</button>' },
      global: { stubs: teleportStub },
    })
    const trigger = wrapper.find('.bz-popover__trigger')
    await trigger.trigger('keydown', { key: 'Enter' })
    expect(wrapper.find('.bz-popover__panel').exists()).toBe(true)
    await trigger.trigger('keydown', { key: 'Escape' })
    expect(wrapper.find('.bz-popover__panel').exists()).toBe(false)
  })
})

describe('BzTreeSelect · T-18 层级渲染与取值（壳 + BzTree 面板）', () => {
  const data = [
    {
      value: 'east',
      label: '华东',
      children: [
        { value: 'sh', label: '上海' },
        { value: 'sz', label: '苏州', disabled: true },
      ],
    },
    { value: 'north', label: '华北' },
  ]

  /** 一律挂到 document.body：jsdom 的 checkbox 激活行为（切 checkedness 并派发 input/change）只在文档内生效 */
  const mountShell = (props: Record<string, unknown> = {}) =>
    mount(BzTreeSelect, {
      props: { modelValue: null, data, ...props },
      global: { stubs: teleportStub },
      attachTo: document.body,
    })
  type Shell = ReturnType<typeof mountShell>

  const openPanel = async (wrapper: Shell) => {
    await wrapper.find('.bz-tree-select__trigger').trigger('click')
  }
  const rowOf = (wrapper: Shell, key: string | number) => {
    const el = wrapper.element.querySelector(`[data-bz-tree-key="${String(key)}"]`)
    if (!el) throw new Error(`treeitem ${String(key)} 未渲染`)
    return el as HTMLElement
  }
  const checkboxOf = (wrapper: Shell, key: string | number) => {
    const input = rowOf(wrapper, key).querySelector('input[type="checkbox"]')
    if (!input) throw new Error(`节点 ${String(key)} 无复选框`)
    return input as HTMLInputElement
  }
  /** 箭头展开：面板由 BzTree 懒渲染，子孙只有在展开后才进入 DOM */
  const expand = async (wrapper: Shell, key: string | number) => {
    await (rowOf(wrapper, key).querySelector('.bz-tree__toggle') as HTMLElement).click()
    await wrapper.vm.$nextTick()
  }

  it('空值时显示 placeholder；面板容器不自封 role=tree，层级树角色归 BzTree', async () => {
    const wrapper = mountShell({ placeholder: '请选择区域' })
    expect(wrapper.find('.bz-tree-select__placeholder').text()).toBe('请选择区域')

    await openPanel(wrapper)
    expect(wrapper.find('.bz-tree-select__panel').attributes('role')).toBeUndefined()
    expect(wrapper.find('.bz-tree').attributes('role')).toBe('tree')
    // 折叠态只渲染顶层（EP 懒渲染口径），逐层展开后才出现二级
    const collapsed = wrapper.findAll('[role="treeitem"]')
    expect(collapsed.map((i) => i.text())).toEqual(['华东', '华北'])
    expect(collapsed.map((i) => i.attributes('aria-level'))).toEqual(['1', '1'])

    await expand(wrapper, 'east')
    const items = wrapper.findAll('[role="treeitem"]')
    expect(items).toHaveLength(4)
    expect(items.map((i) => i.attributes('aria-level'))).toEqual(['1', '2', '2', '1'])
  })

  it('单选：点击叶子选中并关闭面板，回显 label', async () => {
    const wrapper = mountShell()
    await openPanel(wrapper)
    await expand(wrapper, 'east')
    await rowOf(wrapper, 'sh').click()
    await wrapper.vm.$nextTick()
    expect(wrapper.emitted('update:modelValue')!.at(-1)).toEqual(['sh'])
    expect(wrapper.emitted('change')!.at(-1)).toEqual(['sh'])
    expect(wrapper.find('.bz-tree-select__panel').exists()).toBe(false)

    await wrapper.setProps({ modelValue: 'sh' })
    expect(wrapper.find('.bz-tree-select__value').text()).toBe('上海')
  })

  it('单选：点击父节点行只展开，不入值', async () => {
    const wrapper = mountShell()
    await openPanel(wrapper)
    await rowOf(wrapper, 'east').click()
    expect(wrapper.emitted('update:modelValue')).toBeUndefined()
    expect(wrapper.element.querySelector('[data-bz-tree-key="sh"]')).not.toBeNull()
  })

  it('多选：复选框受控回显 + 取消/追加', async () => {
    const wrapper = mountShell({ modelValue: ['sh'], multiple: true })
    await openPanel(wrapper)
    // 「华东」是已选值的父链，打开面板时自动展开，无需再手动点开
    // 受控同步：modelValue 里的键在打开面板时即反映到复选框
    expect(checkboxOf(wrapper, 'sh').checked).toBe(true)

    // 「上海」已选 → 取消
    checkboxOf(wrapper, 'sh').click()
    await wrapper.vm.$nextTick()
    expect(wrapper.emitted('update:modelValue')!.at(-1)).toEqual([[]])

    await wrapper.setProps({ modelValue: [] })
    // 「华北」是顶层叶子 → 追加
    checkboxOf(wrapper, 'north').click()
    await wrapper.vm.$nextTick()
    expect(wrapper.emitted('update:modelValue')!.at(-1)).toEqual([['north']])
  })

  it('禁用节点不可选；disabled 组件不可展开', async () => {
    const wrapper = mountShell()
    await openPanel(wrapper)
    await expand(wrapper, 'east')
    await rowOf(wrapper, 'sz').click()
    expect(wrapper.emitted('update:modelValue')).toBeUndefined()

    const disabled = mountShell({ disabled: true })
    await openPanel(disabled)
    expect(disabled.find('.bz-tree-select__panel').exists()).toBe(false)
  })

  it('clearable：清空按钮发 null（单选）/ []（多选）', async () => {
    const single = mountShell({ modelValue: 'sh', clearable: true })
    await single.find('.bz-tree-select__clear').trigger('click')
    expect(single.emitted('update:modelValue')!.at(-1)).toEqual([null])

    const multiple = mountShell({ modelValue: ['sh'], clearable: true, multiple: true })
    await multiple.find('.bz-tree-select__clear').trigger('click')
    expect(multiple.emitted('update:modelValue')!.at(-1)).toEqual([[]])
  })

  it('键盘：ArrowDown 打开面板并把焦点交给树，方向键移动游标，Enter 取当前行', async () => {
    const wrapper = mountShell({})
    const trigger = wrapper.find('.bz-tree-select__trigger')
    await trigger.trigger('keydown', { key: 'ArrowDown' })
    expect(wrapper.find('.bz-tree-select__panel').exists()).toBe(true)

    const tree = wrapper.find('.bz-tree')
    // 焦点进入树，方向键才可达（导航权威在 BzTree，游标由 aria-activedescendant 承载）
    expect(document.activeElement).toBe(tree.element)
    await tree.trigger('keydown', { key: 'ArrowDown' })
    expect(document.getElementById(tree.attributes('aria-activedescendant') as string)?.textContent).toBe('华东')

    await expand(wrapper, 'east')
    await tree.trigger('keydown', { key: 'ArrowDown' })
    expect(document.getElementById(tree.attributes('aria-activedescendant') as string)?.textContent).toBe('上海')
    await tree.trigger('keydown', { key: 'Enter' })
    expect(wrapper.emitted('update:modelValue')!.at(-1)).toEqual(['sh'])
  })

  it('键盘：禁用行 Enter 不产生取值（与 EP el-tree 一致）', async () => {
    const wrapper = mountShell({})
    await openPanel(wrapper)
    const tree = wrapper.find('.bz-tree')
    await expand(wrapper, 'east')
    // 华东 → 上海 → 苏州（禁用）
    await tree.trigger('keydown', { key: 'ArrowDown' })
    await tree.trigger('keydown', { key: 'ArrowDown' })
    await tree.trigger('keydown', { key: 'ArrowDown' })
    const currentId = tree.attributes('aria-activedescendant') as string
    expect(document.getElementById(currentId)?.getAttribute('aria-disabled')).toBe('true')
    await tree.trigger('keydown', { key: 'Enter' })
    expect(wrapper.emitted('update:modelValue')).toBeUndefined()
  })

  it('键盘：面板内按 Esc 关闭', async () => {
    const wrapper = mountShell({})
    await openPanel(wrapper)
    expect(wrapper.find('.bz-tree-select__panel').exists()).toBe(true)
    await wrapper.find('.bz-tree').trigger('keydown', { key: 'Escape' })
    expect(wrapper.find('.bz-tree-select__panel').exists()).toBe(false)
  })

  it('空数据时显示 emptyText（空态由 BzTree 面板给出）', async () => {
    const wrapper = mountShell({ data: [], emptyText: '暂无区域' })
    await openPanel(wrapper)
    expect(wrapper.find('.bz-tree__empty').text()).toBe('暂无区域')
  })
})
