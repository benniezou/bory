import { describe, it, expect, beforeEach, afterEach, vi } from 'vitest'
import { defineComponent, h, nextTick, ref } from 'vue'
import { mount, enableAutoUnmount } from '@vue/test-utils'
import ErpPagination from '../../src/components/BzErp/ErpPagination/ErpPagination.vue'
import ErpDataTable from '../../src/components/BzErp/ErpDataTable/ErpDataTable.vue'
import BzEmpty from '../../src/components/Bz/BzEmpty/BzEmpty.vue'
import type { ErpTableColumn } from '../../src/components/BzErp/ErpDataTable/ErpDataTable.types.ts'
import { initBzTestAppearance, flushUi, setNativeChecked } from './bz-helpers'

enableAutoUnmount(afterEach)

function selectOptionByText(text: string): HTMLElement {
  const option = Array.from(document.body.querySelectorAll('.bz-popper [role="option"]')).find(
    (el) => el.textContent?.trim() === text,
  )
  if (!option) throw new Error(`option not found: ${text}`)
  return option as HTMLElement
}

describe('ErpPagination', () => {
  beforeEach(() => {
    initBzTestAppearance()
  })

  afterEach(() => {
    document.body.innerHTML = ''
  })

  it('归一化参数并通过 expose 暴露；渲染总数、aria-current 与边界禁用', () => {
    const wrapper = mount(ErpPagination, {
      props: { total: 95, page: 10, pageSize: 10 },
    })
    expect(wrapper.attributes('aria-label')).toBe('分页')
    expect(wrapper.find('.bz-erp-pagination__total').text()).toContain('共 95 条')
    expect(wrapper.find('[aria-current="page"]').text().trim()).toBe('10')
    expect(wrapper.find('[aria-label="上一页"]').attributes('disabled')).toBeUndefined()
    expect(wrapper.find('[aria-label="下一页"]').attributes('disabled')).toBeDefined()
    const exposed = (wrapper.vm as unknown as { normalized: { page: number; maxPage: number; total: number; pageSize: number } }).normalized
    expect(exposed).toEqual({ total: 95, pageSize: 10, maxPage: 10, page: 10 })

    const clamped = mount(ErpPagination, {
      props: { total: 12, page: -3, pageSize: 0, showTotal: false },
    })
    const vm = clamped.vm as unknown as { normalized: { page: number; pageSize: number; maxPage: number } }
    expect(vm.normalized).toMatchObject({ page: 1, pageSize: 10, maxPage: 2 })
    expect(clamped.find('.bz-erp-pagination__total').exists()).toBe(false)
    expect(clamped.find('[aria-label="上一页"]').attributes('disabled')).toBeDefined()
    expect(clamped.find('[aria-label="下一页"]').attributes('disabled')).toBeUndefined()
  })

  it('页码项包含省略号 aria-hidden；点击页码/上一页/下一页 emit update:page 与 change，同页不 emit', async () => {
    const wrapper = mount(ErpPagination, {
      props: { total: 100, page: 5, pageSize: 10 },
    })
    expect(wrapper.findAll('.bz-erp-pagination__ellipsis')).toHaveLength(2)
    for (const ellipsis of wrapper.findAll('.bz-erp-pagination__ellipsis')) {
      expect(ellipsis.attributes('aria-hidden')).toBe('true')
    }
    const labels = wrapper
      .findAll('.bz-erp-pagination__pages button')
      .map((button) => button.attributes('aria-label'))
    expect(labels).toEqual([
      '上一页',
      '第 1 页',
      '第 4 页',
      '第 5 页',
      '第 6 页',
      '第 10 页',
      '下一页',
    ])

    await wrapper.find('[aria-label="第 6 页"]').trigger('click')
    expect(wrapper.emitted('update:page')?.[0]).toEqual([6])
    expect(wrapper.emitted('change')?.[0]).toEqual([{ page: 6, pageSize: 10 }])

    await wrapper.find('[aria-label="上一页"]').trigger('click')
    expect(wrapper.emitted('update:page')?.[1]).toEqual([4])

    await wrapper.find('[aria-label="下一页"]').trigger('click')
    expect(wrapper.emitted('update:page')?.[2]).toEqual([6])

    await wrapper.find('[aria-current="page"]').trigger('click')
    expect(wrapper.emitted('update:page')).toHaveLength(3)
    expect(wrapper.emitted('change')).toHaveLength(3)
  })

  it('受控 Host 切换每页条数：重置第 1 页并只触发一次 change，更新后的页码与选择值生效', async () => {
    const changes: Array<{ page: number; pageSize: number }> = []
    const Host = defineComponent({
      setup() {
        const page = ref(3)
        const pageSize = ref(10)
        return () =>
          h(ErpPagination, {
            total: 95,
            page: page.value,
            pageSize: pageSize.value,
            onChange: (payload: { page: number; pageSize: number }) => changes.push(payload),
            'onUpdate:page': (value: number) => {
              page.value = value
            },
            'onUpdate:pageSize': (value: number) => {
              pageSize.value = value
            },
          })
      },
    })
    const wrapper = mount(Host, { attachTo: document.body })
    expect(wrapper.find('[aria-current="page"]').text().trim()).toBe('3')

    await wrapper.find('.bz-select__trigger').trigger('click')
    await nextTick()
    selectOptionByText('20 条/页').dispatchEvent(new MouseEvent('click', { bubbles: true }))
    await flushUi()

    expect(changes).toEqual([{ page: 1, pageSize: 20 }])
    expect(wrapper.find('[aria-current="page"]').text().trim()).toBe('1')
    expect(wrapper.find('.bz-erp-pagination__size .bz-select__value').text()).toBe('20 条/页')
    expect(wrapper.find('.bz-erp-pagination__total').text()).toContain('共 95 条')
  })

  it('跳页输入：合法 Enter 更新并 emit；受控更新后 blur 不重复；非法值恢复当前页且不 emit', async () => {
    const pageChanges: number[] = []
    const changes: Array<{ page: number; pageSize: number }> = []
    const Host = defineComponent({
      setup() {
        const page = ref(2)
        return () =>
          h(ErpPagination, {
            total: 100,
            page: page.value,
            pageSize: 10,
            showJumper: true,
            'onUpdate:page': (value: number) => {
              pageChanges.push(value)
              page.value = value
            },
            onChange: (payload: { page: number; pageSize: number }) => changes.push(payload),
          })
      },
    })
    const wrapper = mount(Host, { attachTo: document.body })
    const input = wrapper.find('.bz-erp-pagination__jumper input')
    expect(input.attributes('aria-label')).toBe('跳转到页码')
    expect(input.attributes('id')).toBeTruthy()
    expect(input.attributes('name')).toBe('page')

    await input.setValue('4')
    await input.trigger('keydown', { key: 'Enter' })
    await flushUi()
    expect(pageChanges).toEqual([4])
    expect(changes).toEqual([{ page: 4, pageSize: 10 }])

    await input.trigger('blur')
    await flushUi()
    expect(pageChanges).toEqual([4])
    expect(changes).toHaveLength(1)

    for (const invalid of ['abc', '0', '11', '', '1.5']) {
      await input.setValue(invalid)
      await input.trigger('keydown', { key: 'Enter' })
      expect(pageChanges).toEqual([4])
      expect((input.element as HTMLInputElement).value).toBe('4')
    }

    await input.setValue('1')
    await input.trigger('blur')
    await flushUi()
    expect(pageChanges).toEqual([4, 1])
    expect(wrapper.find('[aria-current="page"]').text().trim()).toBe('1')
  })

  it('disabled / loading 阻断操作并暴露 ARIA 状态；showJumper 与 pageSizes 可隐藏', async () => {
    const wrapper = mount(ErpPagination, {
      props: {
        total: 50,
        page: 2,
        pageSize: 10,
        loading: true,
        showJumper: true,
        disabled: true,
        pageSizes: [],
      },
    })
    expect(wrapper.attributes('aria-disabled')).toBe('true')
    expect(wrapper.attributes('aria-busy')).toBe('true')
    expect(wrapper.find('.bz-erp-pagination__status[role="status"]').text()).toContain('加载中')
    expect(wrapper.find('.bz-erp-pagination__size').exists()).toBe(false)
    expect(wrapper.find('.bz-erp-pagination__jumper').exists()).toBe(true)

    await wrapper.find('[aria-label="第 3 页"]').trigger('click')
    await wrapper.find('[aria-label="下一页"]').trigger('click')
    const input = wrapper.find('.bz-erp-pagination__jumper input')
    expect((input.element as HTMLInputElement).disabled).toBe(true)
    expect((input.element as HTMLInputElement).value).toBe('2')
    await input.trigger('keydown', { key: 'Enter' })
    await input.trigger('blur')
    await flushUi()
    expect(wrapper.emitted('update:page')).toBeUndefined()
    expect(wrapper.emitted('change')).toBeUndefined()

    await wrapper.setProps({ loading: false, disabled: false, showJumper: false })
    expect(wrapper.attributes('aria-busy')).toBeUndefined()
    expect(wrapper.find('.bz-erp-pagination__status').exists()).toBe(false)
    expect(wrapper.find('.bz-erp-pagination__jumper').exists()).toBe(false)
    await wrapper.find('[aria-label="第 3 页"]').trigger('click')
    expect(wrapper.emitted('update:page')?.[0]).toEqual([3])
  })
})

