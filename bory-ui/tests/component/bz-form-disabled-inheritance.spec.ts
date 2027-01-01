/**
 * 禁用继承（<BzForm disabled> → <BzFormItem> → 控件）行为门禁
 * ---------------------------------------------------------------
 * 为什么需要这条门禁：`disabled` 有两条来源——
 *   1. 控件自身 prop `disabled`（各组件都有，且早已有测试）；
 *   2. 祖先 `<BzForm disabled>` / `<BzFormItem>` 通过 formItem 上下文下发（**只有部分组件消费**）。
 * 2026-12-31 实测（`7a923877` 树上真实挂载 8 个控件，均置于 `<BzForm disabled>` 内）：
 *   BzInput / BzCheckbox / BzRadio 已被禁用（native disabled=true、带 `--disabled` 类）；
 *   BzTextarea / BzInputNumber / BzSwitch / BzTreeSelect **完全未被禁用**，
 *   其中 BzSwitch 点击后仍然 emit `update:modelValue` + `change`——表单整体禁用时仍可改数据。
 * 既有测试只覆盖来源 1，因此这类「表单禁用了但控件还能点」的缺陷不会被任何门禁发现。
 *
 * 判据：
 *   A. 继承生效：`<BzForm disabled>` 内，控件必须呈现禁用态（native disabled 或 aria-disabled）；
 *   B. 交互归零（仅脚本兜底型组件）：同上场景执行「激活手势」必须零 emit；
 *      —— 原生 disabled 已拦住真实输入/点击的控件（BzInput / BzTextarea）不做此项，
 *         避免为「程序化 dispatch 合成事件」去改既有输入组件（那属顺手重构，不在本批次范围）；
 *   C. 反向对照：同结构但不加 `disabled` 时，同一手势必须 emit（防「永久禁用」式假绿）；
 *   D. 未禁用表单内不得误禁。
 */
import { describe, it, expect } from 'vitest'
import { mount } from '@vue/test-utils'
import { h, defineComponent, nextTick, type Component } from 'vue'
import BzForm from '../../src/components/Bz/BzForm/BzForm.vue'
import BzFormItem from '../../src/components/Bz/BzFormItem/BzFormItem.vue'
import BzInput from '../../src/components/Bz/BzInput/BzInput.vue'
import BzTextarea from '../../src/components/Bz/BzTextarea/BzTextarea.vue'
import BzInputNumber from '../../src/components/Bz/BzInputNumber/BzInputNumber.vue'
import BzSelect from '../../src/components/Bz/BzSelect/BzSelect.vue'
import BzSwitch from '../../src/components/Bz/BzSwitch/BzSwitch.vue'
import BzCheckbox from '../../src/components/Bz/BzCheckbox/BzCheckbox.vue'
import BzRadio from '../../src/components/Bz/BzRadio/BzRadio.vue'
import BzTreeSelect from '../../src/components/Bz/BzTreeSelect/BzTreeSelect.vue'
import { initBzTestAppearance, flushUi, setNativeChecked } from './bz-helpers.ts'

/**
 * 程序化派发点击（穿透原生 disabled 的抑制）。
 * 理由：jsdom 的 `el.click()` 对 disabled 元素会被原生语义吞掉——只证"原生 disabled 生效"，
 * 证不到组件内是否有脚本兜底；而 BzButton 已确立"原生 + 脚本双保险"标准，
 * `dispatchEvent` 正是脚本兜底要拦的那条路（事件冒泡 / 程序化触发）。
 */
function fireClick(el: Element): void {
  el.dispatchEvent(new MouseEvent('click', { bubbles: true, cancelable: true }))
}

interface Case {
  name: string
  comp: Component
  props: Record<string, unknown>
  /** 是否在脚本里对 disabled 做兜底（决定 B 判据是否适用） */
  scriptGuard: boolean
  /** 返回用于判定「是否呈现禁用态」的元素 */
  control: (root: Element) => Element | null
  /** 该控件的激活手势（模拟用户真实操作，不是直接调用内部函数） */
  activate: () => Promise<void>
}

