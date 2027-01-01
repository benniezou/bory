/**
 * BzForm EP 对齐批次 4 —— props 长尾 + 可达性
 * 覆盖：hide-required-asterisk（视觉星隐藏但 aria-required 保留）、
 * require-asterisk-position、show-message（表单级/项级）、inline-message、
 * 项级 label-width、项级 for、validate-status（error/warning/success）、
 * label-position=right、错误聚合顺序确定性。
 */
import { describe, it, expect, afterEach, beforeEach } from 'vitest'
import { h, nextTick, reactive } from 'vue'
import { mount } from '@vue/test-utils'
import BzForm from '../../src/components/Bz/BzForm/BzForm.vue'
import BzFormItem from '../../src/components/Bz/BzFormItem/BzFormItem.vue'
import BzInput from '../../src/components/Bz/BzInput/BzInput.vue'
import { initBzTestAppearance, flushUi } from './bz-helpers'

function mountWith(props: Record<string, unknown> = {}, itemProps: Record<string, unknown> = {}) {
  const model = reactive<Record<string, unknown>>({ name: '' })
  const wrapper = mount(BzForm, {
    props: {
      model,
      showRequiredMark: true,
      rules: { name: [{ required: true, message: '名称必填' }] },
      ...props,
    },
    slots: {
      default: () => [
        h(BzFormItem, { label: '名称', prop: 'name', ...itemProps }, () =>
          h(BzInput, {
            modelValue: model.name as string,
            'onUpdate:modelValue': (v: string) => {
              model.name = v
            },
          }),
        ),
      ],
    },
    attachTo: document.body,
  })
  return { wrapper, model, form: wrapper.vm as any }
}

describe('必填记号与可达性', () => {
  beforeEach(() => initBzTestAppearance())
  afterEach(() => {
    document.body.innerHTML = ''
  })

  it('必填控件带 aria-required，星号本身 aria-hidden', async () => {
    const { wrapper, form } = mountWith()
    await form.validate().catch(() => false)
    const input = wrapper.find('input')
    expect(input.attributes('aria-required')).toBe('true')
    const star = wrapper.find('.bz-form-item__required')
    expect(star.exists()).toBe(true)
    expect(star.attributes('aria-hidden')).toBe('true')
  })

  it('hide-required-asterisk：不渲染星号，但 aria-required 保留', async () => {
    const { wrapper, form } = mountWith({ hideRequiredAsterisk: true })
    await form.validate().catch(() => false)
    expect(wrapper.find('.bz-form-item__required').exists()).toBe(false)
    expect(wrapper.find('input').attributes('aria-required')).toBe('true')
    // 标签文本不含星号（辅助技术朗读干净）
    expect(wrapper.find('label').text()).toBe('名称')
  })

  it('require-asterisk-position=end：星号在标签文字之后', async () => {
    const { wrapper } = mountWith({ requireAsteriskPosition: 'end' })
    const label = wrapper.find('label')
    expect(label.text()).toBe('名称*')
    expect(label.text()).not.toBe('*名称')
  })
})

describe('错误消息显隐', () => {
  beforeEach(() => initBzTestAppearance())
  afterEach(() => {
    document.body.innerHTML = ''
  })

  it('表单 show-message=false：错误文本不渲染，describedby 不再引用错误区', async () => {
    const { wrapper, form } = mountWith({ showMessage: false })
    await form.validate().catch(() => false)
    await nextTick()
    expect(wrapper.text()).not.toContain('名称必填')
    expect(wrapper.find('.bz-form-item__error').exists()).toBe(false)
    const describedBy = wrapper.find('input').attributes('aria-describedby') ?? ''
    expect(describedBy).not.toContain('error')
    // 但无效状态仍可感知
    expect(wrapper.find('.bz-form-item').classes()).toContain('bz-form-item--invalid')
  })

  it('项级 showMessage=false 覆盖表单默认', async () => {
    const { wrapper, form } = mountWith({}, { showMessage: false })
    await form.validate().catch(() => false)
    await nextTick()
    expect(wrapper.text()).not.toContain('名称必填')
  })

  it('项级 showMessage=true 覆盖表单 false', async () => {
    const { wrapper, form } = mountWith({ showMessage: false }, { showMessage: true })
    await form.validate().catch(() => false)
    await nextTick()
    expect(wrapper.text()).toContain('名称必填')
  })

  it('inline-message 表单级下发项类名', () => {
    const { wrapper } = mountWith({ inlineMessage: true })
    expect(wrapper.find('.bz-form-item').classes()).toContain('bz-form-item--inline-message')
  })
})

