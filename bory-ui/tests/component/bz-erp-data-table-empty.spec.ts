/**
 * EP-10-05A-04 · R-ah-3 ErpDataTable 默认空状态接入 BzEmpty
 * ---------------------------------------------------------------------
 * 决策来源：时段 19 用户签字「批准 ErpDataTable 默认 #empty 改用 BzEmpty，
 * 作为统一缺陷修复和组件接入，必须做视觉回归」。
 * 本文件只锁契约边界（三个条件），像素与视觉验收在 V8/04-05 联合回归：
 *  1. 未提供 #empty 时，空态渲染 BzEmpty，文案取自 emptyText；
 *  2. 业务显式提供 #empty 时，业务内容优先，BzEmpty 不得出现（默认值可覆盖）；
 *  3. BzEmpty 不接受 imageSize 入参——插图边长由密度契约派生，不被调用点改写。
 */
import { describe, it, expect, afterEach } from 'vitest'
import { mount, enableAutoUnmount } from '@vue/test-utils'
import { h } from 'vue'
import ErpDataTable from '../../src/components/BzErp/ErpDataTable/ErpDataTable.vue'
import BzEmpty from '../../src/components/Bz/BzEmpty/BzEmpty.vue'

enableAutoUnmount(afterEach)

const columns = [
  { key: 'code', title: '编码' },
  { key: 'name', title: '名称' },
]

const mountEmpty = (props: Record<string, unknown> = {}, slots: Record<string, unknown> = {}) =>
  mount(ErpDataTable, { props: { data: [], columns, ...props }, slots })

describe('ErpDataTable · 默认空状态接入 BzEmpty（R-ah-3）', () => {
  it('未提供 #empty：空态渲染 BzEmpty，不再是一行裸文字', () => {
    const wrapper = mountEmpty()
    const empty = wrapper.findComponent(BzEmpty)
    expect(empty.exists()).toBe(true)
    // 旧的裸文字节点必须消失，否则等于「两套空状态并存」
    expect(wrapper.element.querySelector('.bz-erp-data-table__state-text')?.textContent ?? '').toBe('')
  })

  it('空态文案透传到 BzEmpty 的 title（主文案位），且不产生重复文案', () => {
    const wrapper = mountEmpty({ emptyText: '没有符合条件的单据' })
    const empty = wrapper.findComponent(BzEmpty)
    expect(empty.props('title')).toBe('没有符合条件的单据')
    // 接 description 位会与 BzEmpty 默认标题叠成两行，故 description 不得承接 emptyText
    expect(empty.props('description')).toBeUndefined()
    expect((empty.text() || '').replace(/\s/g, '')).toBe('没有符合条件的单据')
  })

  it('BzEmpty 的 state 走默认值（default），不被表格擅自改写', () => {
    const wrapper = mountEmpty()
    // BzEmpty 默认 state 为 'default'；表格不得把它改成 search/error/forbidden
    expect(wrapper.findComponent(BzEmpty).props('state')).toBe('default')
  })

  it('业务显式提供 #empty：业务内容优先，BzEmpty 不出现', () => {
    const wrapper = mountEmpty({}, { empty: () => h('div', { class: 'biz-custom-empty' }, '自定义空态') })
    expect(wrapper.find('.biz-custom-empty').exists()).toBe(true)
    expect(wrapper.findComponent(BzEmpty).exists()).toBe(false)
  })

  it('显式插槽仍能拿到 columns 作用域参数', () => {
    let seen: unknown = null
    const wrapper = mountEmpty({}, {
      empty: (props: { columns?: unknown }) => {
        seen = props.columns
        return h('div', { class: 'biz-custom-empty' }, '自定义空态')
      },
    })
    expect(wrapper.find('.biz-custom-empty').exists()).toBe(true)
    expect(Array.isArray(seen)).toBe(true)
    expect((seen as unknown[]).length).toBe(2)
  })

  it('表格不向 BzEmpty 传 imageSize：插图边长必须由密度契约派生', () => {
    const wrapper = mountEmpty()
    const empty = wrapper.findComponent(BzEmpty)
    // 未显式传 imageSize 时 BzEmpty 内部为 undefined，走密度真值
    expect(empty.props('imageSize')).toBeUndefined()
    expect(empty.attributes('data-image-size')).toBeUndefined()
  })

  it('加载态不渲染 BzEmpty（加载与空态必须分离）', () => {
    const wrapper = mountEmpty({ loading: true })
    expect(wrapper.findComponent(BzEmpty).exists()).toBe(false)
  })
})
