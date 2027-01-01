/**
 * BzPagination · 原生分页契约（vitest + jsdom）
 * ---------------------------------------------------------------------------
 * 契约来源（BZ-COMP3 · 独立组件批次）：
 *   1. Element Plus pagination 源码对齐（node_modules/element-plus/es/components/pagination/）：
 *      受控/非受控双模、layout 解析（'->' 右移包装）、pageCount 优先于 total、
 *      页码越界钳制、pager-count 省略号算法（含 quickprev/quicknext 跳转 ±(pagerCount-2)）。
 *   2. 项目真实调用面普查（2ee24db5 树实测）：<el-pagination> 241 处 / 212 文件；
 *      最高频 layout="total, sizes, prev, pager, next, jumper"（187 处），事件 @size-change 212 / @current-change 199。
 *   3. ErpPagination 语义：normalizeErpPagination 钳制（page ∈ [1,maxPage]）、
 *      change 为对象载荷（BZ 定为 {currentPage, pageSize}，与 ERP {page,pageSize} 的字段映射由适配层负责）。
 *
 * 覆盖：layout 解析与缺省、页码钳制（越界 / total=0 / page-count+total 同时给）、
 *      pager-count 首尾省略号与 break 点、改 pageSize 后 currentPage 重算、
 *      hide-on-single-page、disabled 零 emit、jumper 非法输入（空/非数字/越界）、
 *      事件载荷类型与 change {currentPage,pageSize} 形状、键盘导航与 ARIA。
 *
 * harness 约定：sizes 用原生 <select>（零 Teleport），change 类原生激活行为一律 attachTo 真实容器。
 */
import { describe, it, expect, afterEach } from 'vitest'
import { mount, enableAutoUnmount, type VueWrapper } from '@vue/test-utils'
import { defineComponent, h, nextTick, ref } from 'vue'
import { BzPagination } from '../../src/components/Bz/index.ts'
import BzPaginationSFC from '../../src/components/Bz/BzPagination/BzPagination.vue'

enableAutoUnmount(afterEach)

/** BZ 无默认密度：挂到显式 [data-bz-density] 容器，避免混入「未初始化」诊断噪声 */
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

type Props = Record<string, unknown>
function mountPagination(props: Props = {}) {
  return mount(BzPaginationSFC as never, {
    props: props as never,
    attachTo: mountHost(),
  }) as unknown as VueWrapper
}

/** 页码按钮（含 1、中间、末页，不含省略号） */
function numberButtons(w: VueWrapper) {
  return w.findAll('.bz-pagination__number')
}
function numberTexts(w: VueWrapper): string[] {
  return numberButtons(w).map((b) => b.text())
}
function moreButtons(w: VueWrapper) {
  return w.findAll('.bz-pagination__more')
}
function prevBtn(w: VueWrapper) {
  return w.find('.bz-pagination__prev')
}
function nextBtn(w: VueWrapper) {
  return w.find('.bz-pagination__next')
}
function editor(w: VueWrapper) {
  return w.find('.bz-pagination__editor')
}
function sizesSelect(w: VueWrapper) {
  return w.find('.bz-pagination__sizes-select')
}

describe('BzPagination · 出口与登记', () => {
  it('统一出口 @/components/Bz 导出 BzPagination 且目录名===default 名', () => {
    expect(BzPagination).toBeTruthy()
    expect((BzPaginationSFC as { name?: string }).name ?? 'BzPagination').toBe('BzPagination')
  })
})

