/**
 * 文案关联（formItem.describedBy → 控件 aria-describedby）行为门禁
 * ---------------------------------------------------------------
 * 与「禁用继承」「校验态继承」同一类病根的第三条维度，2026-12-31 实测（树 `7f421cb7`）：
 *   在 `<BzFormItem hint="…">` 里逐个真实挂载 9 个输入件，读控件子树上的 aria-describedby：
 *     BzInput / BzSelect / BzCheckbox / BzRadio → 拿到 `…-hint`；
 *     BzTextarea / BzInputNumber / BzSwitch / BzTreeSelect / ErpUpload → **null**。
 *   这 5 个当时已经会因校验失败亮 `aria-invalid=true`，但读屏读不到「错在哪 / 有什么要求」。
 *
 * 判据：
 *   A. hint 关联：hint 存在时，控件上必须有 aria-describedby 指向该 hint 元素，且元素文本就是 hint；
 *   B. 错误关联：校验失败后，必须指向 role=alert 的错误元素，文本就是校验消息；
 *   C. 零悬空：describedby 里出现的每个 id 必须能在文档里解析到，且落在同一个 FormItem 内
 *      （防「指向别的字段的 id」这种看起来有值、实际读错文案的假绿）；
 *   D. 反向对照：无 hint 且无错误时不得输出 aria-describedby；控件不在 FormItem 内时也不得输出。
 */
import { describe, it, expect } from 'vitest'
import { mount } from '@vue/test-utils'
import { h, defineComponent, ref, type Component } from 'vue'
import BzForm from '../../src/components/Bz/BzForm/BzForm.vue'
import BzFormItem from '../../src/components/Bz/BzFormItem/BzFormItem.vue'
import BzInput from '../../src/components/Bz/BzInput/BzInput.vue'
import BzTextarea from '../../src/components/Bz/BzTextarea/BzTextarea.vue'
import BzInputNumber from '../../src/components/Bz/BzInputNumber/BzInputNumber.vue'
import BzSwitch from '../../src/components/Bz/BzSwitch/BzSwitch.vue'
import BzSelect from '../../src/components/Bz/BzSelect/BzSelect.vue'
import BzTreeSelect from '../../src/components/Bz/BzTreeSelect/BzTreeSelect.vue'
import BzCheckbox from '../../src/components/Bz/BzCheckbox/BzCheckbox.vue'
import BzCheckboxGroup from '../../src/components/Bz/BzCheckboxGroup/BzCheckboxGroup.vue'
import BzRadio from '../../src/components/Bz/BzRadio/BzRadio.vue'
import BzRadioGroup from '../../src/components/Bz/BzRadioGroup/BzRadioGroup.vue'
import ErpUpload from '../../src/components/BzErp/ErpUpload/ErpUpload.vue'
import { initBzTestAppearance, flushUi } from './bz-helpers.ts'

interface Case {
  name: string
  comp: Component
  props: Record<string, unknown>
}

const CASES: Case[] = [
  { name: 'BzInput', comp: BzInput, props: { modelValue: '' } },
  { name: 'BzTextarea', comp: BzTextarea, props: { modelValue: '' } },
  { name: 'BzInputNumber', comp: BzInputNumber, props: { modelValue: null } },
  { name: 'BzSwitch', comp: BzSwitch, props: { modelValue: false } },
  { name: 'BzSelect', comp: BzSelect, props: { modelValue: null, options: [{ label: 'A', value: 'a' }] } },
  {
    name: 'BzTreeSelect',
    comp: BzTreeSelect,
    props: { modelValue: null, data: [{ key: '1', label: '根节点' }] },
  },
  { name: 'BzCheckbox', comp: BzCheckbox, props: { modelValue: false } },
  {
    name: 'BzCheckboxGroup',
    comp: BzCheckboxGroup,
    props: { modelValue: [], options: [{ label: 'A', value: 'a' }] },
  },
  { name: 'BzRadio', comp: BzRadio, props: { modelValue: '', value: 'a' } },
  {
    name: 'BzRadioGroup',
    comp: BzRadioGroup,
    props: { modelValue: '', options: [{ label: 'A', value: 'a' }] },
  },
  { name: 'ErpUpload', comp: ErpUpload, props: {} },
]

/** 采集组件自身子树里所有「带 aria-describedby」的节点，返回其 id 列表与宿主标签 */
function describedNodes(componentRoot: Element): Array<{ ids: string[]; tag: string }> {
  const all = [componentRoot, ...Array.from(componentRoot.querySelectorAll('*'))] as Element[]
  return all
    .filter((el) => (el.getAttribute('aria-describedby') || '').length > 0)
    .map((el) => ({
      ids: (el.getAttribute('aria-describedby') || '').split(' ').filter(Boolean),
      tag: el.tagName.toLowerCase(),
    }))
}

const HINT = '这里是一句字段提示'

