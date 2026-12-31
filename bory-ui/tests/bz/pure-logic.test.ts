import { describe, it } from 'node:test'
import assert from 'node:assert/strict'
import {
  isEmptyBzFormValue,
  normalizeBzFormRuleList,
  runBzValidationRules,
  type BzFormRule,
} from '../../src/components/Bz/_internal/validation.ts'
import {
  DEFAULT_ERP_STATUS_REGISTRY,
  lookupDefaultErpStatus,
  resolveErpStatus,
} from '../../src/components/BzErp/ErpStatus/status-registry.ts'
import { resolveErpDictItems } from '../../src/components/BzErp/ErpDictTag/dict-resolve.ts'
import {
  formatErpCellText,
  formatErpDate,
  formatErpMoney,
  formatErpNumber,
  getErpRowKey,
  nextErpSort,
  resolveErpCellValue,
  resolveErpStatusCell,
  sortErpEntries,
  sortErpRows,
} from '../../src/components/BzErp/ErpDataTable/table.ts'
import type { ErpTableColumn, ErpTableSort } from '../../src/components/BzErp/ErpDataTable/ErpDataTable.types.ts'
import {
  buildErpPageItems,
  normalizeErpPagination,
} from '../../src/components/BzErp/ErpPagination/pagination.ts'
import {
  clampErpProgress,
  createErpUploadFile,
  exceedsErpUploadSize,
  extractErpUploadUrl,
  matchesErpAccept,
} from '../../src/components/BzErp/ErpUpload/upload.ts'
import * as designSystem from '../../src/design-system/index.ts'

describe('pure logic · validation helpers', () => {
  it('isEmptyBzFormValue 仅将 undefined/null/空串/空数组视为空，0/false/对象均非空', () => {
    for (const empty of [undefined, null, '', []]) {
      assert.equal(isEmptyBzFormValue(empty), true)
    }
    for (const nonEmpty of [0, false, ' ', 'x', [0], { a: 1 }]) {
      assert.equal(isEmptyBzFormValue(nonEmpty), false)
    }
  })

  it('normalizeBzFormRuleList 归一化 undefined/单规则/数组', () => {
    const rule: BzFormRule = { required: true, message: '必填' }
    assert.deepEqual(normalizeBzFormRuleList(undefined), [])
    assert.deepEqual(normalizeBzFormRuleList(rule), [rule])
    const rules = [rule, { min: 2 }]
    assert.equal(normalizeBzFormRuleList(rules), rules)
  })

  it('required：空值按消息/默认文案失败，非空值通过', async () => {
    const rules: BzFormRule[] = [{ required: true }]
    assert.equal(await runBzValidationRules(undefined, rules, {}, '名称'), '名称不能为空')
    assert.equal(await runBzValidationRules('', rules, {}, '名称'), '名称不能为空')
    assert.equal(await runBzValidationRules([], rules, {}, '名称'), '名称不能为空')
    assert.equal(await runBzValidationRules(null, [{ required: true, message: '   ' }], {}, '名称'), '名称不能为空')
    assert.equal(await runBzValidationRules(0, [{ required: true, message: '自定义' }], {}, '数量'), null)
    assert.equal(await runBzValidationRules(false, rules, {}, '开关'), null)
  })

  it('min/max：数值比较大小，数组/字符串比较长度；空值跳过非 required 约束', async () => {
    assert.equal(await runBzValidationRules(3, [{ min: 5 }], {}, '年龄'), '年龄不能小于5')
    assert.equal(await runBzValidationRules(7, [{ max: 5 }], {}, '年龄'), '年龄不能大于5')
    assert.equal(await runBzValidationRules('abc', [{ min: 5 }], {}, '名称'), '名称长度不能少于5')
    assert.equal(await runBzValidationRules('abcdef', [{ max: 3 }], {}, '名称'), '名称长度不能超过3')
    assert.equal(await runBzValidationRules([1, 2], [{ min: 3 }], {}, '标签'), '标签长度不能少于3')
    assert.equal(await runBzValidationRules([1, 2, 3, 4], [{ max: 3 }], {}, '标签'), '标签长度不能超过3')
    assert.equal(await runBzValidationRules(5, [{ min: 5, max: 5 }], {}, '年龄'), null)
    assert.equal(await runBzValidationRules([], [{ min: 1, max: 0 }], {}, '标签'), null)
    assert.equal(await runBzValidationRules(3, [{ min: 5, message: '太小' }], {}, '年龄'), '太小')
  })

  it('pattern：测试前重置 lastIndex，全局正则多次校验不误报；失败使用消息/默认文案', async () => {
    const pattern = /^[a-z]+$/g
    const rules: BzFormRule[] = [{ pattern }]
    assert.equal(await runBzValidationRules('abc', rules, {}, '编码'), null)
    assert.equal(await runBzValidationRules('def', rules, {}, '编码'), null)
    assert.equal(await runBzValidationRules('123', rules, {}, '编码'), '编码格式不正确')
    assert.equal(await runBzValidationRules('123', [{ pattern, message: '仅小写字母' }], {}, '编码'), '仅小写字母')
    assert.equal(await runBzValidationRules('', rules, {}, '编码'), null)
  })

  it('validator：字符串结果、false、异常、异步与 model 透传', async () => {
    const seen: Array<[unknown, Record<string, unknown>]> = []
    const passRule: BzFormRule = {
      validator: async (value, model) => {
        seen.push([value, model])
        return true
      },
    }
    const model = { a: 1 }
    assert.equal(await runBzValidationRules('x', [passRule], model, '字段'), null)
    assert.deepEqual(seen, [['x', model]])

    assert.equal(await runBzValidationRules('x', [{ validator: () => '服务端拒绝' }], model, '字段'), '服务端拒绝')
    assert.equal(
      await runBzValidationRules('x', [{ validator: () => '   ' }], model, '字段'),
      '字段校验失败',
    )
    assert.equal(
      await runBzValidationRules('x', [{ validator: () => false, message: '自定义失败' }], model, '字段'),
      '自定义失败',
    )
    assert.equal(await runBzValidationRules('x', [{ validator: () => false }], model, '字段'), '字段校验失败')
    assert.equal(
      await runBzValidationRules('x', [{ validator: () => { throw new Error('boom') } }], model, '字段'),
      '字段校验失败',
    )
    assert.equal(
      await runBzValidationRules(
        'x',
        [{ validator: async () => { throw new Error('boom') }, message: '异步失败' }],
        model,
        '字段',
      ),
      '异步失败',
    )
  })

  it('按规则声明顺序返回首个错误', async () => {
    const rules: BzFormRule[] = [
      { required: true, message: '先必填' },
      { pattern: /^\d+$/, message: '后格式' },
      { validator: () => '后校验' },
    ]
    assert.equal(await runBzValidationRules('', rules, {}, '字段'), '先必填')
    assert.equal(await runBzValidationRules('abc', rules, {}, '字段'), '后格式')
    const passingPattern: BzFormRule[] = [{ pattern: /^\d+$/ }, { validator: () => '最后失败' }]
    assert.equal(await runBzValidationRules('123', passingPattern, {}, '字段'), '最后失败')
  })
})