const CASES: Case[] = [
  {
    name: 'BzInput',
    comp: BzInput,
    props: { modelValue: '' },
    scriptGuard: false,
    control: (r) => r.querySelector('input.bz-input__field'),
    activate: async () => {
      const el = document.body.querySelector('input.bz-input__field') as HTMLInputElement
      el.value = 'abc'
      el.dispatchEvent(new Event('input', { bubbles: true }))
      await nextTick()
    },
  },
  {
    name: 'BzTextarea',
    comp: BzTextarea,
    props: { modelValue: '' },
    scriptGuard: false,
    control: (r) => r.querySelector('textarea'),
    activate: async () => {
      const el = document.body.querySelector('textarea') as HTMLTextAreaElement
      el.value = 'abc'
      el.dispatchEvent(new Event('input', { bubbles: true }))
      await nextTick()
    },
  },
  {
    name: 'BzInputNumber',
    comp: BzInputNumber,
    props: { modelValue: 1 },
    scriptGuard: true,
    control: (r) => r.querySelector('input'),
    activate: async () => {
      fireClick(document.body.querySelectorAll('.bz-input-number__step')[1])
      await nextTick()
    },
  },
  {
    name: 'BzSwitch',
    comp: BzSwitch,
    props: { modelValue: false },
    scriptGuard: true,
    control: (r) => r.querySelector('button.bz-switch'),
    activate: async () => {
      fireClick(document.body.querySelector('button.bz-switch')!)
      await nextTick()
    },
  },
  {
    name: 'BzCheckbox',
    comp: BzCheckbox,
    props: { modelValue: false },
    scriptGuard: true,
    control: (r) => r.querySelector('input[type="checkbox"]'),
    activate: async () => {
      setNativeChecked(document.body.querySelector('input[type="checkbox"]') as HTMLInputElement, true)
      await nextTick()
    },
  },
  {
    name: 'BzRadio',
    comp: BzRadio,
    props: { modelValue: 'b', value: 'a' },
    scriptGuard: true,
    control: (r) => r.querySelector('input[type="radio"]'),
    activate: async () => {
      setNativeChecked(document.body.querySelector('input[type="radio"]') as HTMLInputElement, true)
      await nextTick()
    },
  },
  {
    name: 'BzSelect',
    comp: BzSelect,
    props: { modelValue: null, options: [{ label: 'A', value: 'a' }] },
    scriptGuard: true,
    control: (r) => r.querySelector('.bz-select__trigger'),
    activate: async () => {
      fireClick(document.body.querySelector('.bz-select__trigger')!)
      await flushUi()
      // 面板 Teleport 到 body
      const option = document.body.querySelector('.bz-select__option')
      if (option) fireClick(option)
      await flushUi()
    },
  },
  {
    name: 'BzTreeSelect',
    comp: BzTreeSelect,
    props: { modelValue: null, data: [{ value: 'a', label: 'A' }] },
    scriptGuard: true,
    control: (r) => r.querySelector('.bz-tree-select__trigger'),
    activate: async () => {
      fireClick(document.body.querySelector('.bz-tree-select__trigger')!)
      await flushUi()
      // 面板 Teleport 到 body。批准动作③ 后面板是 BzTree，行元素为 `.bz-tree__node`
      //（旧 `__item` 类随重构删除）；数据 `[{ value:'a' }]` 无子级即叶子，点击必须入值。
      const item = document.body.querySelector('.bz-tree__node')
      if (item) fireClick(item)
      await flushUi()
    },
  },
]

function mountInForm(comp: Component, props: Record<string, unknown>, formDisabled: boolean) {
  const Host = defineComponent({
    name: 'BzFormDisabledHost',
    render() {
      return h(BzForm, { model: {}, disabled: formDisabled }, () =>
        h(BzFormItem, { prop: 'x', label: 'X' }, () => h(comp, props as never)),
      )
    },
  })
  const wrapper = mount(Host, { attachTo: document.body })
  return { wrapper, root: wrapper.element }
}

function emittedKeys(wrapper: ReturnType<typeof mount>, comp: Component): string[] {
  const child = wrapper.findComponent(comp)
  return child.exists() ? Object.keys(child.emitted()) : []
}

function isDisabledLooking(el: Element): boolean {
  if (el instanceof HTMLButtonElement || el instanceof HTMLInputElement || el instanceof HTMLTextAreaElement) {
    if (el.disabled) return true
  }
  if (el.getAttribute('aria-disabled') === 'true') return true
  return /--disabled/.test(el.className) || /--disabled/.test(el.parentElement?.className ?? '')
}

describe('A. <BzForm disabled> 内控件必须呈现禁用态', () => {
  for (const c of CASES) {
    it(`${c.name} 呈现禁用态`, async () => {
      initBzTestAppearance()
      const { wrapper, root } = mountInForm(c.comp, c.props, true)
      await flushUi()
      const el = c.control(root)
      expect(el, `${c.name} 未找到可判定控件元素`).not.toBeNull()
      expect(isDisabledLooking(el!), `${c.name} 在 <BzForm disabled> 内未呈现禁用态`).toBe(true)
      wrapper.unmount()
    })
  }
})

describe('B. <BzForm disabled> 内激活手势必须零 emit（脚本兜底型组件）', () => {
  for (const c of CASES.filter((item) => item.scriptGuard)) {
    it(`${c.name} 禁用时零 emit`, async () => {
      initBzTestAppearance()
      const { wrapper } = mountInForm(c.comp, c.props, true)
      await flushUi()
      await c.activate()
      await flushUi()
      expect(emittedKeys(wrapper, c.comp), `${c.name} 在禁用表单内仍 emit`).toEqual([])
      wrapper.unmount()
    })
  }
})

describe('C. 反向对照：未禁用时必须 emit（防永久禁用式假绿）', () => {
  for (const c of CASES) {
    it(`${c.name} 未禁用时有 emit`, async () => {
      initBzTestAppearance()
      const { wrapper } = mountInForm(c.comp, c.props, false)
      await flushUi()
      await c.activate()
      await flushUi()
      expect(emittedKeys(wrapper, c.comp).length, `${c.name} 未禁用时手势没产生任何 emit（手势本身失效）`).toBeGreaterThan(0)
      wrapper.unmount()
    })
  }
})

describe('D. 未禁用表单内不得误禁', () => {
  for (const c of CASES) {
    it(`${c.name} 未禁用时不呈现禁用态`, async () => {
      initBzTestAppearance()
      const { wrapper, root } = mountInForm(c.comp, c.props, false)
      await flushUi()
      const el = c.control(root)!
      expect(isDisabledLooking(el), `${c.name} 在未禁用表单内被误禁`).toBe(false)
      wrapper.unmount()
    })
  }
})
