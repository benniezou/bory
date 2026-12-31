/**
 * BzInput · EP-10-02B-00 §4 权威契约测试
 * Props / v-model / IME / change / enter / clear 顺序与焦点 / attrs 切分 / 表单联动
 */
import { describe, it, expect, vi, afterEach } from 'vitest'
import { defineComponent, h, nextTick, reactive } from 'vue'
import { mount, enableAutoUnmount } from '@vue/test-utils'
import BzInput from '../../src/components/Bz/BzInput/BzInput.vue'
import BzForm from '../../src/components/Bz/BzForm/BzForm.vue'
import BzFormItem from '../../src/components/Bz/BzFormItem/BzFormItem.vue'
import { initBzTestAppearance, flushUi } from './bz-helpers'

enableAutoUnmount(afterEach)

function inputOf(wrapper: ReturnType<typeof mount>): HTMLInputElement {
  return wrapper.element.querySelector('input') as HTMLInputElement
}

describe('BzInput §4 API', () => {
  afterEach(() => {
    vi.restoreAllMocks()
  })

  it('渲染 modelValue 并支持 number / null / undefined 入参为空串', async () => {
    const wrapper = mount(BzInput, { props: { modelValue: 'ABC-001' } })
    expect(inputOf(wrapper).value).toBe('ABC-001')
    await wrapper.setProps({ modelValue: 12345 })
    expect(inputOf(wrapper).value).toBe('12345')
    await wrapper.setProps({ modelValue: null })
    expect(inputOf(wrapper).value).toBe('')
    await wrapper.setProps({ modelValue: undefined })
    expect(inputOf(wrapper).value).toBe('')
  })

  it('输入触发 update:modelValue 字符串负载，组件不额外 emit input 事件', async () => {
    const wrapper = mount(BzInput, { props: { modelValue: '' } })
    const input = inputOf(wrapper)
    const emitSpy = vi.spyOn(wrapper.vm.$, 'emit')
    input.value = 'MAT-01'
    input.dispatchEvent(new Event('input', { bubbles: true }))
    await nextTick()
    expect(wrapper.emitted('update:modelValue')?.[0]).toEqual(['MAT-01'])
    expect(emitSpy.mock.calls.map((call) => call[0])).not.toContain('input')
  })

  it('相同值重复 input 去重，不重复 emit update:modelValue', async () => {
    const wrapper = mount(BzInput, { props: { modelValue: 'A' } })
    const input = inputOf(wrapper)
    input.dispatchEvent(new Event('input', { bubbles: true }))
    input.dispatchEvent(new Event('input', { bubbles: true }))
    await nextTick()
    expect(wrapper.emitted('update:modelValue')).toBeUndefined()
  })

  it('受控闭环：输入 → 事件负载 → 宿主回写 → DOM 跟随；反向赋值也跟随', async () => {
    const wrapper = mount(BzInput, { props: { modelValue: 'A' } })
    const input = inputOf(wrapper)
    input.value = 'AB'
    input.dispatchEvent(new Event('input'))
    expect(wrapper.emitted('update:modelValue')?.at(-1)).toEqual(['AB'])
    await wrapper.setProps({ modelValue: 'AB' })
    expect(input.value).toBe('AB')
    await wrapper.setProps({ modelValue: 'ZZ' })
    expect(input.value).toBe('ZZ')
  })

  it('type=number 输出事件负载仍为字符串', async () => {
    const wrapper = mount(BzInput, { props: { modelValue: '', type: 'number' } })
    const input = inputOf(wrapper)
    expect(input.type).toBe('number')
    input.value = '42'
    input.dispatchEvent(new Event('input'))
    expect(wrapper.emitted('update:modelValue')?.[0]).toEqual(['42'])
  })

  it('IME：compositionstart 期间 input 不 emit；compositionend 补发一次；后续同值 input 去重', async () => {
    const wrapper = mount(BzInput, { props: { modelValue: '' } })
    const input = inputOf(wrapper)
    input.dispatchEvent(new CompositionEvent('compositionstart'))
    input.value = 'ni'
    input.dispatchEvent(new Event('input', { bubbles: true }))
    await nextTick()
    expect(wrapper.emitted('update:modelValue')).toBeUndefined()

    input.value = '你好'
    input.dispatchEvent(new CompositionEvent('compositionend', { bubbles: true }))
    await nextTick()
    expect(wrapper.emitted('update:modelValue')).toEqual([['你好']])

    input.dispatchEvent(new Event('input', { bubbles: true }))
    await nextTick()
    expect(wrapper.emitted('update:modelValue')).toHaveLength(1)
  })

  it('IME compositionend 值未变化时不补发', async () => {
    const wrapper = mount(BzInput, { props: { modelValue: 'abc' } })
    const input = inputOf(wrapper)
    input.dispatchEvent(new CompositionEvent('compositionstart'))
    input.value = 'abc'
    input.dispatchEvent(new CompositionEvent('compositionend', { bubbles: true }))
    await nextTick()
    expect(wrapper.emitted('update:modelValue')).toBeUndefined()
  })

  it('IME 组合期间忽略外部 modelValue 同步，compositionend 后再恢复同步', async () => {
    const wrapper = mount(BzInput, { props: { modelValue: '' } })
    const input = inputOf(wrapper)
    input.dispatchEvent(new CompositionEvent('compositionstart'))
    input.value = '正在输入'
    input.dispatchEvent(new Event('input', { bubbles: true }))
    await wrapper.setProps({ modelValue: '外部值' })
    expect(input.value).toBe('正在输入')
    input.dispatchEvent(new CompositionEvent('compositionend', { bubbles: true }))
    await nextTick()
    expect(wrapper.emitted('update:modelValue')?.at(-1)).toEqual(['正在输入'])
    await wrapper.setProps({ modelValue: '外部值2' })
    expect(input.value).toBe('外部值2')
  })

  it('clearable：有值显示清空按钮；disabled / readonly / 无值时不显示', async () => {
    const wrapper = mount(BzInput, { props: { modelValue: '', clearable: true } })
    expect(wrapper.find('.bz-input__clear').exists()).toBe(false)
    await wrapper.setProps({ modelValue: 'x' })
    expect(wrapper.find('.bz-input__clear').exists()).toBe(true)
    await wrapper.setProps({ disabled: true })
    expect(wrapper.find('.bz-input__clear').exists()).toBe(false)
    await wrapper.setProps({ disabled: false, readonly: true })
    expect(wrapper.find('.bz-input__clear').exists()).toBe(false)
    await wrapper.setProps({ readonly: false })
    expect(wrapper.find('.bz-input__clear').exists()).toBe(true)
  })

  it('清空严格按 update:modelValue("") → change("") → clear 顺序 emit', async () => {
    const order: Array<[string, unknown]> = []
    const wrapper = mount(BzInput, {
      props: {
        modelValue: 'x',
        clearable: true,
        'onUpdate:modelValue': (v: string) => order.push(['update', v]),
        onChange: (v: string) => order.push(['change', v]),
        onClear: () => order.push(['clear', undefined]),
      },
      attachTo: document.body,
    })
    await wrapper.find('.bz-input__clear').trigger('click')
    expect(order).toEqual([
      ['update', ''],
      ['change', ''],
      ['clear', undefined],
    ])
    expect(wrapper.emitted('update:modelValue')?.[0]).toEqual([''])
    expect(wrapper.emitted('change')?.[0]).toEqual([''])
    expect(wrapper.emitted('clear')).toHaveLength(1)
  })

  it('清空按钮 mousedown preventDefault；聚焦清空按钮点击后焦点回到输入框', async () => {
    const wrapper = mount(BzInput, {
      props: { modelValue: 'x', clearable: true },
      attachTo: document.body,
    })
    const input = inputOf(wrapper)
    const clearBtn = wrapper.find('.bz-input__clear')
    input.focus()
    const down = new MouseEvent('mousedown', { bubbles: true, cancelable: true })
    clearBtn.element.dispatchEvent(down)
    expect(down.defaultPrevented).toBe(true)
    expect(document.activeElement).toBe(input)
    expect(wrapper.emitted('blur')).toBeFalsy()

    const btnEl = clearBtn.element as HTMLButtonElement
    btnEl.focus()
    expect(document.activeElement).toBe(btnEl)
    await clearBtn.trigger('click')
    await nextTick()
    expect(document.activeElement).toBe(input)
  })

  it('清空时若焦点不在输入框/清空按钮（body），清空后下一帧聚焦输入框', async () => {
    const wrapper = mount(BzInput, {
      props: { modelValue: 'x', clearable: true },
      attachTo: document.body,
    })
    expect(document.activeElement).toBe(document.body)
    await wrapper.find('.bz-input__clear').trigger('click')
    await nextTick()
    expect(document.activeElement).toBe(inputOf(wrapper))
  })

  it('清空按钮为 type=button 且内联 SVG 带 aria-hidden，含中文 aria-label', () => {
    const wrapper = mount(BzInput, { props: { modelValue: 'x', clearable: true } })
    const clearBtn = wrapper.find('.bz-input__clear')
    expect(clearBtn.attributes('type')).toBe('button')
    expect(clearBtn.attributes('aria-label')).toBe('清空输入')
    const svg = clearBtn.find('svg')
    expect(svg.exists()).toBe(true)
    expect(svg.attributes('aria-hidden')).toBe('true')
  })

  it('disabled / readonly / invalid 落到原生属性、状态类与 aria-invalid', async () => {
    const wrapper = mount(BzInput, { props: { disabled: true } })
    const input = inputOf(wrapper)
    expect(input.disabled).toBe(true)
    expect(wrapper.classes()).toContain('bz-input--disabled')

    await wrapper.setProps({ disabled: false, readonly: true, invalid: true })
    expect(input.readOnly).toBe(true)
    expect(wrapper.classes()).toContain('bz-input--readonly')
    expect(wrapper.classes()).toContain('bz-input--invalid')
    expect(input.getAttribute('aria-invalid')).toBe('true')

    await wrapper.setProps({ invalid: false })
    expect(input.getAttribute('aria-invalid')).toBeNull()
  })

  it('DOM 顺序固定：prefix → input → clear → suffix', () => {
    const wrapper = mount(BzInput, {
      props: { modelValue: 'x', clearable: true },
      slots: { prefix: '<span class="p">P</span>', suffix: '<span class="s">S</span>' },
    })
    const children = Array.from(wrapper.element.children) as HTMLElement[]
    expect(children.map((el) => el.className)).toEqual([
      'bz-input__prefix',
      'bz-input__field',
      'bz-input__clear',
      'bz-input__suffix',
    ])
  })

  it('inheritAttrs=false：class/style 合并到根，其余 attrs 转发到原生 input', () => {
    const wrapper = mount(BzInput, {
      props: {
        type: 'search',
        name: 'materialCode',
        id: 'material-code',
        placeholder: '请输入料号',
        autocomplete: 'off',
        maxlength: 12,
      },
      attrs: {
        class: 'outer-class',
        style: 'width: 200px',
        'aria-label': '料号',
        'data-test': 'input-attr',
      },
    })
    const root = wrapper.element as HTMLElement
    const input = inputOf(wrapper)
    expect(root.classList.contains('bz-input')).toBe(true)
    expect(root.classList.contains('outer-class')).toBe(true)
    expect(root.getAttribute('style')).toContain('width: 200px')
    expect(root.getAttribute('aria-label')).toBeNull()
    expect(input.getAttribute('aria-label')).toBe('料号')
    expect(input.getAttribute('data-test')).toBe('input-attr')
    expect(input.id).toBe('material-code')
    expect(input.name).toBe('materialCode')
    expect(input.type).toBe('search')
    expect(input.placeholder).toBe('请输入料号')
    expect(input.getAttribute('autocomplete')).toBe('off')
    expect(input.getAttribute('maxlength')).toBe('12')
  })

  it('focus / blur / change 事件透传负载，blur 触发一次', async () => {
    const wrapper = mount(BzInput, { attachTo: document.body })
    const input = inputOf(wrapper)
    input.focus()
    input.value = 'abc'
    input.dispatchEvent(new Event('change', { bubbles: true }))
    input.blur()
    await nextTick()
    expect(wrapper.emitted('focus')?.[0]?.[0]).toBeInstanceOf(FocusEvent)
    expect(wrapper.emitted('change')?.[0]).toEqual(['abc'])
    expect(wrapper.emitted('blur')?.[0]?.[0]).toBeInstanceOf(FocusEvent)
    expect(wrapper.emitted('blur')).toHaveLength(1)
  })

  it('Enter：非 IME 触发 enter 且不 preventDefault；IME/composition/keyCode 229 不触发', async () => {
    const wrapper = mount(BzInput)
    const input = inputOf(wrapper)

    const normal = new KeyboardEvent('keydown', { key: 'Enter', bubbles: true, cancelable: true })
    input.dispatchEvent(normal)
    expect(wrapper.emitted('enter')).toHaveLength(1)
    expect(normal.defaultPrevented).toBe(false)

    const composing = new KeyboardEvent('keydown', {
      key: 'Enter',
      bubbles: true,
      cancelable: true,
      isComposing: true,
    })
    input.dispatchEvent(composing)
    expect(wrapper.emitted('enter')).toHaveLength(1)

    const key229 = new KeyboardEvent('keydown', { key: 'Enter', bubbles: true, cancelable: true })
    Object.defineProperty(key229, 'keyCode', { value: 229 })
    input.dispatchEvent(key229)
    expect(wrapper.emitted('enter')).toHaveLength(1)

    input.dispatchEvent(new CompositionEvent('compositionstart'))
    input.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter', bubbles: true }))
    input.dispatchEvent(new CompositionEvent('compositionend', { bubbles: true }))
    expect(wrapper.emitted('enter')).toHaveLength(1)
  })

  it('非 Enter 按键不触发 enter', () => {
    const wrapper = mount(BzInput)
    inputOf(wrapper).dispatchEvent(new KeyboardEvent('keydown', { key: 'a', bubbles: true }))
    expect(wrapper.emitted('enter')).toBeUndefined()
  })

  it('expose focus(options) / blur 控制原生 input', async () => {
    const wrapper = mount(BzInput, { attachTo: document.body })
    const input = inputOf(wrapper)
    const vm = wrapper.vm as unknown as {
      focus: (options?: FocusOptions) => void
      blur: () => void
    }
    vm.focus({ preventScroll: true })
    expect(document.activeElement).toBe(input)
    vm.blur()
    expect(document.activeElement).not.toBe(input)
  })

  it('与 BzFormItem 联动：使用表单项 id，合并 aria-describedby，derive disabled/invalid', async () => {
    initBzTestAppearance()
    const model = reactive({ name: '' })
    const Parent = defineComponent({
      render() {
        return h(
          BzForm,
          { model, rules: { name: [{ required: true, message: '必填' }] } },
          {
            default: () =>
              h(
                BzFormItem,
                { prop: 'name', label: '名称', hint: '提示' },
                () =>
                  h(BzInput, {
                    modelValue: model.name,
                    'onUpdate:modelValue': (v: string) => {
                      model.name = v
                    },
                    'aria-describedby': 'extra-desc',
                  }),
              ),
          },
        )
      },
    })
    const wrapper = mount(Parent, { attachTo: document.body })
    const input = wrapper.find('input').element as HTMLInputElement
    const label = wrapper.find('label')
    expect(input.id).toBeTruthy()
    expect(label.attributes('for')).toBe(input.id)
    const hintId = wrapper.find('.bz-form-item__hint').attributes('id')!
    expect(input.getAttribute('aria-describedby')).toBe(`${hintId} extra-desc`)

    await wrapper.find('form').trigger('submit')
    await flushUi()
    expect(input.getAttribute('aria-invalid')).toBe('true')
  })
  it('API 契约与 EP-10-02B-00 §4 一致：11 个 prop，且不含 size 等被否决项', () => {
    const wrapper = mount(BzInput, { props: { modelValue: '' } })
    const keys = Object.keys(wrapper.vm.$props).sort()
    expect(keys).toEqual(
      [
        'autocomplete',
        'clearable',
        'disabled',
        'id',
        'invalid',
        'maxlength',
        'modelValue',
        'name',
        'placeholder',
        'readonly',
        'type',
      ].sort(),
    )
    // 文档明确「不提供 size / clearIcon / showPassword / formatter-parser」
    for (const banned of ['size', 'clearIcon', 'showPassword', 'formatter', 'parser']) {
      expect(keys).not.toContain(banned)
    }
  })

  it('placeholder 透传原生且不施加内联高度/裁切样式（密度切换时由令牌控制）', () => {
    const wrapper = mount(BzInput, { props: { placeholder: '请输入物料编码' } })
    const input = inputOf(wrapper)
    expect(input.getAttribute('placeholder')).toBe('请输入物料编码')
    expect(input.getAttribute('style')).toBeNull()
    expect(wrapper.element.getAttribute('style')).toBeNull()
  })

  it('disabled / readonly 只改状态类与原生属性，不写入内联尺寸', async () => {
    const wrapper = mount(BzInput, { props: { modelValue: 'X' } })
    await wrapper.setProps({ disabled: true })
    expect(wrapper.classes()).toContain('bz-input--disabled')
    expect(inputOf(wrapper).disabled).toBe(true)
    expect(wrapper.element.getAttribute('style')).toBeNull()

    await wrapper.setProps({ disabled: false, readonly: true })
    expect(wrapper.classes()).toContain('bz-input--readonly')
    expect(inputOf(wrapper).hasAttribute('readonly')).toBe(true)
    expect(inputOf(wrapper).disabled).toBe(false)
    expect(wrapper.element.getAttribute('style')).toBeNull()
  })
})