describe('validateStatus / label 布局', () => {
  beforeEach(() => initBzTestAppearance())
  afterEach(() => {
    document.body.innerHTML = ''
  })

  it('项 validateStatus=error：无消息也置无效态与 aria-invalid', () => {
    const { wrapper } = mountWith({}, { validateStatus: 'error', rules: undefined, prop: undefined })
    const item = wrapper.find('.bz-form-item')
    expect(item.classes()).toContain('bz-form-item--invalid')
    expect(wrapper.find('input').attributes('aria-invalid')).toBe('true')
  })

  it('项 validateStatus=warning：warning 类且不置无效', () => {
    const { wrapper } = mountWith({}, { validateStatus: 'warning' })
    const item = wrapper.find('.bz-form-item')
    expect(item.classes()).toContain('bz-form-item--warning')
    expect(item.classes()).not.toContain('bz-form-item--invalid')
  })

  it('项 validateStatus=success：清除校验错误态显示', async () => {
    const { wrapper, form } = mountWith({}, { validateStatus: 'success' })
    await form.validate().catch(() => false)
    await nextTick()
    expect(wrapper.find('.bz-form-item__error').exists()).toBe(false)
    expect(wrapper.find('.bz-form-item').classes()).toContain('bz-form-item--success')
  })

  it('项级 label-width 写为局部 CSS 变量', () => {
    const { wrapper } = mountWith({}, { labelWidth: '9.5rem' })
    const style = wrapper.find('.bz-form-item').attributes('style') ?? ''
    expect(style).toContain('--bz-form-label-width')
  })

  it('项级 for 覆盖自动发现的控件 id', () => {
    const { wrapper } = mountWith({}, { for: 'custom-control' })
    expect(wrapper.find('label').attributes('for')).toBe('custom-control')
  })

  it('label-position=right 下发项类名', () => {
    const { wrapper } = mountWith({ labelPosition: 'right' })
    expect(wrapper.find('.bz-form-item').classes()).toContain('bz-form-item--label-right')
  })
})

describe('错误聚合顺序', () => {
  beforeEach(() => initBzTestAppearance())
  afterEach(() => {
    document.body.innerHTML = ''
  })

  it('fields 键序 = 表单项注册顺序（确定性）', async () => {
    const model = reactive<Record<string, unknown>>({ c: '', a: '', b: '' })
    const wrapper = mount(BzForm, {
      props: {
        model,
        rules: {
          c: [{ required: true, message: 'C 必填' }],
          a: [{ required: true, message: 'A 必填' }],
          b: [{ required: true, message: 'B 必填' }],
        },
      },
      slots: {
        default: () =>
          ['c', 'a', 'b'].map((key) =>
            h(BzFormItem, { label: key.toUpperCase(), prop: key }, () =>
              h(BzInput, {
                modelValue: model[key] as string,
                'onUpdate:modelValue': (v: string) => {
                  model[key] = v
                },
              }),
            ),
          ),
      },
      attachTo: document.body,
    })
    const form = wrapper.vm as any
    const fields = await new Promise<Record<string, string[]>>((resolve) => {
      form.validate((ok: boolean, invalid?: Record<string, string[]>) => resolve(invalid ?? {}))
    })
    expect(Object.keys(fields)).toEqual(['c', 'a', 'b'])
  })
})

describe('validateOnRuleChange', () => {
  beforeEach(() => initBzTestAppearance())
  afterEach(() => {
    document.body.innerHTML = ''
  })

  function mountRuleful(onRuleChange?: boolean) {
    const rules = reactive<Record<string, unknown>>({ name: [] as unknown[] })
    const model = reactive<Record<string, unknown>>({ name: '' })
    const wrapper = mount(BzForm, {
      props: { model, rules, ...(onRuleChange === undefined ? {} : { validateOnRuleChange: onRuleChange }) },
      slots: {
        default: () => [
          h(BzFormItem, { label: '名称', prop: 'name' }, () =>
            h(BzInput, {
              modelValue: model.name as string,
              'onUpdate:modelValue': (v: string) => {
                model.name = v
              },
            }),
          ),
        ],
      },
      attachTo: document.body,
    })
    return { wrapper, rules, model, form: wrapper.vm as any }
  }

  it('默认 true：规则变更静默重校验，错误刷新但不发 invalid 事件', async () => {
    const { wrapper, rules, form } = mountRuleful()
    expect(await form.validate()).toBe(true)
    expect(wrapper.emitted('invalid')).toBeUndefined()
    rules.name = [{ required: true, message: '名称必填' }]
    await nextTick()
    await flushUi()
    expect(wrapper.text()).toContain('名称必填')
    expect(wrapper.emitted('invalid')).toBeUndefined()
  })

  it('显式 false：规则变更不触发重校验', async () => {
    const { wrapper, rules, form } = mountRuleful(false)
    expect(await form.validate()).toBe(true)
    rules.name = [{ required: true, message: '名称必填' }]
    await nextTick()
    await flushUi()
    expect(wrapper.text()).not.toContain('名称必填')
  })
})
