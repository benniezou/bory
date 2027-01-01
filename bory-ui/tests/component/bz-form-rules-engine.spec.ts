/**
 * BzForm EP 能力对齐 · 批次 2：校验规则引擎
 * 锁死行为（对应业务实测频次）：
 *   - validator callback 形态 (rule, value, callback)（业务 433 处 validator 全部为 3 参形态）
 *   - rule.field 注入；callback(new Error(msg)) 的 msg 优先于 rule.message（EP async-validator 语义）
 *   - trigger 支持数组 ['blur','change']（业务 40 处数组形态）与单值；无 trigger 的规则任意触发都执行
 *   - len / type(number|email|array|integer|url) / enum / whitespace / pattern 字符串形态
 *   - message 支持函数（动态消息）
 *   - BZ 传统 validator (value, model) 语义不变（参数 ≤2 判定）
 *   - 异步 validator 竞态：旧结果不得覆盖新结果（表单级）
 */
import { describe, it, expect, beforeEach, afterEach } from 'vitest'
import { h, nextTick, reactive } from 'vue'
import { mount, flushPromises, enableAutoUnmount } from '@vue/test-utils'
import BzForm from '../../src/components/Bz/BzForm/BzForm.vue'
import BzFormItem from '../../src/components/Bz/BzFormItem/BzFormItem.vue'
import BzInput from '../../src/components/Bz/BzInput/BzInput.vue'
import {
  normalizeBzFormRuleList,
  runBzValidationRules,
} from '../../src/components/Bz/_internal/validation.ts'
import { initBzTestAppearance, flushUi } from './bz-helpers'
import type { BzFormItemRule } from '../../src/components/Bz/BzForm/index.ts'

enableAutoUnmount(afterEach)

