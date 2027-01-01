/**
 * BzTransfer · 穿梭选择契约（vitest + jsdom）
 * ---------------------------------------------------------------------------
 * 判据来源（node_modules/element-plus/es/components/transfer 实测回读，非记忆）：
 *  · transfer.vue：modelValue = **右列表键集合**；data 按 modelValue 分裂左右（保持 data 原序）；
 *    emits change(value, direction, movedKeys) 三参；disabled 条目两侧均不可勾选、不可移动；
 *    移动后新值 = 既有右列表顺序 + 新移入（移出则从右列表剔除），候选勾选清空。
 *  本批为收尾最小契约（实测仅 1 处：components/RightToolbar，v-model/:titles/:data/@change）：
 *    未移植 filterable、left/right-default-checked、双击整行移动、props 字段重映射、
 *    render-content、button-operation（登记于 migration-baseline el-transfer.note）。
 *  jsdom 陷阱：勾选断言必须 attachTo document.body —— 激活语义（切 checkedness 并派发
 *  input/change）只对文档内元素生效；这里用 setValue(true) 走的就是该语义路径。
 */
import { describe, it, expect, beforeEach, afterEach } from 'vitest'
import { mount, enableAutoUnmount } from '@vue/test-utils'
import BzTransfer from '../../src/components/Bz/BzTransfer/BzTransfer.vue'
import { initBzTestAppearance } from './bz-helpers'

enableAutoUnmount(afterEach)

beforeEach(() => {
  initBzTestAppearance()
})

afterEach(() => {
  document.body.innerHTML = ''
})

const DATA = [
  { key: 'code', label: '物料编码' },
  { key: 'name', label: '物料名称' },
  { key: 'unit', label: '计量单位', disabled: true },
  { key: 'price', label: '含税单价' },
]

function mountTransfer(props: Record<string, unknown> = {}) {
  return mount(BzTransfer, {
    props: { data: DATA, modelValue: [], titles: ['显示', '隐藏'], ...props },
    attachTo: document.body,
  })
}

const panelItems = (wrapper: ReturnType<typeof mountTransfer>, side: 0 | 1) =>
  wrapper.findAll('.bz-transfer__panel')[side].findAll('.bz-transfer__item')

describe('BzTransfer', () => {
  it('modelValue 即右列表键集合：左右按 data 原序分裂，titles 渲染于面板头', () => {
    const wrapper = mountTransfer({ modelValue: ['unit'] })
    expect(wrapper.findAll('.bz-transfer__panel-header').map((n) => n.text())).toEqual(['显示', '隐藏'])
    expect(panelItems(wrapper, 0).map((n) => n.text())).toEqual(['物料编码', '物料名称', '含税单价'])
    expect(panelItems(wrapper, 1).map((n) => n.text())).toEqual(['计量单位'])
  })

  it('勾选左侧 → 点击右移按钮：emit update:modelValue 与 change(value, "right", movedKeys) 三参同 EP', async () => {
    const wrapper = mountTransfer()
    await panelItems(wrapper, 0)[0].find('input[type="checkbox"]').setValue(true)
    await wrapper.findAll('.bz-transfer__action')[0].trigger('click')
    expect(wrapper.emitted('update:modelValue')?.[0][0]).toEqual(['code'])
    const change = wrapper.emitted('change')?.[0]
    expect(change).toEqual([['code'], 'right', ['code']])
    // 移动后候选勾选清空
    expect(panelItems(wrapper, 0)[0].find('input').element.checked).toBe(false)
  })

  it('受控回填后从右列表移回：update:modelValue 剔除该键且保持其余既有顺序', async () => {
    const wrapper = mountTransfer({ modelValue: ['code', 'price'] })
    await wrapper.findAll('.bz-transfer__panel')[1].findAll('input[type="checkbox"]')[1].setValue(true)
    await wrapper.findAll('.bz-transfer__action')[1].trigger('click')
    const change = wrapper.emitted('change')?.[0]
    expect(change?.[1]).toBe('left')
    expect(change?.[0]).toEqual(['code'])
    expect(change?.[2]).toEqual(['price'])
  })

  it('disabled 条目：checkbox 原生禁用、右移按钮保持不可用（EP 双侧禁移语义）', async () => {
    const wrapper = mountTransfer({ modelValue: [] })
    const disabledItem = panelItems(wrapper, 0)[2]
    expect(disabledItem.classes()).toContain('bz-transfer__item--disabled')
    expect(disabledItem.find('input').element.disabled).toBe(true)
    expect(wrapper.findAll('.bz-transfer__action')[0].attributes('disabled')).toBeDefined()
  })

  it('空候选时两个移动按钮都禁用；勾选后可用；无勾选的反向侧仍禁用', async () => {
    const wrapper = mountTransfer()
    const actions = wrapper.findAll('.bz-transfer__action')
    expect(actions[0].attributes('disabled')).toBeDefined()
    expect(actions[1].attributes('disabled')).toBeDefined()
    await panelItems(wrapper, 0)[0].find('input').setValue(true)
    expect(wrapper.findAll('.bz-transfer__action')[0].attributes('disabled')).toBeUndefined()
    expect(wrapper.findAll('.bz-transfer__action')[1].attributes('disabled')).toBeDefined()
  })

  it('右侧集合语义：移入键不重复，且新值 = 既有顺序 + 新移入', async () => {
    const wrapper = mountTransfer({ modelValue: ['code'] })
    // 左列表此时为 name / unit(disabled) / price；勾选 name 移入
    await panelItems(wrapper, 0)[0].find('input').setValue(true)
    await wrapper.findAll('.bz-transfer__action')[0].trigger('click')
    expect(wrapper.emitted('update:modelValue')?.[0][0]).toEqual(['code', 'name'])
  })

  it('无障碍骨架：根 role=group，面板标题经 aria-labelledby 关联，列表为 ul/li', () => {
    const wrapper = mountTransfer()
    expect(wrapper.attributes('role')).toBe('group')
    const panel = wrapper.findAll('.bz-transfer__panel')[0]
    const header = panel.find('.bz-transfer__panel-header')
    expect(panel.find('ul').attributes('aria-labelledby')).toBe(header.attributes('id'))
  })
})
