/**
 * BzDescriptions / BzDescriptionsItem · 行为契约（vitest + jsdom）
 * ---------------------------------------------------------------------------
 * 对标 EP `el-descriptions` / `el-descriptions-item`（主仓实测 405 / 4796 个标签）。
 * 覆盖：column 断行、direction=vertical、border 模式 DOM 语义、label 宽度/对齐、
 *       span 跨列与钳制、空值占位、slot 自定义内容、密度三档接线、无 label 兜底。
 *
 * 判据口径（与普查证据一致）：
 *  · border 模式由父件产出真 `<table>`（列宽/跨列必须整行协同，子件无法独立完成）；
 *  · 非 border 模式由子件自渲染 `dl > div > dt/dd`，断行交给 CSS Grid；
 *  · 空值统一占位 `—`（业务实测 `—` 1276 处 / `-` 829 处），并补屏读文本「无内容」。
 */
import { describe, it, expect, beforeEach, afterEach, vi } from 'vitest'
import { mount, enableAutoUnmount } from '@vue/test-utils'
import { h, nextTick, ref, type VNode } from 'vue'
import { readFileSync } from 'node:fs'
import { join } from 'node:path'
import BzDescriptions from '../../src/components/Bz/BzDescriptions/BzDescriptions.vue'
import BzDescriptionsItem from '../../src/components/Bz/BzDescriptionsItem/BzDescriptionsItem.vue'
import { BORY_UI_ROOT } from '../bz/helpers.ts'
import { initBzTestAppearance } from './bz-helpers.ts'

enableAutoUnmount(afterEach)

type Align = 'left' | 'center' | 'right'

interface ItemSpec {
  label?: string
  span?: number
  align?: Align
  emptyText?: string
  /** 默认插槽内容：字符串/数字按文本处理，函数返回值按节点处理 */
  content?: unknown
  /** #label 插槽内容 */
  labelNode?: unknown
}

function toNodes(value: unknown): unknown[] {
  if (value === undefined) return []
  const resolved = typeof value === 'function' ? (value as () => unknown)() : value
  return Array.isArray(resolved) ? resolved : [resolved]
}

function item(spec: ItemSpec, index: number): VNode {
  const slots: Record<string, () => unknown[]> = {}
  if (spec.content !== undefined) slots.default = () => toNodes(spec.content)
  if (spec.labelNode !== undefined) slots.label = () => toNodes(spec.labelNode)
  return h(
    BzDescriptionsItem,
    {
      key: `item-${index}`,
      label: spec.label,
      span: spec.span,
      align: spec.align,
      emptyText: spec.emptyText,
    },
    Object.keys(slots).length ? slots : undefined,
  )
}

function mountList(props: Record<string, unknown>, specs: ItemSpec[]) {
  return mount(BzDescriptions as never, {
    props: props as never,
    slots: { default: () => specs.map((s, i) => item(s, i)) },
  } as never)
}

const FOUR = [
  { label: '物料编码', content: 'M-1001' },
  { label: '批次', content: 'B7' },
  { label: '数量', content: '120' },
  { label: '状态', content: '已入库' },
]

beforeEach(() => {
  initBzTestAppearance()
})

describe('BzDescriptions · 结构与非 border 语义', () => {
  it('默认 column=3 且非 border 模式输出 dl/dt/dd 定义列表语义', () => {
    const w = mountList({}, [
      { label: '单号', content: 'SO-1' },
      { label: '客户', content: 'abcd' },
    ])
    const list = w.find('dl.bz-descriptions__list')
    expect(list.exists()).toBe(true)
    expect(list.attributes('style')).toContain('repeat(3,')
    expect(w.findAll('dt')).toHaveLength(2)
    expect(w.findAll('dd')).toHaveLength(2)
    expect(w.find('table').exists()).toBe(false)
  })

  it('子件按 span 声明跨列，且 span 大于 column 时被钳到整行', () => {
    const w = mountList({ column: 3 }, [
      { label: '摘要', content: '一段很长的说明', span: 2 },
      { label: '备注', content: 'x', span: 9 },
    ])
    const cells = w.findAll('.bz-descriptions-item')
    expect(cells[0].attributes('style')).toContain('grid-column: span 2;')
    expect(cells[1].attributes('style')).toContain('grid-column: span 3;')
  })

  it('direction=vertical 时子件输出纵向排布修饰类（label 在值上方）', () => {
    const w = mountList({ direction: 'vertical' }, [{ label: '单号', content: 'SO-1' }])
    expect(w.find('.bz-descriptions-item').classes()).toContain('bz-descriptions-item--vertical')
  })

  it('direction=horizontal 时不带 vertical 修饰类', () => {
    const w = mountList({ direction: 'horizontal' }, [{ label: '单号', content: 'SO-1' }])
    expect(w.find('.bz-descriptions-item').classes()).not.toContain('bz-descriptions-item--vertical')
  })
})

