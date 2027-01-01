/**
 * BzSpace · 行为契约（vitest + jsdom）
 * 覆盖：方向/对齐/wrap/命名间距档、separator 插入与 key 保留、
 * 空子节点（v-if 落空、注释）不计入项、slot 内事件不被吞、attrs 透传。
 */
import { describe, it, expect, afterEach, vi } from 'vitest'
import { defineComponent, h } from 'vue'
import { mount, enableAutoUnmount } from '@vue/test-utils'
import BzSpace from '../../src/components/Bz/BzSpace/BzSpace.vue'

enableAutoUnmount(afterEach)

const items = ['A', 'B', 'C']

describe('BzSpace · 间距容器行为', () => {
  it('默认横向 + normal 档 + 不换行', () => {
    const w = mount(BzSpace, { slots: { default: items.map((t) => h('span', t)) } })
    expect(w.classes()).toContain('bz-space')
    expect(w.classes()).toContain('bz-space--horizontal')
    expect(w.classes()).toContain('bz-space--size-normal')
    expect(w.classes()).not.toContain('bz-space--wrap')
  })

  it('direction=vertical / wrap / alignment 输出对应类', () => {
    const w = mount(BzSpace, {
      props: { direction: 'vertical', wrap: true, alignment: 'end' },
      slots: { default: () => h('span', 'x') },
    })
    expect(w.classes()).toContain('bz-space--vertical')
    expect(w.classes()).toContain('bz-space--wrap')
    expect(w.classes()).toContain('bz-space--align-end')
    expect(w.classes()).not.toContain('bz-space--horizontal')
  })

  it('size 命名档映射（tight / normal / loose）', () => {
    for (const size of ['tight', 'normal', 'loose'] as const) {
      const w = mount(BzSpace, { props: { size }, slots: { default: () => h('span', 'x') } })
      expect(w.classes()).toContain(`bz-space--size-${size}`)
    }
  })

  it('separator 字符串插入到相邻子项之间，首尾没有', () => {
    const w = mount(BzSpace, {
      props: { separator: '/' },
      slots: { default: () => items.map((t) => h('span', { key: t }, t)) },
    })
    const seps = w.findAll('.bz-space__separator')
    expect(seps).toHaveLength(2)
    expect(seps[0].text()).toBe('/')
    expect(seps[0].attributes('aria-hidden')).toBe('true')
    // 首尾不是 separator
    expect(w.element.firstElementChild?.className).not.toContain('bz-space__separator')
    expect(w.element.lastElementChild?.className).not.toContain('bz-space__separator')
  })

  it('separator 插槽优先于字符串，且自定义节点可渲染', () => {
    const w = mount(BzSpace, {
      props: { separator: '/' },
      slots: {
        default: () => items.map((t) => h('span', { key: t }, t)),
        separator: () => h('i', { class: 'my-sep' }),
      },
    })
    expect(w.findAll('.my-sep')).toHaveLength(2)
  })

  it('子节点 key 保留：数据驱动更新后原地复用，separator 不占子项 key', async () => {
    const Host = defineComponent({
      data: () => ({ list: ['A', 'B', 'C'] }),
      render() {
        return h(
          BzSpace,
          { separator: '|' },
          {
            default: () =>
              this.list.map((t) =>
                h('span', { key: t, class: 'item' }, [
                  t,
                ]),
              ),
          },
        )
      },
    })
    const w = mount(Host)
    const first = w.findAll('.item')[0].element
    expect(w.findAll('.item')).toHaveLength(3)
    await w.setData({ list: ['A', 'B'] })
    // A 仍是同一 DOM 节点（key 保留，无复用错乱）
    expect(w.findAll('.item')[0].element).toBe(first)
    expect(w.findAll('.item')).toHaveLength(2)
    expect(w.findAll('.bz-space__separator')).toHaveLength(1)
  })

  it('v-if 落空节点与注释节点不产生子项', () => {
    const Host = defineComponent({
      data: () => ({ show: false }),
      render() {
        return h(BzSpace, null, {
          default: () => [
            h('span', '1'),
            this.show ? h('span', '2') : null,
            // 注释节点
            h(defineComponent({ render: () => null }), null),
          ],
        })
      },
    })
    const w = mount(Host)
    expect(w.findAll('span')).toHaveLength(1)
    // 无多余元素/分隔符
    expect(w.element.children).toHaveLength(1)
  })

  it('空插槽：容器存在但没有子项', () => {
    const w = mount(BzSpace, { slots: { default: () => [] } })
    expect(w.find('.bz-space').exists()).toBe(true)
    expect(w.element.children).toHaveLength(0)
  })

  it('slot 内事件绑定不被吞掉', async () => {
    const onClick = vi.fn()
    const w = mount(BzSpace, {
      slots: { default: () => h('button', { onClick }, 'btn') },
    })
    await w.find('button').trigger('click')
    expect(onClick).toHaveBeenCalledTimes(1)
  })

  it('attrs 透传到容器根节点', () => {
    const w = mount(BzSpace, {
      attrs: { class: 'item-actions', 'data-x': '1' },
      slots: { default: () => h('span', 'x') },
    })
    expect(w.classes()).toContain('item-actions')
    expect(w.attributes('data-x')).toBe('1')
  })
})
