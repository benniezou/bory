/**
 * BzBreadcrumb · 面包屑契约（vitest + jsdom）
 * ---------------------------------------------------------------------------
 * 判据来源（node_modules/element-plus/es/components/breadcrumb 实测回读，非记忆）：
 *  · breadcrumb.vue：provide separator（缺省 '/'）；根类 el-breadcrumb。
 *  · breadcrumb-item.vue：inner 末项渲染 span（is-link=false 时不可点）+ aria-current；
 *    非末项渲染 a（:to 经 vue-router linkify 跳转，无 router 时退化为 span 不可导航）；
 *    separator 以 ::after content 呈现并 aria-hidden。
 *  收尾批次裁决（任务书「组件 vs options」）：面包屑项走 **items 数组**
 *  （item={text,to,noRedirect}），不建 BzBreadcrumbItem 子组件——EP item 只承载
 *  「末项 / 可点」两态，数组契约完全覆盖。现网调用点（layout Breadcrumb，1+1 处）
 *  本就是「末项或 redirect=noRedirect → 不可点 span，否则 a + 自导航」，
 *  BZ 层不触 vue-router：点击非末项抛 select(item, index)，导航由调用方完成。
 *  未移植：separator-icon 图标分隔（实测 0 处）、item :to 的路由跳转、
 *  transition-group 动效（调用点外置过渡，属页面编排而非组件契约）。
 */
import { describe, it, expect, beforeEach, afterEach } from 'vitest'
import { mount, enableAutoUnmount } from '@vue/test-utils'
import BzBreadcrumb from '../../src/components/Bz/BzBreadcrumb/BzBreadcrumb.vue'
import { initBzTestAppearance } from './bz-helpers'

enableAutoUnmount(afterEach)

beforeEach(() => {
  initBzTestAppearance()
})

afterEach(() => {
  document.body.innerHTML = ''
})

const ITEMS = [
  { text: '生产管理', to: '/production' },
  { text: '工单列表', to: '/production/workorder' },
  { text: '工单详情' },
]

function mountBreadcrumb(props: Record<string, unknown> = {}) {
  return mount(BzBreadcrumb, { props: { items: ITEMS, ...props }, attachTo: document.body })
}

describe('BzBreadcrumb', () => {
  it('根为 nav（地标语义），默认 aria-label=面包屑，列表结构 ol>li 对齐层级序', () => {
    const wrapper = mountBreadcrumb()
    expect(wrapper.element.tagName).toBe('NAV')
    expect(wrapper.classes()).toContain('bz-breadcrumb')
    expect(wrapper.attributes('aria-label')).toBe('面包屑')
    expect(wrapper.find('ol.bz-breadcrumb__list').exists()).toBe(true)
    expect(wrapper.findAll('.bz-breadcrumb__item')).toHaveLength(3)
  })

  it('末项渲染为 span.bz-breadcrumb__current + aria-current=page，不可点', async () => {
    const wrapper = mountBreadcrumb()
    const last = wrapper.findAll('.bz-breadcrumb__item')[2]
    expect(last.find('a').exists()).toBe(false)
    const current = last.find('.bz-breadcrumb__current')
    expect(current.attributes('aria-current')).toBe('page')
    await last.trigger('click')
    expect(wrapper.emitted('select')).toBeUndefined()
  })

  it('非末项渲染 a（href 落 to），点击抛 select(item, index) 且阻止默认导航', async () => {
    const wrapper = mountBreadcrumb()
    const link = wrapper.findAll('.bz-breadcrumb__item')[0].find('a.bz-breadcrumb__link')
    expect(link.attributes('href')).toBe('/production')
    await link.trigger('click')
    const select = wrapper.emitted('select')
    expect(select).toHaveLength(1)
    expect(select?.[0][0]).toEqual(ITEMS[0])
    expect(select?.[0][1]).toBe(0)
  })

  it('无 to 的可点项 href 回退 #（保持可聚焦/可点语义，导航仍走 select）', () => {
    const wrapper = mountBreadcrumb({ items: [{ text: 'A' }, { text: 'B' }] })
    expect(wrapper.findAll('a')[0].attributes('href')).toBe('#')
  })

  it('noRedirect 中段项：渲染不可点 current，但分隔符仍保留（对齐调用点 redirect===noRedirect 分支）', () => {
    const wrapper = mountBreadcrumb({ items: [{ text: '当前锁定', noRedirect: true }, { text: '末项' }] })
    const first = wrapper.findAll('.bz-breadcrumb__item')[0]
    expect(first.find('a').exists()).toBe(false)
    expect(first.find('.bz-breadcrumb__current').exists()).toBe(true)
    expect(first.find('.bz-breadcrumb__separator').text()).toBe('/')
  })

  it('separator 自定义且 aria-hidden；末项后无分隔符', () => {
    const wrapper = mountBreadcrumb({ separator: '>' })
    const separators = wrapper.findAll('.bz-breadcrumb__separator')
    expect(separators).toHaveLength(2)
    expect(separators[0].text()).toBe('>')
    expect(separators[0].attributes('aria-hidden')).toBe('true')
  })

  it('空 items：渲染空 nav，不抛错（迁移期 levelList 可能为空）', () => {
    const wrapper = mountBreadcrumb({ items: [] })
    expect(wrapper.findAll('.bz-breadcrumb__item')).toHaveLength(0)
  })
})
