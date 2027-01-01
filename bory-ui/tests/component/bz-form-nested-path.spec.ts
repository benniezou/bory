/**
 * BzForm EP 对齐批次 3 —— 嵌套路径 prop（a.b.c / list[0].x）
 * 对齐 Element Plus：FormItem prop 支持点路径与数组下标，取值、重置、按路径校验/清除均可用。
 */
import { describe, it, expect, afterEach, beforeEach } from 'vitest'
import { h, nextTick, reactive } from 'vue'
import { mount } from '@vue/test-utils'
import BzForm from '../../src/components/Bz/BzForm/BzForm.vue'
import BzFormItem from '../../src/components/Bz/BzFormItem/BzFormItem.vue'
import BzInput from '../../src/components/Bz/BzInput/BzInput.vue'
import { initBzTestAppearance } from './bz-helpers'
import { getBzPathValue, setBzPathValue } from '../../src/components/Bz/_internal/validation'

describe('路径助手（纯函数）', () => {
  it('getBzPathValue：对象点路径、数组下标、缺失中间层返回 undefined', () => {
    const model = { a: { b: { c: 42 } }, list: [{ x: 'x0' }, { x: 'x1' }] }
    expect(getBzPathValue(model, 'a.b.c')).toBe(42)
    expect(getBzPathValue(model, 'list[1].x')).toBe('x1')
    expect(getBzPathValue(model, 'a.missing.c')).toBeUndefined()
    expect(getBzPathValue(model, 'nope')).toBeUndefined()
  })

  it('setBzPathValue：写回数组元素与嵌套对象，返回是否成功', () => {
    const model = { a: { b: { c: 1 } }, list: [{ x: 'old' }] } as Record<string, unknown>
    expect(setBzPathValue(model, 'a.b.c', 9)).toBe(true)
    expect(model.a.b.c).toBe(9)
    expect(setBzPathValue(model, 'list[0].x', 'new')).toBe(true)
    expect((model.list as Array<{ x: string }>)[0].x).toBe('new')
    // 缺失中间层不强造，返回 false
    expect(setBzPathValue(model, 'ghost.deep', 1)).toBe(false)
  })
})

describe('嵌套路径表单项（组件级）', () => {
  beforeEach(() => initBzTestAppearance())
  afterEach(() => {
    document.body.innerHTML = ''
  })

  function mountNested() {
    const model = reactive<Record<string, any>>({
      user: { name: '', profile: { age: null as number | null } },
      rows: [{ code: '' }],
    })
    const wrapper = mount(BzForm, {
      props: { model, showRequiredMark: false },
      slots: {
        default: () => [
          h(BzFormItem, { label: '姓名', prop: 'user.name', rules: { required: true, message: '姓名必填' } }, () =>
            h(BzInput, { modelValue: model.user.name, 'onUpdate:modelValue': (v: string) => (model.user.name = v) }),
          ),
          h(
            BzFormItem,
            { label: '年龄', prop: 'user.profile.age', rules: { required: true, message: '年龄必填' } },
            () => h('input', { value: '' }),
          ),
          h(
            BzFormItem,
            { label: '编码', prop: 'rows[0].code', rules: { required: true, message: '编码必填' } },
            () =>
              h(BzInput, {
                modelValue: model.rows[0].code,
                'onUpdate:modelValue': (v: string) => (model.rows[0].code = v),
              }),
          ),
        ],
      },
      attachTo: document.body,
    })
    return { wrapper, model, form: wrapper.vm as any }
  }

  it('validate() 空嵌套值整体失败，错误按路径键聚合', async () => {
    const { wrapper, form } = mountNested()
    const ok = await form.validate().catch(() => false)
    expect(ok).toBe(false)
    await nextTick()
    const html = wrapper.text()
    expect(html).toContain('姓名必填')
    expect(html).toContain('编码必填')
  })

  it('填值后 validate() 通过；清空后可再次失败（路径读取实时生效）', async () => {
    const { wrapper, model } = mountNested()
    model.user.name = '张三'
    model.user.profile.age = 20
    model.rows[0].code = 'A1'
    const form = wrapper.vm as any
    expect(await form.validate()).toBe(true)

    model.user.name = ''
    expect(await form.validate()).toBe(false)
  })

  it('resetFields() 恢复挂载时的嵌套初始快照', async () => {
    const { wrapper, model } = mountNested()
    model.user.name = '改过'
    model.user.profile.age = 33
    model.rows[0].code = 'B2'
    await nextTick()
    const form = wrapper.vm as any
    form.resetFields()
    await nextTick()
    expect(model.user.name).toBe('')
    expect(model.user.profile.age).toBeNull()
    expect(model.rows[0].code).toBe('')
  })

  it('resetFields(["rows[0].code"]) 只重置目标路径', async () => {
    const { wrapper, model } = mountNested()
    model.user.name = '保留'
    model.rows[0].code = 'B2'
    await nextTick()
    const form = wrapper.vm as any
    form.resetFields(['rows[0].code'])
    await nextTick()
    expect(model.rows[0].code).toBe('')
    expect(model.user.name).toBe('保留')
  })

  it('validateField("user.name") 单路径校验并渲染错误', async () => {
    const { wrapper, form } = mountNested()
    const result = await form.validateField(['user.name'])
    expect(result).toBe(false)
    await nextTick()
    expect(wrapper.text()).toContain('姓名必填')
    expect(wrapper.text()).not.toContain('编码必填')
  })

  it('clearValidate(["user.name"]) 只清目标路径错误态', async () => {
    const { wrapper, form } = mountNested()
    await form.validate().catch(() => false)
    await nextTick()
    expect(wrapper.text()).toContain('姓名必填')
    form.clearValidate(['user.name'])
    await nextTick()
    expect(wrapper.text()).not.toContain('姓名必填')
    expect(wrapper.text()).toContain('编码必填')
  })
})
