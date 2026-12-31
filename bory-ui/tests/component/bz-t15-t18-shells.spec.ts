/**
 * T-15 / T-18 薄壳 · 行为契约（vitest + jsdom）
 * 覆盖：Popover 开合与关闭条件、受控/非受控、TreeSelect 层级渲染与单选/多选/清空/键盘。
 */
import { describe, it, expect, afterEach } from 'vitest'
import { mount, enableAutoUnmount } from '@vue/test-utils'
import BzPopover from '../../src/components/Bz/BzPopover/BzPopover.vue'
import BzTreeSelect from '../../src/components/Bz/BzTreeSelect/BzTreeSelect.vue'

enableAutoUnmount(afterEach)

const teleportStub = { teleport: true }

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

describe('BzTreeSelect · T-18 层级渲染与取值', () => {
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

  it('空值时显示 placeholder，展开后按层级渲染 role=treeitem', async () => {
    const wrapper = mount(BzTreeSelect, {
      props: { modelValue: null, data, placeholder: '请选择区域' },
      global: { stubs: teleportStub },
    })
    expect(wrapper.find('.bz-tree-select__placeholder').text()).toBe('请选择区域')

    await wrapper.find('.bz-tree-select__trigger').trigger('click')
    const items = wrapper.findAll('[role="treeitem"]')
    expect(items).toHaveLength(4)
    expect(items.map((i) => i.attributes('aria-level'))).toEqual(['1', '2', '2', '1'])
    expect(wrapper.find('.bz-tree-select__panel').attributes('role')).toBe('tree')
  })

  it('单选：点击选中并关闭面板，显示 label', async () => {
    const wrapper = mount(BzTreeSelect, {
      props: { modelValue: null, data },
      global: { stubs: teleportStub },
    })
    await wrapper.find('.bz-tree-select__trigger').trigger('click')
    await wrapper.findAll('[role="treeitem"]')[1].trigger('click')
    expect(wrapper.emitted('update:modelValue')!.at(-1)).toEqual(['sh'])
    expect(wrapper.emitted('change')!.at(-1)).toEqual(['sh'])
    expect(wrapper.find('.bz-tree-select__panel').exists()).toBe(false)

    await wrapper.setProps({ modelValue: 'sh' })
    expect(wrapper.find('.bz-tree-select__value').text()).toBe('上海')
  })

  it('多选：重复点击切换选中集合', async () => {
    const wrapper = mount(BzTreeSelect, {
      props: { modelValue: ['sh'], data, multiple: true },
      global: { stubs: teleportStub },
    })
    await wrapper.find('.bz-tree-select__trigger').trigger('click')
    // 索引1 = 上海（已选）→ 取消
    await wrapper.findAll('[role="treeitem"]')[1].trigger('click')
    expect(wrapper.emitted('update:modelValue')!.at(-1)).toEqual([[]])
    // 索引3 = 华北 → 追加
    await wrapper.findAll('[role="treeitem"]')[3].trigger('click')
    expect(wrapper.emitted('update:modelValue')!.at(-1)).toEqual([['sh', 'north']])
  })

  it('禁用节点不可选；disabled 组件不可展开', async () => {
    const wrapper = mount(BzTreeSelect, {
      props: { modelValue: null, data },
      global: { stubs: teleportStub },
    })
    await wrapper.find('.bz-tree-select__trigger').trigger('click')
    await wrapper.findAll('[role="treeitem"]')[2].trigger('click')
    expect(wrapper.emitted('update:modelValue')).toBeUndefined()

    const disabled = mount(BzTreeSelect, {
      props: { modelValue: null, data, disabled: true },
      global: { stubs: teleportStub },
    })
    await disabled.find('.bz-tree-select__trigger').trigger('click')
    expect(disabled.find('.bz-tree-select__panel').exists()).toBe(false)
  })

  it('clearable：清空按钮发 null（单选）/ []（多选）', async () => {
    const single = mount(BzTreeSelect, {
      props: { modelValue: 'sh', data, clearable: true },
      global: { stubs: teleportStub },
    })
    await single.find('.bz-tree-select__clear').trigger('click')
    expect(single.emitted('update:modelValue')!.at(-1)).toEqual([null])

    const multiple = mount(BzTreeSelect, {
      props: { modelValue: ['sh'], data, clearable: true, multiple: true },
      global: { stubs: teleportStub },
    })
    await multiple.find('.bz-tree-select__clear').trigger('click')
    expect(multiple.emitted('update:modelValue')!.at(-1)).toEqual([[]])
  })

  it('键盘：ArrowDown 移动 active，Enter 选中；跳过禁用节点', async () => {
    const wrapper = mount(BzTreeSelect, {
      props: { modelValue: null, data },
      global: { stubs: teleportStub },
    })
    const trigger = wrapper.find('.bz-tree-select__trigger')
    await trigger.trigger('keydown', { key: 'ArrowDown' })
    expect(wrapper.find('.bz-tree-select__panel').exists()).toBe(true)
    expect(wrapper.findAll('[role="treeitem"]')[0].classes()).toContain('bz-tree-select__item--active')

    // 第 2 次：落到「上海」（索引 1）
    await trigger.trigger('keydown', { key: 'ArrowDown' })
    expect(wrapper.findAll('[role="treeitem"]')[1].classes()).toContain('bz-tree-select__item--active')

    // 第 3 次：索引 2 是禁用节点「苏州」，应直接跳过落到「华北」（索引 3）
    await trigger.trigger('keydown', { key: 'ArrowDown' })
    expect(wrapper.findAll('[role="treeitem"]')[3].classes()).toContain('bz-tree-select__item--active')
    expect(wrapper.findAll('[role="treeitem"]')[2].classes()).not.toContain('bz-tree-select__item--active')

    await trigger.trigger('keydown', { key: 'Enter' })
    expect(wrapper.emitted('update:modelValue')!.at(-1)).toEqual(['north'])
  })

  it('空数据时显示 emptyText', async () => {
    const wrapper = mount(BzTreeSelect, {
      props: { modelValue: null, data: [], emptyText: '暂无区域' },
      global: { stubs: teleportStub },
    })
    await wrapper.find('.bz-tree-select__trigger').trigger('click')
    expect(wrapper.find('.bz-tree-select__empty').text()).toBe('暂无区域')
  })
})