describe('BzDescriptions · border 模式表格语义与断行', () => {
  it('column=2 时四项断成两行 tr', () => {
    const w = mountList({ column: 2, border: true }, FOUR)
    const rows = w.findAll('tbody tr')
    expect(rows).toHaveLength(2)
    expect(rows[0].findAll('th')).toHaveLength(2)
    expect(rows[0].findAll('td')).toHaveLength(2)
    expect(rows[1].findAll('th').map((n) => n.text())).toEqual(['数量', '状态'])
  })

  it('column=1 时每单项一行', () => {
    const w = mountList({ column: 1, border: true }, FOUR)
    expect(w.findAll('tbody tr')).toHaveLength(4)
  })

  it('横向表头用 th scope=row，保证「表头指向本行」', () => {
    const w = mountList({ column: 2, border: true }, FOUR)
    for (const th of w.findAll('th')) expect(th.attributes('scope')).toBe('row')
  })

  it('span=2 的内容格 colspan=2*span-1，整行单位数守恒', () => {
    const w = mountList({ column: 3, border: true }, [
      { label: '单号', content: 'SO-1' },
      { label: '摘要', content: '说明', span: 2 },
      { label: '金额', content: '12.50' },
      { label: '税率', content: '13%' },
    ])
    const rows = w.findAll('tbody tr')
    expect(rows).toHaveLength(2)
    expect(rows[0].findAll('td')[1].attributes('colspan')).toBe('3')
    // 每行的 colspan 总和恒等于 2*column：不满行的尾格吃满余量，边框才不会错位
    for (const row of rows) {
      const units =
        row.findAll('th').length +
        row.findAll('td').reduce((sum, td) => sum + Number(td.attributes('colspan') ?? 1), 0)
      expect(units).toBe(6)
    }
  })

  it('span 超过 column 时钳到 column，不会溢出到下一行留洞', () => {
    const w = mountList({ column: 2, border: true }, [{ label: '备注', content: '长文本', span: 5 }])
    const rows = w.findAll('tbody tr')
    expect(rows).toHaveLength(1)
    expect(rows[0].findAll('td')[0].attributes('colspan')).toBe('3')
  })

  it('装不下的项整体换行（不留半空行）', () => {
    const w = mountList({ column: 3, border: true }, [
      { label: 'A', content: 'a', span: 2 },
      { label: 'B', content: 'b', span: 2 },
    ])
    const rows = w.findAll('tbody tr')
    expect(rows).toHaveLength(2)
    expect(rows[0].findAll('th')).toHaveLength(1)
    expect(rows[1].findAll('th')).toHaveLength(1)
  })

  it('direction=vertical 时表头行与数值行分开，表头用 scope=col', () => {
    const w = mountList({ column: 3, border: true, direction: 'vertical' }, [
      { label: '单号', content: 'SO-1' },
      { label: '客户', content: '甲方' },
      { label: '金额', content: '100' },
      { label: '状态', content: '已审' },
    ])
    const rows = w.findAll('tbody tr')
    // 前三项填满一组（label 行 + value 行），第四项另起一组
    expect(rows).toHaveLength(4)
    expect(rows[0].findAll('th')).toHaveLength(3)
    expect(rows[0].findAll('td')).toHaveLength(0)
    for (const th of rows[0].findAll('th')) expect(th.attributes('scope')).toBe('col')
    expect(rows[1].findAll('td').map((td) => td.text())).toEqual(['SO-1', '甲方', '100'])
    expect(rows[2].findAll('th').map((th) => th.text())).toEqual(['状态'])
    expect(rows[3].findAll('td').map((td) => td.text())).toEqual(['已审'])
  })

  it('非 border 模式不得产出 table 元素（两种模式互斥）', () => {
    const w = mountList({ column: 2, border: false }, FOUR)
    expect(w.find('table').exists()).toBe(false)
    expect(w.findAll('dt')).toHaveLength(4)
  })

  it('无 label 的项：表头格标记 blank 且不参与朗读', () => {
    const w = mountList({ column: 2, border: true }, [{ content: '整段说明文本' }])
    const th = w.find('th')
    expect(th.classes()).toContain('bz-descriptions__label--blank')
    expect(th.attributes('aria-hidden')).toBe('true')
    expect(th.text()).toBe('')
  })

  it('v-if 关闭的项不占列位（少一个节点就少一格）', () => {
    const full = mountList({ column: 2, border: true }, FOUR)
    expect(full.findAll('tbody tr')).toHaveLength(2)
    expect(full.findAll('tbody tr')[1].findAll('th')).toHaveLength(2)
    full.unmount()

    const shrunk = mountList({ column: 2, border: true }, FOUR.slice(0, 3))
    const rows = shrunk.findAll('tbody tr')
    expect(rows).toHaveLength(2)
    expect(rows[1].findAll('th')).toHaveLength(1)
    expect(rows[1].findAll('td')[0].attributes('colspan')).toBe('3')
  })

  it('零项时不产出空表格骨架', () => {
    const w = mountList({ border: true }, [])
    expect(w.find('table').exists()).toBe(false)
    expect(w.find('dl').exists()).toBe(false)
    expect(w.find('.bz-descriptions').exists()).toBe(true)
  })
})