describe('pure logic · ErpStatus registry', () => {
  it('默认注册表包含 6 个冻结状态与期望 tone', () => {
    assert.deepEqual(DEFAULT_ERP_STATUS_REGISTRY, {
      draft: { label: '草稿', tone: 'neutral' },
      pending: { label: '待处理', tone: 'warning' },
      approved: { label: '已通过', tone: 'info' },
      completed: { label: '已完成', tone: 'success' },
      rejected: { label: '已驳回', tone: 'danger' },
      cancelled: { label: '已取消', tone: 'neutral' },
    })
  })

  it('lookupDefaultErpStatus 仅 common 域查表，支持数字状态，未知/其他域返回 undefined', () => {
    assert.deepEqual(lookupDefaultErpStatus('draft'), { label: '草稿', tone: 'neutral' })
    assert.deepEqual(lookupDefaultErpStatus('pending', 'common'), { label: '待处理', tone: 'warning' })
    assert.equal(lookupDefaultErpStatus('approved', 'purchase'), undefined)
    assert.equal(lookupDefaultErpStatus('unknown'), undefined)
    assert.equal(lookupDefaultErpStatus(1), undefined)
  })

  it('resolveErpStatus：Provider 优先、label 覆盖不改 tone、unknown 回退 neutral', () => {
    const provider = {
      get: (status: string | number, domain: string) => {
        if (domain === 'purchase' && status === 'approved') {
          return { label: '已审批', tone: 'success' as const, icon: '✓' }
        }
        if (status === 'draft') return { label: 'Provider 草稿', tone: 'danger' as const }
        return undefined
      },
    }
    assert.deepEqual(resolveErpStatus('approved', 'purchase', provider), {
      label: '已审批',
      tone: 'success',
      icon: '✓',
      known: true,
    })
    assert.deepEqual(resolveErpStatus('approved', 'purchase', provider, '已通过(覆盖)'), {
      label: '已通过(覆盖)',
      tone: 'success',
      icon: '✓',
      known: true,
    })
    assert.deepEqual(resolveErpStatus('draft', 'common', provider), {
      label: 'Provider 草稿',
      tone: 'danger',
      icon: undefined,
      known: true,
    })
    assert.deepEqual(resolveErpStatus('completed', 'common', provider, '验收'), {
      label: '验收',
      tone: 'success',
      icon: undefined,
      known: true,
    })
    assert.deepEqual(resolveErpStatus('phantom', 'common', provider, '覆盖未知'), {
      label: '覆盖未知',
      tone: 'neutral',
      known: false,
    })
    assert.deepEqual(resolveErpStatus('phantom', 'common', null), {
      label: 'phantom',
      tone: 'neutral',
      known: false,
    })
  })
})

