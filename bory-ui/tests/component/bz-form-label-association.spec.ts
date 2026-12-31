/**
 * 名称关联（表单行 label → 控件可访问名称）行为门禁
 * -----------------------------------------------------
 * 与「禁用继承」「校验态继承」「文案关联」同一病根的**第四条维度**，2026-12-31 实测（树 `5736d219`）：
 *   在 `<BzFormItem label="客户名称">` 里逐个真实挂载 11 个控件，按 accname 规则取**真实交互面**
 *   （跳过 `aria-hidden="true"` / `tabindex="-1"` 的原生件）的可访问名称：
 *     通过 label[for] 拿到「客户名称」：BzInput / BzTextarea / BzInputNumber / BzCheckbox / BzRadio
 *     通过 aria-labelledby 拿到「客户名称」：BzCheckboxGroup / BzRadioGroup（早已做对）
 *     **拿不到（空名）**：BzSwitch / BzSelect / BzTreeSelect  —— 读屏只有「开关 / 组合框」
 *     **名不对**：ErpUpload —— 只有投放区文案「点击选择文件…」，听不到这是哪个字段
 *   病根：`<label for>` 只对 labelable 元素（input/select/textarea/button/meter/output/progress）
 *   产生名称，而 `button[role=switch]`、`div[role=combobox]`、上传投放区都不是；
 *   这三类必须显式 `aria-labelledby` 到 `labelId`。而 `labelId` 只在 label 真的渲染时才存在，
 *   故由 `BzFormItem` 下发 `hasLabel`，禁止指到不存在的 id。
 *
 * 判据：
 *   A. 有 label：真实交互面必须有可计算名称，且**逐字等于** label 文案（不接受空名、不接受只有控件文案）；
 *   B. 零悬空：`<label for>` 若为非空值，必须能在文档里解析到真实元素；
 *   C. 指向正确：`aria-labelledby` 里每个 id 都能解析，且其文本就是本次 label 文案（防指到别的字段）；
 *   D. 无 label 时不得输出 aria-labelledby（不得制造指向不存在元素的引用），且控件不被污染；
 *   E. 控件自身名称优先：`BzSwitch label` / `BzSelect ariaLabel` 存在时用自身的，不被 labelId 覆盖。
 */
import { describe, it, expect } from 'vitest'
import { mount } from '@vue/test-utils'
import { h, defineComponent, type Component } from 'vue'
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

const LABEL = '客户名称'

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

/**
 * labelable 元素里**能靠 `<label for>` 取名**的只有表单控件本身。
 * `button` 虽也是 labelable（点标签会转发激活），但 HTML-AAM 里它的名称来自内容而非 label，
 * 所以 `button[role=switch]` / `button[role=combobox]` 的取名只认 aria-labelledby / aria-label —— 故此处不含 BUTTON。
 */
const LABELABLE = new Set(['INPUT', 'SELECT', 'TEXTAREA', 'METER', 'OUTPUT', 'PROGRESS'])
const NAME_FROM_CONTENT = new Set(['button', 'link', 'checkbox', 'radio', 'option', 'menuitem', 'tab'])

/** 简化 accname：aria-labelledby > aria-label > label[for]（仅 labelable）> 内容（仅 name-from-content 角色） */
function accName(el: Element): { name: string; via: string } {
  const lb = (el.getAttribute('aria-labelledby') || '').trim()
  if (lb) {
    const texts = lb
      .split(/\s+/)
      .filter(Boolean)
      .map((id) => document.getElementById(id)?.textContent?.trim() || '')
    const joined = texts.filter(Boolean).join(' ').trim()
    if (joined) return { name: joined, via: 'aria-labelledby' }
    return { name: '', via: `aria-labelledby(悬空:${lb})` }
  }
  const la = (el.getAttribute('aria-label') || '').trim()
  if (la) return { name: la, via: 'aria-label' }
  const role = (el.getAttribute('role') || '').toLowerCase()
  if (LABELABLE.has(el.tagName) && el.id) {
    const lbl = document.querySelector(`label[for="${el.id}"]`)
    if (lbl?.textContent?.trim()) return { name: lbl.textContent.trim(), via: 'label[for]' }
  }
  const hostRole = role || el.tagName.toLowerCase()
  if (NAME_FROM_CONTENT.has(hostRole)) {
    const t = (el.textContent || '').trim()
    if (t) return { name: t, via: 'content' }
  }
  return { name: '', via: 'none' }
}

/**
 * 真实交互面：先按 aria-hidden / tabindex=-1 剔除隐藏件（如 ErpUpload 的 file input），
 * 再优先取原生控件或 role=combobox/switch/button/group/radiogroup 的承载元素。
 * 注意：role=button 必须在内 —— 否则 ErpUpload 会退化成那个 aria-hidden 的 file input。
 */
const SURFACE_ROLES = ['combobox', 'switch', 'button', 'listbox', 'group', 'radiogroup']
const SURFACE_TAGS = ['INPUT', 'TEXTAREA', 'SELECT', 'BUTTON']

function surfaceOf(root: Element): Element | null {
  const own = root.matches('input,textarea,select,button,[role]') ? [root] : []
  const all = [...own, ...Array.from(root.querySelectorAll('input,textarea,select,button,[role]'))]
  const usable = all.filter(
    (el) => el.getAttribute('aria-hidden') !== 'true' && el.getAttribute('tabindex') !== '-1',
  )
  const pool = usable.length > 0 ? usable : all
  const preferred = pool.filter(
    (el) =>
      SURFACE_TAGS.includes(el.tagName) ||
      SURFACE_ROLES.includes((el.getAttribute('role') || '').toLowerCase()),
  )
  return preferred[0] ?? pool[0] ?? null
}