describe('BzDescriptions · label 宽度与对齐', () => {
  it('label-width 落到 border 模式的表头格宽度上', () => {
    const w = mountList({ column: 2, border: true, labelWidth: '7em' }, FOUR)
    for (const th of w.findAll('th')) expect(th.attributes('style')).toContain('width: 7em;')
  })

  it('label-align 落到表头格 text-align，且 align 只作用于内容格', () => {
    const w = mountList({ column: 2, border: true, labelAlign: 'right' }, [
      { label: '金额', content: '12.50', align: 'right' },
      { label: '数量', content: '3' },
    ])
    const ths = w.findAll('th')
    expect(ths[0].attributes('style')).toContain('text-align: right;')
    expect(ths[1].attributes('style')).toContain('text-align: right;')
    const tds = w.findAll('td')
    expect(tds[0].attributes('style')).toContain('text-align: right;')
    expect(tds[1].attributes('style') ?? '').not.toContain('text-align')
  })

  it('非 border 模式下 label-width / label-align / align 同样落到 dt / dd', () => {
    const w = mountList({ column: 2, labelWidth: '9em', labelAlign: 'center' }, [
      { label: '金额', content: '1', align: 'right' },
    ])
    expect(w.find('dt').attributes('style')).toContain('width: 9em;')
    expect(w.find('dt').attributes('style')).toContain('text-align: center;')
    expect(w.find('dd').attributes('style')).toContain('text-align: right;')
  })

  it('未给 label-width / align 时不写任何内联尺寸（继承密度令牌即可）', () => {
    const w = mountList({ column: 2, border: true }, [{ label: '单号', content: 'SO-1' }])
    expect(w.find('th').attributes('style') ?? '').toBe('')
    expect(w.find('td').attributes('style') ?? '').toBe('')
  })
})

