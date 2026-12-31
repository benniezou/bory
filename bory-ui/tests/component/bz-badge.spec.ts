/**
 * BzBadge · T-16 行为契约（vitest + jsdom）
 * 覆盖：计数/超限/圆点/隐藏/无障碍/色调/slot 保留。
 */
import { describe, it, expect, afterEach } from 'vitest'
import { mount, enableAutoUnmount } from '@vue/test-utils'
import BzBadge from '../../src/components/Bz/BzBadge/BzBadge.vue'

enableAutoUnmount(afterEach)

describe('BzBadge · T-16', () => {
  it('数字直接显示，默认装饰（aria-hidden，无 role）', () => {
    const w = mount(BzBadge, { props: { value: 3 } })
    const sup = w.find('sup')
    expect(sup.text()).toBe('3')
    expect(sup.attributes('aria-hidden')).toBe('true')
    expect(sup.attributes('role')).toBeUndefined()
    expect(sup.classes()).toContain('bz-badge__content--danger')
  })

  it('超过 max 显示 max+', () => {
    const w = mount(BzBadge, { props: { value: 120, max: 99 } })
    expect(w.find('sup').text()).toBe('99+')
  })

  it('等于 max 不钳制', () => {
    const w = mount(BzBadge, { props: { value: 99, max: 99 } })
    expect(w.find('sup').text()).toBe('99')
  })

  it('圆点形态：有节点、无文字、带 dot 修饰类', () => {
    const w = mount(BzBadge, { props: { isDot: true } })
    const sup = w.find('sup')
    expect(sup.exists()).toBe(true)
    expect(sup.text()).toBe('')
    expect(sup.classes()).toContain('bz-badge__content--dot')
  })

  it('hidden 不渲染徽章（宿主仍在）', () => {
    const w = mount(BzBadge, { props: { value: 5, hidden: true } })
    expect(w.find('sup').exists()).toBe(false)
    expect(w.find('.bz-badge').exists()).toBe(true)
  })

  it('无值且非圆点：不渲染空徽章', () => {
    const w = mount(BzBadge, { props: {} })
    expect(w.find('sup').exists()).toBe(false)
  })

  it('给 label 时变成可朗读：role=img + aria-label，且不再 aria-hidden', () => {
    const w = mount(BzBadge, { props: { value: 7, label: '未读消息 7 条' } })
    const sup = w.find('sup')
    expect(sup.attributes('role')).toBe('img')
    expect(sup.attributes('aria-label')).toBe('未读消息 7 条')
    expect(sup.attributes('aria-hidden')).toBeUndefined()
  })

  it('tone=primary 换色调类', () => {
    const w = mount(BzBadge, { props: { value: 2, tone: 'primary' } })
    expect(w.find('sup').classes()).toContain('bz-badge__content--primary')
  })

  it('slot 宿主内容原样保留', () => {
    const w = mount(BzBadge, { props: { value: 1 }, slots: { default: '<button>收件箱</button>' } })
    expect(w.find('button').text()).toBe('收件箱')
  })
})
