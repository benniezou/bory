import { describe, it, expect, beforeEach, afterEach } from 'vitest'
import { defineComponent, h } from 'vue'
import { mount, enableAutoUnmount } from '@vue/test-utils'
import ErpStatus from '../../src/components/BzErp/ErpStatus/ErpStatus.vue'
import ErpDictTag from '../../src/components/BzErp/ErpDictTag/ErpDictTag.vue'
import { provideBzStatusProvider } from '../../src/components/BzErp/ErpStatus/ErpStatus.context.ts'
import type { ErpStatusDefinition, ErpStatusProvider } from '../../src/components/BzErp/ErpStatus/ErpStatus.types.ts'
import type { ErpDictOption } from '../../src/components/BzErp/ErpDictTag/ErpDictTag.types.ts'
import { initBzTestAppearance } from './bz-helpers'

enableAutoUnmount(afterEach)

describe('ErpStatus', () => {
  beforeEach(() => {
    initBzTestAppearance()
  })

  afterEach(() => {
    document.body.innerHTML = ''
  })

  it.each([
    ['draft', '草稿', 'neutral'],
    ['pending', '待处理', 'warning'],
    ['approved', '已通过', 'info'],
    ['completed', '已完成', 'success'],
    ['rejected', '已驳回', 'danger'],
    ['cancelled', '已取消', 'neutral'],
  ] as const)('默认注册表 %s → %s / %s', (status, label, tone) => {
    const wrapper = mount(ErpStatus, { props: { status } })
    expect(wrapper.text()).toContain(label)
    expect(wrapper.attributes('aria-label')).toBe(label)
    expect(wrapper.classes()).toContain(`bz-erp-status--${tone}`)
    expect(wrapper.find('.bz-erp-status__dot').attributes('aria-hidden')).toBe('true')
  })

  it('未知状态使用 neutral 并显示原始值；非 common 域不回退默认注册表', () => {
    const unknown = mount(ErpStatus, { props: { status: 'custom_state' } })
    expect(unknown.text()).toContain('custom_state')
    expect(unknown.classes()).toContain('bz-erp-status--neutral')

    const scoped = mount(ErpStatus, { props: { status: 'approved', domain: 'purchase' } })
    expect(scoped.text()).toContain('approved')
    expect(scoped.classes()).toContain('bz-erp-status--neutral')
  })

  it('Provider 注入优先于默认注册表，支持 icon；label 覆盖不改 tone', async () => {
    const provider: ErpStatusProvider = {
      get: (status, domain) => {
        if (domain === 'purchase' && status === 'approved') {
          return { label: '已审批', tone: 'success', icon: '✓' } satisfies ErpStatusDefinition
        }
        if (status === 'draft') return { label: '接管草稿', tone: 'warning' }
        return undefined
      },
    }
    const Host = defineComponent({
      setup() {
        provideBzStatusProvider(provider)
        return () => h(ErpStatus, { status: 'approved', domain: 'purchase' })
      },
    })
    const wrapper = mount(Host)
    expect(wrapper.text()).toContain('已审批')
    expect(wrapper.find('.bz-erp-status__icon').text()).toBe('✓')
    expect(wrapper.classes()).toContain('bz-erp-status--success')

    const defaultOverride = mount(ErpStatus, { props: { status: 'draft' } })
    expect(defaultOverride.text()).toContain('草稿')

    const providerDraft = mount(
      defineComponent({
        setup() {
          provideBzStatusProvider(provider)
          return () => h(ErpStatus, { status: 'draft', label: '自定义草稿' })
        },
      }),
    )
    expect(providerDraft.text()).toContain('自定义草稿')
    expect(providerDraft.classes()).toContain('bz-erp-status--warning')
    expect(providerDraft.attributes('aria-label')).toBe('自定义草稿')

    const overridden = mount(ErpStatus, {
      props: { status: 'completed', label: '验收完成' },
    })
    expect(overridden.text()).toContain('验收完成')
    expect(overridden.classes()).toContain('bz-erp-status--success')
  })

  it('数字状态按字符串匹配默认注册表', () => {
    const wrapper = mount(ErpStatus, { props: { status: 1 } })
    expect(wrapper.text()).toContain('1')
    expect(wrapper.classes()).toContain('bz-erp-status--neutral')
  })

  it('透传 attrs 到根节点', () => {
    const wrapper = mount(ErpStatus, { props: { status: 'draft' }, attrs: { 'data-test': 'status' } })
    expect(wrapper.attributes('data-test')).toBe('status')
  })
})

