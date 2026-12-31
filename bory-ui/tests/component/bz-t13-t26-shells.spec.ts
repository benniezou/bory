/**
 * T-13～T-26 组件薄壳 · 行为契约（vitest + jsdom）
 * 覆盖：图标语义/挂起标记、图标按钮复用 BzButton、数字输入的钳制与步进、
 * 开关的双向绑定、单选按钮形态的 roving tabindex 与箭头导航、文本域取值。
 */
import { describe, it, expect, afterEach } from 'vitest'
import { mount, enableAutoUnmount } from '@vue/test-utils'
import BzIcon from '../../src/components/Bz/BzIcon/BzIcon.vue'
import BzIconButton from '../../src/components/Bz/BzIconButton/BzIconButton.vue'
import BzInputNumber from '../../src/components/Bz/BzInputNumber/BzInputNumber.vue'
import BzSwitch from '../../src/components/Bz/BzSwitch/BzSwitch.vue'
import BzRadioGroup from '../../src/components/Bz/BzRadioGroup/BzRadioGroup.vue'
import BzTextarea from '../../src/components/Bz/BzTextarea/BzTextarea.vue'

enableAutoUnmount(afterEach)

describe('BzIcon · T-13 语义与挂起标记', () => {
  it('默认装饰模式：aria-hidden=true、无 role、无内联尺寸', () => {
    const wrapper = mount(BzIcon, { props: { name: 'search' } })
    const el = wrapper.element as HTMLElement
    expect(el.getAttribute('aria-hidden')).toBe('true')
    expect(el.getAttribute('role')).toBeNull()
    expect(el.getAttribute('style')).toBeNull()
    expect(el.getAttribute('data-icon-name')).toBe('search')
  })

  it('非装饰模式：role=img 且带 label', () => {
    const wrapper = mount(BzIcon, {
      props: { name: 'warning', decorative: false, label: '风险提示' },
    })
    const el = wrapper.element as HTMLElement
    expect(el.getAttribute('role')).toBe('img')
    expect(el.getAttribute('aria-label')).toBe('风险提示')
    expect(el.getAttribute('aria-hidden')).toBeNull()
  })

  it('size 数字按 px 落到 --bz-icon-size，字符串原样透传', () => {
    const numeric = mount(BzIcon, { props: { size: 24 } })
    expect((numeric.element as HTMLElement).style.getPropertyValue('--bz-icon-size')).toBe('24px')
    const textual = mount(BzIcon, { props: { size: '1.25em' } })
    expect((textual.element as HTMLElement).style.getPropertyValue('--bz-icon-size')).toBe('1.25em')
  })

  it('始终输出 EP-10-03 挂起标记（图标库未定不可静默）', () => {
    const wrapper = mount(BzIcon, { props: { name: 'any' } })
    expect((wrapper.element as HTMLElement).getAttribute('data-blocked-by')).toBe('EP-10-03')
  })
})

describe('BzIconButton · T-14 复用 BzButton', () => {
  it('渲染为 icon-only 按钮，label 落到 aria-label', () => {
    const wrapper = mount(BzIconButton, { props: { label: '刷新', name: 'refresh' } })
    const button = wrapper.find('button')
    expect(button.exists()).toBe(true)
    expect(button.classes()).toContain('bz-button--icon-only')
    expect(button.attributes('aria-label')).toBe('刷新')
    expect(wrapper.find('.bz-icon').attributes('data-blocked-by')).toBe('EP-10-03')
  })

  it('loading 时出现 spinner 且不可点击', async () => {
    const wrapper = mount(BzIconButton, { props: { label: '保存', loading: true } })
    expect(wrapper.find('.bz-button__spinner').exists()).toBe(true)
    expect((wrapper.find('button').element as HTMLButtonElement).disabled).toBe(true)
  })

  it('点击向上抛 click，disabled 时不抛', async () => {
    const wrapper = mount(BzIconButton, { props: { label: '删除' } })
    await wrapper.find('button').trigger('click')
    expect(wrapper.emitted('click')).toHaveLength(1)
    await wrapper.setProps({ disabled: true })
    await wrapper.find('button').trigger('click')
    expect(wrapper.emitted('click')).toHaveLength(1)
  })

  it('nativeType 透传到原生 button，submit 不误为默认 button', async () => {
    const wrapper = mount(BzIconButton, { props: { label: '保存', nativeType: 'submit' } })
    expect(wrapper.find('button').attributes('type')).toBe('submit')
  })
})

