import { describe, it, expect, beforeEach, afterEach } from 'vitest'
import { nextTick } from 'vue'
import { mount, enableAutoUnmount } from '@vue/test-utils'
import BzTree from '../../src/components/Bz/BzTree/BzTree.vue'
import { initBzTestAppearance, flushUi } from './bz-helpers'
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'

enableAutoUnmount(afterEach)

/** EP el-tree 普查实测：`:props="{ label: 'deptName', children: 'children', value: 'id', disabled: 'disabled' }"` 形态 */
const FIELDS = { label: 'name', children: 'children', value: 'id', disabled: 'disabled' }

function sampleData() {
  return [
    {
      id: 1,
      name: '总部',
      children: [
        {
          id: 11,
          name: '生产部',
          children: [
            { id: 111, name: '装配线A' },
            { id: 112, name: '装配线B', disabled: true },
          ],
        },
        { id: 12, name: '质量部' },
      ],
    },
    {
      id: 2,
      name: '分部',
      children: [{ id: 21, name: '仓库' }],
    },
  ]
}

function rowEls(root: HTMLElement): HTMLElement[] {
  return Array.from(root.querySelectorAll('[role="treeitem"]'))
}
function rowByKey(wrapper: ReturnType<typeof mount>, key: string | number): HTMLElement {
  const el = wrapper.element.querySelector(`[data-bz-tree-key="${String(key)}"]`)
  if (!el) throw new Error(`treeitem ${String(key)} 未渲染`)
  return el as HTMLElement
}

