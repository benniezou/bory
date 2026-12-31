import { describe, it, expect, beforeEach, afterEach } from 'vitest'
import { h, nextTick, reactive } from 'vue'
import { mount, flushPromises, enableAutoUnmount } from '@vue/test-utils'
import BzForm from '../../src/components/Bz/BzForm/BzForm.vue'
import BzFormItem from '../../src/components/Bz/BzFormItem/BzFormItem.vue'
import BzInput from '../../src/components/Bz/BzInput/BzInput.vue'
import BzCheckboxGroup from '../../src/components/Bz/BzCheckboxGroup/BzCheckboxGroup.vue'
import BzCheckbox from '../../src/components/Bz/BzCheckbox/BzCheckbox.vue'
import { initBzTestAppearance, flushUi } from './bz-helpers'

enableAutoUnmount(afterEach)

describe('BzForm / BzFormItem', () => {
  beforeEach(() => {
    initBzTestAppearance()
  })

  afterEach(() => {
    document.body.innerHTML = ''
  })

  function createTextForm(model: Record<string, unknown>, rules: Record<string, any>, extraProps: Record<string, any> = {}) {
    return mount(BzForm, {
      props: { model, rules, ...extraProps },
      slots: {
        default: () =>
          h(
            BzFormItem,
            { prop: 'name', label: '名称', hint: '请输入名称' },
            () =>
              h(BzInput, {
                modelValue: model.name as string,
                'onUpdate:modelValue': (v: string) => {
                  model.name = v
                },
                placeholder: '名称',
              }),
          ),
      },
      attachTo: document.body,
    })
  }

  it('渲染 form / label for / 控件 id / hint aria-describedby / 必填标记', () => {
    const model = reactive<Record<string, unknown>>({ name: '' })
    const wrapper = createTextForm(model, { name: [{ required: true, message: '名称必填' }] })

    expect(wrapper.find('form').exists()).toBe(true)
    expect(wrapper.find('form').attributes('novalidate')).toBeDefined()

    const input = wrapper.find('input').element as HTMLInputElement
    const label = wrapper.find('label')
    const hint = wrapper.find('.bz-form-item__hint')

    expect(label.attributes('for')).toBeTruthy()
    expect(label.attributes('for')).toBe(input.id)
    expect(hint.attributes('id')).toBeTruthy()
    expect(input.getAttribute('aria-describedby')).toContain(hint.attributes('id')!)
    expect(wrapper.find('.bz-form-item__required').text()).toBe('*')
    expect(wrapper.find('.bz-form-item').classes()).not.toContain('bz-form-item--label-top')
  })

  it('控件显式 id 时 label for 对齐实际控件 id', async () => {
    const model = reactive<Record<string, unknown>>({ name: '' })
    const wrapper = mount(BzForm, {
      props: { model, rules: { name: [{ required: true, message: '名称必填' }] } },
      slots: {
        default: () =>
          h(BzFormItem, { prop: 'name', label: '名称' }, () =>
            h(BzInput, {
              id: 'explicit-name-field',
              name: 'name',
              modelValue: model.name as string,
              'onUpdate:modelValue': (v: string) => {
                model.name = v
              },
            }),
          ),
      },
      attachTo: document.body,
    })
    await nextTick()
    const input = wrapper.find('input').element as HTMLInputElement
    expect(input.id).toBe('explicit-name-field')
    expect(wrapper.find('label').attributes('for')).toBe('explicit-name-field')
  })

  it('提交有效表单时 emit submit(model)', async () => {
    const model = reactive<Record<string, unknown>>({ name: 'A' })
    const submitted: unknown[] = []
    const wrapper = createTextForm(model, { name: [{ required: true, message: '名称必填' }] }, {
      onSubmit: (value: unknown) => submitted.push(value),
    })

    await wrapper.find('form').trigger('submit')
    await flushUi()

    expect(submitted).toHaveLength(1)
    expect((submitted[0] as Record<string, unknown>).name).toBe('A')
    expect(wrapper.find('.bz-form-item__error').exists()).toBe(false)
  })

  it('提交非法表单时 emit invalid(errors) 并聚焦首个错误控件、保持 error 稳定 id', async () => {
    const model = reactive<Record<string, unknown>>({ name: '' })
    const invalidPayloads: unknown[] = []
    const wrapper = mount(BzForm, {
      props: {
        model,
        rules: {
          name: [{ required: true, message: '名称必填' }],
          code: [{ required: true, message: '编码必填' }],
        },
        onInvalid: (errors: unknown) => invalidPayloads.push(errors),
      },
      slots: {
        default: () => [
          h(
            BzFormItem,
            { prop: 'name', label: '名称' },
            () =>
              h(BzInput, {
                modelValue: model.name as string,
                'onUpdate:modelValue': (v: string) => {
                  model.name = v
                },
              }),
          ),
          h(
            BzFormItem,
            { prop: 'code', label: '编码' },
            () =>
              h(BzInput, {
                modelValue: (model.code as string) ?? '',
                'onUpdate:modelValue': (v: string) => {
                  model.code = v
                },
              }),
          ),
        ],
      },
      attachTo: document.body,
    })

    await wrapper.find('form').trigger('submit')
    await flushUi()

    expect(invalidPayloads[0]).toEqual({ name: '名称必填', code: '编码必填' })
    const errorEl = wrapper.findAll('.bz-form-item__error')[0]
    expect(errorEl.attributes('role')).toBe('alert')
    expect(errorEl.text()).toBe('名称必填')
    expect(errorEl.attributes('id')).toBeTruthy()

    const input = wrapper.find('input').element as HTMLInputElement
    expect(input.getAttribute('aria-invalid')).toBe('true')
    expect(input.getAttribute('aria-describedby')).toContain(errorEl.attributes('id')!)
    expect(document.activeElement).toBe(input)
  })

  it('规则按声明顺序执行：required → pattern → min/max，可在 validateField 后动态更新', async () => {
    const model = reactive<Record<string, unknown>>({ name: '', age: 5 })
    const wrapper = mount(BzForm, {
      props: {
        model,
        rules: {
          name: [
            { required: true, message: '必填' },
            { pattern: /^[A-Z]/, message: '格式' },
          ],
          age: [{ min: 10, message: '至少10' }],
        },
      },
      slots: {
        default: () => [
          h(
            BzFormItem,
            { prop: 'name', label: '名称' },
            () =>
              h(BzInput, {
                modelValue: model.name as string,
                'onUpdate:modelValue': (v: string) => {
                  model.name = v
                },
              }),
          ),
          h(
            BzFormItem,
            { prop: 'age', label: '年龄' },
            () =>
              h(BzInput, {
                modelValue: String(model.age),
                'onUpdate:modelValue': (v: string) => {
                  model.age = Number(v)
                },
              }),
          ),
        ],
      },
      attachTo: document.body,
    })

    const formVm = wrapper.vm as unknown as {
      validateField: (prop: string) => Promise<boolean>
    }

    expect(await formVm.validateField('name')).toBe(false)
    await nextTick()
    expect(wrapper.findAll('.bz-form-item__error')[0].text()).toBe('必填')

    model.name = 'abc'
    expect(await formVm.validateField('name')).toBe(false)
    await nextTick()
    expect(wrapper.findAll('.bz-form-item__error')[0].text()).toBe('格式')

    model.name = 'ABC'
    expect(await formVm.validateField('name')).toBe(true)
    await nextTick()
    expect(wrapper.findAll('.bz-form-item__error')[0]?.exists() ?? false).toBe(false)

    expect(await formVm.validateField('age')).toBe(false)
    await nextTick()
    expect(wrapper.findAll('.bz-form-item__error')[0].text()).toBe('至少10')

    model.age = 15
    expect(await formVm.validateField('age')).toBe(true)
  })

  it('异步 validator：等待完成才 submit；连续校验时旧结果不覆盖新结果', async () => {
    const model = reactive<Record<string, unknown>>({ name: '' })
    const resolvers: Array<(value: unknown) => void> = []
    const wrapper = mount(BzForm, {
      props: {
        model,
        rules: {
          name: [
            {
              validator: () =>
                new Promise((resolve) => {
                  resolvers.push(resolve)
                }),
            },
          ],
        },
      },
      slots: {
        default: () =>
          h(
            BzFormItem,
            { prop: 'name', label: '名称' },
            () =>
              h(BzInput, {
                modelValue: model.name as string,
                'onUpdate:modelValue': (v: string) => {
                  model.name = v
                },
              }),
          ),
      },
      attachTo: document.body,
    })

    const formVm = wrapper.vm as unknown as {
      validateField: (prop: string) => Promise<boolean>
    }

    const first = formVm.validateField('name')
    const second = formVm.validateField('name')
    expect(resolvers).toHaveLength(2)

    resolvers[1]('新错误')
    expect(await second).toBe(false)
    await nextTick()
    expect(wrapper.find('.bz-form-item__error').text()).toBe('新错误')

    resolvers[0]('旧错误')
    expect(await first).toBe(false)
    await nextTick()
    expect(wrapper.find('.bz-form-item__error').text()).toBe('新错误')

    const submitResolvers: Array<(value: boolean) => void> = []
    const submitWrapper = mount(BzForm, {
      props: {
        model: reactive({ name: 'x' }),
        rules: {
          name: [
            {
              validator: () =>
                new Promise<boolean>((resolve) => {
                  submitResolvers.push(resolve)
                }),
            },
          ],
        },
      },
      slots: {
        default: () =>
          h(
            BzFormItem,
            { prop: 'name', label: '名称' },
            () =>
              h(BzInput, {
                modelValue: 'x',
              }),
          ),
      },
      attachTo: document.body,
    })

    void submitWrapper.find('form').trigger('submit')
    await flushPromises()
    expect(submitResolvers).toHaveLength(1)
    expect(submitWrapper.emitted('submit')).toBeUndefined()

    submitResolvers[0](true)
    await flushUi()
    expect(submitWrapper.emitted('submit')).toBeTruthy()
  })

  it('外部 error 优先于内部校验，并支持 error slot', async () => {
    const model = reactive<Record<string, unknown>>({ name: '' })
    const wrapper = mount(BzForm, {
      props: { model, rules: { name: [{ required: true, message: '内部错误' }] } },
      slots: {
        default: () =>
          h(
            BzFormItem,
            { prop: 'name', label: '名称', error: '外部错误' },
            {
              default: () =>
                h(BzInput, {
                  modelValue: model.name as string,
                  'onUpdate:modelValue': (v: string) => {
                    model.name = v
                  },
                }),
              error: ({ error }: { error: string }) => h('span', { class: 'custom-error' }, `外部:${error}`),
            },
          ),
      },
      attachTo: document.body,
    })

    expect(wrapper.find('.custom-error').text()).toBe('外部:外部错误')
    await wrapper.find('form').trigger('submit')
    await flushUi()
    expect(wrapper.find('.custom-error').text()).toBe('外部:外部错误')
    expect(wrapper.emitted('invalid')?.[0]?.[0]).toEqual({ name: '外部错误' })
    expect((wrapper.find('input').element as HTMLInputElement).getAttribute('aria-invalid')).toBe('true')
  })

  it('validateField / clearValidate / resetFields 与初值克隆', async () => {
    const initialTags = ['a']
    const model = reactive<Record<string, unknown>>({ name: '初始', tags: initialTags })
    const wrapper = mount(BzForm, {
      props: {
        model,
        rules: {
          name: [{ required: true, message: '名称必填' }],
          tags: [{ required: true, message: '标签必填' }],
        },
      },
      slots: {
        default: () => [
          h(
            BzFormItem,
            { prop: 'name', label: '名称' },
            () =>
              h(BzInput, {
                modelValue: model.name as string,
                'onUpdate:modelValue': (v: string) => {
                  model.name = v
                },
              }),
          ),
          h(
            BzFormItem,
            { prop: 'tags', label: '标签' },
            () =>
              h(BzInput, {
                modelValue: 'present',
              }),
          ),
        ],
      },
      attachTo: document.body,
    })

    const formVm = wrapper.vm as unknown as {
      validate: () => Promise<boolean>
      validateField: (prop: string) => Promise<boolean>
      clearValidate: (prop?: string) => void
      resetFields: () => void
    }

    model.name = ''
    model.tags = []
    expect(await formVm.validate()).toBe(false)
    await nextTick()
    expect(wrapper.findAll('.bz-form-item__error')).toHaveLength(2)

    formVm.clearValidate('name')
    await nextTick()
    expect(wrapper.findAll('.bz-form-item__error')).toHaveLength(1)
    expect(wrapper.find('.bz-form-item__error').text()).toBe('标签必填')

    model.tags = ['mutated']
    formVm.resetFields()
    await nextTick()
    expect(model.name).toBe('初始')
    expect(model.tags).toEqual(['a'])
    expect(model.tags).not.toBe(initialTags)
    expect(wrapper.find('.bz-form-item__error').exists()).toBe(false)
  })

  it('父级替换 model 引用后，表单校验与提交使用新 model', async () => {
    const modelA = reactive<Record<string, unknown>>({ name: '有效' })
    const modelB = reactive<Record<string, unknown>>({ name: '' })
    let activeModel: Record<string, unknown> = modelA
    const wrapper = mount(BzForm, {
      props: { model: modelA, rules: { name: [{ required: true, message: '名称必填' }] } },
      slots: {
        default: () =>
          h(
            BzFormItem,
            { prop: 'name', label: '名称' },
            () =>
              h(BzInput, {
                modelValue: activeModel.name as string,
              }),
          ),
      },
      attachTo: document.body,
    })

    const formVm = wrapper.vm as unknown as { validate: () => Promise<boolean> }
    expect(await formVm.validate()).toBe(true)

    activeModel = modelB
    await wrapper.setProps({ model: modelB })
    expect(await formVm.validate()).toBe(false)
    await wrapper.find('form').trigger('submit')
    await flushUi()
    expect(wrapper.emitted('invalid')?.[0]?.[0]).toEqual({ name: '名称必填' })
  })

  it('disabled / labelPosition / labelWidth / showRequiredMark 级联到控件与 label', async () => {
    const model = reactive<Record<string, unknown>>({ name: '' })
    const wrapper = createTextForm(model, { name: [{ required: true, message: '必填' }] }, {
      disabled: true,
      labelPosition: 'top',
      labelWidth: '120px',
      showRequiredMark: false,
    })

    expect(wrapper.classes()).toContain('bz-form--disabled')
    expect(wrapper.find('.bz-form-item').classes()).toContain('bz-form-item--label-top')
    expect(wrapper.attributes('style')).toContain('--bz-form-label-width: 120px')
    expect(wrapper.find('.bz-form-item__required').exists()).toBe(false)
    expect((wrapper.find('input').element as HTMLInputElement).disabled).toBe(true)

    await wrapper.setProps({ showRequiredMark: true, labelPosition: 'left', disabled: false })
    expect(wrapper.find('.bz-form-item__required').exists()).toBe(true)
    expect(wrapper.find('.bz-form-item').classes()).not.toContain('bz-form-item--label-top')
    expect((wrapper.find('input').element as HTMLInputElement).disabled).toBe(false)
  })

  it('BzInput clear 与 blur 触发对应 trigger 的表单校验', async () => {
    const model = reactive<Record<string, unknown>>({ name: 'x' })
    const wrapper = mount(BzForm, {
      props: {
        model,
        rules: {
          name: [
            { required: true, trigger: 'change', message: 'change 必填' },
            { pattern: /^[a-z]+$/, trigger: 'blur', message: 'blur 格式' },
          ],
        },
      },
      slots: {
        default: () =>
          h(
            BzFormItem,
            { prop: 'name', label: '名称' },
            () =>
              h(BzInput, {
                modelValue: model.name as string,
                clearable: true,
                'onUpdate:modelValue': (v: string) => {
                  model.name = v
                },
              }),
          ),
      },
      attachTo: document.body,
    })

    const clearButton = wrapper.find('.bz-input__clear')
    expect(clearButton.exists()).toBe(true)
    await clearButton.trigger('mousedown')
    await clearButton.trigger('click')
    await flushUi()

    expect(model.name).toBe('')
    expect(wrapper.find('.bz-form-item__error').text()).toBe('change 必填')

    model.name = 'ABC'
    await flushUi()
    const input = wrapper.find('input')
    await input.trigger('blur')
    await flushUi()
    expect(wrapper.find('.bz-form-item__error').text()).toBe('blur 格式')
  })

  it('BzCheckboxGroup 通过 FormItem 获得 label 关联、错误 aria 与必填校验', async () => {
    const model = reactive<Record<string, unknown>>({ tags: [] as string[] })
    const wrapper = mount(BzForm, {
      props: {
        model,
        rules: { tags: [{ required: true, message: '至少选择一项' }] },
      },
      slots: {
        default: () =>
          h(
            BzFormItem,
            { prop: 'tags', label: '标签' },
            () =>
              h(
                BzCheckboxGroup,
                {
                  modelValue: model.tags as string[],
                  'onUpdate:modelValue': (v: string[]) => {
                    model.tags = v
                  },
                },
                () => [
                  h(BzCheckbox, { value: 'a' }, () => 'A'),
                  h(BzCheckbox, { value: 'b' }, () => 'B'),
                ],
              ),
          ),
      },
      attachTo: document.body,
    })

    await wrapper.find('form').trigger('submit')
    await flushUi()

    const group = wrapper.find('[role="group"]')
    const label = wrapper.find('label')
    const error = wrapper.find('.bz-form-item__error')
    expect(group.exists()).toBe(true)
    expect(group.attributes('aria-labelledby')).toBe(label.attributes('id'))
    expect(group.attributes('aria-invalid')).toBe('true')
    expect(group.attributes('aria-describedby')).toContain(error.attributes('id')!)

    const checkboxInput = wrapper.find('input[type="checkbox"]')
    expect(checkboxInput.attributes('aria-invalid')).toBe('true')
    expect(checkboxInput.attributes('aria-describedby')).toContain(error.attributes('id')!)

    model.tags = ['a']
    await wrapper.find('form').trigger('submit')
    await flushUi()
    expect(wrapper.find('.bz-form-item__error').exists()).toBe(false)
    expect(wrapper.emitted('submit')).toBeTruthy()
  })
})
