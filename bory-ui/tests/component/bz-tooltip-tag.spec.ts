import { describe, it, expect, beforeEach, afterEach, vi } from 'vitest'
import { h, nextTick } from 'vue'
import { mount, enableAutoUnmount } from '@vue/test-utils'
import BzTooltip from '../../src/components/Bz/BzTooltip/BzTooltip.vue'
import BzTag from '../../src/components/Bz/BzTag/BzTag.vue'
import { initBzTestAppearance, flushUi } from './bz-helpers'

enableAutoUnmount(afterEach)

function tooltipEl(): HTMLElement | null {
  return document.body.querySelector('[role="tooltip"]')
}

describe('BzTooltip', () => {
  beforeEach(() => {
    initBzTestAppearance()
  })

  afterEach(() => {
    vi.useRealTimers()
    document.body.innerHTML = ''
  })

  it('hover 按 delay 打开/关闭，Teleport role=tooltip，trigger 维护 aria-describedby 与事件', async () => {
    vi.useFakeTimers()
    const wrapper = mount(BzTooltip, {
      props: { content: '提示文本', delay: 100, trigger: 'hover' },
      slots: { default: () => '悬停我' },
      attachTo: document.body,
    })
    const trigger = wrapper.find('.bz-tooltip__trigger')
    expect(trigger.attributes('tabindex')).toBe('0')

    await trigger.trigger('mouseenter')
    expect(tooltipEl()).toBeNull()
    vi.advanceTimersByTime(99)
    await nextTick()
    expect(tooltipEl()).toBeNull()

    vi.advanceTimersByTime(1)
    await nextTick()
    await nextTick()
    const popper = tooltipEl()!
    expect(popper).not.toBeNull()
    expect(popper.textContent).toContain('提示文本')
    expect(trigger.attributes('aria-describedby')).toBe(popper.id)
    expect(wrapper.emitted('open')).toHaveLength(1)
    expect(wrapper.emitted('update:open')?.[0]).toEqual([true])

    await trigger.trigger('mouseleave')
    vi.advanceTimersByTime(100)
    await nextTick()
    expect(tooltipEl()).toBeNull()
    expect(wrapper.emitted('close')).toHaveLength(1)
    expect(wrapper.emitted('update:open')?.[1]).toEqual([false])
  })

  it('hover 重复进入不重复打开，delay=0 立即打开；无内容时不打开', async () => {
    vi.useFakeTimers()
    const wrapper = mount(BzTooltip, {
      props: { content: '即时', delay: 0 },
      slots: { default: () => '目标' },
      attachTo: document.body,
    })
    await wrapper.find('.bz-tooltip__trigger').trigger('mouseenter')
    await nextTick()
    await nextTick()
    expect(tooltipEl()?.textContent).toContain('即时')
    expect(wrapper.emitted('open')).toHaveLength(1)
    await wrapper.find('.bz-tooltip__trigger').trigger('mouseenter')
    await nextTick()
    expect(wrapper.emitted('open')).toHaveLength(1)

    const empty = mount(BzTooltip, {
      props: { content: '   ', delay: 0 },
      slots: { default: () => '空' },
      attachTo: document.body,
    })
    await empty.find('.bz-tooltip__trigger').trigger('mouseenter')
    await nextTick()
    expect(empty.emitted('open')).toBeUndefined()
  })

  it('interactive 浮层桥接：进入浮层取消关闭，离开再次按 delay 关闭；非 interactive 不带桥接类', async () => {
    vi.useFakeTimers()
    const wrapper = mount(BzTooltip, {
      props: { content: '可交互提示', delay: 100, interactive: true },
      slots: { default: () => '悬停' },
      attachTo: document.body,
    })
    const trigger = wrapper.find('.bz-tooltip__trigger')
    await trigger.trigger('mouseenter')
    vi.advanceTimersByTime(100)
    await nextTick()
    await nextTick()
    const popper = tooltipEl()!
    expect(popper.classList.contains('bz-tooltip__popper--interactive')).toBe(true)

    await trigger.trigger('mouseleave')
    vi.advanceTimersByTime(50)
    popper.dispatchEvent(new MouseEvent('mouseenter'))
    vi.advanceTimersByTime(200)
    await nextTick()
    expect(tooltipEl()).not.toBeNull()

    popper.dispatchEvent(new MouseEvent('mouseleave'))
    vi.advanceTimersByTime(100)
    await nextTick()
    expect(tooltipEl()).toBeNull()

    const plain = mount(BzTooltip, {
      props: { content: '普通', delay: 0 },
      slots: { default: () => '普通' },
      attachTo: document.body,
    })
    await plain.find('.bz-tooltip__trigger').trigger('mouseenter')
    await nextTick()
    const plainPopper = document.body.querySelectorAll('[role="tooltip"]')
    const last = plainPopper[plainPopper.length - 1]
    expect(last.classList.contains('bz-tooltip__popper--interactive')).toBe(false)
  })

  it('focus/focusout：focusin 立即打开，内部焦点移动保持，离开关闭', async () => {
    const wrapper = mount(BzTooltip, {
      props: { content: '焦点提示', delay: 1000, trigger: 'focus' },
      slots: {
        default: () => h('button', { class: 'slotted-btn', type: 'button' }, '聚焦'),
      },
      attachTo: document.body,
    })
    const trigger = wrapper.find('.bz-tooltip__trigger')
    const button = wrapper.find('.slotted-btn')

    await trigger.trigger('focusin')
    await nextTick()
    await nextTick()
    expect(tooltipEl()?.textContent).toContain('焦点提示')

    await trigger.trigger('focusout', { relatedTarget: button.element })
    await nextTick()
    expect(tooltipEl()).not.toBeNull()

    await trigger.trigger('focusout', { relatedTarget: document.body })
    await nextTick()
    expect(tooltipEl()).toBeNull()
  })

  it('hover 模式下 focusin 也会打开；Escape 关闭并阻止冒泡', async () => {
    const wrapper = mount(BzTooltip, {
      props: { content: 'hover 也可聚焦', delay: 200 },
      slots: { default: () => '悬停' },
      attachTo: document.body,
    })
    const trigger = wrapper.find('.bz-tooltip__trigger')
    await trigger.trigger('focusin')
    await nextTick()
    await nextTick()
    expect(tooltipEl()).not.toBeNull()

    const escapeEvent = new KeyboardEvent('keydown', { key: 'Escape', bubbles: true, cancelable: true })
    trigger.element.dispatchEvent(escapeEvent)
    await nextTick()
    expect(escapeEvent.defaultPrevented).toBe(true)
    expect(tooltipEl()).toBeNull()
  })

  it('click trigger 点击切换、键盘 Enter/Space 激活 wrapper、外部点击与 Escape 关闭', async () => {
    const wrapper = mount(BzTooltip, {
      props: { content: '点击提示', trigger: 'click' },
      slots: { default: () => '点击' },
      attachTo: document.body,
    })
    const trigger = wrapper.find('.bz-tooltip__trigger')

    await trigger.trigger('click')
    await nextTick()
    await nextTick()
    expect(tooltipEl()).not.toBeNull()

    document.body.dispatchEvent(new MouseEvent('click', { bubbles: true }))
    await nextTick()
    expect(tooltipEl()).toBeNull()

    await trigger.trigger('keydown', { key: 'Enter' })
    await nextTick()
    await nextTick()
    expect(tooltipEl()).not.toBeNull()
    await trigger.trigger('keydown', { key: ' ' })
    await nextTick()
    expect(tooltipEl()).toBeNull()

    await trigger.trigger('click')
    await nextTick()
    await nextTick()
    expect(tooltipEl()).not.toBeNull()
    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }))
    await nextTick()
    expect(tooltipEl()).toBeNull()
  })

  it('slotted 原生可聚焦子元素独立占 Tab 停靠点，wrapper 不重复加 tabindex', async () => {
    const wrapper = mount(BzTooltip, {
      props: { content: '按钮提示', trigger: 'focus' },
      slots: {
        default: () => h('button', { class: 'slotted-btn', type: 'button' }, '可聚焦按钮'),
      },
      attachTo: document.body,
    })
    await nextTick()
    const trigger = wrapper.find('.bz-tooltip__trigger')
    const button = wrapper.find('.slotted-btn')
    expect(trigger.attributes('tabindex')).toBeUndefined()
    expect((button.element as HTMLElement).tabIndex).toBe(0)

    await button.trigger('focusin')
    await nextTick()
    await nextTick()
    expect(tooltipEl()?.textContent).toContain('按钮提示')
  })

  it('click trigger 内部 slotted button 的 Enter 不触发 wrapper 二次切换', async () => {
    const wrapper = mount(BzTooltip, {
      props: { content: '点击提示', trigger: 'click' },
      slots: {
        default: () => h('button', { class: 'slotted-btn', type: 'button' }, '按钮'),
      },
      attachTo: document.body,
    })
    const button = wrapper.find('.slotted-btn')
    await button.trigger('keydown', { key: 'Enter' })
    await nextTick()
    expect(tooltipEl()).toBeNull()
    expect(wrapper.emitted('open')).toBeUndefined()
  })

  it('disabled 时不打开、不响应 hover/focus/click，trigger 无 tabindex 且关闭已打开浮层', async () => {
    const wrapper = mount(BzTooltip, {
      props: { content: '禁用提示', delay: 0, disabled: false },
      slots: { default: () => '目标' },
      attachTo: document.body,
    })
    const trigger = wrapper.find('.bz-tooltip__trigger')
    await trigger.trigger('mouseenter')
    await nextTick()
    expect(tooltipEl()).not.toBeNull()

    await wrapper.setProps({ disabled: true })
    await nextTick()
    expect(tooltipEl()).toBeNull()
    expect(trigger.attributes('tabindex')).toBeUndefined()

    await wrapper.setProps({ disabled: false, trigger: 'click' })
    await wrapper.setProps({ disabled: true })
    await trigger.trigger('click')
    await trigger.trigger('focusin')
    await trigger.trigger('mouseenter')
    await nextTick()
    expect(tooltipEl()).toBeNull()
  })

  it('content slot、外观属性复制与 fixed 定位', async () => {
    const host = document.createElement('div')
    host.dataset.bzDensity = 'comfortable'
    host.dataset.bzTheme = 'light'
    document.body.appendChild(host)
    const wrapper = mount(BzTooltip, {
      props: { content: 'fallback', delay: 0, trigger: 'click' },
      slots: {
        default: () => '带插槽',
        content: () => h('strong', { class: 'custom-tip' }, '插槽内容'),
      },
      attachTo: host,
    })
    await wrapper.find('.bz-tooltip__trigger').trigger('click')
    await flushUi()
    const popper = tooltipEl()!
    expect(popper.querySelector('.custom-tip')?.textContent).toBe('插槽内容')
    expect(popper.dataset.bzDensity).toBe('comfortable')
    expect(popper.dataset.bzTheme).toBe('light')
    expect(popper.getAttribute('style')).toContain('position: fixed')
  })
})

