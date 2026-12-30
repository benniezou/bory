/**
 * BzInput · 组件测试（Props / v-model / 清空 / 禁用只读 / 错误态 / 插槽 / 焦点）
 */
import { describe, it, expect, vi } from 'vitest'
import { nextTick } from 'vue'
import { mount } from '@vue/test-utils'
import { BzInput } from '../../src/components/Bz/BzInput/index.ts'

describe('BzInput', () => {
  it('渲染 modelValue，并支持 number / null 入参', async () => {
    const wrapper = mount(BzInput, { props: { modelValue: 'ABC-001' } })
    expect((wrapper.element.querySelector('input') as HTMLInputElement).value).toBe('ABC-001')
    await wrapper.setProps({ modelValue: 12345 })
    expect((wrapper.element.querySelector('input') as HTMLInputElement).value).toBe('12345')
    await wrapper.setProps({ modelValue: null })
    expect((wrapper.element.querySelector('input') as HTMLInputElement).value).toBe('')
  })

  it('输入触发 update:modelValue 与 input 事件', async () => {
    const wrapper = mount(BzInput, { props: { modelValue: '' } })
    const input = wrapper.element.querySelector('input') as HTMLInputElement
    input.value = 'MAT-01'
    input.dispatchEvent(new Event('input', { bubbles: true }))
    await nextTick()
    expect(wrapper.emitted('update:modelValue')?.[0]).toEqual(['MAT-01'])
    expect(wrapper.emitted('input')?.[0]?.[0]).toBe('MAT-01')
  })

  it('受控闭环：输入 → 事件负载 → 宿主回写 → DOM 值跟随（v-model 真实链路）', async () => {
    const wrapper = mount(BzInput, { props: { modelValue: 'A' } })
    const input = wrapper.element.querySelector('input') as HTMLInputElement

    input.value = 'AB'
    input.dispatchEvent(new Event('input'))
    expect(wrapper.emitted('update:modelValue')?.at(-1)).toEqual(['AB'])

    await wrapper.setProps({ modelValue: 'AB' })
    expect(input.value, '宿主回写后 DOM 保持一致').toBe('AB')

    await wrapper.setProps({ modelValue: 'ZZ' })
    expect(input.value, '宿主反向赋值（联动/重置）也跟随').toBe('ZZ')
  })

  it('type=number 时事件负载仍是字符串（与 BzInputEmits 契约一致）', () => {
    const wrapper = mount(BzInput, { props: { modelValue: '', type: 'number' } })
    const input = wrapper.element.querySelector('input') as HTMLInputElement
    expect(input.type).toBe('number')

    input.value = '42'
    input.dispatchEvent(new Event('input'))
    // 浏览器对 number 输入也只给字符串；若 payload 转成 number，宿主侧比较/精度会分叉
    expect(wrapper.emitted('update:modelValue')?.[0]).toEqual(['42'])
  })

  it('clearable：有值显示清空按钮，点击后回空并聚焦输入框', async () => {
    const wrapper = mount(BzInput, { props: { modelValue: 'x', clearable: true }, attachTo: document.body })
    const clearBtn = wrapper.element.querySelector('.bz-input__clear') as HTMLButtonElement
    expect(clearBtn).not.toBeNull()
    clearBtn.click()
    await nextTick()
    expect(wrapper.emitted('update:modelValue')?.[0]).toEqual([''])
    expect(wrapper.emitted('clear')).toBeTruthy()
    expect(document.activeElement).toBe(wrapper.element.querySelector('input'))
  })

  it('清空按钮在 mousedown 阶段阻止焦点转移：input 不失焦，blur 校验不被误触发', async () => {
    const wrapper = mount(BzInput, { props: { modelValue: 'x', clearable: true }, attachTo: document.body })
    const input = wrapper.element.querySelector('input') as HTMLInputElement
    const clearBtn = wrapper.element.querySelector('.bz-input__clear') as HTMLButtonElement

    input.focus()
    expect(document.activeElement).toBe(input)

    const down = new MouseEvent('mousedown', { bubbles: true, cancelable: true })
    clearBtn.dispatchEvent(down)

    expect(down.defaultPrevented, '必须 preventDefault，否则浏览器会把焦点移到按钮').toBe(true)
    expect(document.activeElement, '焦点仍留在输入框').toBe(input)
    expect(wrapper.emitted('blur'), '未产生 blur，校验不会被清空动作误触发').toBeFalsy()

    clearBtn.click()
    await new Promise((r) => setTimeout(r, 0))
    // 受控组件：清空通过事件交给宿主，DOM value 由下一次 props 更新决定，这里断言事件负载
    expect(wrapper.emitted('update:modelValue')?.at(-1)).toEqual([''])
    expect(wrapper.emitted('clear')).toBeTruthy()
    expect(document.activeElement).toBe(input)
  })

  it('clearable 在无值 / 禁用 / 只读时不显示清空按钮', async () => {
    const wrapper = mount(BzInput, { props: { modelValue: '', clearable: true } })
    expect(wrapper.element.querySelector('.bz-input__clear')).toBeNull()
    await wrapper.setProps({ modelValue: 'x', disabled: true })
    expect(wrapper.element.querySelector('.bz-input__clear')).toBeNull()
    await wrapper.setProps({ disabled: false, readonly: true })
    expect(wrapper.element.querySelector('.bz-input__clear')).toBeNull()
  })

  it('disabled / readonly 落到原生属性与状态类', async () => {
    const wrapper = mount(BzInput, { props: { disabled: true } })
    const input = wrapper.element.querySelector('input') as HTMLInputElement
    expect(input.disabled).toBe(true)
    expect(wrapper.classes()).toContain('bz-input--disabled')

    await wrapper.setProps({ disabled: false, readonly: true })
    expect(input.readOnly).toBe(true)
    expect(wrapper.classes()).toContain('bz-input--readonly')
  })

  it('invalid 状态设置 aria-invalid 与错误类', async () => {
    const wrapper = mount(BzInput, { props: { invalid: true } })
    const input = wrapper.element.querySelector('input') as HTMLInputElement
    expect(input.getAttribute('aria-invalid')).toBe('true')
    expect(wrapper.classes()).toContain('bz-input--invalid')
  })

  it('prefix / suffix 插槽渲染', () => {
    const wrapper = mount(BzInput, {
      slots: { prefix: '<span class="p">料号</span>', suffix: '<span class="s">单位</span>' },
    })
    expect(wrapper.element.querySelector('.p')).not.toBeNull()
    expect(wrapper.element.querySelector('.s')).not.toBeNull()
  })

  it('原生属性透传到内部 input（maxlength / aria-label / type）', () => {
    const wrapper = mount(BzInput, {
      props: { type: 'number' },
      attrs: { maxlength: '12', 'aria-label': '数量' },
    })
    const input = wrapper.element.querySelector('input') as HTMLInputElement
    expect(input.getAttribute('maxlength')).toBe('12')
    expect(input.getAttribute('aria-label')).toBe('数量')
    expect(input.type).toBe('number')
  })

  it('focus / blur 事件上报', async () => {
    const wrapper = mount(BzInput, { attachTo: document.body })
    const input = wrapper.element.querySelector('input') as HTMLInputElement
    input.dispatchEvent(new FocusEvent('focus'))
    input.dispatchEvent(new FocusEvent('blur'))
    await nextTick()
    expect(wrapper.emitted('focus')).toBeTruthy()
    expect(wrapper.emitted('blur')).toBeTruthy()
  })

  it('尺寸档切换为 small / large 类名', async () => {
    const wrapper = mount(BzInput, { props: { size: 'small' } })
    expect(wrapper.classes()).toContain('bz-input--small')
    await wrapper.setProps({ size: 'large' })
    expect(wrapper.classes()).toContain('bz-input--large')
  })

  it('expose focus() 可程序化聚焦', async () => {
    const wrapper = mount(BzInput, { attachTo: document.body })
    ;(wrapper.vm as unknown as { focus: () => void }).focus()
    await nextTick()
    expect(document.activeElement).toBe(wrapper.element.querySelector('input'))
  })
})