describe('pure logic · ErpDictTag resolve', () => {
  const options = [
    { label: '启用', value: 'enabled', tone: 'success' as const },
    { label: '停用', value: 'disabled', tone: 'danger' as const },
    { label: '零值', value: 0, tone: 'info' as const },
    { label: '否值', value: false, tone: 'warning' as const },
    { label: '首项', value: 1, tone: 'info' as const },
    { label: '重复', value: 1, tone: 'danger' as const },
  ]

  it('空值/空数组返回空；数组过滤 null/undefined/空串并保留 0/false', () => {
    assert.deepEqual(resolveErpDictItems(null, options), [])
    assert.deepEqual(resolveErpDictItems(undefined, options), [])
    assert.deepEqual(resolveErpDictItems('', options), [])
    assert.deepEqual(resolveErpDictItems([], options), [])
    assert.deepEqual(
      resolveErpDictItems(['enabled', null, undefined, '', 0, false] as never, options).map((item) => item.label),
      ['启用', '零值', '否值'],
    )
  })

  it('字符串按 separator 拆分过滤空项；separator 为空串不拆分；自定义分隔符拼接未匹配', () => {
    assert.deepEqual(
      resolveErpDictItems('enabled,,disabled,', options).map((item) => item.label),
      ['启用', '停用'],
    )
    const noSplit = resolveErpDictItems('enabled|disabled', options, '')
    assert.equal(noSplit.length, 1)
    assert.equal(noSplit[0].label, 'enabled|disabled')
    assert.equal(noSplit[0].matched, false)

    const custom = resolveErpDictItems('enabled|ghost|phantom', options, '|')
    assert.deepEqual(custom.map((item) => item.label), ['启用', 'ghost|phantom'])
    assert.equal(custom[1].tone, 'neutral')
    assert.equal(custom[1].matched, false)
    assert.equal(custom[1].key, 'unmatched')
  })

  it('选项 Map 按 String(value) 匹配、重复 value 取首项，单值 0/false 保留', () => {
    const single = resolveErpDictItems(0, options)
    assert.deepEqual(single, [{ key: 'matched-0-0', label: '零值', tone: 'info', matched: true }])
    assert.deepEqual(resolveErpDictItems(false, options).map((item) => item.label), ['否值'])
    assert.deepEqual(
      resolveErpDictItems('1,2', options).map((item) => item.label),
      ['首项', '2'],
    )
    assert.deepEqual(
      resolveErpDictItems([1, '1'], options).map((item) => item.label),
      ['首项', '首项'],
    )
  })

  it('未匹配项合并为一个 neutral 项，showValue=false 时不输出；全未匹配返回空', () => {
    const hidden = resolveErpDictItems('enabled,ghost,phantom', options, ',', false)
    assert.deepEqual(hidden.map((item) => item.label), ['启用'])
    assert.deepEqual(resolveErpDictItems('ghost,phantom', options, ',', false), [])
    const unmatched = resolveErpDictItems('ghost,phantom', options)
    assert.equal(unmatched.length, 1)
    assert.equal(unmatched[0].label, 'ghost,phantom')
    assert.equal(unmatched[0].matched, false)
  })
})

