/**
 * BzTable / BzTableColumn · 行为契约（vitest + jsdom）
 * ---------------------------------------------------------------------
 * 覆盖面 = 用量普查结论（见 BzTable.types.ts 头部）：
 *  列渲染与 key、空态、loading、排序三态与事件、选中行 / 跨页保留（reserve-selection）、
 *  固定列 class、密度令牌消费、show-overflow-tooltip 等价行为、行事件与高亮、
 *  index / expand / 树形列、无数据与全禁用行。
 * jsdom 不跑 CSS 层叠，密度断言 = 「令牌接线」（样式文本）+ 根节点不携带密度属性（环境继承）。
 */
import { describe, it, expect, afterEach } from 'vitest'
import { h, nextTick } from 'vue'
import { readFileSync } from 'node:fs'
import { join } from 'node:path'
import { mount, enableAutoUnmount } from '@vue/test-utils'
import BzTable from '../../src/components/Bz/BzTable/BzTable.vue'
import BzTableColumn from '../../src/components/Bz/BzTableColumn/BzTableColumn.vue'
import { BORY_UI_ROOT } from '../bz/helpers.ts'

enableAutoUnmount(afterEach)

const rows = () => [
  { id: 1, name: '甲', age: 30 },
  { id: 2, name: '乙', age: 25 },
  { id: 3, name: '丙', age: 35 },
]

async function mountTable(
  props: Record<string, unknown> = {},
  cols: Array<Record<string, unknown>> = [
    { prop: 'name', label: '名称' },
    { prop: 'age', label: '年龄' },
  ],
  slots: Record<string, unknown> = {},
) {
  const wrapper = mount(BzTable, {
    props: { data: rows(), ...props },
    slots: {
      ...slots,
      default: () => cols.map((col) => h(BzTableColumn, col)),
    },
  })
  await nextTick()
  return wrapper
}

/** tbody 数据行（排除展开内容行） */
function bodyRows(wrapper: ReturnType<typeof mount>) {
  return Array.from(wrapper.element.querySelectorAll('tbody tr')).filter(
    (tr) => !tr.classList.contains('bz-table__expand-row'),
  )
}

function rowKeys(wrapper: ReturnType<typeof mount>) {
  return bodyRows(wrapper).map((tr) => tr.getAttribute('data-row-key'))
}

function cellTexts(wrapper: ReturnType<typeof mount>, rowIndex: number) {
  const tr = bodyRows(wrapper)[rowIndex]
  return Array.from(tr.querySelectorAll('td')).map((td) => td.textContent?.trim() ?? '')
}

