import { describe, it, expect, beforeEach, afterEach } from 'vitest'
import { h, nextTick, reactive } from 'vue'
import { mount, enableAutoUnmount } from '@vue/test-utils'
import BzSelect from '../../src/components/Bz/BzSelect/BzSelect.vue'
import BzForm from '../../src/components/Bz/BzForm/BzForm.vue'
import BzFormItem from '../../src/components/Bz/BzFormItem/BzFormItem.vue'
import { initBzTestAppearance, flushUi } from './bz-helpers'

enableAutoUnmount(afterEach)

const OPTIONS = [
  { label: '草稿', value: 'draft' },
  { label: '已通过', value: 'approved' },
  { label: '已驳回', value: 'rejected' },
]

function popperEl(): HTMLElement | null {
  return document.body.querySelector('.bz-popper')
}

function optionEls(): HTMLElement[] {
  return Array.from(document.body.querySelectorAll('.bz-popper [role="option"]'))
}

describe('BzSelect', () => {
  beforeEach(() => {
    initBzTestAppearance()
  })

  afterEach(() => {
    document.body.innerHTML = ''
  })

  it('combobox ARIA / id / hidden input / placeholder / 选中值展示（未匹配保留原始值）', async () => {
    const wrapper = mount(BzSelect, {
      props: {
        options: OPTIONS,
        modelValue: 'draft',
        name: 'status',
        ariaLabel: '状态',
      },
      attachTo: document.body,
    })
    const trigger = wrapper.find('.bz-select__trigger')
    expect(trigger.attributes('role')).toBe('combobox')
    expect(trigger.attributes('aria-haspopup')).toBe('listbox')
    expect(trigger.attributes('aria-expanded')).toBe('false')
    expect(trigger.attributes('aria-label')).toBe('状态')
    expect(trigger.attributes('tabindex')).toBe('0')
    expect(trigger.attributes('aria-controls')).toBeTruthy()
    expect(wrapper.find('.bz-select__value').text()).toBe('草稿')
    const hidden = wrapper.find('input[type="hidden"]').element as HTMLInputElement
    expect(hidden.name).toBe('status')
    expect(hidden.value).toBe('draft')

    await wrapper.setProps({ modelValue: 'missing' })
    expect(wrapper.find('.bz-select__value').text()).toBe('missing')

    await wrapper.setProps({ modelValue: null, placeholder: '请选择' })
    expect(wrapper.find('.bz-select__value').text()).toBe('请选择')
    expect(wrapper.find('.bz-select__value').classes()).toContain('bz-select__value--placeholder')
  })

  it('点击打开 Teleport 浮层，点击选项 emit update/change/close 并聚焦 trigger', async () => {
    const wrapper = mount(BzSelect, {
      props: { options: OPTIONS, modelValue: 'draft' },
      attachTo: document.body,
    })
    const trigger = wrapper.find('.bz-select__trigger')
    await trigger.trigger('click')
    await nextTick()

    expect(trigger.attributes('aria-expanded')).toBe('true')
    expect(wrapper.emitted('open')).toHaveLength(1)
    const popper = popperEl()
    expect(popper).not.toBeNull()
    const listbox = popper!.querySelector('[role="listbox"]')!
    expect(listbox.id).toBe(trigger.attributes('aria-controls'))
    const options = optionEls()
    expect(options.map((el) => el.textContent?.trim())).toEqual(['草稿', '已通过', '已驳回'])
    expect(options[0].getAttribute('aria-selected')).toBe('true')
    expect(options[1].getAttribute('aria-selected')).toBe('false')

    options[1].dispatchEvent(new MouseEvent('click', { bubbles: true }))
    await flushUi()

    expect(wrapper.emitted('update:modelValue')?.[0]).toEqual(['approved'])
    expect(wrapper.emitted('change')?.[0]).toEqual(['approved'])
    expect(wrapper.emitted('close')).toHaveLength(1)
    expect(trigger.attributes('aria-expanded')).toBe('false')
    expect(popperEl()).toBeNull()
    expect(document.activeElement).toBe(trigger.element)
  })

  it('键盘：ArrowDown/Up/Home/End 移动 activeDescendant 跳过 disabled，Enter/Space 选择，Escape/Tab 关闭', async () => {
    const options = [
      { label: 'A', value: 'a' },
      { label: 'B', value: 'b', disabled: true },
      { label: 'C', value: 'c' },
    ]
    const wrapper = mount(BzSelect, {
      props: { options, modelValue: null },
      attachTo: document.body,
    })
    const trigger = wrapper.find('.bz-select__trigger')

    await trigger.trigger('keydown', { key: 'ArrowDown' })
    await nextTick()
    expect(trigger.attributes('aria-expanded')).toBe('true')
    expect(trigger.attributes('aria-activedescendant')).toBe(optionEls()[0].id)

    await trigger.trigger('keydown', { key: 'ArrowDown' })
    await nextTick()
    expect(trigger.attributes('aria-activedescendant')).toBe(optionEls()[2].id)

    await trigger.trigger('keydown', { key: 'End' })
    await nextTick()
    expect(trigger.attributes('aria-activedescendant')).toBe(optionEls()[2].id)

    await trigger.trigger('keydown', { key: 'Home' })
    await nextTick()
    expect(trigger.attributes('aria-activedescendant')).toBe(optionEls()[0].id)

    await trigger.trigger('keydown', { key: 'ArrowUp' })
    await nextTick()
    expect(trigger.attributes('aria-activedescendant')).toBe(optionEls()[2].id)

    // Disabled option click/mouseenter is ignored.
    optionEls()[1].dispatchEvent(new MouseEvent('click', { bubbles: true }))
    await nextTick()
    expect(wrapper.emitted('update:modelValue')).toBeUndefined()
    expect(popperEl()).not.toBeNull()

    await trigger.trigger('keydown', { key: 'Enter' })
    await flushUi()
    expect(wrapper.emitted('update:modelValue')?.[0]).toEqual(['c'])
    expect(popperEl()).toBeNull()

    await trigger.trigger('keydown', { key: ' ' })
    await nextTick()
    expect(popperEl()).not.toBeNull()
    await trigger.trigger('keydown', { key: 'Escape' })
    await nextTick()
    expect(popperEl()).toBeNull()
    expect(wrapper.emitted('close')).toHaveLength(2)

    await trigger.trigger('keydown', { key: 'ArrowDown' })
    await nextTick()
    expect(popperEl()).not.toBeNull()
    await trigger.trigger('keydown', { key: 'Tab' })
    await nextTick()
    expect(popperEl()).toBeNull()
    expect(wrapper.emitted('close')).toHaveLength(3)
  })

  it('键盘 Space 关闭时打开并在打开后选择；ArrowUp 关闭时打开并定位最后一项', async () => {
    const wrapper = mount(BzSelect, {
      props: { options: OPTIONS, modelValue: null },
      attachTo: document.body,
    })
    const trigger = wrapper.find('.bz-select__trigger')

    await trigger.trigger('keydown', { key: 'ArrowUp' })
    await nextTick()
    expect(trigger.attributes('aria-activedescendant')).toBe(optionEls()[2].id)
    await trigger.trigger('keydown', { key: ' ' })
    await flushUi()
    expect(wrapper.emitted('update:modelValue')?.[0]).toEqual(['rejected'])
  })

  it('multiple 显示前两个 chip 与 +n，保持打开，支持增删、hidden input 与 clear', async () => {
    const wrapper = mount(BzSelect, {
      props: {
        options: [...OPTIONS, { label: '新', value: 'new' }],
        modelValue: ['draft', 'approved', 'rejected'],
        multiple: true,
        clearable: true,
        name: 'statuses',
      },
      attachTo: document.body,
    })
    expect(wrapper.findAll('.bz-select__chip').map((el) => el.text().trim())).toEqual([
      '草稿',
      '已通过',
      '+1',
    ])
    const hidden = wrapper.find('input[type="hidden"]').element as HTMLInputElement
    expect(hidden.value).toBe('draft,approved,rejected')

    await wrapper.find('.bz-select__trigger').trigger('click')
    await nextTick()
    expect(popperEl()!.querySelector('[role="listbox"]')!.getAttribute('aria-multiselectable')).toBe('true')
    expect(optionEls()[0].getAttribute('aria-selected')).toBe('true')

    optionEls()[3].dispatchEvent(new MouseEvent('click', { bubbles: true }))
    await nextTick()
    expect(wrapper.emitted('update:modelValue')?.[0]).toEqual([['draft', 'approved', 'rejected', 'new']])
    expect(popperEl()).not.toBeNull()

    const clear = wrapper.find('.bz-select__clear')
    expect(clear.exists()).toBe(true)
    await clear.trigger('click')
    await flushUi()
    expect(wrapper.emitted('update:modelValue')?.[1]).toEqual([[]])
    expect(wrapper.emitted('change')?.[1]).toEqual([[]])
    expect(wrapper.emitted('clear')).toHaveLength(1)
    expect(popperEl()).not.toBeNull()
  })

  it('multiple 点击已选项取消选中', async () => {
    const wrapper = mount(BzSelect, {
      props: { options: OPTIONS, modelValue: ['draft', 'approved'], multiple: true },
      attachTo: document.body,
    })
    await wrapper.find('.bz-select__trigger').trigger('click')
    await nextTick()
    optionEls()[0].dispatchEvent(new MouseEvent('click', { bubbles: true }))
    await nextTick()
    expect(wrapper.emitted('update:modelValue')?.[0]).toEqual([['approved']])
  })

  it('clearable 单选 clear 触发 update null/change/clear 并聚焦 trigger；禁用/只读时不显示 clear', async () => {
    const wrapper = mount(BzSelect, {
      props: { options: OPTIONS, modelValue: 'draft', clearable: true },
      attachTo: document.body,
    })
    const clear = wrapper.find('.bz-select__clear')
    expect(clear.exists()).toBe(true)
    await clear.trigger('click')
    await nextTick()
    expect(wrapper.emitted('update:modelValue')?.[0]).toEqual([null])
    expect(wrapper.emitted('change')?.[0]).toEqual([null])
    expect(wrapper.emitted('clear')).toHaveLength(1)
    expect(document.activeElement).toBe(wrapper.find('.bz-select__trigger').element)

    await wrapper.setProps({ disabled: true })
    await nextTick()
    expect(wrapper.find('.bz-select__clear').exists()).toBe(false)
    await wrapper.setProps({ disabled: false, readonly: true })
    await nextTick()
    expect(wrapper.find('.bz-select__clear').exists()).toBe(false)
  })

  it('filterable：自动聚焦搜索框，输入过滤并 emit search，空格/Home/End 保留输入行为，点击搜索框不关闭', async () => {
    const wrapper = mount(BzSelect, {
      props: { options: OPTIONS, modelValue: null, filterable: true, emptyText: '无匹配' },
      attachTo: document.body,
    })
    await wrapper.find('.bz-select__trigger').trigger('click')
    await flushUi()
    const search = wrapper.find('.bz-select__search')
    expect(search.exists()).toBe(true)
    expect(document.activeElement).toBe(search.element)

    await search.trigger('click')
    expect(popperEl()).not.toBeNull()

    const spaceEvent = new KeyboardEvent('keydown', { key: ' ', bubbles: true, cancelable: true })
    search.element.dispatchEvent(spaceEvent)
    expect(spaceEvent.defaultPrevented).toBe(false)
    const homeEvent = new KeyboardEvent('keydown', { key: 'Home', bubbles: true, cancelable: true })
    search.element.dispatchEvent(homeEvent)
    expect(homeEvent.defaultPrevented).toBe(false)

    await search.setValue('通过')
    await nextTick()
    expect(wrapper.emitted('search')?.at(-1)).toEqual(['通过'])
    expect(optionEls().map((el) => el.textContent?.trim())).toEqual(['已通过'])

    await search.setValue('zzz')
    await nextTick()
    expect(optionEls()).toHaveLength(0)
    expect(popperEl()!.textContent).toContain('无匹配')

    await search.setValue('草稿')
    await nextTick()
    await search.trigger('keydown', { key: 'Enter' })
    await flushUi()
    expect(wrapper.emitted('update:modelValue')?.[0]).toEqual(['draft'])
    expect(popperEl()).toBeNull()
  })

  it('multiple + filterable：点击选项后保持打开并重新聚焦搜索框', async () => {
    const wrapper = mount(BzSelect, {
      props: { options: OPTIONS, modelValue: [], multiple: true, filterable: true },
      attachTo: document.body,
    })
    await wrapper.find('.bz-select__trigger').trigger('click')
    await flushUi()
    const search = wrapper.find('.bz-select__search')
    expect(search.exists()).toBe(true)
    expect(wrapper.find('.bz-select__trigger').attributes('aria-activedescendant')).toBeUndefined()

    // With multiple+filterable, no option is initially active until navigation.
    await search.trigger('keydown', { key: 'ArrowDown' })
    await nextTick()
    expect(wrapper.find('.bz-select__trigger').attributes('aria-activedescendant')).toBe(optionEls()[0].id)
    await search.trigger('keydown', { key: 'Enter' })
    await flushUi()
    expect(wrapper.emitted('update:modelValue')?.[0]).toEqual([['draft']])
    expect(popperEl()).not.toBeNull()
    expect(document.activeElement).toBe(search.element)
  })

  it('loading：浮层显示加载状态，listbox aria-busy，选项不可选', async () => {
    const wrapper = mount(BzSelect, {
      props: { options: OPTIONS, modelValue: null, loading: true },
      attachTo: document.body,
    })
    const trigger = wrapper.find('.bz-select__trigger')
    await trigger.trigger('click')
    await nextTick()
    const listbox = popperEl()!.querySelector('[role="listbox"]')!
    expect(listbox.getAttribute('aria-busy')).toBe('true')
    expect(popperEl()!.querySelector('[role="status"]')!.textContent).toContain('加载中')
    expect(optionEls()[0].getAttribute('aria-disabled')).toBe('true')
    expect(trigger.attributes('aria-activedescendant')).toBeUndefined()
    optionEls()[0].dispatchEvent(new MouseEvent('click', { bubbles: true }))
    await nextTick()
    expect(wrapper.emitted('update:modelValue')).toBeUndefined()
  })

  it('disabled / readonly 阻止打开，ARIA 正确', async () => {
    const wrapper = mount(BzSelect, {
      props: { options: OPTIONS, modelValue: null, disabled: true },
      attachTo: document.body,
    })
    const trigger = wrapper.find('.bz-select__trigger')
    expect(trigger.attributes('aria-disabled')).toBe('true')
    expect(trigger.attributes('tabindex')).toBe('-1')
    await trigger.trigger('click')
    await trigger.trigger('keydown', { key: 'ArrowDown' })
    await nextTick()
    expect(wrapper.emitted('open')).toBeUndefined()
    expect(popperEl()).toBeNull()

    await wrapper.setProps({ disabled: false, readonly: true })
    await nextTick()
    expect(trigger.attributes('aria-readonly')).toBe('true')
    await trigger.trigger('click')
    await nextTick()
    expect(wrapper.emitted('open')).toBeUndefined()
    expect(popperEl()).toBeNull()
  })

  it('外部 mousedown 关闭；内部 popper mousedown 不关闭；focusin/focusout emit 事件', async () => {
    const wrapper = mount(BzSelect, {
      props: { options: OPTIONS, modelValue: null },
      attachTo: document.body,
    })
    const trigger = wrapper.find('.bz-select__trigger')
    await trigger.trigger('focusin')
    expect(wrapper.emitted('focus')).toHaveLength(1)

    await trigger.trigger('click')
    await nextTick()
    const popper = popperEl()!
    popper.dispatchEvent(new MouseEvent('mousedown', { bubbles: true }))
    await nextTick()
    expect(popperEl()).not.toBeNull()

    document.body.dispatchEvent(new MouseEvent('mousedown', { bubbles: true }))
    await nextTick()
    expect(popperEl()).toBeNull()
    expect(wrapper.emitted('close')).toHaveLength(1)

    await trigger.trigger('focusout', { relatedTarget: document.body })
    expect(wrapper.emitted('blur')).toHaveLength(1)
  })

  it('复制密度/主题外观属性到 Teleport 浮层，并使用 fixed 定位样式', async () => {
    const host = document.createElement('div')
    host.dataset.bzDensity = 'compact'
    host.dataset.bzTheme = 'light'
    document.body.appendChild(host)

    const wrapper = mount(BzSelect, {
      props: { options: OPTIONS, modelValue: null },
      attachTo: host,
    })
    await wrapper.find('.bz-select__trigger').trigger('click')
    await nextTick()
    const popper = popperEl()!
    expect(popper.dataset.bzDensity).toBe('compact')
    expect(popper.dataset.bzTheme).toBe('light')
    expect(popper.getAttribute('style')).toContain('position: fixed')
    expect(popper.getAttribute('style')).toContain('var(--bz-z-popover)')
  })

  it('在 BzFormItem 内关联 label/id/error ARIA 并触发 blur/change 校验', async () => {
    const model = reactive<Record<string, unknown>>({ status: null })
    const wrapper = mount(BzForm, {
      props: {
        model,
        rules: { status: [{ required: true, message: '请选择状态' }] },
      },
      slots: {
        default: () =>
          h(
            BzFormItem,
            { prop: 'status', label: '状态' },
            () =>
              h(BzSelect, {
                options: OPTIONS,
                modelValue: model.status as string | null,
                'onUpdate:modelValue': (v: string | null) => {
                  model.status = v
                },
              }),
          ),
      },
      attachTo: document.body,
    })

    const trigger = wrapper.find('.bz-select__trigger')
    const label = wrapper.find('label')
    expect(trigger.attributes('id')).toBe(label.attributes('for'))

    await wrapper.find('form').trigger('submit')
    await flushUi()
    const error = wrapper.find('.bz-form-item__error')
    expect(error.text()).toBe('请选择状态')
    expect(trigger.attributes('aria-invalid')).toBe('true')
    expect(trigger.attributes('aria-describedby')).toContain(error.attributes('id')!)

    // Opening and selecting clears the error via formItem.onChange.
    await trigger.trigger('click')
    await nextTick()
    optionEls()[0].dispatchEvent(new MouseEvent('click', { bubbles: true }))
    await flushUi()
    expect(model.status).toBe('draft')
    expect(wrapper.find('.bz-form-item__error').exists()).toBe(false)
  })
})