describe('BzDescriptions · 空值占位', () => {
  it('空字符串 / null / undefined 都落占位符 —，并附屏读文本', () => {
    for (const value of ['', null, undefined]) {
      const w = mountList({ column: 1, border: true }, [{ label: '备注', content: value }])
      const td = w.find('td')
      expect(td.find('.bz-descriptions__empty').text()).toBe('—')
      expect(td.find('.bz-descriptions__empty').attributes('aria-hidden')).toBe('true')
      expect(td.find('.bz-descriptions__empty-alt').text()).toBe('无内容')
      w.unmount()
    }
  })

  it('非 border 模式的空值同样落占位符（两种模式口径一致）', () => {
    const w = mountList({ column: 1 }, [{ label: '备注', content: '' }])
    expect(w.find('dd .bz-descriptions-item__empty').text()).toBe('—')
    expect(w.find('dd .bz-descriptions-item__empty-alt').text()).toBe('无内容')
  })

  it('数字 0 与字符串 "0" 是有效值，不得占位', () => {
    const w = mountList({ column: 2, border: true }, [
      { label: '数量', content: 0 },
      { label: '折扣', content: '0' },
    ])
    for (const td of w.findAll('td')) {
      expect(td.text()).toBe('0')
      expect(td.find('.bz-descriptions__empty').exists()).toBe(false)
    }
  })

  it('插槽里只有空白文本也算空值', () => {
    const w = mountList({ column: 1, border: true }, [{ label: '备注', content: '   ' }])
    expect(w.find('td .bz-descriptions__empty').exists()).toBe(true)
  })

  it('插槽渲染出元素节点时即使无文本也不算空值（图标/标签型内容）', () => {
    const w = mountList({ column: 1, border: true }, [
      { label: '附件', content: () => h('span', { class: 'page-file-icon' }) },
    ])
    expect(w.find('td .bz-descriptions__empty').exists()).toBe(false)
    expect(w.find('td .page-file-icon').exists()).toBe(true)
  })

  it('emptyText 可在容器级与单项级覆盖，空串表示显式不占位', () => {
    const byContainer = mountList({ column: 2, border: true, emptyText: 'N/A' }, [
      { label: 'A', content: '' },
      { label: 'B', content: '' },
    ])
    expect(byContainer.findAll('td .bz-descriptions__empty').map((n) => n.text())).toEqual(['N/A', 'N/A'])
    byContainer.unmount()

    const byItem = mountList({ column: 2, border: true, emptyText: 'N/A' }, [
      { label: 'A', content: '' },
      { label: 'B', content: '', emptyText: '待填' },
    ])
    expect(byItem.findAll('td .bz-descriptions__empty').map((n) => n.text())).toEqual(['N/A', '待填'])
    byItem.unmount()

    const suppressed = mountList({ column: 1, border: true, emptyText: '' }, [{ label: 'A', content: '' }])
    expect(suppressed.find('td').text()).toBe('')
    expect(suppressed.find('.bz-descriptions__empty-alt').exists()).toBe(false)
  })

  it('非 border 模式的 emptyText 覆盖同样生效', () => {
    const w = mountList({ column: 1 }, [{ label: '备注', content: '', emptyText: '待填' }])
    expect(w.find('dd .bz-descriptions-item__empty').text()).toBe('待填')
  })
})

