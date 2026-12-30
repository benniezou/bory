/**
 * BzButton · 组件测试（渲染 / Props / Events / Slots / Disabled / Loading / 键盘与无障碍）
 */
import { describe, it, expect, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import { BzButton } from '../../src/components/Bz/BzButton/index.ts'

describe('BzButton', () => {
  it('渲染为原生 button，默认 type=primary、size=default、nativeType=button', () => {
    const wrapper = mount(BzButton, { slots: { default: '保存' } })
    const el = wrapper.element as HTMLButtonElement
    expect(el.tagName).toBe('BUTTON')
    expect(el.type).toBe('button')
    expect(wrapper.classes()).toContain('bz-button--primary')
    expect(wrapper.classes()).toContain('bz-button--default')
    expect(wrapper.text()).toContain('保存')
  })

  it('四种类型与三种尺寸都落到对应类名', async () => {
    const wrapper = mount(BzButton)
    for (const type of ['secondary', 'text', 'danger'] as const) {
      await wrapper.setProps({ type })
      expect(wrapper.classes()).toContain(`bz-button--${type}`)
    }
    for (const size of ['small', 'large'] as const) {
      await wrapper.setProps({ size })
      expect(wrapper.classes()).toContain(`bz-button--${size}`)
    }
  })

  it('点击触发 click 事件并透传原生事件对象', async () => {
    const onClick = vi.fn()
    const wrapper = mount(BzButton, { props: { onClick } })
    await wrapper.trigger('click')
    expect(onClick).toHaveBeenCalledTimes(1)
    expect(onClick.mock.calls[0][0]).toBeInstanceOf(MouseEvent)
  })

  it('disabled 时不触发 click，且原生 disabled / aria-disabled 均生效', async () => {
    const onClick = vi.fn()
    const wrapper = mount(BzButton, { props: { disabled: true, onClick } })
    const el = wrapper.element as HTMLButtonElement
    expect(el.disabled).toBe(true)
    expect(el.getAttribute('aria-disabled')).toBe('true')
    await wrapper.trigger('click')
    expect(onClick).not.toHaveBeenCalled()
  })

  it('loading 时禁用交互、带 aria-busy 与指示器，并阻止重复触发', async () => {
    const onClick = vi.fn()
    const wrapper = mount(BzButton, { props: { loading: true, onClick } })
    expect((wrapper.element as HTMLButtonElement).disabled).toBe(true)
    expect(wrapper.attributes('aria-busy')).toBe('true')
    expect(wrapper.find('.bz-button__spinner').exists()).toBe(true)
    await wrapper.trigger('click')
    await wrapper.trigger('click')
    expect(onClick).not.toHaveBeenCalled()
  })

  it('loading 解除后恢复点击（防连点是 loading 期行为，不是永久限流）', async () => {
    const onClick = vi.fn()
    const wrapper = mount(BzButton, { props: { loading: true, onClick } })

    await wrapper.trigger('click')
    expect(onClick).not.toHaveBeenCalled()

    await wrapper.setProps({ loading: false })
    expect((wrapper.element as HTMLButtonElement).disabled).toBe(false)
    expect(wrapper.find('.bz-button__spinner').exists()).toBe(false)
    expect(wrapper.attributes('aria-busy')).toBeUndefined()

    await wrapper.trigger('click')
    await wrapper.trigger('click')
    expect(onClick, '解除后每次点击都算，证明不是「只放行一次」').toHaveBeenCalledTimes(2)
  })

  it('程序化 dispatch 的 click 也不能穿透 disabled（防冒泡绕过）', () => {
    const onClick = vi.fn()
    const wrapper = mount(BzButton, { props: { disabled: true, onClick } })
    const event = new MouseEvent('click', { bubbles: true, cancelable: true })
    wrapper.element.dispatchEvent(event)
    expect(onClick).not.toHaveBeenCalled()
    expect(event.defaultPrevented).toBe(true)
  })

  it('原生属性透传（aria-* / data-* / form / autofocus）', () => {
    const wrapper = mount(BzButton, {
      attrs: { 'aria-label': '提交订单', 'data-test': 'btn', form: 'order-form' },
    })
    const el = wrapper.element as HTMLButtonElement
    expect(el.getAttribute('aria-label')).toBe('提交订单')
    expect(el.getAttribute('data-test')).toBe('btn')
    expect(el.getAttribute('form')).toBe('order-form')
  })

  it('nativeType 可设为 submit，默认不误触发表单提交', async () => {
    const wrapper = mount(BzButton)
    expect((wrapper.element as HTMLButtonElement).type).toBe('button')
    await wrapper.setProps({ nativeType: 'submit' })
    expect((wrapper.element as HTMLButtonElement).type).toBe('submit')
  })

  it('键盘可操作：具备原生 button 语义（可聚焦、Enter/Space 由浏览器触发 click）', () => {
    const wrapper = mount(BzButton)
    const el = wrapper.element as HTMLButtonElement
    // 原生 button 默认可聚焦，且未被人为设置负 tabindex
    expect(el.hasAttribute('tabindex')).toBe(false)
    expect(el.tabIndex).toBe(0)
    expect(el.type).toBe('button')
  })

  it('loading 时给按钮设置 disabled，从而移出 Tab 序列', async () => {
    const wrapper = mount(BzButton, { props: { loading: true } })
    expect((wrapper.element as HTMLButtonElement).disabled).toBe(true)
  })

  it('block 变体占满宽度', async () => {
    const wrapper = mount(BzButton, { props: { block: true } })
    expect(wrapper.classes()).toContain('bz-button--block')
  })

  it('通过 expose 暴露 isDisabled 供调用方判定', () => {
    const wrapper = mount(BzButton, { props: { loading: true } })
    expect((wrapper.vm as unknown as { isDisabled: boolean }).isDisabled).toBe(true)
  })
})
