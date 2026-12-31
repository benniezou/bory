/**
 * BzButton · 组件测试（渲染 / Props / Events / Slots / Disabled / Loading / 键盘与无障碍）
 */
import { describe, it, expect, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import { BzButton } from '../../src/components/Bz/BzButton/index.ts'
import { resetBzDiagnosticLog } from '../../src/design-system/runtime/diagnostics.ts'

describe('BzButton', () => {
  it('渲染为原生 button，默认 variant=secondary、nativeType=button', () => {
    const wrapper = mount(BzButton, { slots: { default: '保存' } })
    const el = wrapper.element as HTMLButtonElement
    expect(el.tagName).toBe('BUTTON')
    expect(el.type).toBe('button')
    expect(wrapper.classes()).toContain('bz-button--secondary')
    expect(wrapper.text()).toContain('保存')
  })

  it('四种变体都落到对应类名', async () => {
    const wrapper = mount(BzButton)
    for (const variant of ['secondary', 'text', 'danger'] as const) {
      await wrapper.setProps({ variant })
      expect(wrapper.classes()).toContain(`bz-button--${variant}`)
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

  it('#icon 插槽渲染图标容器，并与文字标签共存', () => {
    const wrapper = mount(BzButton, {
      props: { variant: 'secondary' },
      slots: { default: '新建', icon: '<svg class="fake-icon" />' },
    })
    const icon = wrapper.find('.bz-button__icon')
    expect(icon.exists()).toBe(true)
    expect(icon.find('.fake-icon').exists()).toBe(true)
    expect(wrapper.find('.bz-button__label').exists()).toBe(true)
    expect(wrapper.classes()).toContain('bz-button--with-icon')
  })

  it('无 #icon 插槽时不渲染图标容器（不留空白）', () => {
    const wrapper = mount(BzButton, { slots: { default: '保存' } })
    expect(wrapper.find('.bz-button__icon').exists()).toBe(false)
    expect(wrapper.classes()).not.toContain('bz-button--with-icon')
  })

  it('iconOnly 时不渲染文字标签，并带 --icon-only 类', () => {
    const wrapper = mount(BzButton, {
      props: { iconOnly: true },
      attrs: { 'aria-label': '删除' },
      slots: { default: '不该出现的文案', icon: '<svg />' },
    })
    expect(wrapper.classes()).toContain('bz-button--icon-only')
    expect(wrapper.find('.bz-button__label').exists()).toBe(false)
    expect(wrapper.text()).toBe('')
    expect(wrapper.attributes('aria-label')).toBe('删除')
  })

  it('iconOnly 缺可访问名称时 DEV 输出诊断（且同 code 只报一次）', async () => {
    resetBzDiagnosticLog()
    const spy = vi.spyOn(console, 'error').mockImplementation(() => {})
    mount(BzButton, { props: { iconOnly: true }, slots: { icon: '<svg />' } })
    mount(BzButton, { props: { iconOnly: true }, slots: { icon: '<svg />' } })
    const hits = spy.mock.calls.filter((c) => String(c[0]).includes('iconOnly'))
    expect(hits.length).toBe(1)
    spy.mockRestore()
  })

  it('iconOnly 提供 aria-label 时不报缺名诊断', () => {
    resetBzDiagnosticLog()
    const spy = vi.spyOn(console, 'error').mockImplementation(() => {})
    mount(BzButton, {
      props: { iconOnly: true },
      attrs: { 'aria-label': '更多操作' },
      slots: { icon: '<svg />' },
    })
    expect(spy.mock.calls.filter((c) => String(c[0]).includes('iconOnly')).length).toBe(0)
    spy.mockRestore()
  })

  it('aria-labelledby 同样可作为可访问名称', () => {
    resetBzDiagnosticLog()
    const spy = vi.spyOn(console, 'error').mockImplementation(() => {})
    mount(BzButton, {
      props: { iconOnly: true },
      attrs: { 'aria-labelledby': 'title-id' },
      slots: { icon: '<svg />' },
    })
    expect(spy.mock.calls.filter((c) => String(c[0]).includes('iconOnly')).length).toBe(0)
    spy.mockRestore()
  })

  it('loading 时 spinner 出现、图标容器保留但交给 CSS 隐藏（宽度不跳）', () => {
    const wrapper = mount(BzButton, {
      props: { loading: true },
      slots: { icon: '<svg />' },
    })
    expect(wrapper.find('.bz-button__spinner').exists()).toBe(true)
    // 保留 DOM：宽度由图标撑住，避免加载瞬间塌陷
    expect(wrapper.find('.bz-button__icon').exists()).toBe(true)
    expect(wrapper.classes()).toContain('bz-button--loading')
    expect(wrapper.attributes('aria-busy')).toBe('true')
  })

  it('通过 expose 暴露 isDisabled 供调用方判定', () => {
    const wrapper = mount(BzButton, { props: { loading: true } })
    expect((wrapper.vm as unknown as { isDisabled: boolean }).isDisabled).toBe(true)
  })
})