describe('pure logic · ErpDataTable helpers', () => {
  interface Row {
    id?: string | number | null
    code?: string | null
    name?: string
    amount?: number | string | null
    qty?: number | null
    date?: Date | string | number | null
    status?: string | number | null
    [key: string]: unknown
  }

  const columns: ErpTableColumn<Row>[] = [
    { key: 'index', title: '序号', type: 'index' },
    { key: 'name', title: '名称', sortable: true },
    { key: 'alias', title: '别名', dataIndex: 'name' },
    { key: 'qty', title: '数量', type: 'number', sortable: true, precision: 0 },
    { key: 'amount', title: '金额', type: 'money', sortable: true, precision: 2 },
    { key: 'date', title: '日期', type: 'date', sortable: true },
    { key: 'status', title: '状态', type: 'status' },
    { key: 'code', title: '编码', type: 'code' },
    { key: 'custom', title: '自定义', sortable: 'custom' },
  ]

  it('getErpRowKey：string/number 原值，其他缺失回退索引；resolveErpCellValue 优先 dataIndex', () => {
    assert.equal(getErpRowKey({ id: 'abc' }, 'id', 7), 'abc')
    assert.equal(getErpRowKey({ id: 0 }, 'id', 7), 0)
    assert.equal(getErpRowKey({ id: null }, 'id', 7), 7)
    assert.equal(getErpRowKey({ id: undefined }, 'id', 7), 7)
    assert.equal(getErpRowKey({ id: true }, 'id', 7), 7)
    assert.equal(getErpRowKey({}, 'id', 3), 3)

    assert.equal(resolveErpCellValue({ name: 'x', alias: 'y' }, columns[2]), 'x')
    assert.equal(resolveErpCellValue({ name: 'x' }, columns[0]), undefined)
    assert.equal(
      resolveErpCellValue({ name: 'x' }, { key: 'name', title: '空 dataIndex', dataIndex: '' } as ErpTableColumn<Row>),
      undefined,
    )
  })

  it('formatErpNumber / formatErpMoney：空值、非有限、千分位、精度钳制', () => {
    for (const empty of [null, undefined, '']) {
      assert.equal(formatErpNumber(empty), '—')
    }
    assert.equal(formatErpNumber(1234567), '1,234,567')
    assert.equal(formatErpNumber(-1234567), '-1,234,567')
    assert.equal(formatErpNumber('1234.5678'), '1,234.5678')
    assert.equal(formatErpNumber('001234'), '1,234')
    assert.equal(formatErpNumber(1234.5, 2), '1,234.50')
    assert.equal(formatErpNumber(1234.5, 0), '1,235')
    assert.equal(formatErpNumber(1234.4, -2), '1,234')
    assert.equal(formatErpNumber(1234.5, Number.NaN), '1,235')
    assert.equal(formatErpNumber(1.5, 25), '1.50000000000000000000')
    assert.equal(formatErpNumber(2.5, 20), '2.50000000000000000000')
    assert.equal(formatErpNumber('abc'), 'abc')
    assert.equal(formatErpNumber(Number.POSITIVE_INFINITY), 'Infinity')
    assert.equal(formatErpNumber(0), '0')
    assert.equal(formatErpMoney(1234.5), '1,234.50')
    assert.equal(formatErpMoney(1234.5, 0), '1,235')
    assert.equal(formatErpMoney(null), '—')
  })

  it('formatErpDate：空值/无效 Date、Date/时间戳/date-only/可解析字符串/无效原样', () => {
    for (const empty of [null, undefined, '']) {
      assert.equal(formatErpDate(empty), '—')
    }
    assert.equal(formatErpDate(new Date(Number.NaN)), '—')
    assert.equal(formatErpDate(new Date(2026, 0, 2, 3, 4, 5)), '2026-01-02 03:04:05')
    assert.equal(formatErpDate(new Date(2026, 4, 6, 7, 8, 9).getTime()), '2026-05-06 07:08:09')
    assert.equal(formatErpDate('2026-01-02'), '2026-01-02 00:00:00')
    assert.equal(formatErpDate('2026-01-02 03:04:05'), '2026-01-02 03:04:05')
    assert.equal(formatErpDate('not-a-date'), 'not-a-date')
    assert.equal(formatErpDate(Number.POSITIVE_INFINITY), 'Infinity')
    assert.equal(formatErpDate(true), 'true')
  })

  it('resolveErpStatusCell：空值占位 neutral、statusMap 按 String key 匹配、缺失 tone 回退 neutral', () => {
    assert.deepEqual(resolveErpStatusCell(null), { label: '—', tone: 'neutral' })
    assert.deepEqual(resolveErpStatusCell(undefined), { label: '—', tone: 'neutral' })
    assert.deepEqual(resolveErpStatusCell(''), { label: '—', tone: 'neutral' })
    const map = {
      draft: { label: '草稿' },
      completed: { label: '完成', tone: 'success' as const, icon: '✓' },
      1: { label: '数字一', tone: 'info' as const },
    }
    assert.deepEqual(resolveErpStatusCell('draft', map), {
      label: '草稿',
      tone: 'neutral',
      icon: undefined,
    })
    assert.deepEqual(resolveErpStatusCell('completed', map), {
      label: '完成',
      tone: 'success',
      icon: '✓',
    })
    assert.deepEqual(resolveErpStatusCell(1, map), {
      label: '数字一',
      tone: 'info',
      icon: undefined,
    })
    assert.deepEqual(resolveErpStatusCell('ghost', map), {
      label: 'ghost',
      tone: 'neutral',
    })
  })

  it('formatErpCellText：formatter 优先（null/undefined 转空串），各类型格式化与空值占位', () => {
    const row: Row = {
      code: 'C-01',
      name: '苹果',
      qty: 12,
      amount: '9.5',
      date: '2026-01-02',
      status: 'completed',
    }
    const formatterColumn = { ...columns[1], formatter: () => null }
    assert.equal(formatErpCellText('anything', formatterColumn, row, 0), '')
    const formatterNumber = { ...columns[1], formatter: () => 0 }
    assert.equal(formatErpCellText('anything', formatterNumber, row, 0), '0')
    assert.equal(formatErpCellText('x', { ...columns[1], formatter: () => undefined }, row, 0), '')
    assert.equal(formatErpCellText('x', columns[0], row, 4), '5')
    assert.equal(formatErpCellText('x', columns[1], row, 4), 'x')
    assert.equal(formatErpCellText(12, columns[3], row, 0), '12')
    assert.equal(formatErpCellText(12.6, columns[3], row, 0), '13')
    assert.equal(formatErpCellText('9.5', columns[4], row, 0), '9.50')
    assert.equal(formatErpCellText('2026-01-02', columns[5], row, 0), '2026-01-02 00:00:00')
    assert.equal(formatErpCellText('completed', columns[6], row, 0), 'completed')
    const statusColumn: ErpTableColumn<Row> = {
      ...columns[6],
      statusMap: { completed: { label: '完成', tone: 'success' } },
    }
    assert.equal(formatErpCellText('completed', statusColumn, row, 0), '完成')
    assert.equal(formatErpCellText('C-01', columns[7], row, 0), 'C-01')
    for (const empty of [null, undefined, '']) {
      assert.equal(formatErpCellText(empty, columns[7], row, 0), '—')
      assert.equal(formatErpCellText(empty, columns[1], row, 0), '—')
    }
  })

  it('sortErpEntries：不修改输入、仅 sortable === true 本地排序、空值置后、稳定排序', () => {
    const entries = [
      { row: { name: 'b', qty: 10, amount: '2', date: '2026-01-02' } as Row, sourceIndex: 0 },
      { row: { name: 'a', qty: '2', amount: '10', date: '2025-12-31' } as Row, sourceIndex: 1 },
      { row: { name: null, qty: null, amount: null, date: null } as Row, sourceIndex: 2 },
      { row: { name: 'a', qty: 2, amount: '10', date: new Date('2025-12-31') } as Row, sourceIndex: 3 },
    ]
    const snapshot = JSON.stringify(entries, (_key, value) => (value instanceof Date ? value.toISOString() : value))
    const noSort = sortErpEntries(entries, columns, null)
    assert.deepEqual(noSort, entries)
    assert.notEqual(noSort, entries)
    assert.notEqual(noSort[0], entries[0])

    const custom = sortErpEntries(entries, columns, { key: 'custom', order: 'asc' })
    assert.deepEqual(custom.map((entry) => entry.sourceIndex), [0, 1, 2, 3])
    const unknown = sortErpEntries(entries, columns, { key: 'missing', order: 'asc' })
    assert.deepEqual(unknown.map((entry) => entry.sourceIndex), [0, 1, 2, 3])
    const nullOrder = sortErpEntries(entries, columns, { key: 'name', order: null })
    assert.deepEqual(nullOrder.map((entry) => entry.sourceIndex), [0, 1, 2, 3])

    const ascName = sortErpEntries(entries, columns, { key: 'name', order: 'asc' })
    assert.deepEqual(ascName.map((entry) => entry.row.name ?? null), ['a', 'a', 'b', null])
    assert.deepEqual(ascName.map((entry) => entry.sourceIndex), [1, 3, 0, 2])
    const descName = sortErpEntries(entries, columns, { key: 'name', order: 'desc' })
    assert.deepEqual(descName.map((entry) => entry.row.name ?? null), ['b', 'a', 'a', null])
    assert.deepEqual(descName.map((entry) => entry.sourceIndex), [0, 1, 3, 2])

    const qtyAsc = sortErpEntries(entries, columns, { key: 'qty', order: 'asc' })
    assert.deepEqual(qtyAsc.map((entry) => entry.sourceIndex), [1, 3, 0, 2])
    const amountDesc = sortErpEntries(entries, columns, { key: 'amount', order: 'desc' })
    assert.deepEqual(amountDesc.map((entry) => entry.row.amount ?? null), ['10', '10', '2', null])
    const dateAsc = sortErpEntries(entries, columns, { key: 'date', order: 'asc' })
    assert.deepEqual(
      dateAsc.map((entry) => entry.sourceIndex),
      [1, 3, 0, 2],
    )

    const after = JSON.stringify(entries, (_key, value) => (value instanceof Date ? value.toISOString() : value))
    assert.equal(after, snapshot)
  })

  it('sortErpEntries 文本采用 zh-CN numeric/case-insensitive，比较相同稳定；排序副本重新映射 sourceIndex', () => {
    const rows: Row[] = [
      { id: 'r1', name: 'item10' },
      { id: 'r2', name: 'Item2' },
      { id: 'r3', name: 'item2' },
    ]
    const sortedRows = sortErpRows(rows, columns, { key: 'name', order: 'asc' })
    assert.deepEqual(sortedRows.map((row) => row.id), ['r2', 'r3', 'r1'])
    assert.deepEqual(rows.map((row) => row.id), ['r1', 'r2', 'r3'])

    const zh = sortErpRows(
      [
        { id: 1, name: '苹果' },
        { id: 2, name: '香蕉' },
        { id: 3, name: '橙子' },
      ],
      columns,
      { key: 'name', order: 'asc' },
    )
    assert.deepEqual(zh.map((row) => row.name), ['橙子', '苹果', '香蕉'])
  })

  it('nextErpSort：不同 key/空状态从 asc 开始，asc→desc→null→asc', () => {
    assert.deepEqual(nextErpSort(null, 'name'), { key: 'name', order: 'asc' })
    const asc: ErpTableSort = { key: 'name', order: 'asc' }
    assert.deepEqual(nextErpSort(asc, 'qty'), { key: 'qty', order: 'asc' })
    assert.deepEqual(nextErpSort(asc, 'name'), { key: 'name', order: 'desc' })
    const desc: ErpTableSort = { key: 'name', order: 'desc' }
    assert.deepEqual(nextErpSort(desc, 'name'), { key: 'name', order: null })
    assert.deepEqual(nextErpSort({ key: 'name', order: null }, 'name'), { key: 'name', order: 'asc' })
  })
})