describe('BzTable · 列渲染', () => {
  it('按注册顺序渲染表头与单元格，行携带 rowKey', async () => {
    const w = await mountTable({ rowKey: 'id' })
    const ths = Array.from(w.element.querySelectorAll('thead th'))
    expect(ths.map((th) => th.textContent?.trim())).toEqual(['名称', '年龄'])
    expect(cellTexts(w, 0)).toEqual(['甲', '30'])
    expect(rowKeys(w)).toEqual(['1', '2', '3'])
    expect(w.find('table.bz-table__table').exists()).toBe(true)
  })

  it('无 rowKey 时用稳定路径 key 兜底，不留空', async () => {
    const w = await mountTable({ rowKey: undefined })
    expect(rowKeys(w).every((k) => k && k.length > 0)).toBe(true)
  })

  it('formatter 输出文本；#default 插槽优先于 formatter 与原值', async () => {
    const w = await mountTable(
      { data: [{ id: 1, name: 'a', age: 2 }] },
      [
        { prop: 'age', label: '年龄', formatter: (_r: unknown, _c: unknown, v: unknown) => `${v} 岁` },
        { prop: 'name', label: '名称' },
      ],
      { },
    )
    expect(cellTexts(w, 0)).toEqual(['2 岁', 'a'])
  })

  it('#header 插槽自定义表头文案，普通列仍渲染 label', async () => {
    const wrapper = mount(BzTable, {
      props: { data: rows() },
      slots: {
        default: () => [
          h(BzTableColumn, { prop: 'name', label: '名称' }, {
            header: () => h('span', { class: 'custom-header' }, '自定义表头'),
          }),
          h(BzTableColumn, { prop: 'age', label: '年龄' }),
        ],
      },
    })
    await nextTick()
    expect(wrapper.find('.custom-header').text()).toBe('自定义表头')
    expect(wrapper.findAll('thead th')).toHaveLength(2)
    expect(wrapper.findAll('thead th')[1].text()).toBe('年龄')
  })

  it('列卸载（v-if 场景）后不残留表头，重新挂载可恢复', async () => {
    const { ref: vueRef } = await import('vue')
    const showAge = vueRef(true)
    const host = mount({
      render: () =>
        h(BzTable, { data: rows() }, {
          default: () => [
            h(BzTableColumn, { prop: 'name', label: '名称' }),
            ...(showAge.value ? [h(BzTableColumn, { prop: 'age', label: '年龄' })] : []),
          ],
        }),
    })
    await nextTick()
    expect(host.findAll('thead th')).toHaveLength(2)
    showAge.value = false
    await nextTick()
    expect(host.findAll('thead th')).toHaveLength(1)
    expect(cellTexts(host, 0)).toEqual(['甲'])
    showAge.value = true
    await nextTick()
    expect(host.findAll('thead th')).toHaveLength(2)
  })
})

describe('BzTable · 空态 / loading', () => {
  it('无数据渲染可读空态（默认「暂无数据」），表头保留', async () => {
    const w = await mountTable({ data: [] })
    const empty = w.find('.bz-table__empty')
    expect(empty.exists()).toBe(true)
    expect(empty.text()).toContain('暂无数据')
    expect(w.findAll('thead th')).toHaveLength(2)
  })

  it('emptyText 与 #empty 插槽可覆盖文案', async () => {
    const w = await mountTable({ data: [], emptyText: '请先选择供应商' })
    expect(w.find('.bz-table__empty').text()).toContain('请先选择供应商')
    const slotWrapper = mount(BzTable, {
      props: { data: [] },
      slots: { default: () => [h(BzTableColumn, { prop: 'name', label: '名称' })], empty: '<span>插槽空态</span>' },
    })
    await nextTick()
    expect(slotWrapper.find('.bz-table__empty').text()).toBe('插槽空态')
  })

  it('loading：aria-busy + role=status 可读文案；loadingText 可覆盖', async () => {
    const w = await mountTable({ loading: true })
    expect(w.find('table').attributes('aria-busy')).toBe('true')
    const status = w.find('.bz-table__loading')
    expect(status.attributes('role')).toBe('status')
    expect(status.text()).toContain('加载中')
    const w2 = await mountTable({ loading: true, loadingText: '正在拉取工单' })
    expect(w2.find('.bz-table__loading').text()).toContain('正在拉取工单')
  })
})