describe('BzDescriptions · 自定义内容保留', () => {
  it('border 模式原样渲染调用方节点（含元素与多节点）', () => {
    const w = mountList({ column: 1, border: true }, [
      { label: '物料', content: () => [h('b', { class: 'page-strong' }, 'M-1'), ' / ', h('i', { class: 'page-unit' }, '件')] },
    ])
    const td = w.find('td')
    expect(td.find('b.page-strong').text()).toBe('M-1')
    expect(td.find('i.page-unit').text()).toBe('件')
    expect(td.text()).toBe('M-1 / 件')
  })

  it('#label 插槽优先于 label 文本（border 与非 border 两条路径都生效）', () => {
    const bordered = mountList({ column: 1, border: true }, [
      { label: '物料', labelNode: () => h('span', { class: 'page-label' }, '物料编码'), content: 'M-1' },
    ])
    expect(bordered.find('th .page-label').text()).toBe('物料编码')
    expect(bordered.find('th').text()).toBe('物料编码')
    bordered.unmount()

    const plain = mountList({ column: 1 }, [
      { label: '物料', labelNode: () => h('span', { class: 'page-label' }, '物料编码'), content: 'M-1' },
    ])
    expect(plain.find('dt .page-label').exists()).toBe(true)
    expect(plain.find('dt').text()).toBe('物料编码')
  })

  it('内容里的响应式数据变化会重排单元格（不是首屏快照）', async () => {
    const filled = ref(true)
    const w = mount(BzDescriptions as never, {
      props: { column: 1, border: true } as never,
      slots: {
        default: () => [
          h(
            BzDescriptionsItem as never,
            { key: 'x', label: '状态' } as never,
            { default: () => [filled.value ? '已审' : ''] } as never,
          ),
        ],
      },
    } as never)
    expect(w.find('td').text()).toBe('已审')
    expect(w.find('td .bz-descriptions__empty-alt').exists()).toBe(false)
    filled.value = false
    await nextTick()
    // jsdom 不跑 CSS，屏读文本也在 text() 里，故分别断言占位符与补语义节点
    expect(w.find('td .bz-descriptions__empty').text()).toBe('—')
    expect(w.find('td .bz-descriptions__empty-alt').text()).toBe('无内容')
  })

  it('嵌套的 BzDescriptions 子项归内层所有，外层不得抢节点', () => {
    const nested = h(
      BzDescriptions as never,
      { column: 1, border: true } as never,
      { default: () => [h(BzDescriptionsItem as never, { label: '内层' } as never, { default: () => ['IN'] } as never)] } as never,
    )
    const w = mountList({ column: 2, border: true }, [
      { label: '单号', content: 'SO-1' },
      { label: '明细', content: () => nested },
    ])
    const outerTable = w.element.querySelector('table') as HTMLTableElement
    const innerTable = outerTable.querySelector('table') as HTMLTableElement
    expect(innerTable).toBeTruthy()
    const directText = (root: Element, sel: string) =>
      [...root.querySelectorAll(`:scope > ${sel}`)].map((n) => n.textContent?.trim() ?? '')
    expect(directText(outerTable, 'tbody > tr > th')).toEqual(['单号', '明细'])
    expect(directText(innerTable, 'tbody > tr > th')).toEqual(['内层'])
    expect(directText(innerTable, 'tbody > tr > td')).toEqual(['IN'])
    // 内层表格落在外层「明细」格内部，外层没有把内层子项当成自己的列
    const outerContents = [...outerTable.querySelectorAll(':scope > tbody > tr > td')]
    expect(outerContents).toHaveLength(2)
    expect(outerContents[1].contains(innerTable)).toBe(true)
  })
})

describe('BzDescriptions · 标题与无障碍挂载点', () => {
  it('title 渲染标题区，并把它接成表格的可访问名称', () => {
    const w = mountList({ column: 2, border: true, title: '入库信息' }, FOUR)
    const title = w.find('.bz-descriptions__title')
    expect(title.text()).toBe('入库信息')
    expect(w.find('table').attributes('aria-labelledby')).toBe(title.attributes('id'))
    expect(title.attributes('id')).toMatch(/^bz-descriptions-title-\d+$/)
  })

  it('#title 插槽可整体替换标题文案，仍然接上 aria-labelledby', () => {
    const w = mount(BzDescriptions as never, {
      props: { column: 1, border: true } as never,
      slots: {
        default: () => [h(BzDescriptionsItem as never, { label: 'A', content: 'a' } as never)],
        title: () => h('span', { class: 'page-title' }, '自定义标题'),
      },
    } as never)
    expect(w.find('.bz-descriptions__title .page-title').text()).toBe('自定义标题')
    expect(w.find('table').attributes('aria-labelledby')).toBeTruthy()
  })

  it('无标题时不产出标题区，也不留悬空 aria-labelledby', () => {
    const w = mountList({ column: 2, border: true }, FOUR)
    expect(w.find('.bz-descriptions__header').exists()).toBe(false)
    expect(w.find('table').attributes('aria-labelledby')).toBeUndefined()
    const plain = mountList({}, [{ label: 'A', content: 'a' }])
    expect(plain.find('dl').attributes('aria-labelledby')).toBeUndefined()
  })

  it('attrs 透传到根容器（class 与 id 都要落 DOM，业务有 100+ 处传 class）', () => {
    const w = mount(BzDescriptions as never, {
      props: { column: 1 } as never,
      attrs: { class: 'page-desc', id: 'desc-1', 'data-test': 'x' },
      slots: { default: () => [h(BzDescriptionsItem as never, { label: 'A', content: 'a' } as never)] },
    } as never)
    const root = w.find('.bz-descriptions')
    expect(root.classes()).toContain('page-desc')
    expect(root.attributes('id')).toBe('desc-1')
    expect(root.attributes('data-test')).toBe('x')
  })
})