describe('pure logic · ErpPagination helpers', () => {
  it('normalizeErpPagination 安全归一化负值、非有限、非法 pageSize 与页码钳制', () => {
    assert.deepEqual(normalizeErpPagination(100, 2, 10), {
      total: 100,
      pageSize: 10,
      maxPage: 10,
      page: 2,
    })
    assert.deepEqual(normalizeErpPagination(0, 0, 10), {
      total: 0,
      pageSize: 10,
      maxPage: 1,
      page: 1,
    })
    assert.deepEqual(normalizeErpPagination(-5, Number.NaN, 0, 20), {
      total: 0,
      pageSize: 20,
      maxPage: 1,
      page: 1,
    })
    assert.deepEqual(normalizeErpPagination(101, 99, 10), {
      total: 101,
      pageSize: 10,
      maxPage: 11,
      page: 11,
    })
    assert.deepEqual(normalizeErpPagination(99.9, -3, 9.9, 0), {
      total: 99,
      pageSize: 9,
      maxPage: 11,
      page: 1,
    })
    assert.deepEqual(normalizeErpPagination(Number.POSITIVE_INFINITY, 1, Number.POSITIVE_INFINITY, Number.NaN), {
      total: 0,
      pageSize: 10,
      maxPage: 1,
      page: 1,
    })
  })

  it('buildErpPageItems：<=7 全量；>7 首页/末页 + 当前邻域与省略号', () => {
    assert.deepEqual(buildErpPageItems(1, 1), [1])
    assert.deepEqual(buildErpPageItems(3, 7), [1, 2, 3, 4, 5, 6, 7])
    assert.deepEqual(buildErpPageItems(1, 10), [1, 2, 3, 4, 5, 'ellipsis-end', 10])
    assert.deepEqual(buildErpPageItems(4, 10), [1, 2, 3, 4, 5, 'ellipsis-end', 10])
    assert.deepEqual(buildErpPageItems(5, 10), [
      1,
      'ellipsis-start',
      4,
      5,
      6,
      'ellipsis-end',
      10,
    ])
    assert.deepEqual(buildErpPageItems(6, 10), [
      1,
      'ellipsis-start',
      5,
      6,
      7,
      'ellipsis-end',
      10,
    ])
    assert.deepEqual(buildErpPageItems(7, 10), [1, 'ellipsis-start', 6, 7, 8, 9, 10])
    assert.deepEqual(buildErpPageItems(10, 10), [1, 'ellipsis-start', 6, 7, 8, 9, 10])
    assert.deepEqual(buildErpPageItems(5, 9), [
      1,
      'ellipsis-start',
      4,
      5,
      6,
      'ellipsis-end',
      9,
    ])
    assert.deepEqual(buildErpPageItems(6, 9), [1, 'ellipsis-start', 5, 6, 7, 8, 9])
  })
})