describe('BzPagination · layout 解析与缺省', () => {
  it('默认 layout = prev, pager, next, jumper, ->, total：total 落在右移包装内', () => {
    const w = mountPagination({ total: 95 })
    expect(w.find('.bz-pagination__prev').exists()).toBe(true)
    expect(w.find('.bz-pagination__pager').exists()).toBe(true)
    expect(w.find('.bz-pagination__next').exists()).toBe(true)
    expect(w.find('.bz-pagination__jump').exists()).toBe(true)
    const right = w.find('.bz-pagination__rightwrapper')
    expect(right.exists()).toBe(true)
    expect(right.find('.bz-pagination__total').text()).toContain('95')
  })

  it('ERP 高频形态 total, sizes, prev, pager, next, jumper 按序渲染', () => {
    const w = mountPagination({ total: 100, layout: 'total, sizes, prev, pager, next, jumper' })
    const root = w.element as HTMLElement
    const cls = Array.from(root.children).map((el) => el.className)
    expect(cls.join('|')).toContain('bz-pagination__total')
    expect(cls[0]).toContain('bz-pagination__total')
    expect(cls[1]).toContain('bz-pagination__sizes-select')
    expect(cls[2]).toContain('bz-pagination__prev')
    expect(cls[3]).toContain('bz-pagination__pager')
    expect(cls[4]).toContain('bz-pagination__next')
    expect(cls[5]).toContain('bz-pagination__jump')
    // sizes 默认档位对齐 EP：[10,20,30,40,50,100]
    const options = sizesSelect(w).findAll('option').map((o) => Number(o.attributes('value')))
    expect(options).toEqual([10, 20, 30, 40, 50, 100])
  })

  it('未知 layout 项被忽略；空 layout 不渲染', async () => {
    const w = mountPagination({ total: 30, layout: 'total, mystery, pager' })
    const root = w.element as HTMLElement
    expect(root.children).toHaveLength(2)
    await w.setProps({ layout: '' })
    expect(w.find('.bz-pagination').exists()).toBe(false)
  })

  it('缺省双约束：total 与 page-count 均未给 → 不渲染（EP assertValidUsage 同向）', () => {
    const w = mountPagination()
    expect(w.find('.bz-pagination').exists()).toBe(false)
  })
})

describe('BzPagination · 页码钳制', () => {
  it('total=95（默认 pageSize=10）→ pageCount=10，超 pager-count 收敛且末页 10 保留', () => {
    const w = mountPagination({ total: 95 })
    // EP 算法：count(10) > pagerCount(7)，cur=1 → showNext → 段 2..pc-1，首尾恒显
    expect(numberTexts(w)).toEqual(['1', '2', '3', '4', '5', '6', '10'])
    expect(moreButtons(w)).toHaveLength(1)
  })

  it('total=0 → pageCount 仍为 1，第 1 页为当前页', () => {
    const w = mountPagination({ total: 0 })
    expect(numberButtons(w)).toHaveLength(1)
    expect(numberButtons(w)[0].attributes('aria-current')).toBe('page')
  })

  it('page-count 与 total 同时给 → page-count 优先（EP 语义）', () => {
    const w = mountPagination({ total: 1000, pageCount: 5, currentPage: 1, pageSize: 10 })
    expect(numberTexts(w)).toEqual(['1', '2', '3', '4', '5'])
  })

  it('受控值越界（currentPage=50 > pageCount=10）→ 内部钳到 10 并 emit', async () => {
    const w = mountPagination({ total: 95, currentPage: 50, pageSize: 10 })
    await nextTick()
    expect(w.emitted('update:current-page')?.flat()).toEqual([10])
  })

  it('非受控：点第 3 页 → DOM 与事件同步更新', async () => {
    const w = mountPagination({ total: 95 })
    await numberButtons(w)[2].trigger('click')
    expect(w.emitted('update:current-page')).toEqual([[3]])
    expect(w.emitted('current-change')).toEqual([[3]])
    expect(numberButtons(w)[2].attributes('aria-current')).toBe('page')
  })

  it('defaultCurrentPage=3 决定非受控初值', () => {
    const w = mountPagination({ total: 95, defaultCurrentPage: 3 })
    expect(numberButtons(w)[2].attributes('aria-current')).toBe('page')
  })

  it('受控不回写：父不改 prop，则当前页显示不变，但事件已抛出', async () => {
    const w = mountPagination({ total: 95, currentPage: 3, pageSize: 10 })
    await numberButtons(w)[1].trigger('click') // 点第 2 页
    expect(w.emitted('update:current-page')).toEqual([[2]])
    expect(numberButtons(w)[2].attributes('aria-current')).toBe('page') // 受控仍是 3
  })
})