type Row = Record<string, unknown>

const ROWS: Row[] = [
  { id: 'r1', name: '苹果', amount: 1234.5, qty: 2, status: 'draft', code: 'A-01', createdAt: '2026-01-02' },
  { id: 'r2', name: '香蕉', amount: 200, qty: 10, status: 'completed', code: '', createdAt: new Date(2026, 0, 1), locked: true },
  { id: 'r3', name: '橙子', amount: null, qty: null, status: 'ghost', code: 'C-3', createdAt: null },
]

const STATUS_MAP = {
  draft: { label: '草稿', tone: 'neutral' as const },
  completed: { label: '完成', tone: 'success' as const, icon: '✓' },
}

const COLUMNS: ErpTableColumn<Row>[] = [
  { key: 'index', title: '序号', type: 'index', width: 60 },
  { key: 'name', title: '名称', sortable: true, minWidth: 120 },
  { key: 'amount', title: '金额', type: 'money', precision: 2, sortable: true },
  { key: 'qty', title: '数量', type: 'number' },
  { key: 'status', title: '状态', type: 'status', statusMap: STATUS_MAP },
  { key: 'code', title: '编码', type: 'code' },
  { key: 'createdAt', title: '创建日期', type: 'date' },
]

function rowTexts(wrapper: ReturnType<typeof mount>): string[][] {
  return wrapper
    .findAll('.bz-erp-data-table__row')
    .map((row) => row.findAll('.bz-erp-data-table__cell').map((cell) => cell.text().trim()))
}