describe('校验引擎 runBzValidationRules（纯逻辑）', () => {
  it('required 空值失败、0 与非空数组视为有值（EP 语义）', async () => {
    const rules: BzFormItemRule[] = [{ required: true, message: '必填' }]
    expect(await runBzValidationRules(undefined, rules, {}, '字段')).toBe('必填')
    expect(await runBzValidationRules('', rules, {}, '字段')).toBe('必填')
    expect(await runBzValidationRules([], rules, {}, '字段')).toBe('必填')
    expect(await runBzValidationRules(0, rules, {}, '字段')).toBeNull()
    expect(await runBzValidationRules([1], rules, {}, '字段')).toBeNull()
  })

  it('whitespace: true 时纯空白字符串触发 required（async-validator 对齐）', async () => {
    const rules: BzFormItemRule[] = [{ required: true, whitespace: true, message: '不能为空白' }]
    expect(await runBzValidationRules('   ', rules, {}, '字段')).toBe('不能为空白')
    const noWs: BzFormItemRule[] = [{ required: true, message: '必填' }]
    expect(await runBzValidationRules('   ', noWs, {}, '字段')).toBeNull()
  })

  it('len 精确长度：字符串与数组', async () => {
    const rules: BzFormItemRule[] = [{ len: 5, message: '必须5位' }]
    expect(await runBzValidationRules('abcd', rules, {}, '字段')).toBe('必须5位')
    expect(await runBzValidationRules('abcde', rules, {}, '字段')).toBeNull()
    expect(await runBzValidationRules([1, 2, 3], rules, {}, '字段')).toBe('必须5位')
    // 空值跳过
    expect(await runBzValidationRules('', rules, {}, '字段')).toBeNull()
  })

  it('type 校验：number / integer / float / email / url / array', async () => {
    const cases: Array<[BzFormItemRule, unknown, string | null]> = [
      [{ type: 'number', message: '需为数字' }, 'abc', '需为数字'],
      [{ type: 'number', message: '需为数字' }, 3, null],
      [{ type: 'integer', message: '需为整数' }, 3.5, '需为整数'],
      [{ type: 'float', message: '需为小数' }, 3, '需为小数'],
      [{ type: 'email', message: '邮箱不对' }, 'a@b', '邮箱不对'],
      [{ type: 'email', message: '邮箱不对' }, 'a@b.com', null],
      [{ type: 'url', message: 'URL 不对' }, 'not a url', 'URL 不对'],
      [{ type: 'url', message: 'URL 不对' }, 'https://x.com', null],
      [{ type: 'array', message: '需为数组' }, 'x', '需为数组'],
      [{ type: 'array', message: '需为数组' }, ['x'], null],
    ]
    for (const [rule, value, expected] of cases) {
      expect(await runBzValidationRules(value, [rule], {}, '字段'), `${rule.type} vs ${String(value)}`).toBe(expected)
    }
    // 空值跳过非 required 的 type 校验（EP 语义）
    expect(await runBzValidationRules('', [{ type: 'number', message: '需为数字' }], {}, '字段')).toBeNull()
  })

  it('enum 白名单', async () => {
    const rules: BzFormItemRule[] = [{ enum: ['a', 'b'], message: '取值受限' }]
    expect(await runBzValidationRules('c', rules, {}, '字段')).toBe('取值受限')
    expect(await runBzValidationRules('a', rules, {}, '字段')).toBeNull()
  })

  it('pattern 支持字符串与 RegExp；min/max 数字与长度双轨', async () => {
    expect(await runBzValidationRules('ab1', [{ pattern: '^[a-z]+$' }] as BzFormItemRule[], {}, '字段')).toContain('格式不正确')
    expect(await runBzValidationRules('abc', [{ pattern: '^[a-z]+$' }] as BzFormItemRule[], {}, '字段')).toBeNull()
    expect(await runBzValidationRules(5, [{ min: 10, message: 'm' }], {}, '字段')).toBe('m')
    expect(await runBzValidationRules('ab', [{ max: 1, message: 'M' }], {}, '字段')).toBe('M')
    expect(await runBzValidationRules([1, 2], [{ max: 1, message: 'M' }], {}, '字段')).toBe('M')
  })

  it('message 支持函数：接收 { field, value, type }', async () => {
    const rules: BzFormItemRule[] = [
      {
        required: true,
        message: (params) => `${params.field ?? '?'}=${String(params.value)} 非法`,
      } as BzFormItemRule,
    ]
    expect(await runBzValidationRules(undefined, rules, {}, '字段', 'age')).toBe('age=undefined 非法')
  })

  it('EP callback 形态 validator：声明 ≥3 参走 (rule, value, callback)，callback(new Error) 消息优先', async () => {
    const seen: Array<{ field?: string; gotValue: unknown }> = []
    const rules: BzFormItemRule[] = [
      {
        validator: (_rule, value, callback) => {
          seen.push({ field: _rule.field, gotValue: value })
          callback(new Error('必须为数字'))
        },
        message: '兜底消息',
      },
    ]
    // callback 携带 Error 时，Error.message 优先于 rule.message（async-validator 语义）
    expect(await runBzValidationRules('abc', rules, { code: 'abc' }, '编码', 'code')).toBe('必须为数字')
    expect(seen[0]).toEqual({ field: 'code', gotValue: 'abc' })

    const passRules: BzFormItemRule[] = [
      {
        validator: (_rule, _value, callback) => callback(),
      },
    ]
    expect(await runBzValidationRules('abc', passRules, {}, '编码', 'code')).toBeNull()

    const strCbRules: BzFormItemRule[] = [
      { validator: (_rule, _value, callback) => callback('字符串错误') },
    ]
    expect(await runBzValidationRules('x', strCbRules, {}, '编码', 'code')).toBe('字符串错误')
  })

  it('callback 形态同步结算：未调用 callback 且未报错 → 通过；callback 形态内 throw → Error.message 优先', async () => {
    const noCb: BzFormItemRule[] = [
      { validator: (_rule, _value, _callback) => undefined },
    ]
    expect(await runBzValidationRules('x', noCb, {}, '编码', 'code')).toBeNull()
    // callback 形态的 throw 等同 callback(err)（async-validator 语义），Error.message 优先于 rule.message
    const cbThrow: BzFormItemRule[] = [
      { validator: (_rule, _value, _callback) => { throw new Error('callback形态炸') }, message: '兜底' },
    ]
    expect(await runBzValidationRules('x', cbThrow, {}, '编码', 'code')).toBe('callback形态炸')
  })

  it('BZ 传统 validator (value, model) 语义保持不变：返回字符串/false/reject Promise', async () => {
    const legacyStr: BzFormItemRule[] = [{ validator: (value: unknown) => (value === 'ok' ? true : '旧形态失败') }]
    expect(await runBzValidationRules('bad', legacyStr, {}, '字段')).toBe('旧形态失败')
    expect(await runBzValidationRules('ok', legacyStr, {}, '字段')).toBeNull()

    const legacyFalse: BzFormItemRule[] = [{ validator: () => false, message: '旧形态兜底' }]
    expect(await runBzValidationRules('x', legacyFalse, {}, '字段')).toBe('旧形态兜底')

    const legacyModel: BzFormItemRule[] = [
      { validator: (_value: unknown, model: Record<string, unknown>) => (model.flag ? true : '联动失败') },
    ]
    expect(await runBzValidationRules('x', legacyModel, { flag: false }, '字段')).toBe('联动失败')

    // 传统形态的 throw / reject 沿用 rule.message 或兜底文案，不外泄内部异常消息
    // （EP 口径为 Error.message 优先；分歧已在批次报告登记为决策项）
    const legacyReject: BzFormItemRule[] = [
      { validator: async () => Promise.reject(new Error('内部错误')), message: '异步失败' },
    ]
    expect(await runBzValidationRules('x', legacyReject, {}, '字段')).toBe('异步失败')
    const legacyThrow: BzFormItemRule[] = [{ validator: () => { throw new Error('boom') } }]
    expect(await runBzValidationRules('x', legacyThrow, {}, '字段')).toBe('字段校验失败')
  })

  it('normalizeBzFormRuleList 对 undefined / 单规则 / 数组三形态稳定', () => {
    expect(normalizeBzFormRuleList(undefined)).toEqual([])
    const single: BzFormItemRule = { required: true }
    expect(normalizeBzFormRuleList(single)).toHaveLength(1)
    expect(normalizeBzFormRuleList([single, { min: 1 }])).toHaveLength(2)
  })
})