describe('BzPagination · pager-count 省略号与 break 点', () => {
  it('pageCount=20 default pagerCount=7 current=1 → 1..6 … 20', () => {
    const w = mountPagination({ total: 200, defaultPageSize: 10, defaultCurrentPage: 1 })
    expect(numberTexts(w)).toEqual(['1', '2', '3', '4', '5', '6', '20'])
    expect(moreButtons(w)).toHaveLength(1)
    expect(moreButtons(w)[0].text()).toBe('…')
  })

  it('current=10 → 1 … 8 9 10 11 12 … 20（双侧省略号）', () => {
    const w = mountPagination({ total: 200, defaultPageSize: 10, defaultCurrentPage: 10 })
    expect(numberTexts(w)).toEqual(['1', '8', '9', '10', '11', '12', '20'])
    expect(moreButtons(w)).toHaveLength(2)
  })

  it('current=20 → 1 … 15 16 17 18 19 20（仅左侧省略号）', () => {
    const w = mountPagination({ total: 200, defaultPageSize: 10, defaultCurrentPage: 20 })
    // EP 算法：prevOnly → start = count-(pagerCount-2) = 20-5 = 15，段 15..19
    expect(numberTexts(w)).toEqual(['1', '15', '16', '17', '18', '19', '20'])
    expect(moreButtons(w)).toHaveLength(1)
  })

  it('break 点：pageCount=7 不出现省略号；pageCount=8 current=8 收敛为 1 … 3..7 8', () => {
    const exact = mountPagination({ pageCount: 7, currentPage: 4, pageSize: 10 })
    expect(moreButtons(exact)).toHaveLength(0)
    const edge = mountPagination({ pageCount: 8, currentPage: 8, pageSize: 10 })
    expect(numberTexts(edge)).toEqual(['1', '3', '4', '5', '6', '7', '8'])
    expect(moreButtons(edge)).toHaveLength(1)
  })

  it('pagerCount=5：pageCount=20 current=1 → 1 2 3 4 … 20', () => {
    const w = mountPagination({ total: 200, pageSize: 10, currentPage: 1, pagerCount: 5 })
    expect(numberTexts(w)).toEqual(['1', '2', '3', '4', '20'])
    expect(moreButtons(w)).toHaveLength(1)
  })

  it('点击省略号快速跳转 ±(pagerCount-2) 页并钳制', async () => {
    const w = mountPagination({ total: 300, defaultPageSize: 10, defaultCurrentPage: 15 })
    expect(moreButtons(w)).toHaveLength(2)
    await moreButtons(w)[0].trigger('click') // prevMore → 15-5=10
    expect(w.emitted('update:current-page')).toEqual([[10]])
    const w2 = mountPagination({ total: 300, defaultPageSize: 10, defaultCurrentPage: 15 })
    await moreButtons(w2)[1].trigger('click') // nextMore → 15+5=20
    expect(w2.emitted('update:current-page')).toEqual([[20]])
  })
})

describe('BzPagination · 改 pageSize 后 currentPage 重算', () => {
  it('非受控：第 10 页 ×10 → 改 50/页 → 钳到第 2 页，change 载荷一次且形状正确', async () => {
    const w = mountPagination({ total: 100, defaultCurrentPage: 10, layout: 'sizes, prev, pager, next, jumper' })
    await sizesSelect(w).setValue('50')
    expect(w.emitted('update:page-size')).toEqual([[50]])
    expect(w.emitted('size-change')).toEqual([[50]])
    expect(w.emitted('update:current-page')).toEqual([[2]])
    expect(w.emitted('current-change')).toEqual([[2]])
    expect(w.emitted('change')).toEqual([[{ currentPage: 2, pageSize: 50 }]])
  })

  it('当前页未越界时仅 size-change：change = {1, 20}', async () => {
    const w = mountPagination({ total: 100, defaultCurrentPage: 1, layout: 'sizes, prev, pager, next, jumper' })
    await sizesSelect(w).setValue('20')
    expect(w.emitted('current-change')).toBeUndefined()
    expect(w.emitted('change')).toEqual([[{ currentPage: 1, pageSize: 20 }]])
  })

  it('自定义 page-sizes 档位渲染', () => {
    const w = mountPagination({ total: 100, pageSizes: [20, 40], pageSize: 20, currentPage: 1, layout: 'sizes, prev, pager, next' })
    const options = sizesSelect(w).findAll('option').map((o) => Number(o.attributes('value')))
    expect(options).toEqual([20, 40])
  })
})