async function mountCase(
  comp: Component,
  props: Record<string, unknown>,
  options: { label?: string | null; labelSlot?: string } = {},
) {
  const Host = defineComponent({
    name: 'BzFormLabelHost',
    render() {
      const itemProps: Record<string, unknown> = { prop: 'x' }
      if (options.label !== null) itemProps.label = options.label ?? LABEL
      return h(BzForm, { model: { x: '' } }, () =>
        h(
          BzFormItem,
          itemProps,
          options.labelSlot
            ? { default: () => h(comp, props as never), label: () => options.labelSlot }
            : () => h(comp, props as never),
        ),
      )
    },
  })
  const wrapper = mount(Host, { attachTo: document.body })
  await flushUi()
  const root = wrapper.findComponent(comp).element as Element
  const labelEl = wrapper.find('label.bz-form-item__label')
  const surface = surfaceOf(root)
  return {
    wrapper,
    root,
    surface,
    labelEl: labelEl.exists() ? (labelEl.element as HTMLElement) : null,
  }
}

describe('A. 有 label：真实交互面必须逐字拿到字段名', () => {
  for (const c of CASES) {
    it(`${c.name} 在 <BzFormItem label> 内名称 = 字段名`, async () => {
      initBzTestAppearance()
      const { wrapper, surface } = await mountCase(c.comp, c.props)
      expect(surface, `${c.name} 没找到可聚焦的交互面`).toBeTruthy()
      const got = accName(surface as Element)
      expect(
        got.name,
        `${c.name} 的可访问名称为空（来源=${got.via}）——读屏只报控件类型，听不到是哪个字段`,
      ).toBe(LABEL)
      wrapper.unmount()
    })
  }
})

describe('B. 零悬空：label[for] 非空必须解析到真实元素', () => {
  for (const c of CASES) {
    it(`${c.name} 的 label[for] 不悬空`, async () => {
      initBzTestAppearance()
      const { wrapper, labelEl } = await mountCase(c.comp, c.props)
      const forAttr = labelEl?.getAttribute('for') || ''
      if (forAttr) {
        expect(
          document.getElementById(forAttr),
          `${c.name} 的 label[for="${forAttr}"] 指向不存在的元素（点标签不会聚焦控件）`,
        ).toBeTruthy()
      }
      wrapper.unmount()
    })
  }
})

describe('C. 指向正确：aria-labelledby 的每个 id 都解析且文本就是本字段名', () => {
  for (const c of CASES) {
    it(`${c.name} 的 aria-labelledby 不指向别处`, async () => {
      initBzTestAppearance()
      const { wrapper, root } = await mountCase(c.comp, c.props)
      const holders = [root, ...Array.from(root.querySelectorAll('[aria-labelledby]'))].filter((el) =>
        (el.getAttribute('aria-labelledby') || '').trim().length > 0,
      )
      for (const holder of holders) {
        const ids = (holder.getAttribute('aria-labelledby') || '').split(/\s+/).filter(Boolean)
        for (const id of ids) {
          const target = document.getElementById(id)
          expect(target, `${c.name} 的 aria-labelledby 含悬空 id：${id}`).toBeTruthy()
        }
        const text = ids
          .map((id) => document.getElementById(id)?.textContent?.trim() || '')
          .filter(Boolean)
          .join(' ')
          .trim()
        if (text) {
          expect(text, `${c.name} 的 aria-labelledby 指向了不是本字段名的元素：${text}`).toBe(LABEL)
        }
      }
      wrapper.unmount()
    })
  }
})

describe('D. 无 label：不得制造指向不存在元素的引用', () => {
  for (const c of CASES) {
    it(`${c.name} 无 label 时不输出悬空 aria-labelledby`, async () => {
      initBzTestAppearance()
      const { wrapper, root } = await mountCase(c.comp, c.props, { label: null })
      const holders = [root, ...Array.from(root.querySelectorAll('[aria-labelledby]'))].filter((el) =>
        (el.getAttribute('aria-labelledby') || '').trim().length > 0,
      )
      for (const holder of holders) {
        const ids = (holder.getAttribute('aria-labelledby') || '').split(/\s+/).filter(Boolean)
        for (const id of ids) {
          expect(
            document.getElementById(id),
            `${c.name} 在无 label 的表单行里输出了悬空 aria-labelledby：${id}`,
          ).toBeTruthy()
        }
      }
      wrapper.unmount()
    })
  }
})

describe('E. 控件自身名称优先，不被 labelId 覆盖', () => {
  it('BzSwitch 传 label 时用自身文案', async () => {
    initBzTestAppearance()
    const { wrapper, surface } = await mountCase(BzSwitch, { modelValue: false, label: '启用' })
    expect(accName(surface as Element).name).toBe('启用')
    wrapper.unmount()
  })

  it('BzSelect 传 ariaLabel 时用自身文案', async () => {
    initBzTestAppearance()
    const { wrapper, surface } = await mountCase(BzSelect, {
      modelValue: null,
      options: [{ label: 'A', value: 'a' }],
      ariaLabel: '筛选字段',
    })
    expect(accName(surface as Element).name).toBe('筛选字段')
    wrapper.unmount()
  })

  it('label 插槽同样生效（hasLabel 覆盖插槽写法）', async () => {
    initBzTestAppearance()
    const { wrapper, surface } = await mountCase(BzSwitch, { modelValue: false }, { label: null, labelSlot: LABEL })
    expect(accName(surface as Element).name).toBe(LABEL)
    wrapper.unmount()
  })
})
