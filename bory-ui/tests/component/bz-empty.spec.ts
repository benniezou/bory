/**
 * BzEmpty 行为 + 无障碍断言（ARCH-01-01）
 *
 * 契约要点：
 *  · 四种空状态，`loading` 不在状态枚举内（加载态不是空态）；
 *  · `imageSize` 只作上限：无 prop 时不产生 max-* 内联样式；
 *    传值时只写 max-width / max-height，因此实际渲染 = min(imageSize, 密度上限)；
 *  · 四段插槽各自可替换；操作区只在给了 actionText 或 action 插槽时渲染。
 */
import { describe, it, expect, afterEach } from 'vitest'
import { mount, enableAutoUnmount } from '@vue/test-utils'

import BzEmpty from '../../src/components/Bz/BzEmpty/BzEmpty.vue'
import { initBzTestAppearance } from './bz-helpers'

enableAutoUnmount(afterEach)

function mountEmpty(props: Record<string, unknown> = {}, slots?: Record<string, () => unknown>) {
  initBzTestAppearance()
  return mount(BzEmpty, { props, slots, attachTo: document.body })
}

describe('BzEmpty · 状态与默认文案', () => {
  it('缺省 state=default，标题落到「暂无数据」', () => {
    const wrapper = mountEmpty()
    expect(wrapper.attributes('data-bz-empty-state')).toBe('default')
    expect(wrapper.find('.bz-empty__title').text()).toBe('暂无数据')
  })

  it('四种空状态各有独立默认标题，且互不相同', () => {
    const titles = ['default', 'search', 'forbidden', 'error'].map((state) => {
      const wrapper = mountEmpty({ state })
      expect(wrapper.attributes('data-bz-empty-state')).toBe(state)
      return wrapper.find('.bz-empty__title').text()
    })
    expect(titles).toEqual(['暂无数据', '没有找到匹配的结果', '无权限查看', '加载失败'])
    expect(new Set(titles).size).toBe(4)
  })

  it('title / description 覆盖默认文案，description 为空时不渲染描述行', () => {
    const wrapper = mountEmpty({ state: 'forbidden', title: '无权访问该工单', description: '请联系管理员' })
    expect(wrapper.find('.bz-empty__title').text()).toBe('无权访问该工单')
    expect(wrapper.find('.bz-empty__description').text()).toBe('请联系管理员')

    const bare = mountEmpty({ state: 'search' })
    expect(bare.find('.bz-empty__description').exists()).toBe(false)
  })
})

describe('BzEmpty · 操作区与事件', () => {
  it('actionText 渲染操作按钮，点击触发 action 事件', async () => {
    const wrapper = mountEmpty({ state: 'error', actionText: '重新加载' })
    const button = wrapper.find('.bz-empty__actions button')
    expect(button.exists()).toBe(true)
    expect(button.text()).toBe('重新加载')

    await button.trigger('click')
    expect(wrapper.emitted('action')).toHaveLength(1)
  })

  it('不给 actionText 也不给 action 插槽时不渲染操作区', () => {
    const wrapper = mountEmpty({ state: 'default' })
    expect(wrapper.find('.bz-empty__actions').exists()).toBe(false)
  })

  it('action 插槽优先于 actionText', () => {
    const wrapper = mountEmpty(
      { actionText: '内置文案' },
      { action: () => '插槽内容' },
    )
    expect(wrapper.find('.bz-empty__actions').text()).toBe('插槽内容')
    expect(wrapper.find('.bz-empty__actions button').exists()).toBe(false)
  })

  it('icon / title / description / action 四段插槽各自生效', () => {
    const wrapper = mountEmpty(
      { state: 'default' },
      {
        icon: () => '自定义插图',
        title: () => '自定义标题',
        description: () => '自定义描述',
        action: () => '自定义操作',
      },
    )
    expect(wrapper.find('.bz-empty__figure').text()).toBe('自定义插图')
    expect(wrapper.find('.bz-empty__title').text()).toBe('自定义标题')
    expect(wrapper.find('.bz-empty__description').text()).toBe('自定义描述')
    expect(wrapper.find('.bz-empty__actions').text()).toBe('自定义操作')
  })
})

describe('BzEmpty · imageSize 只作上限', () => {
  it('不传 imageSize 时不产生任何内联尺寸样式（尺寸由 --bz-comp-empty-image-size 密度派生）', () => {
    const wrapper = mountEmpty()
    const figure = wrapper.find('.bz-empty__figure')
    expect(figure.attributes('style')).toBeUndefined()
  })

  it('传 imageSize 时只写 max-width / max-height，不写死 width / height', () => {
    const wrapper = mountEmpty({ imageSize: 48 })
    // 读 CSSStyleDeclaration 而不是 style 属性字符串：jsdom 的 cssstyle 会把等值的
    // max-width + max-height 序列化成非标准简写 `max-size`，属性字符串不可作为判据。
    const el = wrapper.find('.bz-empty__figure').element as HTMLElement
    expect(el.style.maxWidth).toBe('48px')
    expect(el.style.maxHeight).toBe('48px')
    expect(el.style.width).toBe('')
    expect(el.style.height).toBe('')
  })

  it('非法 imageSize（0 / 负数 / 非数字）一律忽略，不产生上限', () => {
    for (const bad of [0, -12, Number.NaN, 'x' as unknown as number]) {
      const wrapper = mountEmpty({ imageSize: bad })
      expect(wrapper.find('.bz-empty__figure').attributes('style')).toBeUndefined()
    }
  })
})

describe('BzEmpty · 无障碍', () => {
  it('容器 role=status，插图 aria-hidden', () => {
    const wrapper = mountEmpty({ state: 'search' })
    expect(wrapper.attributes('role')).toBe('status')
    expect(wrapper.find('.bz-empty__figure').attributes('aria-hidden')).toBe('true')
  })

  it('forbidden 状态标题进入可访问文本（不是仅靠颜色表达）', () => {
    const wrapper = mountEmpty({ state: 'forbidden' })
    expect(wrapper.text()).toContain('无权限查看')
    // 状态是写在属性上的，样式只做弱化，不承担语义
    expect(wrapper.attributes('data-bz-empty-state')).toBe('forbidden')
  })

  it('操作区按钮是真实可聚焦的 button，不是 div 伪按钮', () => {
    const wrapper = mountEmpty({ actionText: '去新建' })
    const button = wrapper.find('.bz-empty__actions').element.querySelector('button')
    expect(button).not.toBeNull()
    expect(button!.tagName).toBe('BUTTON')
    expect(button!.hasAttribute('disabled')).toBe(false)
  })

  it('未提供可访问说明时也不产生 aria-hidden 的标题（内容对辅助技术可见）', () => {
    const wrapper = mountEmpty()
    expect(wrapper.find('.bz-empty__title').attributes('aria-hidden')).toBeUndefined()
  })
})
