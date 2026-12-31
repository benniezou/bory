import { describe, it, expect, beforeEach, afterEach } from 'vitest'
import { h, nextTick, reactive } from 'vue'
import { mount, enableAutoUnmount } from '@vue/test-utils'
import BzCheckbox from '../../src/components/Bz/BzCheckbox/BzCheckbox.vue'
import BzCheckboxGroup from '../../src/components/Bz/BzCheckboxGroup/BzCheckboxGroup.vue'
import BzRadio from '../../src/components/Bz/BzRadio/BzRadio.vue'
import BzRadioGroup from '../../src/components/Bz/BzRadioGroup/BzRadioGroup.vue'
import BzForm from '../../src/components/Bz/BzForm/BzForm.vue'
import BzFormItem from '../../src/components/Bz/BzFormItem/BzFormItem.vue'
import { initBzTestAppearance, setNativeChecked, flushUi } from './bz-helpers'

enableAutoUnmount(afterEach)

describe('BzCheckbox / BzCheckboxGroup', () => {
  beforeEach(() => {
    initBzTestAppearance()
  })

  afterEach(() => {
    document.body.innerHTML = ''
  })

  it('独立 Checkbox：原生 type/name/aria-label，change 与 update:modelValue，受控 checked', async () => {
    const wrapper = mount(BzCheckbox, {
      props: { modelValue: false, name: 'agree', ariaLabel: '同意条款' },
      slots: { default: () => '同意' },
      attachTo: document.body,
    })

    const input = wrapper.find('input').element as HTMLInputElement
    expect(input.type).toBe('checkbox')
    expect(input.name).toBe('agree')
    expect(input.getAttribute('aria-label')).toBe('同意条款')
    expect(input.checked).toBe(false)
    expect(wrapper.text()).toContain('同意')

    setNativeChecked(input, true)
    await nextTick()
    expect(wrapper.emitted('update:modelValue')?.[0]).toEqual([true])
    expect(wrapper.emitted('change')?.[0]).toEqual([true])
    expect(input.checked).toBe(false)

    await wrapper.setProps({ modelValue: true })
    await nextTick()
    expect(input.checked).toBe(true)
    expect(wrapper.classes()).toContain('bz-checkbox--checked')
  })

  it('Checkbox indeterminate 同步 DOM property 与 aria-checked=mixed', async () => {
    const wrapper = mount(BzCheckbox, {
      props: { modelValue: false, indeterminate: true },
      attachTo: document.body,
    })
    const input = wrapper.find('input').element as HTMLInputElement
    expect(input.indeterminate).toBe(true)
    expect(input.getAttribute('aria-checked')).toBe('mixed')
    expect(wrapper.classes()).toContain('bz-checkbox--indeterminate')

    await wrapper.setProps({ indeterminate: false })
    await nextTick()
    expect(input.indeterminate).toBe(false)
    expect(input.getAttribute('aria-checked')).toBeNull()
  })

  it('Checkbox disabled 阻止变更并恢复 DOM，invalid 传递 aria-invalid', async () => {
    const wrapper = mount(BzCheckbox, {
      props: { modelValue: false, disabled: true, invalid: true },
      attachTo: document.body,
    })
    const input = wrapper.find('input').element as HTMLInputElement
    expect(input.disabled).toBe(true)
    expect(input.getAttribute('aria-invalid')).toBe('true')
    expect(wrapper.classes()).toContain('bz-checkbox--disabled')

    setNativeChecked(input, true)
    await nextTick()
    expect(wrapper.emitted('update:modelValue')).toBeUndefined()
    expect(wrapper.emitted('change')).toBeUndefined()
    expect(input.checked).toBe(false)

    await wrapper.setProps({ disabled: false })
    await nextTick()
    expect(input.disabled).toBe(false)
    expect(input.getAttribute('aria-invalid')).toBe('true')
  })

  it('CheckboxGroup：role=group、选中/取消/去重/0/false 值、disabled 与 ARIA 级联', async () => {
    const wrapper = mount(BzCheckboxGroup, {
      props: { modelValue: ['a', 0], name: 'tags' },
      slots: {
        default: () => [
          h(BzCheckbox, { value: 'a', ariaLabel: 'A' }, () => 'A'),
          h(BzCheckbox, { value: 0, ariaLabel: '零' }, () => '零'),
          h(BzCheckbox, { value: false, ariaLabel: '否' }, () => '否'),
        ],
      },
      attachTo: document.body,
    })

    const group = wrapper.find('[role="group"]')
    expect(group.exists()).toBe(true)
    expect(group.attributes('aria-invalid')).toBeUndefined()

    const inputs = wrapper.findAll('input').map((w) => w.element as HTMLInputElement)
    expect(inputs.map((input) => input.name)).toEqual(['tags', 'tags', 'tags'])
    expect(inputs[0].checked).toBe(true)
    expect(inputs[1].checked).toBe(true)
    expect(inputs[2].checked).toBe(false)
    expect(inputs[0].getAttribute('aria-label')).toBe('A')

    setNativeChecked(inputs[2], true)
    await nextTick()
    expect(wrapper.emitted('update:modelValue')?.[0]).toEqual([['a', 0, false]])

    setNativeChecked(inputs[0], false)
    await nextTick()
    expect(wrapper.emitted('update:modelValue')?.[1]).toEqual([[0]])

    await wrapper.setProps({ modelValue: ['a', 'a', 0], invalid: true, disabled: true })
    await nextTick()
    expect(group.attributes('aria-invalid')).toBe('true')
    expect(group.attributes('aria-disabled')).toBe('true')
    expect(wrapper.findAll('input').map((w) => (w.element as HTMLInputElement).disabled)).toEqual([
      true,
      true,
      true,
    ])

    const emitCountBefore = wrapper.emitted('update:modelValue')?.length ?? 0
    setNativeChecked(inputs[0], false)
    await nextTick()
    expect(wrapper.emitted('update:modelValue')?.length ?? 0).toBe(emitCountBefore)
  })

  it('CheckboxGroup toggle 对重复值去重（不新增重复项）', async () => {
    const wrapper = mount(BzCheckboxGroup, {
      props: { modelValue: ['a'] },
      slots: {
        default: () => [h(BzCheckbox, { value: 'a' }, () => 'A'), h(BzCheckbox, { value: 'b' }, () => 'B')],
      },
      attachTo: document.body,
    })
    const inputs = wrapper.findAll('input').map((w) => w.element as HTMLInputElement)
    setNativeChecked(inputs[0], true)
    await nextTick()
    expect(wrapper.emitted('update:modelValue')?.[0]).toEqual([['a']])
    setNativeChecked(inputs[1], true)
    await nextTick()
    expect(wrapper.emitted('update:modelValue')?.[1]).toEqual([['a', 'b']])
  })

  it('BzForm disabled 级联到 Checkbox，Checkbox blur 触发 blur 规则', async () => {
    const model = reactive<Record<string, unknown>>({ agree: false })
    const wrapper = mount(BzForm, {
      props: {
        model,
        disabled: true,
        rules: {
          agree: [{ validator: (value: unknown) => value === true, trigger: 'blur', message: '请勾选' }],
        },
      },
      slots: {
        default: () =>
          h(
            BzFormItem,
            { prop: 'agree', label: '同意' },
            () =>
              h(BzCheckbox, {
                modelValue: model.agree as boolean,
                'onUpdate:modelValue': (v: boolean) => {
                  model.agree = v
                },
              }, () => '同意'),
          ),
      },
      attachTo: document.body,
    })

    const input = wrapper.find('input[type="checkbox"]').element as HTMLInputElement
    expect(input.disabled).toBe(true)
    expect(input.getAttribute('aria-invalid')).toBeNull()

    await wrapper.setProps({ disabled: false })
    await nextTick()
    expect(input.disabled).toBe(false)

    await wrapper.find('input[type="checkbox"]').trigger('blur')
    await flushUi()
    expect(wrapper.find('.bz-form-item__error').text()).toBe('请勾选')
    expect(input.getAttribute('aria-invalid')).toBe('true')
  })
})