describe('pure logic · ErpUpload helpers', () => {
  it('matchesErpAccept：空 accept 通过，扩展名/MIME 通配/精确 MIME/无点 token 大小写不敏感', () => {
    assert.equal(matchesErpAccept('a.txt', 'text/plain', undefined), true)
    assert.equal(matchesErpAccept('a.txt', 'text/plain', '  '), true)
    assert.equal(matchesErpAccept('A.TXT', 'text/plain', '.txt'), true)
    assert.equal(matchesErpAccept('a.pdf', 'application/pdf', '.txt,.pdf'), true)
    assert.equal(matchesErpAccept('a.png', 'image/png', 'image/*'), true)
    assert.equal(matchesErpAccept('a.txt', 'text/plain', 'image/*'), false)
    assert.equal(matchesErpAccept('a.pdf', 'application/pdf', 'application/pdf'), true)
    assert.equal(matchesErpAccept('a.pdf', 'application/pdf', 'text/plain'), false)
    assert.equal(matchesErpAccept('a.txt', undefined, 'image/*'), false)
    assert.equal(matchesErpAccept('a.txt', 'text/plain', 'txt'), true)
    assert.equal(matchesErpAccept('a.txt', 'text/plain', 'text/*, pdf'), true)
    assert.equal(matchesErpAccept('a.txt', 'text/plain', 'image/png, application/pdf'), false)
  })

  it('exceedsErpUploadSize：边界等于不超；undefined/负数/非有限 maxSizeMb 不限制', () => {
    assert.equal(exceedsErpUploadSize(1024 * 1024, 1), false)
    assert.equal(exceedsErpUploadSize(1024 * 1024 + 1, 1), true)
    assert.equal(exceedsErpUploadSize(undefined, 1), false)
    assert.equal(exceedsErpUploadSize(1, 0), true)
    assert.equal(exceedsErpUploadSize(undefined, 0), false)
    assert.equal(exceedsErpUploadSize(10 ** 12, undefined), false)
    assert.equal(exceedsErpUploadSize(10 ** 12, Number.NaN), false)
    assert.equal(exceedsErpUploadSize(10 ** 12, Number.POSITIVE_INFINITY), false)
    assert.equal(exceedsErpUploadSize(10 ** 12, -1), false)
  })

  it('clampErpProgress 与 createErpUploadFile', () => {
    assert.equal(clampErpProgress(-5), 0)
    assert.equal(clampErpProgress(0), 0)
    assert.equal(clampErpProgress(33.3), 33.3)
    assert.equal(clampErpProgress(100), 100)
    assert.equal(clampErpProgress(150), 100)
    assert.equal(clampErpProgress(Number.NaN), 0)
    assert.equal(clampErpProgress(Number.POSITIVE_INFINITY), 0)

    const file = new File(['abc'], 'a.txt', { type: 'text/plain' })
    const created = createErpUploadFile(file, 'bz-upload-1')
    assert.deepEqual(created, {
      uid: 'bz-upload-1',
      name: 'a.txt',
      size: 3,
      type: 'text/plain',
      status: 'ready',
      progress: 0,
      raw: file,
    })
    assert.equal(created.raw, file)
    assert.equal(createErpUploadFile(file, 'u2', 'uploading').status, 'uploading')
  })

  it('extractErpUploadUrl：字符串协议白名单与对象 url 字段', () => {
    assert.equal(extractErpUploadUrl('https://x/a.txt'), 'https://x/a.txt')
    assert.equal(extractErpUploadUrl('  HTTPS://x/a.txt  '), 'HTTPS://x/a.txt')
    assert.equal(extractErpUploadUrl('http://x/a'), 'http://x/a')
    assert.equal(extractErpUploadUrl('blob:abc'), 'blob:abc')
    assert.equal(extractErpUploadUrl('data:text/plain;base64,abc'), 'data:text/plain;base64,abc')
    assert.equal(extractErpUploadUrl('/files/a.txt'), '/files/a.txt')
    assert.equal(extractErpUploadUrl('ftp://x/a'), undefined)
    assert.equal(extractErpUploadUrl('javascript:alert(1)'), undefined)
    assert.equal(extractErpUploadUrl(''), undefined)
    assert.equal(extractErpUploadUrl({ url: '  /files/b.txt  ' }), '/files/b.txt')
    assert.equal(extractErpUploadUrl({ url: '   ' }), undefined)
    assert.equal(extractErpUploadUrl({ url: 123 }), undefined)
    assert.equal(extractErpUploadUrl({ url: 'https://x/ok' , id: 1 }), 'https://x/ok')
    assert.equal(extractErpUploadUrl({ id: 1 }), undefined)
    assert.equal(extractErpUploadUrl(null), undefined)
    assert.equal(extractErpUploadUrl(undefined), undefined)
    assert.equal(extractErpUploadUrl(12), undefined)
    assert.equal(extractErpUploadUrl([]), undefined)
  })
})