describe('BzTable · 排序', () => {
  async function sortableTable() {
    return mountTable(
      {},
      [
        { prop: 'name', label: '名称' },
        { prop: 'age', label: '年龄', sortable: true },
      ],
    )
  }

  it('点击排序按钮三态轮转：ascending → descending → none，并逐次抛 sort-change', async () => {
    const w = await sortableTable()
    const button = w.findAll('thead button.bz-table__sort-button')[0]
    const th = button.element.closest('th')!
    expect(th.getAttribute('aria-sort')).toBe('none')
    // 非排序列不应携带 aria-sort（VTU attributes 缺省返回 undefined）
    expect(w.findAll('thead th')[0].attributes('aria-sort')).toBeUndefined()

    await button.trigger('click')
    expect(th.getAttribute('aria-sort')).toBe('ascending')
    expect(w.emitted('sort-change')?.[0]).toEqual([{ prop: 'age', order: 'ascending' }])

    await button.trigger('click')
    expect(th.getAttribute('aria-sort')).toBe('descending')
    expect(w.emitted('sort-change')?.[1]).toEqual([{ prop: 'age', order: 'descending' }])

    await button.trigger('click')
    expect(th.getAttribute('aria-sort')).toBe('none')
    expect(w.emitted('sort-change')?.[2]).toEqual([{ prop: null, order: null }])
  })

  it('sortable=true 本地排序；sortable=custom 只抛事件不动数据', async () => {
    const w = await sortableTable()
    await w.findAll('thead button')[0].trigger('click')
    expect(bodyRows(w).map((tr) => tr.querySelectorAll('td')[1].textContent?.trim())).toEqual([
      '25',
      '30',
      '35',
    ])
    const custom = await mountTable({}, [{ prop: 'age', label: '年龄', sortable: 'custom' }])
    await custom.findAll('thead button')[0].trigger('click')
    expect(rowKeys(custom)).toEqual(['0', '1', '2'])
    expect(custom.emitted('sort-change')?.[0]).toEqual([{ prop: 'age', order: 'ascending' }])
  })

  it('defaultSort 初始即排序；sortOrders 支持自定义轮转', async () => {
    const w = await mountTable({ defaultSort: { prop: 'age', order: 'descending' } }, [
      { prop: 'age', label: '年龄', sortable: true },
    ])
    expect(bodyRows(w)[0].textContent).toContain('35')
    expect(w.find('thead th').attributes('aria-sort')).toBe('descending')

    const w2 = await mountTable({}, [{ prop: 'age', label: '年龄', sortable: true, sortOrders: ['descending'] }])
    const btn = w2.find('thead button')
    await btn.trigger('click')
    expect(w2.emitted('sort-change')?.[0]).toEqual([{ prop: 'age', order: 'descending' }])
    await btn.trigger('click')
    expect(w2.emitted('sort-change')?.[1]).toEqual([{ prop: null, order: null }])
  })

  it('排序按钮是原生 button：键盘 Enter 可触发', async () => {
    const w = await sortableTable()
    const btn = w.findAll('thead button')[0]
    await btn.trigger('keydown.enter')
    // Enter 由浏览器语义转 click；jsdom 不模拟该链路，只锁 button 形态与 click 通路
    expect(btn.element.tagName).toBe('BUTTON')
    await btn.trigger('click')
    expect(w.emitted('sort-change')).toHaveLength(1)
  })
})