describe('trigger 时机（组件级）', () => {
  beforeEach(() => initBzTestAppearance())
  afterEach(() => {
    document.body.innerHTML = ''
  })

  function mountTriggered(initial = 'x') {
    const model = reactive<Record<string, unknown>>({ name: initial })
    const wrapper = mount(BzForm, {
      props: {
        model,
        rules: {
          name: [
            { pattern: /^[a-z]+$/, trigger: ['blur', 'change'], message: '大小写不合法' },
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
    return { wrapper, model }
  }

  async function typeInto(wrapper: ReturnType<typeof mount>, value: string) {
    const input = wrapper.find('input')
    ;(input.element as HTMLInputElement).value = value
    await input.trigger('input')
    await flushUi()
  }

  it("trigger: ['blur','change'] 数组在 change 与 blur 都触发", async () => {
    const { wrapper } = mountTriggered('ok')
    await typeInto(wrapper, 'BAD')
    // 控件输入 → change 触发
    expect(wrapper.find('.bz-form-item__error').text()).toBe('大小写不合法')

    await typeInto(wrapper, 'ok')
    await wrapper.find('input').trigger('blur')
    await flushUi()
    expect(wrapper.find('.bz-form-item__error').exists()).toBe(false)

    await typeInto(wrapper, 'BAD')
    await wrapper.find('input').trigger('blur')
    await flushUi()
    expect(wrapper.find('.bz-form-item__error').text()).toBe('大小写不合法')
  })

  it('无 trigger 的规则在 change 与 blur 都执行', async () => {
    const model = reactive<Record<string, unknown>>({ name: 'AB' })
    const wrapper = mount(BzForm, {
      props: {
        model,
        rules: { name: [{ pattern: /^[a-z]+$/, message: '任意时机' }] },
      },
      slots: {
        default: () =>
          h(BzFormItem, { prop: 'name', label: '名称' }, () =>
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
    await typeInto(wrapper, 'AB1')
    expect(wrapper.find('.bz-form-item__error').text()).toBe('任意时机')
    ;(wrapper.vm as unknown as { clearValidate: () => void }).clearValidate()
    await flushUi()
    await typeInto(wrapper, 'AB2')
    await wrapper.find('input').trigger('blur')
    await flushUi()
    expect(wrapper.find('.bz-form-item__error').text()).toBe('任意时机')
  })

  it('异步 validator 竞态：后完成的旧校验结果不得覆盖新结果', async () => {
    const model = reactive<Record<string, unknown>>({ name: '' })
    const resolvers: Array<(v: boolean) => void> = []
    const wrapper = mount(BzForm, {
      props: {
        model,
        rules: {
          name: [
            {
              validator: (value: unknown) =>
                new Promise<boolean>((resolve) => {
                  resolvers.push(resolve)
                }).then((ok) => (ok ? true : `失败:${String(value)}`)),
            } as BzFormItemRule,
          ],
        },
      },
      slots: {
        default: () =>
          h(BzFormItem, { prop: 'name', label: '名称' }, () => h(BzInput, { modelValue: '' })),
      },
      attachTo: document.body,
    })
    const form = wrapper.vm as unknown as { validate: () => Promise<boolean> }
    const first = form.validate()
    const second = form.validate()
    await flushPromises()
    expect(resolvers.length).toBeGreaterThanOrEqual(2)
    // 后发起的校验先完成（通过），再让先发起的旧校验完成（失败）：
    // 旧失败结果不得写入错误态
    resolvers[resolvers.length - 1](true)
    expect(await second).toBe(true)
    await flushUi()
    resolvers[0](false)
    await first
    await flushUi()
    expect(wrapper.find('.bz-form-item__error').exists()).toBe(false)
  })
})