describe('ErpDictTag', () => {
  beforeEach(() => {
    initBzTestAppearance()
  })

  const OPTIONS: ErpDictOption[] = [
    { label: '启用', value: 'enabled', tone: 'success' },
    { label: '停用', value: 'disabled', tone: 'danger' },
    { label: '零值', value: 0, tone: 'info' },
    { label: '否值', value: false, tone: 'warning' },
  ]

  function renderTags(wrapper: ReturnType<typeof mount>): string[] {
    return wrapper.findAll('.bz-tag').map((el) => el.text().trim())
  }

  it('数组值按 Map 匹配并保留 0 / false，tone 传递到 BzTag', () => {
    const wrapper = mount(ErpDictTag, {
      props: { value: ['enabled', 0, false], options: OPTIONS },
    })
    expect(renderTags(wrapper)).toEqual(['启用', '零值', '否值'])
    const tags = wrapper.findAll('.bz-tag')
    expect(tags[0].classes()).toContain('bz-tag--success')
    expect(tags[1].classes()).toContain('bz-tag--info')
    expect(tags[2].classes()).toContain('bz-tag--warning')
  })

  it('字符串分隔符拆分并过滤空项，0/false 单值保留；separator 空串不拆分', () => {
    const wrapper = mount(ErpDictTag, {
      props: { value: 'enabled,,disabled,', options: OPTIONS, separator: ',' },
    })
    expect(renderTags(wrapper)).toEqual(['启用', '停用'])

    const zero = mount(ErpDictTag, { props: { value: 0, options: OPTIONS } })
    expect(renderTags(zero)).toEqual(['零值'])
    const falsy = mount(ErpDictTag, { props: { value: false, options: OPTIONS } })
    expect(renderTags(falsy)).toEqual(['否值'])

    const custom = mount(ErpDictTag, {
      props: { value: 'enabled|disabled', options: OPTIONS, separator: '|' },
    })
    expect(renderTags(custom)).toEqual(['启用', '停用'])

    const noSplit = mount(ErpDictTag, {
      props: { value: 'enabled|disabled', options: OPTIONS, separator: '' },
    })
    expect(renderTags(noSplit)).toEqual(['enabled|disabled'])
  })

  it('空值/空数组不渲染标签', () => {
    for (const value of [null, undefined, '', []]) {
      const wrapper = mount(ErpDictTag, { props: { value: value as never, options: OPTIONS } })
      expect(wrapper.findAll('.bz-tag')).toHaveLength(0)
    }
  })

  it('未匹配项合并为一个 neutral 标签，showValue=false 时不输出未匹配项', () => {
    const wrapper = mount(ErpDictTag, {
      props: { value: 'enabled,ghost,phantom', options: OPTIONS },
    })
    expect(renderTags(wrapper)).toEqual(['启用', 'ghost,phantom'])
    const tags = wrapper.findAll('.bz-tag')
    expect(tags[1].classes()).toContain('bz-tag--neutral')

    const hide = mount(ErpDictTag, {
      props: { value: 'enabled,ghost', options: OPTIONS, showValue: false },
    })
    expect(renderTags(hide)).toEqual(['启用'])

    const allUnknown = mount(ErpDictTag, {
      props: { value: 'ghost,phantom', options: OPTIONS, showValue: false },
    })
    expect(allUnknown.findAll('.bz-tag')).toHaveLength(0)
  })

  it('options 优先于 provider + dictType；未传 options 时使用 provider', () => {
    const providerCalls: string[] = []
    const provider = {
      get: (dictType: string) => {
        providerCalls.push(dictType)
        if (dictType === 'order_status') {
          return [{ label: '已完成', value: 'done', tone: 'success' as const }]
        }
        return undefined
      },
    }

    const withOptions = mount(ErpDictTag, {
      props: {
        value: 'enabled',
        options: OPTIONS,
        provider,
        dictType: 'order_status',
      },
    })
    expect(renderTags(withOptions)).toEqual(['启用'])
    expect(providerCalls).toHaveLength(0)

    const withProvider = mount(ErpDictTag, {
      props: { value: 'done', provider, dictType: 'order_status' },
    })
    expect(renderTags(withProvider)).toEqual(['已完成'])
    expect(withProvider.find('.bz-tag').classes()).toContain('bz-tag--success')
    expect(providerCalls).toEqual(['order_status'])

    const missing = mount(ErpDictTag, {
      props: { value: 'done', provider, dictType: 'unknown' },
    })
    expect(renderTags(missing)).toEqual(['done'])
    expect(missing.find('.bz-tag').classes()).toContain('bz-tag--neutral')
  })

  it('字符串数字与数值选项互通匹配，重复 value 使用第一个选项', () => {
    const wrapper = mount(ErpDictTag, {
      props: {
        value: '1,2',
        options: [
          { label: '首项', value: 1, tone: 'info' },
          { label: '重复', value: 1, tone: 'danger' },
          { label: '次项', value: '2', tone: 'success' },
        ],
      },
    })
    expect(renderTags(wrapper)).toEqual(['首项', '次项'])
  })
})