function rowCheckboxes(wrapper: ReturnType<typeof mount>): HTMLInputElement[] {
  return wrapper
    .findAll('.bz-erp-data-table__row input[type="checkbox"]')
    .map((w) => w.element as HTMLInputElement)
}

function headerCheckbox(wrapper: ReturnType<typeof mount>): HTMLInputElement {
  return wrapper.find('thead input[type="checkbox"]').element as HTMLInputElement
}

describe('ErpDataTable', () => {
  beforeEach(() => {
    initBzTestAppearance()
  })

  afterEach(() => {
    document.body.innerHTML = ''
  })

  it('原生 table 语义、列宽对齐、格式化单元格、状态标签与 code aria-label', () => {
    const wrapper = mount(ErpDataTable, {
      props: { data: ROWS, columns: COLUMNS, ariaLabel: '订单列表' },
    })
    expect(wrapper.find('table').attributes('aria-label')).toBe('订单列表')
    expect(wrapper.findAll('thead th').every((th) => th.attributes('scope') === 'col')).toBe(true)
    expect(wrapper.findAll('thead th').map((th) => th.text().replace(/↕|↑|↓/g, '').trim())).toEqual([
      '序号',
      '名称',
      '金额',
      '数量',
      '状态',
      '编码',
      '创建日期',
    ])

    const ths = wrapper.findAll('thead th')
    expect(ths[0].attributes('style')).toContain('width: 60px')
    expect(ths[0].attributes('style')).toContain('text-align: center')
    expect(ths[1].attributes('style')).toContain('min-width: 120px')
    expect(ths[1].attributes('style')).toContain('text-align: left')
    expect(ths[2].attributes('style')).toContain('text-align: right')
    expect(ths[4].attributes('style')).toContain('text-align: center')
    expect(ths[6].attributes('style')).toContain('text-align: center')

    expect(rowTexts(wrapper)).toEqual([
      ['1', '苹果', '1,234.50', '2', '草稿', 'A-01', '2026-01-02 00:00:00'],
      ['2', '香蕉', '200.00', '10', '✓完成', '—', '2026-01-01 00:00:00'],
      ['3', '橙子', '—', '—', 'ghost', 'C-3', '—'],
    ])
    const statuses = wrapper.findAll('.bz-erp-data-table__status')
    expect(statuses[0].classes()).toContain('bz-erp-data-table__status--neutral')
    expect(statuses[0].find('.bz-erp-data-table__status-dot').exists()).toBe(true)
    expect(statuses[1].classes()).toContain('bz-erp-data-table__status--success')
    expect(statuses[1].find('.bz-erp-data-table__status-icon').text()).toBe('✓')
    expect(statuses[2].classes()).toContain('bz-erp-data-table__status--neutral')
    expect(wrapper.findAll('.bz-erp-data-table__number')).toHaveLength(6)
    const codes = wrapper.findAll('.bz-erp-data-table__code')
    expect(codes[0].attributes('aria-label')).toBe('编码：A-01')
    expect(codes[1].attributes('aria-label')).toBe('编码为空')
    expect(codes[1].text()).toBe('—')
  })

  it('formatter 优先于内置格式化，header-*/cell-* 插槽覆盖默认渲染', () => {
    const columns: ErpTableColumn<Row>[] = [
      { key: 'name', title: '名称', formatter: (value) => `[${String(value)}]` },
      {
        key: 'amount',
        title: '金额',
        type: 'money',
        formatter: (value) => (value === null ? '空' : '固定'),
      },
      {
        key: 'status',
        title: '状态',
        type: 'status',
        formatter: (value) => `S:${String(value)}`,
      },
    ]
    const wrapper = mount(ErpDataTable, {
      props: { data: ROWS, columns },
      slots: {
        'header-name': ({ column }: { column: { title: string } }) =>
          h('em', { class: 'custom-header' }, `H:${column.title}`),
        'cell-name': ({ row }: { row: Row }) => h('strong', { class: 'custom-cell' }, `C:${String(row.name)}`),
      },
    })
    expect(wrapper.find('.custom-header').text()).toBe('H:名称')
    expect(wrapper.findAll('.custom-cell').map((el) => el.text())).toEqual(['C:苹果', 'C:香蕉', 'C:橙子'])
    expect(rowTexts(wrapper).map((cells) => cells[1])).toEqual(['固定', '固定', '空'])
    expect(rowTexts(wrapper).map((cells) => cells[2])).toEqual(['S:draft', 'S:completed', 'S:ghost'])
    expect(wrapper.find('.bz-erp-data-table__status').exists()).toBe(false)
  })

  it('本地排序按 asc → desc → none 循环，同步 aria-sort、指示符与行顺序并 emit sort-change', async () => {
    const wrapper = mount(ErpDataTable, {
      props: {
        data: ROWS,
        columns: [
          { key: 'id', title: 'ID' },
          { key: 'name', title: '名称', sortable: true },
        ] satisfies ErpTableColumn<Row>[],
      },
    })
    const nameTh = () => wrapper.findAll('thead th')[1]
    expect(nameTh().attributes('aria-sort')).toBe('none')
    expect(wrapper.findAll('thead th')[0].attributes('aria-sort')).toBeUndefined()
    expect(nameTh().find('.bz-erp-data-table__sort-indicator').text()).toBe('↕')

    await nameTh().find('.bz-erp-data-table__sort').trigger('click')
    expect(wrapper.emitted('sort-change')?.[0]).toEqual([{ key: 'name', order: 'asc' }])
    expect(nameTh().attributes('aria-sort')).toBe('ascending')
    expect(nameTh().find('.bz-erp-data-table__sort-indicator').text()).toBe('↑')
    expect(rowTexts(wrapper).map((cells) => cells[1])).toEqual(['橙子', '苹果', '香蕉'])

    await nameTh().find('.bz-erp-data-table__sort').trigger('click')
    expect(wrapper.emitted('sort-change')?.[1]).toEqual([{ key: 'name', order: 'desc' }])
    expect(nameTh().attributes('aria-sort')).toBe('descending')
    expect(nameTh().find('.bz-erp-data-table__sort-indicator').text()).toBe('↓')
    expect(rowTexts(wrapper).map((cells) => cells[1])).toEqual(['香蕉', '苹果', '橙子'])

    await nameTh().find('.bz-erp-data-table__sort').trigger('click')
    expect(wrapper.emitted('sort-change')?.[2]).toEqual([{ key: 'name', order: null }])
    expect(nameTh().attributes('aria-sort')).toBe('none')
    expect(nameTh().find('.bz-erp-data-table__sort-indicator').text()).toBe('↕')
    expect(rowTexts(wrapper).map((cells) => cells[1])).toEqual(['苹果', '香蕉', '橙子'])
  })

  it('defaultSort 初始排序（空值始终置后）；custom 排序只 emit 不改本地顺序', () => {
    const wrapper = mount(ErpDataTable, {
      props: {
        data: ROWS,
        columns: [{ key: 'amount', title: '金额', type: 'money', sortable: true }] satisfies ErpTableColumn<Row>[],
        defaultSort: { key: 'amount', order: 'desc' },
      },
    })
    expect(rowTexts(wrapper).map((cells) => cells[0])).toEqual(['1,234.50', '200.00', '—'])
    expect(wrapper.find('thead th').attributes('aria-sort')).toBe('descending')

    const custom = mount(ErpDataTable, {
      props: {
        data: ROWS,
        columns: [{ key: 'name', title: '名称', sortable: 'custom' }] satisfies ErpTableColumn<Row>[],
      },
    })
    expect(custom.find('thead th').attributes('aria-sort')).toBe('none')
  })

  it('custom 排序只 emit sort-change，不改变本地行顺序', async () => {
    const wrapper = mount(ErpDataTable, {
      props: {
        data: ROWS,
        columns: [{ key: 'name', title: '名称', sortable: 'custom' }] satisfies ErpTableColumn<Row>[],
      },
    })
    await wrapper.find('.bz-erp-data-table__sort').trigger('click')
    expect(wrapper.emitted('sort-change')?.[0]).toEqual([{ key: 'name', order: 'asc' }])
    expect(wrapper.find('thead th').attributes('aria-sort')).toBe('ascending')
    expect(wrapper.find('.bz-erp-data-table__sort-indicator').text()).toBe('↑')
    expect(rowTexts(wrapper).map((cells) => cells[0])).toEqual(['苹果', '香蕉', '橙子'])
  })

  it('非受控选择：单行/全选/取消全选、跳过禁用行、半选 indeterminate、selection-change rows 与 row-click', async () => {
    const rowClicks: Array<[Row, number]> = []
    const wrapper = mount(ErpDataTable, {
      props: {
        data: ROWS,
        columns: [{ key: 'name', title: '名称' }] satisfies ErpTableColumn<Row>[],
        selectable: true,
        rowSelectable: (row: Row) => !row.locked,
        onRowClick: (row: Row, index: number) => rowClicks.push([row, index]),
      },
    })
    const inputs = rowCheckboxes(wrapper)
    expect(inputs).toHaveLength(3)
    expect(inputs.map((input) => input.getAttribute('aria-label'))).toEqual([
      '选择行 r1',
      '选择行 r2',
      '选择行 r3',
    ])
    expect(inputs[1].disabled).toBe(true)
    expect(headerCheckbox(wrapper).getAttribute('aria-label')).toBe('全选')

    setNativeChecked(inputs[0], true)
    await nextTick()
    expect(wrapper.emitted('update:selectedRowKeys')?.[0]).toEqual([['r1']])
    expect(wrapper.emitted('selection-change')?.[0]).toEqual([['r1'], [ROWS[0]]])
    expect(inputs[0].checked).toBe(true)
    expect(wrapper.findAll('.bz-erp-data-table__row')[0].attributes('aria-selected')).toBe('true')
    expect(wrapper.findAll('.bz-erp-data-table__row')[1].attributes('aria-selected')).toBe('false')
    expect(headerCheckbox(wrapper).indeterminate).toBe(true)

    const selectCell = wrapper.findAll('.bz-erp-data-table__row')[0].find('.bz-erp-data-table__select-cell')
    await selectCell.trigger('click')
    expect(rowClicks).toHaveLength(0)

    await wrapper.findAll('.bz-erp-data-table__row')[0].findAll('.bz-erp-data-table__cell')[0].trigger('click')
    expect(rowClicks).toHaveLength(1)
    expect(rowClicks[0][0]).toEqual(ROWS[0])
    expect(rowClicks[0][1]).toBe(0)

    setNativeChecked(headerCheckbox(wrapper), true)
    await nextTick()
    expect(wrapper.emitted('update:selectedRowKeys')?.[1]).toEqual([['r1', 'r3']])
    expect(wrapper.emitted('selection-change')?.[1]).toEqual([['r1', 'r3'], [ROWS[0], ROWS[2]]])
    expect(headerCheckbox(wrapper).checked).toBe(true)
    expect(headerCheckbox(wrapper).indeterminate).toBe(false)

    setNativeChecked(headerCheckbox(wrapper), false)
    await nextTick()
    expect(wrapper.emitted('update:selectedRowKeys')?.[2]).toEqual([[]])
    expect(wrapper.emitted('selection-change')?.[2]).toEqual([[], []])
  })

  it('受控 selectedRowKeys 不因内部选择改变 DOM；选择事件仍按受控值 + 点击键 emit', async () => {
    const wrapper = mount(ErpDataTable, {
      props: {
        data: ROWS,
        columns: [{ key: 'name', title: '名称' }] satisfies ErpTableColumn<Row>[],
        selectable: true,
        selectedRowKeys: ['r1'],
        rowSelectable: (row: Row) => !row.locked,
      },
    })
    const inputs = rowCheckboxes(wrapper)
    expect(inputs[0].checked).toBe(true)
    expect(headerCheckbox(wrapper).indeterminate).toBe(true)

    setNativeChecked(inputs[2], true)
    await nextTick()
    expect(wrapper.emitted('update:selectedRowKeys')?.[0]).toEqual([['r1', 'r3']])
    expect(inputs[2].checked).toBe(false)
    expect(inputs[0].checked).toBe(true)

    setNativeChecked(headerCheckbox(wrapper), true)
    await nextTick()
    expect(wrapper.emitted('update:selectedRowKeys')?.[1]).toEqual([['r1', 'r3']])
    expect(inputs[2].checked).toBe(false)
  })

  it('rowKey 缺失时回退索引作为选择键；loading/禁用行阻止选择', async () => {
    const rows: Row[] = [{ name: '无 id 行 A' }, { name: '无 id 行 B' }]
    const wrapper = mount(ErpDataTable, {
      props: {
        data: rows,
        columns: [{ key: 'name', title: '名称' }] satisfies ErpTableColumn<Row>[],
        selectable: true,
      },
    })
    expect(wrapper.find('thead input').attributes('aria-label')).toBe('全选')
    const inputs = rowCheckboxes(wrapper)
    expect(inputs.map((input) => input.getAttribute('aria-label'))).toEqual(['选择行 0', '选择行 1'])
    setNativeChecked(inputs[1], true)
    await nextTick()
    expect(wrapper.emitted('update:selectedRowKeys')?.[0]).toEqual([[1]])
    expect(wrapper.emitted('selection-change')?.[0]).toEqual([[1], [rows[1]]])

    await wrapper.setProps({ loading: true })
    await nextTick()
    const loadingInputs = rowCheckboxes(wrapper)
    expect(loadingInputs.every((input) => input.disabled)).toBe(true)
    expect(headerCheckbox(wrapper).disabled).toBe(true)
    setNativeChecked(loadingInputs[0], true)
    await nextTick()
    expect(wrapper.emitted('update:selectedRowKeys')).toHaveLength(1)
    expect(wrapper.emitted('selection-change')).toHaveLength(1)
  })

  it('loading 与 error/empty 状态：状态行、role、colspan、重试按钮、错误/空插槽', async () => {
    const loading = mount(ErpDataTable, {
      props: {
        data: [],
        columns: [{ key: 'name', title: '名称' }] satisfies ErpTableColumn<Row>[],
        selectable: true,
        loading: true,
        loadingText: '正在加载',
        error: '加载失败',
      },
    })
    expect(loading.find('.bz-erp-data-table__loading[role="status"]').text()).toBe('正在加载')
    expect(loading.find('table').attributes('aria-busy')).toBe('true')
    const loadingRow = loading.find('.bz-erp-data-table__state-row')
    expect(loadingRow.find('.bz-erp-data-table__state-text').attributes('role')).toBe('status')
    expect(loadingRow.find('td').attributes('colspan')).toBe('2')
    expect(loading.find('.bz-erp-data-table__error').exists()).toBe(false)

    const error = mount(ErpDataTable, {
      props: {
        data: ROWS,
        columns: [{ key: 'name', title: '名称' }] satisfies ErpTableColumn<Row>[],
        selectable: true,
        error: '网络异常',
        retryText: '再试一次',
      },
    })
    expect(error.find('table').exists()).toBe(true)
    expect(error.findAll('thead th')).toHaveLength(2)
    const alert = error.find('.bz-erp-data-table__error[role="alert"]')
    expect(alert.text()).toContain('网络异常')
    expect(error.find('.bz-erp-data-table__state-row td').attributes('colspan')).toBe('2')
    expect(error.findAll('.bz-erp-data-table__row')).toHaveLength(0)
    await alert.find('button').trigger('click')
    expect(error.emitted('retry')).toHaveLength(1)

    const empty = mount(ErpDataTable, {
      props: { data: [], columns: [{ key: 'name', title: '名称' }] satisfies ErpTableColumn<Row>[], emptyText: '无记录' },
      slots: { error: () => h('span', { class: 'custom-error' }, '错误插槽') },
    })
    // R-ah-3 起默认空态是 BzEmpty（原为一行 .bz-erp-data-table__state-text 裸文字），
    // 断言口径随之改为锁组件契约：文案进 title，旧裸文字节点不再出现。
    expect(empty.findComponent(BzEmpty).props('title')).toBe('无记录')
    expect(empty.find('.bz-erp-data-table__state-text').exists()).toBe(false)
    expect(empty.find('.custom-error').exists()).toBe(false)

    const custom = mount(ErpDataTable, {
      props: { data: ROWS, columns: [{ key: 'name', title: '名称' }] satisfies ErpTableColumn<Row>[], error: '失败' },
      slots: {
        error: ({ error }: { error: string }) => h('span', { class: 'custom-error' }, `E:${error}`),
        empty: () => h('span', { class: 'custom-empty' }, 'E'),
      },
    })
    expect(custom.find('.custom-error').text()).toBe('E:失败')

    const customEmpty = mount(ErpDataTable, {
      props: { data: [], columns: [{ key: 'name', title: '名称' }] satisfies ErpTableColumn<Row>[] },
      slots: { empty: () => h('span', { class: 'custom-empty' }, '没有数据') },
    })
    expect(customEmpty.find('.custom-empty').text()).toBe('没有数据')
  })

  it('点击排序按钮在排序后行索引重排并触发 row-click 的当前索引', async () => {
    const clicks: number[] = []
    const wrapper = mount(ErpDataTable, {
      props: {
        data: ROWS,
        columns: [{ key: 'name', title: '名称', sortable: true }] satisfies ErpTableColumn<Row>[],
        onRowClick: (_row: Row, index: number) => clicks.push(index),
      },
    })
    await wrapper.find('.bz-erp-data-table__sort').trigger('click')
    await wrapper.findAll('.bz-erp-data-table__row')[2].find('td').trigger('click')
    expect(clicks).toEqual([2])
  })
})