describe('BzInputNumber · T-17 钳制 / 精度 / 步进', () => {
  const fieldOf = (w: ReturnType<typeof mount>) =>
    w.find('.bz-input-number__field').element as HTMLInputElement

  it('初始值渲染为字符串，空值渲染空串', () => {
    expect(fieldOf(mount(BzInputNumber, { props: { modelValue: 12 } })).value).toBe('12')
    expect(fieldOf(mount(BzInputNumber, { props: { modelValue: null } })).value).toBe('')
  })

  it('超过 max 时按 max 提交', async () => {
    const wrapper = mount(BzInputNumber, { props: { modelValue: 1, max: 100 } })
    await wrapper.find('.bz-input-number__field').setValue('150')
    await wrapper.find('.bz-input-number__field').trigger('change')
    const emitted = wrapper.emitted('update:modelValue')!
    expect(emitted[emitted.length - 1]).toEqual([100])
    expect(fieldOf(wrapper).value).toBe('100')
  })

  it('precision 生效：1.239 → 1.24', async () => {
    const wrapper = mount(BzInputNumber, { props: { modelValue: 1, precision: 2 } })
    await wrapper.find('.bz-input-number__field').setValue('1.239')
    await wrapper.find('.bz-input-number__field').trigger('change')
    const emitted = wrapper.emitted('update:modelValue')!
    expect(emitted[emitted.length - 1]).toEqual([1.24])
  })

  it('步进按钮按 step 增减，并在 disabled 时禁用', async () => {
    const wrapper = mount(BzInputNumber, { props: { modelValue: 3, step: 2 } })
    const steps = wrapper.findAll('.bz-input-number__step')
    expect(steps).toHaveLength(2)
    await steps[1].trigger('click')
    expect(wrapper.emitted('change')!.at(-1)).toEqual([5])
    await wrapper.setProps({ disabled: true })
    expect((steps[1].element as HTMLButtonElement).disabled).toBe(true)
  })

  it('controls=false 时不渲染步进按钮', () => {
    const wrapper = mount(BzInputNumber, { props: { modelValue: 1, controls: false } })
    expect(wrapper.findAll('.bz-input-number__step')).toHaveLength(0)
  })

  it('低于 min 时回落到 min', async () => {
    const wrapper = mount(BzInputNumber, { props: { modelValue: 5, min: 10 } })
    const field = wrapper.find('.bz-input-number__field')
    await field.setValue('1')
    await field.trigger('change')
    expect(wrapper.emitted('update:modelValue')!.at(-1)).toEqual([10])
    expect(fieldOf(wrapper).value).toBe('10')
  })

  it('非有限值解析为 null，文本回填空串', async () => {
    const wrapper = mount(BzInputNumber, { props: { modelValue: 3 } })
    const field = wrapper.find('.bz-input-number__field')
    await field.setValue('abc')
    await field.trigger('change')
    expect(wrapper.emitted('update:modelValue')!.at(-1)).toEqual([null])
    expect(wrapper.emitted('change')!.at(-1)).toEqual([null])
    expect(fieldOf(wrapper).value).toBe('')
  })

  it('readonly：input/change/步进均不提交，步进按钮禁用', async () => {
    const wrapper = mount(BzInputNumber, { props: { modelValue: 3, readonly: true } })
    const field = wrapper.find('.bz-input-number__field')
    await field.setValue('9')
    await field.trigger('change')
    expect(wrapper.emitted('update:modelValue')).toBeUndefined()
    expect(wrapper.emitted('change')).toBeUndefined()
    const steps = wrapper.findAll('.bz-input-number__step')
    expect(steps.every((s) => (s.element as HTMLButtonElement).disabled)).toBe(true)
  })

  it('减号步进：空文本以 0 为基线向下步进', async () => {
    const wrapper = mount(BzInputNumber, { props: { modelValue: null, step: 2 } })
    const steps = wrapper.findAll('.bz-input-number__step')
    await steps[0].trigger('click')
    expect(wrapper.emitted('change')!.at(-1)).toEqual([-2])
    expect(wrapper.emitted('update:modelValue')!.at(-1)).toEqual([-2])
  })

  it('input 阶段即 update:modelValue，change 事件只在 change 时补发', async () => {
    const wrapper = mount(BzInputNumber, { props: { modelValue: 3 } })
    const field = wrapper.find('.bz-input-number__field')
    ;(field.element as HTMLInputElement).value = '7'
    await field.trigger('input')
    expect(wrapper.emitted('update:modelValue')!.at(-1)).toEqual([7])
    expect(wrapper.emitted('change')).toBeUndefined()
    await field.trigger('change')
    expect(wrapper.emitted('change')!.at(-1)).toEqual([7])
  })
})