describe('BzTag', () => {
  beforeEach(() => {
    initBzTestAppearance()
  })

  it('默认 neutral tone 类、内容渲染', () => {
    const wrapper = mount(BzTag, { slots: { default: () => '标签' } })
    expect(wrapper.classes()).toContain('bz-tag')
    expect(wrapper.classes()).toContain('bz-tag--neutral')
    expect(wrapper.find('.bz-tag__text').text()).toBe('标签')
    expect(wrapper.find('.bz-tag__close').exists()).toBe(false)
  })

  it('tone class、closable 默认 closeLabel=移除、自定义 closeLabel 与 close emit', async () => {
    const wrapper = mount(BzTag, {
      props: { tone: 'success', closable: true },
      slots: { default: () => '完成' },
    })
    expect(wrapper.classes()).toContain('bz-tag--success')
    const close = wrapper.find('.bz-tag__close')
    expect(close.attributes('aria-label')).toBe('移除')
    expect(close.attributes('type')).toBe('button')
    await close.trigger('click')
    expect(wrapper.emitted('close')).toHaveLength(1)

    await wrapper.setProps({ tone: 'danger', closeLabel: '删除标签' })
    expect(wrapper.classes()).toContain('bz-tag--danger')
    expect(wrapper.find('.bz-tag__close').attributes('aria-label')).toBe('删除标签')
    for (const tone of ['primary', 'warning', 'info'] as const) {
      await wrapper.setProps({ tone })
      expect(wrapper.classes()).toContain(`bz-tag--${tone}`)
    }
  })

  it('disabled 标记 aria-disabled，关闭按钮不渲染且不 emit close', async () => {
    const wrapper = mount(BzTag, {
      props: { closable: true, disabled: true },
      slots: { default: () => '禁用' },
    })
    expect(wrapper.attributes('aria-disabled')).toBe('true')
    expect(wrapper.classes()).toContain('bz-tag--disabled')
    expect(wrapper.find('.bz-tag__close').exists()).toBe(false)
  })

  it('close 点击阻止冒泡到父容器', async () => {
    const onParentClick = vi.fn()
    const Host = {
      render() {
        return h('div', { class: 'host', onClick: onParentClick }, [
          h(BzTag, { closable: true, onClose: () => {} }, () => 'x'),
        ])
      },
    }
    const wrapper = mount(Host)
    await wrapper.find('.bz-tag__close').trigger('click')
    expect(onParentClick).not.toHaveBeenCalled()
  })
})