describe('BzPagination · hide-on-single-page', () => {
  it('单页（total=5）+ hideOnSinglePage → 不渲染', () => {
    const w = mountPagination({ total: 5, hideOnSinglePage: true })
    expect(w.find('.bz-pagination').exists()).toBe(false)
  })
  it('多页（total=50）+ hideOnSinglePage → 正常渲染', () => {
    const w = mountPagination({ total: 50, hideOnSinglePage: true, pageSize: 10, currentPage: 1 })
    expect(w.find('.bz-pagination').exists()).toBe(true)
    expect(numberTexts(w)).toEqual(['1', '2', '3', '4', '5'])
  })
})

describe('BzPagination · disabled 零 emit', () => {
  it('禁用后点页码 / prev / next / 改 sizes / 提交 jumper 均无任何事件', async () => {
    const w = mountPagination({
      total: 200,
      pageSize: 10,
      currentPage: 10,
      disabled: true,
      layout: 'sizes, prev, pager, next, jumper',
    })
    await numberButtons(w)[1].trigger('click')
    await prevBtn(w).trigger('click')
    await nextBtn(w).trigger('click')
    await sizesSelect(w).setValue('50')
    await editor(w).setValue('3')
    await editor(w).trigger('change')
    expect(Object.keys(w.emitted())).toEqual([])
    expect(prevBtn(w).attributes('disabled')).toBeDefined()
    expect(prevBtn(w).attributes('aria-disabled')).toBe('true')
    expect(editor(w).attributes('disabled')).toBeDefined()
    expect(sizesSelect(w).attributes('disabled')).toBeDefined()
  })
})

describe('BzPagination · jumper 非法输入', () => {
  it('空输入 → 回显当前页，零事件', async () => {
    const w = mountPagination({ total: 95, currentPage: 4, pageSize: 10 })
    await editor(w).setValue('')
    await editor(w).trigger('change')
    expect(w.emitted('current-change')).toBeUndefined()
    expect(editor(w).element.value).toBe('4')
  })

  it('非数字输入（number 净化为空）→ 回显当前页，零事件', async () => {
    const w = mountPagination({ total: 95, currentPage: 4, pageSize: 10 })
    const el = editor(w).element as HTMLInputElement
    el.value = 'abc'
    el.dispatchEvent(new Event('input', { bubbles: true }))
    el.dispatchEvent(new Event('change', { bubbles: true }))
    await nextTick()
    expect(w.emitted('current-change')).toBeUndefined()
    expect(editor(w).element.value).toBe('4')
  })

  it('越界输入钳到边界：999 → pageCount=10；0 → 1', async () => {
    const w = mountPagination({ total: 95, defaultCurrentPage: 5 })
    await editor(w).setValue('999')
    await editor(w).trigger('change')
    expect(w.emitted('update:current-page')?.at(-1)).toEqual([10])
    await editor(w).setValue('0')
    await editor(w).trigger('change')
    expect(w.emitted('update:current-page')?.at(-1)).toEqual([1])
  })

  it('合法输入 + Enter 提交：跳第 7 页', async () => {
    const w = mountPagination({ total: 95, defaultCurrentPage: 1 })
    await editor(w).setValue('7')
    await editor(w).trigger('keydown.enter')
    expect(w.emitted('current-change')).toEqual([[7]])
    expect(w.emitted('change')).toEqual([[{ currentPage: 7, pageSize: 10 }]])
  })
})