describe('BzRadio / BzRadioGroup', () => {
  beforeEach(() => {
    initBzTestAppearance()
  })

  afterEach(() => {
    document.body.innerHTML = ''
  })

  it('独立 Radio：原生 type/value/change，disabled 阻止，modelValue 受控 checked', async () => {
    const wrapper = mount(BzRadio, {
      props: { modelValue: 'a', value: 'a', name: 'pick' },
      slots: { default: () => '选项 A' },
      attachTo: document.body,
    })

    const input = wrapper.find('input').element as HTMLInputElement
    expect(input.type).toBe('radio')
    expect(input.name).toBe('pick')
    expect(input.value).toBe('a')
    expect(input.checked).toBe(true)

    await wrapper.setProps({ modelValue: 'b' })
    await nextTick()
    expect(input.checked).toBe(false)

    await wrapper.setProps({ disabled: true })
    setNativeChecked(input, true)
    await nextTick()
    expect(wrapper.emitted('update:modelValue')).toBeUndefined()
    expect(wrapper.emitted('change')).toBeUndefined()

    await wrapper.setProps({ disabled: false })
    setNativeChecked(input, true)
    await nextTick()
    expect(wrapper.emitted('update:modelValue')?.[0]).toEqual(['a'])
    expect(wrapper.emitted('change')?.[0]).toEqual(['a'])
  })

  it('独立 Radio 无 name 时生成唯一 fallback name；value 为 0/false 仍可选中', async () => {
    const first = mount(BzRadio, { props: { modelValue: 0, value: 0 }, attachTo: document.body })
    const second = mount(BzRadio, { props: { modelValue: false, value: false }, attachTo: document.body })
    const firstInput = first.find('input').element as HTMLInputElement
    const secondInput = second.find('input').element as HTMLInputElement

    expect(firstInput.name).toBeTruthy()
    expect(secondInput.name).toBeTruthy()
    expect(firstInput.name).not.toBe(secondInput.name)
    expect(firstInput.checked).toBe(true)
    expect(secondInput.checked).toBe(true)
    expect(firstInput.value).toBe('0')
    expect(secondInput.value).toBe('false')
  })

  it('RadioGroup：role=radiogroup、共享 name、方向键循环并跳过 disabled、Home/End 与焦点移动', async () => {
    const wrapper = mount(BzRadioGroup, {
      props: { modelValue: 'a', name: 'ship' },
      slots: {
        default: () => [
          h(BzRadio, { value: 'a' }, () => 'A'),
          h(BzRadio, { value: 'b', disabled: true }, () => 'B'),
          h(BzRadio, { value: 'c' }, () => 'C'),
        ],
      },
      attachTo: document.body,
    })

    expect(wrapper.attributes('role')).toBe('radiogroup')
    const inputs = wrapper.findAll('input').map((w) => w.element as HTMLInputElement)
    expect(inputs.map((input) => input.name)).toEqual(['ship', 'ship', 'ship'])
    expect(inputs[0].checked).toBe(true)

    inputs[0].focus()
    await wrapper.findAll('input')[0].trigger('keydown', { key: 'ArrowRight' })
    await nextTick()
    expect(wrapper.emitted('update:modelValue')?.[0]).toEqual(['c'])
    expect(wrapper.emitted('change')?.[0]).toEqual(['c'])
    expect(document.activeElement).toBe(inputs[2])

    await wrapper.findAll('input')[2].trigger('keydown', { key: 'ArrowRight' })
    await nextTick()
    expect(wrapper.emitted('update:modelValue')?.[1]).toEqual(['a'])
    expect(document.activeElement).toBe(inputs[0])

    await wrapper.findAll('input')[0].trigger('keydown', { key: 'Home' })
    await nextTick()
    expect(wrapper.emitted('update:modelValue')?.length).toBe(2)
    expect(document.activeElement).toBe(inputs[0])

    await wrapper.findAll('input')[0].trigger('keydown', { key: 'End' })
    await nextTick()
    expect(wrapper.emitted('update:modelValue')?.[2]).toEqual(['c'])
    expect(document.activeElement).toBe(inputs[2])

    // Disabled radio cannot be selected through change either.
    setNativeChecked(inputs[1], true)
    await nextTick()
    expect(wrapper.emitted('update:modelValue')?.length).toBe(3)
  })

  it('RadioGroup 未传 name 时使用 formItem.inputId 或 fallback 且组内一致；disabled/invalid 级联', async () => {
    const wrapper = mount(BzRadioGroup, {
      props: { modelValue: 'x', disabled: true, invalid: true },
      slots: {
        default: () => [h(BzRadio, { value: 'x' }, () => 'X'), h(BzRadio, { value: 'y' }, () => 'Y')],
      },
      attachTo: document.body,
    })
    const group = wrapper.find('[role="radiogroup"]')
    expect(group.attributes('aria-disabled')).toBe('true')
    expect(group.attributes('aria-invalid')).toBe('true')
    const inputs = wrapper.findAll('input').map((w) => w.element as HTMLInputElement)
    expect(inputs[0].name).toBeTruthy()
    expect(inputs[0].name).toBe(inputs[1].name)
    expect(inputs.every((input) => input.disabled)).toBe(true)
    expect(inputs.every((input) => input.getAttribute('aria-invalid') === 'true')).toBe(true)

    await wrapper.findAll('input')[1].trigger('keydown', { key: 'ArrowRight' })
    await nextTick()
    expect(wrapper.emitted('update:modelValue')).toBeUndefined()
  })

  it('RadioGroup 在 BzFormItem 内关联 label/error，并触发 blur 校验', async () => {
    const model = reactive<Record<string, unknown>>({ plan: '' })
    const wrapper = mount(BzForm, {
      props: {
        model,
        rules: { plan: [{ required: true, message: '请选择方案' }] },
      },
      slots: {
        default: () =>
          h(
            BzFormItem,
            { prop: 'plan', label: '方案' },
            () =>
              h(
                BzRadioGroup,
                {
                  modelValue: model.plan as string,
                  'onUpdate:modelValue': (v: string) => {
                    model.plan = v
                  },
                },
                () => [
                  h(BzRadio, { value: 'pro' }, () => '专业版'),
                  h(BzRadio, { value: 'basic' }, () => '基础版'),
                ],
              ),
          ),
      },
      attachTo: document.body,
    })

    const group = wrapper.find('[role="radiogroup"]')
    const label = wrapper.find('label')
    const inputs = wrapper.findAll('input[type="radio"]').map((w) => w.element as HTMLInputElement)
    expect(group.attributes('aria-labelledby')).toBe(label.attributes('id'))
    expect(inputs[0].name).toBe(label.attributes('for'))
    expect(inputs[0].name).toBe(inputs[1].name)

    await wrapper.find('form').trigger('submit')
    await flushUi()
    const error = wrapper.find('.bz-form-item__error')
    expect(error.text()).toBe('请选择方案')
    expect(group.attributes('aria-invalid')).toBe('true')
    expect(group.attributes('aria-describedby')).toContain(error.attributes('id')!)
    expect(inputs[0].getAttribute('aria-describedby')).toContain(error.attributes('id')!)
  })
})