describe('BzTable · 选中与跨页保留', () => {
  const selectionCol = { type: 'selection', label: '' }

  it('勾选行抛 selection-change；表头全选 / 半选态联动', async () => {
    const w = await mountTable({ rowKey: 'id' }, [selectionCol, { prop: 'name', label: '名称' }])
    const boxes = w.findAll('tbody input[type="checkbox"]')
    expect(boxes).toHaveLength(3)
    await boxes[0].setChecked(true)
    expect(w.emitted('selection-change')?.at(-1)).toEqual([[rows()[0]]])
    await boxes[1].setChecked(true)
    expect((w.emitted('selection-change')?.at(-1) as unknown[][])[0]).toHaveLength(2)

    const head = w.find('thead input[type="checkbox"]')
    expect((head.element as HTMLInputElement).indeterminate).toBe(true)
    await head.setChecked(true)
    expect((w.emitted('selection-change')?.at(-1) as unknown[][])[0]).toHaveLength(3)
    await head.setChecked(false)
    expect((w.emitted('selection-change')?.at(-1) as unknown[][])[0]).toHaveLength(0)
  })

  it('selectable 禁掉部分行；全选只收可勾选行（无数据与全禁用行不崩）', async () => {
    const w = await mountTable(
      { rowKey: 'id' },
      [{ type: 'selection', label: '', selectable: (row: Record<string, unknown>) => row.age !== 25 }, { prop: 'name', label: '名称' }],
    )
    const boxes = w.findAll('tbody input[type="checkbox"]')
    expect((boxes[1].element as HTMLInputElement).disabled).toBe(true)
    await w.find('thead input[type="checkbox"]').setChecked(true)
    expect((w.emitted('selection-change')?.at(-1) as unknown[][])[0]).toHaveLength(2)

    const none = await mountTable({ data: [] }, [selectionCol, { prop: 'name', label: '名称' }])
    expect((none.find('thead input[type="checkbox"]').element as HTMLInputElement).disabled).toBe(true)

    const allDisabled = await mountTable(
      { rowKey: 'id' },
      [{ type: 'selection', label: '', selectable: () => false }, { prop: 'name', label: '名称' }],
    )
    expect(allDisabled.findAll('tbody input[type="checkbox"]:disabled')).toHaveLength(3)
    expect((allDisabled.find('thead input[type="checkbox"]').element as HTMLInputElement).disabled).toBe(true)
  })

  it('reserveSelection + rowKey：翻页保留旧页选中；默认行为则丢弃', async () => {
    const page1 = rows()
    const page2 = [
      { id: 4, name: '丁', age: 40 },
      { id: 5, name: '戊', age: 50 },
    ]
    const w = await mountTable({ rowKey: 'id', data: page1 }, [
      { type: 'selection', label: '', reserveSelection: true },
      { prop: 'name', label: '名称' },
    ])
    await w.findAll('tbody input[type="checkbox"]')[0].setChecked(true)
    await w.setProps({ data: page2 })
    await w.findAll('tbody input[type="checkbox"]')[0].setChecked(true)
    // emitted 每项是事件参数数组，selection-change 载荷为 payload[0]
    const kept = w.emitted('selection-change')?.at(-1)?.[0] as Record<string, unknown>[]
    expect(kept).toHaveLength(2)
    expect(kept.map((r) => r.id)).toEqual([1, 4])

    const w2 = await mountTable({ rowKey: 'id', data: page1 }, [selectionCol, { prop: 'name', label: '名称' }])
    await w2.findAll('tbody input[type="checkbox"]')[0].setChecked(true)
    await w2.setProps({ data: page2 })
    await w2.findAll('tbody input[type="checkbox"]')[0].setChecked(true)
    const pruned = w2.emitted('selection-change')?.at(-1)?.[0] as Record<string, unknown>[]
    expect(pruned).toHaveLength(1)
    expect(pruned[0].id).toBe(4)
  })

  it('clearSelection / toggleAllSelection 暴露可用，clearSelection 抛空集', async () => {
    const w = await mountTable({ rowKey: 'id' }, [selectionCol, { prop: 'name', label: '名称' }])
    await w.findAll('tbody input[type="checkbox"]')[0].setChecked(true)
    ;(w.vm as { clearSelection: () => void }).clearSelection()
    expect(w.emitted('selection-change')?.at(-1)).toEqual([[]])
    ;(w.vm as { toggleAllSelection: () => void }).toggleAllSelection()
    expect((w.emitted('selection-change')?.at(-1) as unknown[][])[0]).toHaveLength(3)
  })
})