describe('BzSwitch · T-19 双向绑定', () => {
  it('默认未选中，点击抛 activeValue', async () => {
    const wrapper = mount(BzSwitch)
    const button = wrapper.find('button')
    expect(button.attributes('aria-checked')).toBe('false')
    await button.trigger('click')
    expect(wrapper.emitted('update:modelValue')![0]).toEqual([true])
  })

  it('字符串枚举值：activeValue=on 时选中', () => {
    const wrapper = mount(BzSwitch, {
      props: { modelValue: 'on', activeValue: 'on', inactiveValue: 'off' },
    })
    expect(wrapper.find('button').attributes('aria-checked')).toBe('true')
  })

  it('disabled 不抛事件', async () => {
    const wrapper = mount(BzSwitch, { props: { modelValue: false, disabled: true } })
    await wrapper.find('button').trigger('click')
    expect(wrapper.emitted('update:modelValue')).toBeUndefined()
  })
})

describe('BzRadioGroup · T-19 按钮形态', () => {
  const options = [
    { label: '全部', value: 'all' },
    { label: '待处理', value: 'pending' },
    { label: '已完成', value: 'done', disabled: true },
  ]

  it('options 模式渲染 role=radio 按钮并标记选中', () => {
    const wrapper = mount(BzRadioGroup, { props: { modelValue: 'pending', options } })
    const buttons = wrapper.findAll('[role="radio"]')
    expect(buttons).toHaveLength(3)
    expect(buttons[1].attributes('aria-checked')).toBe('true')
    expect(buttons[0].attributes('aria-checked')).toBe('false')
    expect((buttons[2].element as HTMLButtonElement).disabled).toBe(true)
  })

  it('roving tabindex：仅选中项可 tab 聚焦', () => {
    const wrapper = mount(BzRadioGroup, { props: { modelValue: 'pending', options } })
    const buttons = wrapper.findAll('[role="radio"]')
    expect(buttons[1].attributes('tabindex')).toBe('0')
    expect(buttons[0].attributes('tabindex')).toBe('-1')
  })

  it('点击抛 update:modelValue 与 change', async () => {
    const wrapper = mount(BzRadioGroup, { props: { modelValue: 'all', options } })
    await wrapper.findAll('[role="radio"]')[1].trigger('click')
    expect(wrapper.emitted('update:modelValue')!.at(-1)).toEqual(['pending'])
    expect(wrapper.emitted('change')!.at(-1)).toEqual(['pending'])
  })

  it('ArrowRight 跳过禁用项并移动选中', async () => {
    const wrapper = mount(BzRadioGroup, { props: { modelValue: 'all', options } })
    await wrapper.findAll('[role="radio"]')[0].trigger('keydown', { key: 'ArrowRight' })
    expect(wrapper.emitted('update:modelValue')!.at(-1)).toEqual(['pending'])
    await wrapper.findAll('[role="radio"]')[1].trigger('keydown', { key: 'ArrowRight' })
    // 第三项 disabled，回绕到第一项
    expect(wrapper.emitted('update:modelValue')!.at(-1)).toEqual(['all'])
  })

  it('不传 options 时保持原 slot 形态', () => {
    const wrapper = mount(BzRadioGroup, {
      props: { modelValue: 'a' },
      slots: { default: '<span class="probe">slot</span>' },
    })
    expect(wrapper.find('.probe').exists()).toBe(true)
    expect(wrapper.findAll('[role="radio"]')).toHaveLength(0)
  })
})

describe('BzTextarea · T-17 取值与属性透传', () => {
  it('输入抛 update:modelValue，change 抛当前值', async () => {
    const wrapper = mount(BzTextarea, { props: { modelValue: '' } })
    const field = wrapper.find('textarea')
    await field.setValue('第一行\n第二行')
    expect(wrapper.emitted('update:modelValue')!.at(-1)).toEqual(['第一行\n第二行'])
    await field.trigger('change')
    expect(wrapper.emitted('change')!.at(-1)).toEqual(['第一行\n第二行'])
  })

  it('rows / maxlength / placeholder / aria-invalid 正确透传', async () => {
    const wrapper = mount(BzTextarea, {
      props: { rows: 5, maxlength: 200, placeholder: '请输入', invalid: true },
    })
    const field = wrapper.find('textarea')
    expect(field.attributes('rows')).toBe('5')
    expect(field.attributes('maxlength')).toBe('200')
    expect(field.attributes('placeholder')).toBe('请输入')
    expect(field.attributes('aria-invalid')).toBe('true')
  })

  it('disabled / readonly 不写内联尺寸', async () => {
    const wrapper = mount(BzTextarea, { props: { modelValue: 'x', disabled: true } })
    const field = wrapper.find('textarea')
    expect(field.attributes('disabled')).toBeDefined()
    expect(field.attributes('style')).toBeUndefined()
  })

  it('readonly 落到原生属性并带只读修饰类（对齐 BzInput）', async () => {
    const wrapper = mount(BzTextarea, { props: { modelValue: 'x', readonly: true } })
    const field = wrapper.find('textarea')
    expect(field.attributes('readonly')).toBeDefined()
    expect(field.classes()).toContain('bz-textarea--readonly')
  })
})