describe('BzTree', () => {
  beforeEach(() => {
    initBzTestAppearance()
  })

  it('自定义 fields 映射：根层只渲染顶层节点，label 来自映射字段，aria-level=1', () => {
    const wrapper = mount(BzTree, {
      props: { data: sampleData(), fields: FIELDS, nodeKey: 'id' },
      attachTo: document.body,
    })
    const rows = rowEls(wrapper.element)
    expect(rows.map((r) => r.textContent?.trim())).toEqual(['总部', '分部'])
    expect(rows[0].getAttribute('aria-level')).toBe('1')
    expect(rows[0].getAttribute('aria-expanded')).toBe('false')
    // 折叠时子孙不渲染（EP 的 DOM 懒渲染语义）
    expect(wrapper.element.querySelector('[data-bz-tree-key="11"]')).toBeNull()
  })

  it('点击切换展开/收起：子级出现、aria-expanded 翻转，并 emit node-expand / node-collapse', async () => {
    const wrapper = mount(BzTree, { props: { data: sampleData(), fields: FIELDS }, attachTo: document.body })
    await rowByKey(wrapper, 1).click()
    await flushUi()
    expect(rowByKey(wrapper, 1).getAttribute('aria-expanded')).toBe('true')
    expect(wrapper.element.querySelector('[data-bz-tree-key="11"]')).not.toBeNull()
    expect(wrapper.emitted('node-expand')).toHaveLength(1)
    const [data, node] = wrapper.emitted('node-expand')![0]
    expect((data as { id: number }).id).toBe(1)
    expect((node as { key: number; level: number }).key).toBe(1)
    expect((node as { level: number }).level).toBe(1)
    await rowByKey(wrapper, 1).click()
    await flushUi()
    expect(wrapper.emitted('node-collapse')).toHaveLength(1)
    expect(wrapper.element.querySelector('[data-bz-tree-key="11"]')).toBeNull()
  })

  it('default-expand-all 全部展开；缩进走令牌 calc(var(--bz-comp-tree-indent) * n)', () => {
    const wrapper = mount(BzTree, {
      props: { data: sampleData(), fields: FIELDS, defaultExpandAll: true },
      attachTo: document.body,
    })
    expect(rowEls(wrapper.element)).toHaveLength(7) // 总部/生产部/装配线A/装配线B/质量部/分部/仓库
    const leaf = rowByKey(wrapper, 111)
    expect(leaf.getAttribute('aria-level')).toBe('3')
    expect(leaf.getAttribute('style') ?? '').toContain('--bz-comp-tree-indent')
    expect(leaf.getAttribute('style') ?? '').not.toMatch(/\d+px/)
  })

  it('default-expanded-keys 仅展开指定节点；accordion 下互斥', async () => {
    const wrapper = mount(BzTree, {
      props: { data: sampleData(), fields: FIELDS, defaultExpandedKeys: [2], accordion: true },
      attachTo: document.body,
    })
    expect(wrapper.element.querySelector('[data-bz-tree-key="21"]')).not.toBeNull()
    expect(wrapper.element.querySelector('[data-bz-tree-key="11"]')).toBeNull()
    await rowByKey(wrapper, 1).click()
    await flushUi()
    expect(wrapper.element.querySelector('[data-bz-tree-key="21"]')).toBeNull()
    expect(wrapper.element.querySelector('[data-bz-tree-key="11"]')).not.toBeNull()
  })

  it('expand-on-click-node=false 时点击行不展开，仅 node-click；点箭头展开', async () => {
    const wrapper = mount(BzTree, {
      props: { data: sampleData(), fields: FIELDS, expandOnClickNode: false },
      attachTo: document.body,
    })
    await rowByKey(wrapper, 1).click()
    await flushUi()
    expect(wrapper.element.querySelector('[data-bz-tree-key="11"]')).toBeNull()
    expect(wrapper.emitted('node-click')).toHaveLength(1)
    const toggle = rowByKey(wrapper, 1).querySelector('.bz-tree__toggle')!
    ;(toggle as HTMLElement).click()
    await flushUi()
    expect(wrapper.element.querySelector('[data-bz-tree-key="11"]')).not.toBeNull()
  })

  it('node-click 载荷 (data, node)，禁用节点不响应；高亮当前节点并 emit current-change', async () => {
    const wrapper = mount(BzTree, {
      props: { data: sampleData(), fields: FIELDS, defaultExpandAll: true, highlightCurrent: true },
      attachTo: document.body,
    })
    await rowByKey(wrapper, 12).click()
    await flushUi()
    const payload = wrapper.emitted('node-click')![0]
    expect((payload[0] as { id: number }).id).toBe(12)
    expect((payload[1] as { label: string; level: number }).label).toBe('质量部')
    expect(rowByKey(wrapper, 12).getAttribute('aria-selected')).toBe('true')
    expect(wrapper.emitted('current-change')?.[0]?.[0]).toMatchObject({ id: 12 })
    // disabled 节点：click 无效（EP：disabled 节点不响应交互）
    await rowByKey(wrapper, 112).click()
    await flushUi()
    expect(wrapper.emitted('node-click')).toHaveLength(1)
    expect(rowByKey(wrapper, 112).getAttribute('aria-disabled')).toBe('true')
  })

  it('复选：父勾选级联子级、祖先前态；check 事件带 EP 同形 payload', async () => {
    const wrapper = mount(BzTree, {
      props: { data: sampleData(), fields: FIELDS, showCheckbox: true, defaultExpandAll: true },
      attachTo: document.body,
    })
    const input = rowByKey(wrapper, 11).querySelector('input[type="checkbox"]') as HTMLInputElement
    input.click()
    await flushUi()
    const i111 = rowByKey(wrapper, 111).querySelector('input[type="checkbox"]') as HTMLInputElement
    const i1 = rowByKey(wrapper, 1).querySelector('input[type="checkbox"]') as HTMLInputElement
    expect(i111.checked).toBe(true) // 级联到子
    expect(i1.indeterminate).toBe(true) // 前态祖先
    expect(rowByKey(wrapper, 11).getAttribute('aria-checked')).toBe('true')
    expect(rowByKey(wrapper, 1).getAttribute('aria-checked')).toBe('mixed')
    const info = wrapper.emitted('check')![0][1] as { checkedKeys: (number | string)[]; halfCheckedKeys: (number | string)[] }
    expect([...info.checkedKeys].sort((a, b) => Number(a) - Number(b))).toEqual([11, 111, 112])
    expect(info.halfCheckedKeys).toEqual([1])
    // 再点一次取消
    input.click()
    await flushUi()
    expect(i111.checked).toBe(false)
    expect(i1.indeterminate).toBe(false)
  })

  it('check-strictly：父子互不级联', async () => {
    const wrapper = mount(BzTree, {
      props: {
        data: sampleData(),
        fields: FIELDS,
        showCheckbox: true,
        checkStrictly: true,
        defaultExpandAll: true,
      },
      attachTo: document.body,
    })
    const input = rowByKey(wrapper, 1).querySelector('input[type="checkbox"]') as HTMLInputElement
    input.click()
    await flushUi()
    expect(rowByKey(wrapper, 11).querySelector('input')!.checked).toBe(false)
    expect(rowByKey(wrapper, 1).getAttribute('aria-checked')).toBe('true')
    const keys = (wrapper.vm as unknown as { getCheckedKeys: () => (number | string)[] }).getCheckedKeys()
    expect(keys).toEqual([1])
  })

  it('disabled 节点：直接交互被阻断（input disabled），但父级联按 EP 口径仍勾选它', async () => {
    const wrapper = mount(BzTree, {
      props: { data: sampleData(), fields: FIELDS, showCheckbox: true, defaultExpandAll: true },
      attachTo: document.body,
    })
    const disabledInput = rowByKey(wrapper, 112).querySelector('input') as HTMLInputElement
    expect(disabledInput.disabled).toBe(true)
    const input = rowByKey(wrapper, 11).querySelector('input') as HTMLInputElement
    input.click()
    await flushUi()
    expect(disabledInput.checked).toBe(true) // EP：级联写状态，仅阻断用户直接操作
    expect(input.checked).toBe(true)
    expect(rowByKey(wrapper, 1).getAttribute('aria-checked')).toBe('mixed')
  })

  it('命令式 API：setCheckedKeys / getCheckedKeys / getCheckedNodes / setCheckedNodes / setCurrentKey / getCurrentKey', async () => {
    const wrapper = mount(BzTree, {
      props: { data: sampleData(), fields: FIELDS, showCheckbox: true, highlightCurrent: true },
      attachTo: document.body,
    })
    const vm = wrapper.vm as unknown as {
      setCheckedKeys: (keys: (number | string)[]) => void
      getCheckedKeys: () => (number | string)[]
      getCheckedNodes: () => { id: number }[]
      getHalfCheckedKeys: () => (number | string)[]
      setCheckedNodes: (nodes: object[]) => void
      setCurrentKey: (key: number | string | null) => void
      getCurrentKey: () => number | string | null
    }
    vm.setCheckedKeys([11])
    await flushUi()
    expect([...vm.getCheckedKeys()].sort((a, b) => Number(a) - Number(b))).toEqual([11, 111, 112])
    expect(vm.getHalfCheckedKeys()).toEqual([1])
    expect(vm.getCheckedNodes().map((n) => n.id).sort()).toEqual([11, 111, 112])
    vm.setCheckedNodes([{ id: 21 }])
    await flushUi()
    // EP 语义：set 系 API 为替换而非并集；21 全选的父 2 派生选中，11 分支被清
    expect([...vm.getCheckedKeys()].sort((a, b) => Number(a) - Number(b))).toEqual([2, 21])
    expect(vm.getHalfCheckedKeys()).toEqual([])
    vm.setCheckedKeys([])
    await flushUi()
    expect(vm.getCheckedKeys()).toEqual([])
    vm.setCurrentKey(2)
    await flushUi()
    expect(vm.getCurrentKey()).toBe(2)
    expect(rowByKey(wrapper, 2).getAttribute('aria-selected')).toBe('true')
    vm.setCurrentKey(null)
    await flushUi()
    expect(vm.getCurrentKey()).toBeNull()
    expect(rowByKey(wrapper, 2).getAttribute('aria-selected')).toBe('false')
  })

  it('过滤（filter 暴露方法 + filterNodeMethod）：命中节点保留祖先路径，空命中展示空态', async () => {
    const wrapper = mount(BzTree, {
      props: {
        data: sampleData(),
        fields: FIELDS,
        filterNodeMethod: (query: string, data: Record<string, unknown>) =>
          String(data.name).includes(query),
      },
      attachTo: document.body,
    })
    const vm = wrapper.vm as unknown as { filter: (q: string) => void }
    vm.filter('装配线B')
    await flushUi()
    const keys = rowEls(wrapper.element).map((r) => r.getAttribute('data-bz-tree-key'))
    expect(keys).toEqual(['1', '11', '112'])
    vm.filter('不存在')
    await flushUi()
    expect(rowEls(wrapper.element)).toHaveLength(0)
    expect(wrapper.find('.bz-tree__empty').text()).toBe('暂无数据')
    vm.filter('')
    await flushUi()
    expect(rowEls(wrapper.element).map((r) => r.getAttribute('data-bz-tree-key'))).toEqual(['1', '2'])
  })

  it('懒加载 lazy + load：展开时才取数；resolve 空数组后节点转为叶子', async () => {
    const wrapper = mount(BzTree, {
      props: {
        data: [{ id: 'a', name: '节点A' }],
        fields: { label: 'name', children: 'children', value: 'id' },
        lazy: true,
        load: (node: Record<string, unknown>, resolve: (children: Record<string, unknown>[]) => void) => {
          resolve(node.id === 'a' ? [{ id: 'a1', name: '子A1' }] : [])
        },
      },
      attachTo: document.body,
    })
    expect(wrapper.element.querySelector('[data-bz-tree-key="a1"]')).toBeNull()
    await rowByKey(wrapper, 'a').click()
    await flushUi()
    expect(wrapper.element.querySelector('[data-bz-tree-key="a1"]')).not.toBeNull()
    // EP：懒加载未 resolve 的子节点带展开箭头（未知态）
    expect(rowByKey(wrapper, 'a1').getAttribute('aria-expanded')).toBe('false')
    await rowByKey(wrapper, 'a1').click()
    await flushUi()
    // resolve([]) 后转叶子：无 aria-expanded
    expect(rowByKey(wrapper, 'a1').getAttribute('aria-expanded')).toBeNull()
  })

  it('空态：无数据显示 emptyText；#empty 插槽覆盖', () => {
    const wrapper = mount(BzTree, { props: { data: [] }, attachTo: document.body })
    expect(wrapper.find('.bz-tree__empty').text()).toBe('暂无数据')
    const custom = mount(BzTree, {
      props: { data: [], emptyText: '无目录' },
      slots: { empty: '<span>自定义空态</span>' },
      attachTo: document.body,
    })
    expect(custom.find('.bz-tree__empty').text()).toBe('自定义空态')
    const text = mount(BzTree, { props: { data: [], emptyText: '无目录' }, attachTo: document.body })
    expect(text.find('.bz-tree__empty').text()).toBe('无目录')
  })

  it('#default 插槽接管节点内容（EP slot 契约 { node, data }）', () => {
    const wrapper = mount(BzTree, {
      props: { data: sampleData(), fields: FIELDS, defaultExpandAll: true },
      slots: {
        default: ({ node, data }: { node: { level: number }; data: { name?: string } }) =>
          `L${node.level}-${data.name}`,
      },
      attachTo: document.body,
    })
    expect(rowByKey(wrapper, 111).textContent).toBe('L3-装配线A')
  })

  it('键盘：ArrowDown/Up 移动活动节点，ArrowRight 展开 / ArrowLeft 收起，Home/End 跳边界，Enter 触发 node-click', async () => {
    const wrapper = mount(BzTree, {
      props: { data: sampleData(), fields: FIELDS },
      attachTo: document.body,
    })
    const tree = wrapper.find('[role="tree"]')
    await tree.trigger('keydown', { key: 'ArrowDown' })
    await flushUi()
    expect(tree.attributes('aria-activedescendant')).toBe(rowByKey(wrapper, 1).id)
    await tree.trigger('keydown', { key: 'ArrowDown' })
    await flushUi()
    expect(tree.attributes('aria-activedescendant')).toBe(rowByKey(wrapper, 2).id)
    await tree.trigger('keydown', { key: 'ArrowRight' })
    await flushUi()
    expect(wrapper.element.querySelector('[data-bz-tree-key="21"]')).not.toBeNull()
    await tree.trigger('keydown', { key: 'ArrowLeft' })
    await flushUi()
    expect(wrapper.element.querySelector('[data-bz-tree-key="21"]')).toBeNull()
    await tree.trigger('keydown', { key: 'Home' })
    await flushUi()
    expect(tree.attributes('aria-activedescendant')).toBe(rowByKey(wrapper, 1).id)
    await tree.trigger('keydown', { key: 'End' })
    await flushUi()
    expect(tree.attributes('aria-activedescendant')).toBe(rowByKey(wrapper, 2).id)
    await tree.trigger('keydown', { key: 'Enter' })
    await flushUi()
    expect(wrapper.emitted('node-click')).toHaveLength(1)
    expect((wrapper.emitted('node-click')![0][0] as { id: number }).id).toBe(2)
    await tree.trigger('keydown', { key: 'ArrowUp' })
    await flushUi()
    expect(tree.attributes('aria-activedescendant')).toBe(rowByKey(wrapper, 1).id)
  })

  it('ARIA：role=tree / treeitem / aria-expanded / aria-level 齐备', () => {
    const wrapper = mount(BzTree, {
      props: { data: sampleData(), fields: FIELDS, showCheckbox: true },
      attachTo: document.body,
    })
    const tree = wrapper.find('[role="tree"]')
    expect(tree.exists()).toBe(true)
    const row = rowByKey(wrapper, 1)
    expect(row.getAttribute('aria-expanded')).toBe('false')
    expect(row.getAttribute('aria-level')).toBe('1')
    expect(row.getAttribute('aria-checked')).toBe('false')
    // 折叠的子孙不渲染（懒渲染语义）
    expect(wrapper.element.querySelector('[data-bz-tree-key="21"]')).toBeNull()
  })

  it('数据变化后重建：新增节点可见，已失效勾选被清理', async () => {
    const wrapper = mount(BzTree, {
      props: { data: sampleData(), fields: FIELDS, showCheckbox: true, defaultExpandAll: true },
      attachTo: document.body,
    })
    const vm = wrapper.vm as unknown as {
      setCheckedKeys: (keys: (number | string)[]) => void
      getCheckedKeys: () => (number | string)[]
    }
    vm.setCheckedKeys([12])
    await nextTick()
    await wrapper.setProps({
      data: [
        { id: 1, name: '总部', children: [{ id: 13, name: '财务部' }] },
        { id: 2, name: '分部' },
      ],
    })
    await flushUi()
    expect(rowEls(wrapper.element).map((r) => r.textContent?.trim())).toEqual(['总部', '财务部', '分部'])
    expect(vm.getCheckedKeys()).toEqual([])
  })
})

describe('BzTree · 密度令牌接线（结构证据）', () => {
  const tokens = readFileSync(
    resolve(__dirname, '../../src/design-system/tokens/components.scss'),
    'utf8',
  )

  it('行高/缩进/字号令牌在 :root 定义并在三档密度作用域内重声明（随 data-bz-density 变化）', () => {
    for (const token of ['--bz-comp-tree-row-height', '--bz-comp-tree-indent', '--bz-comp-tree-font-size']) {
      expect(tokens).toContain(`${token}:`)
    }
    const block = tokens.slice(tokens.indexOf('[data-bz-density=\'compact\']'))
    for (const token of ['--bz-comp-tree-row-height', '--bz-comp-tree-indent', '--bz-comp-tree-font-size']) {
      expect(block).toContain(`${token}:`)
    }
  })
})