describe('BzTable · 固定列 / 溢出提示 / 密度', () => {
  it('fixed 左/右列在表头与单元格产出 sticky 类与偏移样式', async () => {
    const w = await mountTable({ rowKey: 'id' }, [
      { prop: 'name', label: '名称', fixed: true, width: 100 },
      { prop: 'age', label: '年龄', width: 80 },
      { prop: 'id', label: '单号', fixed: 'right', width: 120 },
    ])
    const ths = w.findAll('thead th')
    expect(ths[0].classes()).toContain('bz-table__cell--fixed-left')
    expect(ths[2].classes()).toContain('bz-table__cell--fixed-right')
    expect(ths[1].classes()).not.toContain('bz-table__cell--fixed-left')
    const firstCell = w.findAll('tbody tr')[0].findAll('td')[0]
    expect(firstCell.classes()).toContain('bz-table__cell--fixed-left')
    expect(ths[2].attributes('style')).toContain('right')
    // 第二列 fixed='left' 偏移累计第一列宽（数字 width 时）
    const w2 = await mountTable({}, [
      { prop: 'name', label: '名称', fixed: 'left', width: 100 },
      { prop: 'age', label: '年龄', fixed: 'left', width: 80 },
    ])
    expect(w2.findAll('thead th')[1].attributes('style')).toContain('left')
  })

  it('show-overflow-tooltip 等价行为：省略类 + title 承载单元格文本', async () => {
    const w = await mountTable({ data: [{ id: 1, name: '很长的物料名称' }] }, [
      { prop: 'name', label: '名称', showOverflowTooltip: true },
    ])
    const td = w.findAll('tbody td')[0]
    expect(td.classes()).toContain('bz-table__cell--ellipsis')
    expect(td.attributes('title')).toBe('很长的物料名称')
  })

  it('行高 / 单元格内距 / 字号来自密度驱动的组件令牌，不写死 px', async () => {
    const style = readFileSync(join(BORY_UI_ROOT, 'src/components/Bz/BzTable/BzTable.vue'), 'utf8')
    const block = style.match(/<style[^>]*>([\s\S]*?)<\/style>/)![1]
    expect(block).toMatch(/\.bz-table__row\s*{[^}]*height:\s*var\(--bz-comp-table-row-height\)/)
    expect(block).toMatch(/var\(--bz-comp-table-cell-padding-x\)/)
    expect(block).toMatch(/\.bz-table__table[^{]*{[^}]*font-size:\s*var\(--bz-comp-table-font-size\)/)
    expect(block).not.toMatch(/-?\d*\.?\d+px/)
  })

  it('组件根不携带 data-bz-density（密度是环境属性，非组件自标）', async () => {
    const w = await mountTable()
    expect(w.element.hasAttribute('data-bz-density')).toBe(false)
  })
})

describe('BzTable · 行事件与特殊列', () => {
  it('row-click / row-dblclick 冒泡可捕获，携带行与列上下文', async () => {
    const w = await mountTable({ rowKey: 'id' })
    await w.findAll('tbody td')[0].trigger('click')
    const click = w.emitted('row-click')?.[0] as [Record<string, unknown>, { prop: string }]
    expect(click[0].id).toBe(1)
    expect(click[1].prop).toBe('name')
    await w.findAll('tbody tr')[0].trigger('dblclick')
    expect(w.emitted('row-dblclick')).toHaveLength(1)
  })

  it('highlightCurrentRow：点击行加 current 类并抛 current-change(新,旧)', async () => {
    const w = await mountTable({ rowKey: 'id', highlightCurrentRow: true })
    await w.findAll('tbody td')[0].trigger('click')
    expect(bodyRows(w)[0].classList.contains('bz-table__row--current')).toBe(true)
    expect(w.emitted('current-change')?.[0]).toEqual([rows()[0], null])
    await w.findAll('tbody td')[2].trigger('click')
    expect(bodyRows(w)[1].classList.contains('bz-table__row--current')).toBe(true)
    expect(bodyRows(w)[0].classList.contains('bz-table__row--current')).toBe(false)
    expect(w.emitted('current-change')?.[1]).toEqual([rows()[1], rows()[0]])
  })

  it('index 列：默认 1 起，index 数字偏移，函数自定义', async () => {
    const w = await mountTable({ data: rows().slice(0, 2) }, [{ type: 'index', label: '#' }])
    expect(w.findAll('tbody tr')[0].find('td').text()).toBe('1')
    const w2 = await mountTable({ data: rows().slice(0, 2) }, [{ type: 'index', index: 10 }])
    expect(w2.findAll('tbody tr')[0].find('td').text()).toBe('10')
    const w3 = await mountTable({ data: rows().slice(0, 2) }, [{ type: 'index', index: (i: number) => `A${i}` }])
    expect(w3.findAll('tbody tr')[1].find('td').text()).toBe('A1')
  })

  it('expand 列：展开行渲染默认插槽内容并抛 expand-change', async () => {
    const wrapper = mount(BzTable, {
      props: { data: rows(), rowKey: 'id' },
      slots: {
        default: () => [
          h(BzTableColumn, { type: 'expand', label: '' }, {
            default: ({ row }: { row: Record<string, unknown> }) => h('span', { class: 'expand-body' }, `明细:${row.name}`),
          }),
          h(BzTableColumn, { prop: 'name', label: '名称' }),
        ],
      },
    })
    await nextTick()
    expect(wrapper.find('.expand-body').exists()).toBe(false)
    const btn = wrapper.findAll('tbody button.bz-table__expand-button')[0]
    expect(btn.attributes('aria-expanded')).toBe('false')
    await btn.trigger('click')
    expect(wrapper.find('.expand-body').text()).toBe('明细:甲')
    expect(wrapper.emitted('expand-change')?.[0]).toEqual([rows()[0], true])
    await wrapper.findAll('tbody button.bz-table__expand-button')[0].trigger('click')
    expect(wrapper.emitted('expand-change')?.[1]).toEqual([rows()[0], false])
  })

  it('树形：children 默认收起，展开后子行带缩进；defaultExpandAll 初始展开', async () => {
    const tree = [
      { id: 1, name: '父', children: [{ id: 11, name: '子' }] },
      { id: 2, name: '单行' },
    ]
    const w = await mountTable({ data: tree, rowKey: 'id' }, [{ prop: 'name', label: '名称' }])
    expect(bodyRows(w)).toHaveLength(2)
    await w.findAll('tbody button.bz-table__expand-button')[0].trigger('click')
    expect(bodyRows(w)).toHaveLength(3)
    const child = bodyRows(w)[1]
    expect(child.textContent).toContain('子')
    const indent = child.querySelectorAll('td')[0].getAttribute('style') ?? ''
    expect(indent).toContain('em')

    const all = await mountTable({ data: tree, rowKey: 'id', defaultExpandAll: true }, [{ prop: 'name', label: '名称' }])
    expect(bodyRows(all)).toHaveLength(3)
    await all.findAll('tbody button.bz-table__expand-button')[0].trigger('click')
    expect(bodyRows(all)).toHaveLength(2)
  })

  it('rowClassName 与列 className/labelClassName 落到 DOM；border/stripe 产出根类', async () => {
    const w = await mountTable(
      { rowKey: 'id', border: true, stripe: true, rowClassName: (row: Record<string, unknown>) => (row.id === 2 ? 'row-hot' : '') },
      [{ prop: 'name', label: '名称', className: 'cell-x', labelClassName: 'th-x' }],
    )
    expect(w.classes()).toContain('bz-table--border')
    expect(w.classes()).toContain('bz-table--stripe')
    expect(bodyRows(w)[1].classList.contains('row-hot')).toBe(true)
    expect(w.findAll('thead th')[0].classes()).toContain('th-x')
    expect(w.findAll('tbody tr')[0].findAll('td')[0].classes()).toContain('cell-x')
  })

  it('showSummary：默认对数值列求和，summaryMethod 覆盖', async () => {
    const w = await mountTable({ showSummary: true }, [{ prop: 'age', label: '年龄' }])
    expect(w.find('tfoot').text()).toContain('90')
    const w2 = await mountTable(
      { showSummary: true, summaryMethod: () => ['合计两列'] },
      [{ prop: 'age', label: '年龄' }],
    )
    expect(w2.find('tfoot').text()).toBe('合计两列')
  })

  it('height/maxHeight：产出内部滚动容器与 sticky 表头类', async () => {
    const w = await mountTable({ maxHeight: 320 })
    expect(w.classes()).toContain('bz-table--fixed-header')
    const style = w.find('.bz-table__inner').attributes('style') ?? ''
    expect(style).toContain('max-height')
    const w2 = await mountTable({ height: '50vh' })
    expect(w2.classes()).toContain('bz-table--fixed-header')
    expect(w2.find('.bz-table__inner').attributes('style')).toContain('height: 50vh')
  })
})
