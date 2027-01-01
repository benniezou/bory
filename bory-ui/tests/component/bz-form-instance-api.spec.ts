/**
 * BzForm EP 能力对齐 · 批次 1：实例 API 面
 * 对齐 Element Plus FormInstance：
 *   validate(callback?) / validateField(props?, callback?) / resetFields(props?) /
 *   clearValidate(props?) / scrollToField(prop)
 * 语义锁死：
 *   - callback 形态永不 reject（EP 行为）
 *   - rejectOnInvalid=true 时，无 callback 的 validate/validateField 失败必须 reject，
 *     且携带 { fields: Record<string, string[]> }（EP FormValidateFailure 形态）
 *   - 默认（rejectOnInvalid=false）保持既有 Promise<boolean> resolve 语义（兼容已锁测试）
 *   - BzFormInstance / BzFormRules / BzFormItemRule 可从 BzForm 出口 import type
 */
import { describe, it, expect, beforeEach, afterEach, vi } from 'vitest'
import { h, nextTick, reactive } from 'vue'
import { mount, enableAutoUnmount } from '@vue/test-utils'
import BzForm from '../../src/components/Bz/BzForm/BzForm.vue'
import BzFormItem from '../../src/components/Bz/BzFormItem/BzFormItem.vue'
import BzInput from '../../src/components/Bz/BzInput/BzInput.vue'
import { initBzTestAppearance, flushUi } from './bz-helpers'
import type { BzFormInstance, BzFormRules } from '../../src/components/Bz/BzForm/index.ts'

enableAutoUnmount(afterEach)

