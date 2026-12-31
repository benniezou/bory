/**
 * EP-10-05A-04-04 · ErpDataTable 局部密度迁移
 * ---------------------------------------------------------------------
 * 原 size="small" 的「重试」按钮在 D17 删除组件级 size 后，改为
 * [data-bz-density="compact"] 局部作用域实现紧凑显示。本文件锁定三件事：
 *  1. compact 边界只落在重试区作用域容器（不生成盒子），不落在表格根 / 行 / 单元格 / 共享容器；
 *  2. 正常、加载、空态下全表零密度边界（不把整表设 compact）；
 *  3. 表格行高仍由表行令牌控制，筛选框 / 分页器 / 上传不携带密度属性。
 * 真机像素（28px 实际渲染）属 V8 矩阵 / 04-05 联合回归，不在本文件断言。
 */
import { describe, it, expect, afterEach } from 'vitest'
import { readFileSync } from 'node:fs'
import { join } from 'node:path'
import { mount, enableAutoUnmount } from '@vue/test-utils'
import ErpDataTable from '../../src/components/BzErp/ErpDataTable/ErpDataTable.vue'
import { BORY_UI_ROOT } from '../bz/helpers.ts'

enableAutoUnmount(afterEach)

const columns = [
  { key: 'code', title: '编码' },
  { key: 'name', title: '名称' },
]

describe('ErpDataTable · 局部密度作用域（运行态）', () => {
  it('错误态：只有重试区容器带 compact，且为唯一密度边界；按钮靠继承而非自标', () => {
    const wrapper = mount(ErpDataTable, {
      props: { data: [], columns, error: '加载失败' },
    })
    const marked = wrapper.element.querySelectorAll('[data-bz-density]')
    expect(marked).toHaveLength(1)
    const scope = wrapper.element.querySelector('.bz-erp-data-table__retry')!
    expect(scope).not.toBeNull()
    expect(scope).toBe(marked[0])
    expect(scope.getAttribute('data-bz-density')).toBe('compact')
    expect(scope.getAttribute('data-bz-density')).not.toBe('standard')

    const btn = wrapper.element.querySelector('button.bz-button')!
    expect(btn).not.toBeNull()
    expect(btn.hasAttribute('data-bz-density')).toBe(false)
    expect(btn.closest('[data-bz-density]')).toBe(scope)
  })

  it('错误态：容器/文案/行/单元格均未携带密度属性（最小作用域，不落共同父容器）', () => {
    const wrapper = mount(ErpDataTable, {
      props: { data: [], columns, error: '加载失败' },
    })
    const root = wrapper.element
    const errorBox = root.querySelector('.bz-erp-data-table__error')!
    const errorText = root.querySelector('.bz-erp-data-table__error-text')!
    const stateRow = root.querySelector('tr.bz-erp-data-table__state-row')!
    const td = root.querySelector('td')!

    expect(root.hasAttribute('data-bz-density')).toBe(false)
    expect(errorBox.hasAttribute('data-bz-density')).toBe(false)
    expect(errorText.hasAttribute('data-bz-density')).toBe(false)
    expect(stateRow.hasAttribute('data-bz-density')).toBe(false)
    expect(td.hasAttribute('data-bz-density')).toBe(false)

    // 文案与作用域容器同父：容器内只有 1 处边界，文案不被纳入 compact
    expect(errorBox.children.length).toBe(2)
    expect(errorBox.querySelectorAll('[data-bz-density]')).toHaveLength(1)
    expect(errorText.closest('[data-bz-density]')).toBeNull()
  })

  it('正常 / 加载 / 空态：全表零密度边界（不把整表设 compact）', () => {
    const cases = [
      { name: '正常数据', props: { data: [{ id: 1, code: 'A', name: '甲' }], columns } },
      { name: '加载中', props: { data: [], columns, loading: true } },
      { name: '空数据', props: { data: [], columns } },
    ]
    for (const c of cases) {
      const wrapper = mount(ErpDataTable, { props: c.props })
      expect(
        wrapper.element.querySelectorAll('[data-bz-density]').length,
        `${c.name} 出现密度边界`,
      ).toBe(0)
    }
  })

  it('局部 compact 不影响表格自身根系：表格根无内联样式、无密度属性', () => {
    const wrapper = mount(ErpDataTable, {
      props: { data: [], columns, error: '加载失败' },
    })
    const table = wrapper.element.querySelector('table')!
    expect(table).not.toBeNull()
    expect(table.getAttribute('style')).toBeNull()
    expect(table.hasAttribute('data-bz-density')).toBe(false)
  })
})

describe('ErpDataTable · 局部密度静态约束', () => {
  const SRC = join(BORY_UI_ROOT, 'src/components/BzErp/ErpDataTable/ErpDataTable.vue')
  const raw = readFileSync(SRC, 'utf8')

  it('源内恰好 1 处 data-bz-density，挂在重试区作用域容器上（不在 BzButton 自身）', () => {
    expect(raw.match(/data-bz-density/g) ?? []).toHaveLength(1)
    const line = raw.split('\n').find((l) => l.includes('data-bz-density'))!
    expect(line).toMatch(/class="bz-erp-data-table__retry"/)
    expect(line).not.toMatch(/<BzButton/)
    // 容器必须不生成盒子：否则包一层会改变错误区布局（逐像素回归风险）
    expect(raw).toMatch(/\.bz-erp-data-table__retry\s*\{\s*display:\s*contents;?\s*\}/)
  })

  it('无遗留 size 属性（原 size="small" 已处理）', () => {
    expect(raw.match(/(^|\s)size=/g)).toBeNull()
  })

  it('表格行高仍由表行令牌控制，未被 compact 或字面值改写', () => {
    const block = raw.match(/\.bz-erp-data-table__state-row\s*\{[^}]*\}/)
    expect(block).not.toBeNull()
    expect(block![0]).toMatch(/height:\s*var\(--bz-comp-table-row-height\)/)
    expect(block![0]).not.toMatch(/\d+px/)
    expect(block![0]).not.toMatch(/compact/)
  })

  it('行/单元格高度不因局部 compact 改写：row 与 td 均走令牌', () => {
    const row = raw.match(/\.bz-erp-data-table__row\s*\{[^}]*\}/)
    expect(row).not.toBeNull()
    expect(row![0]).toMatch(/height:\s*var\(--bz-comp-table-row-height\)/)
    expect(row![0]).not.toMatch(/\d+px/)
  })

  it('同族组件不携带密度边界（筛选框 / 分页器 / 上传不受影响）', () => {
    const family = [
      'ErpPagination/ErpPagination.vue',
      'ErpQueryPanel/ErpQueryPanel.vue',
      'ErpUpload/ErpUpload.vue',
    ]
    for (const rel of family) {
      const src = readFileSync(join(BORY_UI_ROOT, 'src/components/BzErp', rel), 'utf8')
      expect(src, `${rel} 出现 data-bz-density`).not.toContain('data-bz-density')
    }
  })
})
