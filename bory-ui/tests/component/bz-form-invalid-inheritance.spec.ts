/**
 * 校验态继承（<BzForm> 校验失败 → <BzFormItem> → 控件 invalid 态）行为门禁
 * ---------------------------------------------------------------
 * 与「禁用继承」同一类病根的第二条维度：`invalid` 也有两个来源——
 *   1. 控件自身 prop `invalid`；
 *   2. `formItem.invalid`（`<BzForm>` 校验失败 / 手动 error 后由 FormItem 下发）。
 * 2026-12-31 实测（`27e42dd0` 树上真实校验一次）：
 *   BzInput 校验失败后 `aria-invalid="true"`；
 *   BzTextarea / BzInputNumber 校验失败后 `aria-invalid=null` —— 表单标红了，控件本身没标红、也没告诉辅助技术。
 *
 * 判据：
 *   A. 校验失败：控件上必须出现 invalid 标记（`aria-invalid="true"` 或 `--invalid` 类）；
 *   B. 反向对照：校验通过时不得出现 invalid 标记（防"永久标红"式假绿）。
 */
import { describe, it, expect } from 'vitest'
import { mount } from '@vue/test-utils'
import { h, defineComponent, ref, type Component } from 'vue'
import BzForm from '../../src/components/Bz/BzForm/BzForm.vue'
import BzFormItem from '../../src/components/Bz/BzFormItem/BzFormItem.vue'
import BzInput from '../../src/components/Bz/BzInput/BzInput.vue'
import BzTextarea from '../../src/components/Bz/BzTextarea/BzTextarea.vue'
import BzInputNumber from '../../src/components/Bz/BzInputNumber/BzInputNumber.vue'
import BzSelect from '../../src/components/Bz/BzSelect/BzSelect.vue'
import BzCheckbox from '../../src/components/Bz/BzCheckbox/BzCheckbox.vue'
import BzCheckboxGroup from '../../src/components/Bz/BzCheckboxGroup/BzCheckboxGroup.vue'
import BzRadio from '../../src/components/Bz/BzRadio/BzRadio.vue'
import BzRadioGroup from '../../src/components/Bz/BzRadioGroup/BzRadioGroup.vue'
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
  { name: 'BzSelect', comp: BzSelect, props: { modelValue: null, options: [{ label: 'A', value: 'a' }] } },
  { name: 'BzCheckbox', comp: BzCheckbox, props: { modelValue: false } },
  {
    name: 'BzCheckboxGroup',
    comp: BzCheckboxGroup,
    props: { modelValue: [], options: [{ label: 'A', value: 'a' }] },
  },
  { name: 'BzRadio', comp: BzRadio, props: { modelValue: '', value: 'a' } },
  { name: 'BzRadioGroup', comp: BzRadioGroup, props: { modelValue: '', options: [{ label: 'A', value: 'a' }] } },
]

/**
 * 控件自身子树内的 invalid 痕迹数量（aria-invalid=true 或 --invalid 类）。
 * 只扫**组件根及其子树**：`<BzFormItem>` 的包装层本身会带 `--invalid`，
 * 若按整个 Host 树统计，控件不继承时也会因为包装层而"看起来有标记"——那是假绿。
 */
function invalidMarks(componentRoot: Element): number {
  const all = [componentRoot, ...Array.from(componentRoot.querySelectorAll('*'))] as Element[]
  const byAria = all.filter((el) => el.getAttribute('aria-invalid') === 'true').length
  const byClass = all.filter((el) => /--invalid/.test(el.className)).length
  return byAria + byClass
}

async function mountAndValidate(comp: Component, props: Record<string, unknown>, shouldFail: boolean) {
  const formRef = ref<{ validate: () => Promise<boolean> } | null>(null)
  const Host = defineComponent({
    name: 'BzFormInvalidHost',
    render() {
      return h(
        BzForm,
        {
          ref: formRef,
          model: { x: shouldFail ? '' : 'ok' },
          rules: { x: [{ required: true, message: '必填' }] },
        },
        () => h(BzFormItem, { prop: 'x', label: 'X' }, () => h(comp, props as never)),
      )
    },
  })
  const wrapper = mount(Host, { attachTo: document.body })
  await flushUi()
  const valid = await (formRef.value as { validate: () => Promise<boolean> }).validate()
  await flushUi()
  const child = wrapper.findComponent(comp)
  expect(child.exists(), `${comp} 未挂载`).toBe(true)
  return { wrapper, valid, root: child.element }
}

describe('A. 校验失败时控件必须呈现 invalid 态', () => {
  for (const c of CASES) {
    it(`${c.name} 校验失败呈现 invalid`, async () => {
      initBzTestAppearance()
      const { wrapper, valid, root } = await mountAndValidate(c.comp, c.props, true)
      expect(valid, '前置条件：本次校验应当失败').toBe(false)
      expect(
        invalidMarks(root),
        `${c.name} 校验失败后控件上没有任何 invalid 标记（aria-invalid / --invalid 类）`,
      ).toBeGreaterThan(0)
      wrapper.unmount()
    })
  }
})

describe('B. 反向对照：校验通过时不得标红', () => {
  for (const c of CASES) {
    it(`${c.name} 校验通过不标红`, async () => {
      initBzTestAppearance()
      const { wrapper, valid, root } = await mountAndValidate(c.comp, c.props, false)
      expect(valid, '前置条件：本次校验应当通过').toBe(true)
      expect(invalidMarks(root), `${c.name} 校验通过却仍带 invalid 标记`).toBe(0)
      wrapper.unmount()
    })
  }
})