describe('BzDescriptionsItem · 独立可用', () => {
  it('脱离容器单独使用时仍产出 dt/dd 与占位符（默认 column=3 口径）', () => {
    const w = mount(BzDescriptionsItem as never, {
      props: { label: '单号' } as never,
      slots: { default: () => ['SO-9'] },
    } as never)
    expect(w.find('dt').text()).toBe('单号')
    expect(w.find('dd').text()).toBe('SO-9')
    expect(w.find('.bz-descriptions-item').attributes('style') ?? '').toBe('')
  })

  it('空 label 且空内容时不产出 dt，占位符仍可读', () => {
    const w = mount(BzDescriptionsItem as never, { slots: { default: () => [''] } } as never)
    expect(w.find('dt').exists()).toBe(false)
    expect(w.find('dd .bz-descriptions-item__empty').text()).toBe('—')
    expect(w.find('dd .bz-descriptions-item__empty-alt').text()).toBe('无内容')
  })
})

describe('BzDescriptions · 契约与密度接线', () => {
  const VUE_PATH = join(BORY_UI_ROOT, 'src/components/Bz/BzDescriptions/BzDescriptions.vue')
  const ITEM_VUE_PATH = join(BORY_UI_ROOT, 'src/components/Bz/BzDescriptionsItem/BzDescriptionsItem.vue')
  const TYPES_PATH = join(BORY_UI_ROOT, 'src/components/Bz/BzDescriptions/BzDescriptions.types.ts')
  const SCSS_PATH = join(BORY_UI_ROOT, 'src/design-system/tokens/components.scss')

  const vue = readFileSync(VUE_PATH, 'utf8')
  const itemVue = readFileSync(ITEM_VUE_PATH, 'utf8')
  const types = readFileSync(TYPES_PATH, 'utf8')
  const scss = readFileSync(SCSS_PATH, 'utf8')
  const styleOf = (src: string) => src.match(/<style[^>]*>([\s\S]*?)<\/style>/)?.[1] ?? ''

  it('父件挂载即在就近密度作用域上报诊断（未初始化不得静默）', () => {
    delete document.documentElement.dataset.bzDensity
    const errors: string[] = []
    const spy = vi.spyOn(console, 'error').mockImplementation((...args: unknown[]) => {
      errors.push(String(args[0]))
    })
    mountList({}, [{ label: 'A', content: 'a' }])
    spy.mockRestore()
    expect(errors.filter((m) => m.includes('密度未初始化'))).toHaveLength(1)
  })

  it('密度三档必须真正接线：单元格内距/字号/行高都由 --bz-comp-descriptions-* 三档令牌派生', () => {
    for (const style of [styleOf(vue), styleOf(itemVue)]) {
      expect(style).toContain('var(--bz-comp-descriptions-cell-padding-y)')
      expect(style).toContain('var(--bz-comp-descriptions-font-size)')
      expect(style).toContain('var(--bz-comp-descriptions-line-height)')
    }
    for (const token of [
      '--bz-comp-descriptions-font-size',
      '--bz-comp-descriptions-line-height',
      '--bz-comp-descriptions-cell-padding-x',
      '--bz-comp-descriptions-cell-padding-y',
      '--bz-comp-descriptions-gap',
    ]) {
      expect(scss, `${token} 未进组件层令牌`).toContain(`${token}:`)
    }
  })

  it('尺寸只随密度：不接受 size prop、不读旧密度属性', () => {
    expect(types).not.toMatch(/^\s*(size|controlSize|density)\??\s*:/m)
    for (const src of [vue, itemVue]) {
      expect(src).not.toContain('data-density')
      expect(styleOf(src)).not.toMatch(/-?\d*\.?\d+px/)
    }
  })
})