describe('pure logic · design-system barrel exports', () => {
  it('design-system/index.ts 可直接在 Node 加载并导出全部 ERP 纯 helper', () => {
    for (const name of [
      'formatErpCellText',
      'formatErpDate',
      'formatErpMoney',
      'formatErpNumber',
      'getErpRowKey',
      'nextErpSort',
      'resolveErpCellValue',
      'resolveErpStatusCell',
      'sortErpEntries',
      'sortErpRows',
      'resolveErpDictItems',
      'buildErpPageItems',
      'normalizeErpPagination',
      'DEFAULT_ERP_STATUS_REGISTRY',
      'lookupDefaultErpStatus',
      'resolveErpStatus',
      'clampErpProgress',
      'createErpUploadFile',
      'exceedsErpUploadSize',
      'extractErpUploadUrl',
      'matchesErpAccept',
    ] as const) {
      assert.ok(name in designSystem, `缺少导出：${name}`)
      assert.notEqual(designSystem[name], undefined, `${name} 不应为 undefined`)
    }
    assert.equal(designSystem.getErpRowKey({ id: 'x' }, 'id', 0), 'x')
    assert.deepEqual(designSystem.normalizeErpPagination(25, 2, 10), {
      total: 25,
      pageSize: 10,
      maxPage: 3,
      page: 2,
    })
    assert.deepEqual(designSystem.resolveErpStatus('approved', 'common', null), {
      label: '已通过',
      tone: 'info',
      icon: undefined,
      known: true,
    })
    assert.equal(designSystem.matchesErpAccept('a.txt', 'text/plain', '.txt'), true)
    assert.deepEqual(designSystem.resolveErpDictItems('enabled', [
      { label: '启用', value: 'enabled', tone: 'success' },
    ]), [{ key: 'matched-0-enabled', label: '启用', tone: 'success', matched: true }])
    assert.ok(designSystem.BZ_TOKEN_TOTAL > 0)
    assert.equal(typeof designSystem.BZ_TOKEN_LAYER_COUNT, 'object')
    const layerCounts = Object.values(designSystem.BZ_TOKEN_LAYER_COUNT)
    assert.ok(layerCounts.length >= 4)
    assert.ok(layerCounts.every((count) => typeof count === 'number' && count > 0))
    assert.equal(designSystem.BZ_TOKEN_DICTIONARY.length, designSystem.BZ_TOKEN_TOTAL)
  })
})