describe('BzPagination · 事件载荷类型', () => {
  it('prev-click / next-click 抛出钳制后的页码（number）', async () => {
    const w = mountPagination({ total: 95, defaultCurrentPage: 5 })
    await prevBtn(w).trigger('click')
    expect(w.emitted('prev-click')).toEqual([[4]])
    expect(w.emitted('current-change')).toEqual([[4]])
    await nextBtn(w).trigger('click')
    expect(w.emitted('next-click')).toEqual([[5]])
    const allNumbers = (w.emitted('update:current-page') ?? []).flat()
    expect(allNumbers.every((v) => typeof v === 'number')).toBe(true)
  })

  it('同页重复点击不产生重复事件（对齐 ERP visitPage 去重）', async () => {
    const w = mountPagination({ total: 95, defaultCurrentPage: 1 })
    await numberButtons(w)[0].trigger('click') // 已在第 1 页
    expect(w.emitted('current-change')).toBeUndefined()
    expect(w.emitted('change')).toBeUndefined()
  })

  it('change 形状恒为 {currentPage, pageSize} 且均为 number', async () => {
    const w = mountPagination({ total: 95, defaultCurrentPage: 2 })
    await numberButtons(w)[3].trigger('click')
    const events = w.emitted('change') as [BzChangeLike][]
    expect(events.length).toBe(1)
    const payload = events[0][0]
    expect(typeof payload.currentPage).toBe('number')
    expect(typeof payload.pageSize).toBe('number')
    expect(payload).toEqual({ currentPage: 4, pageSize: 10 })
  })
  type BzChangeLike = { currentPage: number; pageSize: number }
})

describe('BzPagination · 键盘与 ARIA', () => {
  it('根节点 nav[aria-label=分页]；当前页 aria-current=page；页码有可访问名称', () => {
    const w = mountPagination({ total: 95, currentPage: 3, pageSize: 10 })
    expect(w.element.tagName).toBe('NAV')
    expect(w.attributes('aria-label')).toBe('分页')
    expect(w.find('[aria-current="page"]').text()).toBe('3')
    expect(numberButtons(w)[0].attributes('aria-label')).toContain('第 1 页')
  })

  it('pager 内 ArrowLeft/ArrowRight 移动焦点', async () => {
    const w = mountPagination({ total: 95, defaultCurrentPage: 3 })
    const nums = numberButtons(w)
    await nums[2].trigger('keydown', { key: 'ArrowRight' })
    expect(document.activeElement).toBe(nums[3].element)
    await nums[3].trigger('keydown', { key: 'ArrowLeft' })
    expect(document.activeElement).toBe(nums[2].element)
  })

  it('jumper 输入有可见前后缀与 aria-label', () => {
    const w = mountPagination({ total: 95, layout: 'pager, jumper' })
    expect(w.find('.bz-pagination__goto').text()).toContain('前往')
    expect(w.find('.bz-pagination__classifier').text()).toContain('页')
    expect(editor(w).attributes('aria-label')).toBeTruthy()
    expect(editor(w).attributes('min')).toBe('1')
    expect(editor(w).attributes('max')).toBe('10')
  })

  it('background 修饰类只影响样式钩子', () => {
    const w = mountPagination({ total: 95, background: true })
    expect(w.classes()).toContain('bz-pagination--background')
  })

  it('v-model:current-page / v-model:page-size 双向联动（宿主模拟）', async () => {
    const Host = defineComponent({
      setup() {
        const page = ref(1)
        const size = ref(10)
        return () =>
          h(BzPaginationSFC as never, {
            total: 100,
            currentPage: page.value,
            'onUpdate:currentPage': (v: number) => (page.value = v),
            pageSize: size.value,
            'onUpdate:pageSize': (v: number) => (size.value = v),
            layout: 'sizes, prev, pager, next',
          } as never)
      },
    })
    const w = mount(Host as never, { attachTo: mountHost() }) as unknown as VueWrapper
    const nums = w.findAll('.bz-pagination__number')
    await nums[4].trigger('click') // 第 5 页
    await nextTick()
    expect(w.findAll('[aria-current="page"]')[0]?.text()).toBe('5')
    await w.find('.bz-pagination__sizes-select').setValue('50')
    await nextTick()
    expect(w.findAll('.bz-pagination__number').map((b) => b.text())).toEqual(['1', '2'])
  })
})