async function mountInItem(
  comp: Component,
  props: Record<string, unknown>,
  options: { hint?: string; shouldFail?: boolean } = {},
) {
  const formRef = ref<{ validate: () => Promise<boolean> } | null>(null)
  const Host = defineComponent({
    name: 'BzFormAriaHost',
    render() {
      return h(
        BzForm,
        {
          ref: formRef,
          model: { x: options.shouldFail ? '' : 'ok' },
          rules: { x: [{ required: true, message: '必填项' }] },
        },
        () =>
          h(
            BzFormItem,
            { prop: 'x', label: 'X', hint: options.hint },
            () => h(comp, props as never),
          ),
      )
    },
  })
  const wrapper = mount(Host, { attachTo: document.body })
  await flushUi()
  const child = wrapper.findComponent(comp)
  expect(child.exists(), `${comp} 未挂载`).toBe(true)
  const itemEl = wrapper.findComponent(BzFormItem).element as Element
  return { wrapper, formRef, itemEl, root: child.element as Element }
}

describe('A. hint 关联：控件必须指到 hint 文案', () => {
  for (const c of CASES) {
    it(`${c.name} 校验前即可读出 hint`, async () => {
      initBzTestAppearance()
      const { wrapper, root } = await mountInItem(c.comp, c.props, { hint: HINT })
      const nodes = describedNodes(root)
      expect(nodes.length, `${c.name} 的交互元素上没有 aria-describedby（读屏读不到字段提示）`).toBeGreaterThan(0)
      const ids = nodes.flatMap((n) => n.ids)
      const target = document.getElementById(ids[0])
      expect(target, `${c.name} 的 aria-describedby 指向不存在的 id：${ids[0]}`).toBeTruthy()
      expect(target!.textContent?.trim()).toBe(HINT)
      wrapper.unmount()
    })
  }
})

describe('B. 错误关联：校验失败后必须指到 role=alert 的错误文案', () => {
  for (const c of CASES) {
    it(`${c.name} 校验失败后指向错误元素`, async () => {
      initBzTestAppearance()
      const { wrapper, formRef, root } = await mountInItem(c.comp, c.props, { shouldFail: true })
      const valid = await (formRef.value as { validate: () => Promise<boolean> }).validate()
      await flushUi()
      expect(valid, '前置条件：本次校验应当失败').toBe(false)
      const nodes = describedNodes(root)
      expect(nodes.length, `${c.name} 校验失败后没有任何 aria-describedby`).toBeGreaterThan(0)
      const ids = nodes.flatMap((n) => n.ids)
      const alerts = ids
        .map((id) => document.getElementById(id))
        .filter((el): el is HTMLElement => !!el && el.getAttribute('role') === 'alert')
      expect(alerts.length, `${c.name} 的 aria-describedby 没有指向 role=alert 的错误元素`).toBeGreaterThan(0)
      expect(alerts[0].textContent?.trim()).toBe('必填项')
      wrapper.unmount()
    })
  }
})

describe('C. 零悬空：每个 id 必须可解析且落在同一 FormItem 内', () => {
  for (const c of CASES) {
    it(`${c.name} 引用的 id 全部可解析`, async () => {
      initBzTestAppearance()
      const { wrapper, formRef, itemEl, root } = await mountInItem(c.comp, c.props, {
        hint: HINT,
        shouldFail: true,
      })
      await (formRef.value as { validate: () => Promise<boolean> }).validate()
      await flushUi()
      const ids = describedNodes(root).flatMap((n) => n.ids)
      expect(ids.length, `${c.name} 没有任何 describedby id`).toBeGreaterThan(0)
      for (const id of ids) {
        const el = document.getElementById(id)
        expect(el, `${c.name} 引用了不存在的 id：${id}`).toBeTruthy()
        expect(
          itemEl.contains(el),
          `${c.name} 引用的 ${id} 不在自己的 FormItem 内（会读到别的字段的文案）`,
        ).toBe(true)
      }
      wrapper.unmount()
    })
  }
})

describe('D. 反向对照：无文案 / 不在 FormItem 内不得输出 describedby', () => {
  for (const c of CASES) {
    it(`${c.name} 无 hint 无错误时不输出`, async () => {
      initBzTestAppearance()
      const { wrapper, root } = await mountInItem(c.comp, c.props)
      expect(describedNodes(root).length, `${c.name} 没有文案时仍输出了 aria-describedby`).toBe(0)
      wrapper.unmount()
    })

    it(`${c.name} 脱离 FormItem 时不输出`, async () => {
      initBzTestAppearance()
      const wrapper = mount(c.comp as never, { props: c.props as never, attachTo: document.body })
      await flushUi()
      expect(describedNodes(wrapper.element as Element).length, `${c.name} 不在表单里却带 describedby`).toBe(0)
      wrapper.unmount()
    })
  }
})