describe('BzForm 实例 API（EP FormInstance 等价面）', () => {
  beforeEach(() => {
    initBzTestAppearance()
  })

  afterEach(() => {
    document.body.innerHTML = ''
  })

  function mountTwoFieldForm(
    rules: BzFormRules,
    formExtra: Record<string, unknown> = {},
    initial: Record<string, unknown> = { name: '', code: '' },
  ) {
    const model = reactive<Record<string, unknown>>({ ...initial })
    const wrapper = mount(BzForm, {
      props: { model, rules, ...formExtra },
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
                modelValue: model.code as string,
                'onUpdate:modelValue': (v: string) => {
                  model.code = v
                },
              }),
          ),
        ],
      },
      attachTo: document.body,
    })
    const form = wrapper.vm as unknown as BzFormInstance
    return { wrapper, model, form }
  }

  it('validate(callback)：失败时回调 (false, fields)，Promise 不 reject', async () => {
    const { form } = mountTwoFieldForm({ name: [{ required: true, message: '名称必填' }] })
    const callback = vi.fn()
    const promise = form.validate(callback)
    await expect(promise).resolves.toBeDefined()
    expect(callback).toHaveBeenCalledTimes(1)
    const [valid, fields] = callback.mock.calls[0] as [
      boolean,
      Record<string, string[]> | undefined,
    ]
    expect(valid).toBe(false)
    // EP 语义：invalidFields 是 Record<string, string[]>
    expect(fields).toBeTruthy()
    expect(fields!.name).toEqual(['名称必填'])
    expect(fields!.code).toBeUndefined()
  })

  it('validate(callback)：成功时回调 (true)，不带 fields', async () => {
    const { form } = mountTwoFieldForm({ name: [{ required: true, message: '名称必填' }] }, {}, {
      name: 'A',
      code: 'B',
    })
    const callback = vi.fn()
    await form.validate(callback)
    expect(callback).toHaveBeenCalledTimes(1)
    const [valid, fields] = callback.mock.calls[0] as [boolean, unknown]
    expect(valid).toBe(true)
    expect(fields).toBeUndefined()
  })

  it('rejectOnInvalid=true：无 callback 的 validate() 失败时 reject，且携带 fields/errors', async () => {
    const { form } = mountTwoFieldForm(
      {
        name: [{ required: true, message: '名称必填' }],
        code: [{ required: true, message: '编码必填' }],
      },
      { rejectOnInvalid: true },
    )
    const failure = await form.validate().then(
      () => null,
      (err: { fields?: Record<string, string[]>; errors?: unknown[] }) => err,
    )
    expect(failure).toBeTruthy()
    expect(failure!.fields).toEqual({ name: ['名称必填'], code: ['编码必填'] })
    expect(Array.isArray(failure!.errors)).toBe(true)
    expect((failure!.errors as Error[]).every((e) => e instanceof Error)).toBe(true)
  })

  it('rejectOnInvalid=true：成功时 validate() 正常 resolve', async () => {
    const { form } = mountTwoFieldForm(
      { name: [{ required: true, message: '名称必填' }] },
      { rejectOnInvalid: true },
      { name: 'A', code: 'B' },
    )
    await expect(form.validate()).resolves.toBeDefined()
  })

  it('rejectOnInvalid=true 但给了 callback 时仍然不 reject（callback 优先）', async () => {
    const { form } = mountTwoFieldForm(
      { name: [{ required: true, message: '名称必填' }] },
      { rejectOnInvalid: true },
    )
    const callback = vi.fn()
    await expect(form.validate(callback)).resolves.toBeDefined()
    expect(callback.mock.calls[0]![0]).toBe(false)
  })

  it('validateField([name, code], callback)：数组批量 + 聚合 fields', async () => {
    const { form } = mountTwoFieldForm(
      {
        name: [{ required: true, message: '名称必填' }],
        code: [{ pattern: /^\d+$/, message: '编码需为数字' }],
      },
      {},
      // EP 语义：非 required 的空值跳过 pattern，故 code 需非空才触发格式错误
      { name: '', code: 'abc' },
    )
    const callback = vi.fn()
    const ok = await form.validateField(['name', 'code'], callback)
    expect(ok).toBe(false)
    const [valid, fields] = callback.mock.calls[0] as [boolean, Record<string, string[]>]
    expect(valid).toBe(false)
    expect(fields.name).toEqual(['名称必填'])
    expect(fields.code).toEqual(['编码需为数字'])
  })

  it('validateField 字符串形态保持既有 resolve<boolean 语义，未知 prop 返回 true', async () => {
    const { form } = mountTwoFieldForm({ name: [{ required: true, message: '名称必填' }] })
    expect(await form.validateField('name')).toBe(false)
    expect(await form.validateField('nope')).toBe(true)
  })

  it('resetFields([name])：只重置指定字段到初值快照，其余字段保持', async () => {
    const { form, model } = mountTwoFieldForm(
      { name: [{ required: true, message: '名称必填' }] },
      {},
      { name: '初始', code: 'keep' },
    )
    model.name = '改了'
    model.code = '也改了'
    await nextTick()
    form.resetFields(['name'])
    expect(model.name).toBe('初始')
    expect(model.code).toBe('也改了')
  })

  it('clearValidate([name])：只清指定字段的错误状态，不动值', async () => {
    const { form, model } = mountTwoFieldForm({
      name: [{ required: true, message: '名称必填' }],
      code: [{ required: true, message: '编码必填' }],
    })
    expect(await form.validate()).toBe(false)
    await nextTick()
    expect(wrapperErrorTexts(document.body)).toEqual(['名称必填', '编码必填'])
    model.name = '有效值'
    form.clearValidate(['name'])
    await nextTick()
    expect(wrapperErrorTexts(document.body)).toEqual(['编码必填'])
  })

  it('scrollToField(name)：命中字段的控件被 scrollIntoView', async () => {
    const scrollSpy = vi.fn()
    const proto = Element.prototype as Element & { scrollIntoView?: (arg?: unknown) => void }
    const original = proto.scrollIntoView
    proto.scrollIntoView = scrollSpy
    try {
      const { form, wrapper } = mountTwoFieldForm({ name: [{ required: true }] })
      form.scrollToField('name')
      expect(scrollSpy).toHaveBeenCalled()
      const scoped = wrapper.findAll('input')[0]
      expect(scoped.exists()).toBe(true)
      // 未知 prop 不抛错
      expect(() => form.scrollToField('nope')).not.toThrow()
    } finally {
      proto.scrollIntoView = original
    }
  })

  function wrapperErrorTexts(root: HTMLElement): string[] {
    return Array.from(root.querySelectorAll('.bz-form-item__error')).map((el) => el.textContent ?? '')
  }
})
