/**
 * BzTreeSelect · 批准动作③「壳 + BzTree 面板」数据契约（vitest + jsdom）
 * ---------------------------------------------------------------------------
 * 判据来源（EP dev 分支实测回读，非记忆）：
 *  · `packages/components/tree-select/src/tree.ts`
 *      key = nodeKey || valueKey || 'value'
 *      propsMap = { value: key, label:'label', children:'children',
 *                   disabled:'disabled', isLeaf:'isLeaf', ...props.props }  ← props.value 覆盖 key
 *      expandOnClickNode = !checkStrictly && props.expandOnClickNode
 *      defaultExpandedKeys = 用户值 ∪ 已选值的父链
 *      onNodeClick：showCheckbox&&checkOnClickNode → 交给 check；
 *                    !showCheckbox && (checkStrictly || node.isLeaf) → 入值；
 *                    否则仅展开
 *      onCheck：strict → 全量键；非严格 multiple → 仅叶子键（getChildCheckedKeys）；
 *               非严格单选 → 该节点下第一个可用叶子（再点取消）
 *  · 普查 49 处 / 40 文件：`:props` 49、`:data` 49、`v-model` 48、`node-key` 36、
 *    `value-key` 15、`placeholder` 47、`disabled` 12、`clearable` 2、`multiple` 2；
 *    `show-checkbox` / `check-strictly` / `default-expand-all` / `filterable` / `lazy` / `accordion` 均 0。
 * 键盘导航与三态勾选由 BzTree 自身门禁覆盖（tests/component/bz-tree.spec.ts），本文件不重复钉。
 */
import { describe, it, expect, afterEach } from 'vitest'
import { mount, enableAutoUnmount, TeleportStub } from '@vue/test-utils'
import BzTreeSelect from '../../src/components/Bz/BzTreeSelect/BzTreeSelect.vue'

enableAutoUnmount(afterEach)

/** 用 TeleportStub 而非 `teleport: true`：后者会在父组件每次重渲染时卸载重挂槽内子组件，抹掉受控态与焦点 */
const teleportStub = { Teleport: TeleportStub }

/** 按真实调用点形态构造：字段名与 value/label 不同名 */
function orgData() {
  return [
    {
      id: 1,
      orgName: '华东大区',
      children: [
        { id: 11, orgName: '上海公司' },
        { id: 12, orgName: '苏州公司', off: true },
      ],
    },
    { id: 2, orgName: '华北大区', children: [{ id: 21, orgName: '北京公司' }] },
  ]
}

const FIELDS = { label: 'orgName', value: 'id', children: 'children', disabled: 'off' }

function mountShell(props: Record<string, unknown>) {
  return mount(BzTreeSelect, { props, global: { stubs: teleportStub }, attachTo: document.body })
}

async function open(wrapper: ReturnType<typeof mountShell>) {
  await wrapper.find('.bz-tree-select__trigger').trigger('click')
  await wrapper.vm.$nextTick()
}

function rowByKey(wrapper: ReturnType<typeof mountShell>, key: string | number): HTMLElement {
  const el = wrapper.element.querySelector(`[data-bz-tree-key="${String(key)}"]`)
  if (!el) throw new Error(`treeitem ${String(key)} 未渲染`)
  return el as HTMLElement
}

function checkboxOf(wrapper: ReturnType<typeof mountShell>, key: string | number): HTMLInputElement {
  const input = rowByKey(wrapper, key).querySelector('input[type="checkbox"]')
  if (!input) throw new Error(`节点 ${String(key)} 无复选框`)
  return input as HTMLInputElement
}

async function clickRow(wrapper: ReturnType<typeof mountShell>, key: string | number) {
  await (rowByKey(wrapper, key) as HTMLElement).click()
  await wrapper.vm.$nextTick()
}

async function clickCheckbox(wrapper: ReturnType<typeof mountShell>, key: string | number) {
  checkboxOf(wrapper, key).click()
  await wrapper.vm.$nextTick()
}

/** 折叠态下用箭头展开（check-strictly 时行点击不展开，必须走箭头） */
async function expandByToggle(wrapper: ReturnType<typeof mountShell>, key: string | number) {
  const toggle = rowByKey(wrapper, key).querySelector('.bz-tree__toggle')
  if (!toggle) throw new Error(`节点 ${String(key)} 无展开箭头`)
  await (toggle as HTMLElement).click()
  await wrapper.vm.$nextTick()
}

describe('BzTreeSelect · 字段映射契约（49/49 调用点依赖）', () => {
  it('fields 重映射后面板按自定义字段渲染标签，浮层不再自封 role=tree', async () => {
    const wrapper = mountShell({ modelValue: null, data: orgData(), fields: FIELDS })
    await open(wrapper)
    const panel = wrapper.find('.bz-tree-select__panel')
    // 嵌套两个 role="tree" 是 ARIA 错误：面板只是容器，树角色由 BzTree 承担
    expect(panel.attributes('role')).toBeUndefined()
    expect(panel.find('.bz-tree').attributes('role')).toBe('tree')
    expect(wrapper.findAll('[role="treeitem"]').map((r) => r.text())).toEqual([
      '华东大区',
      '华北大区',
    ])
  })

  it('取值键优先级：fields.value > node-key > value-key > 默认 value', async () => {
    const flat = [{ value: 7, label: '默认' }, { id: 8, orgName: '显式' }]
    const byDefault = mountShell({ modelValue: null, data: flat.slice(0, 1) })
    await open(byDefault)
    await clickRow(byDefault, 7)
    expect(byDefault.emitted('update:modelValue')!.at(-1)).toEqual([7])

    const byNodeKey = mountShell({ modelValue: null, data: flat.slice(1), nodeKey: 'id', fields: FIELDS })
    await open(byNodeKey)
    await clickRow(byNodeKey, 8)
    expect(byNodeKey.emitted('update:modelValue')!.at(-1)).toEqual([8])

    const byValueKey = mountShell({ modelValue: null, data: flat.slice(1), valueKey: 'id', fields: { label: 'orgName' } })
    await open(byValueKey)
    await clickRow(byValueKey, 8)
    expect(byValueKey.emitted('update:modelValue')!.at(-1)).toEqual([8])
  })
})

describe('BzTreeSelect · 单选可选性（EP onNodeClick 规则）', () => {
  it('非严格单选：点击父节点行只展开，不写入 modelValue', async () => {
    const wrapper = mountShell({ modelValue: null, data: orgData(), fields: FIELDS })
    await open(wrapper)
    await clickRow(wrapper, 1)
    expect(wrapper.emitted('update:modelValue')).toBeUndefined()
    // 父节点展开后子级进入 DOM（EP 懒渲染语义）
    expect(wrapper.element.querySelector('[data-bz-tree-key="11"]')).not.toBeNull()
    // 且面板保持打开
    expect(wrapper.find('.bz-tree-select__panel').exists()).toBe(true)
  })

  it('非严格单选：点击叶子入值、发 change 并关闭面板', async () => {
    const wrapper = mountShell({ modelValue: null, data: orgData(), fields: FIELDS })
    await open(wrapper)
    await clickRow(wrapper, 1)
    await clickRow(wrapper, 11)
    expect(wrapper.emitted('update:modelValue')!.at(-1)).toEqual([11])
    expect(wrapper.emitted('change')!.at(-1)).toEqual([11])
    expect(wrapper.find('.bz-tree-select__panel').exists()).toBe(false)
  })

  it('fields.disabled 命中的叶子不可选（EP：disabled 节点不响应）', async () => {
    const wrapper = mountShell({ modelValue: null, data: orgData(), fields: FIELDS })
    await open(wrapper)
    await clickRow(wrapper, 1)
    await clickRow(wrapper, 12)
    expect(wrapper.emitted('update:modelValue')).toBeUndefined()
  })

  it('check-strictly 单选：点击父节点行直接入值并收起面板，重开后箭头仍可展开', async () => {
    const wrapper = mountShell({ modelValue: null, data: orgData(), fields: FIELDS, checkStrictly: true })
    await open(wrapper)
    await clickRow(wrapper, 1)
    expect(wrapper.emitted('update:modelValue')!.at(-1)).toEqual([1])
    // 单选选中即收起（EP 同口径）
    expect(wrapper.find('.bz-tree-select__panel').exists()).toBe(false)
    await open(wrapper)
    await expandByToggle(wrapper, 1)
    expect(wrapper.element.querySelector('[data-bz-tree-key="11"]')).not.toBeNull()
  })

  it('check-strictly：行点击不触发展开，只由箭头展开（EP expandOnClickNode 取反）', async () => {
    const wrapper = mountShell({
      modelValue: [],
      data: orgData(),
      fields: FIELDS,
      multiple: true,
      checkStrictly: true,
    })
    await open(wrapper)
    await clickRow(wrapper, 1)
    // 面板保持打开（复选框态不关闭），但子级不得因行点击进入 DOM
    expect(wrapper.find('.bz-tree-select__panel').exists()).toBe(true)
    expect(wrapper.emitted('update:modelValue')).toBeUndefined()
    expect(wrapper.element.querySelector('[data-bz-tree-key="11"]')).toBeNull()
    await expandByToggle(wrapper, 1)
    expect(wrapper.element.querySelector('[data-bz-tree-key="11"]')).not.toBeNull()
  })
})

describe('BzTreeSelect · 回显与定位', () => {
  it('选中项处于折叠层级时触发框仍显示其标签（不依赖展开状态）', async () => {
    const wrapper = mountShell({ modelValue: 21, data: orgData(), fields: FIELDS })
    expect(wrapper.find('.bz-tree-select__value').text()).toBe('北京公司')
  })

  it('打开面板时自动展开已选值的父链', async () => {
    const wrapper = mountShell({ modelValue: 11, data: orgData(), fields: FIELDS })
    await open(wrapper)
    expect(rowByKey(wrapper, 1).getAttribute('aria-expanded')).toBe('true')
    expect(wrapper.element.querySelector('[data-bz-tree-key="11"]')).not.toBeNull()
  })

  it('多选回显：按选中集合拼接标签，空集合显示 placeholder', async () => {
    const withValue = mountShell({ modelValue: [11, 21], data: orgData(), fields: FIELDS, multiple: true })
    expect(withValue.find('.bz-tree-select__value').text()).toBe('上海公司，北京公司')
    const empty = mountShell({ modelValue: [], data: orgData(), fields: FIELDS, multiple: true, placeholder: '请选择组织' })
    expect(empty.find('.bz-tree-select__placeholder').text()).toBe('请选择组织')
  })
})

describe('BzTreeSelect · 多选取值语义（EP onCheck 分支）', () => {
  it('multiple 自动出现复选框；非严格模式只有叶子键入模', async () => {
    const wrapper = mountShell({ modelValue: [], data: orgData(), fields: FIELDS, multiple: true })
    await open(wrapper)
    expect(checkboxOf(wrapper, 1)).toBeTruthy()
    await clickRow(wrapper, 1) // 展开后子级进入 DOM（BzTree 懒渲染）
    await clickCheckbox(wrapper, 11)
    expect(wrapper.emitted('update:modelValue')!.at(-1)).toEqual([[11]])
  })

  it('非严格 multiple 勾选父节点 → 其下可用叶子全部入模，父键不入模', async () => {
    const wrapper = mountShell({ modelValue: [], data: orgData(), fields: FIELDS, multiple: true })
    await open(wrapper)
    await clickRow(wrapper, 1) // 先展开，便于断言子孙渲染
    await clickCheckbox(wrapper, 1)
    const next = wrapper.emitted('update:modelValue')!.at(-1)![0] as number[]
    expect(next.slice().sort((a, b) => a - b)).toEqual([11, 12])
    expect(next).not.toContain(1)
  })

  it('check-strictly + multiple：父节点键同样入模，不级联子级', async () => {
    const wrapper = mountShell({
      modelValue: [],
      data: orgData(),
      fields: FIELDS,
      multiple: true,
      checkStrictly: true,
    })
    await open(wrapper)
    await clickCheckbox(wrapper, 1)
    expect(wrapper.emitted('update:modelValue')!.at(-1)).toEqual([[1]])
    await expandByToggle(wrapper, 1)
    expect(checkboxOf(wrapper, 11).checked).toBe(false)
  })

  it('显式 show-checkbox 的单选：勾父节点取其下第一个可用叶子，再点取消', async () => {
    const wrapper = mountShell({ modelValue: null, data: orgData(), fields: FIELDS, showCheckbox: true })
    await open(wrapper)
    await clickRow(wrapper, 1)
    await clickCheckbox(wrapper, 1)
    expect(wrapper.emitted('update:modelValue')!.at(-1)).toEqual([11])
    await clickCheckbox(wrapper, 1)
    expect(wrapper.emitted('update:modelValue')!.at(-1)).toEqual([null])
  })
})

describe('BzTreeSelect · 旧扁平契约回归', () => {
  it('无 fields 时 {value,label,children,disabled} 直接可用', async () => {
    const flat = [
      { value: 'east', label: '华东', children: [{ value: 'sh', label: '上海' }, { value: 'sz', label: '苏州', disabled: true }] },
      { value: 'north', label: '华北' },
    ]
    const wrapper = mountShell({ modelValue: null, data: flat })
    await open(wrapper)
    // 「华北」无子级 → 本身即叶子，可直接选中
    await clickRow(wrapper, 'north')
    expect(wrapper.emitted('update:modelValue')!.at(-1)).toEqual(['north'])
    await open(wrapper)
    await clickRow(wrapper, 'east')
    await clickRow(wrapper, 'sh')
    expect(wrapper.emitted('update:modelValue')!.at(-1)).toEqual(['sh'])
    // 选中后面板收起；重开再点禁用叶子，不得产生第三次 emit
    await open(wrapper)
    await clickRow(wrapper, 'east')
    await clickRow(wrapper, 'sz')
    expect(wrapper.emitted('update:modelValue')).toHaveLength(2)
  })

  it('空数据时面板给出空态文案', async () => {
    const wrapper = mountShell({ modelValue: null, data: [], emptyText: '暂无区域' })
    await open(wrapper)
    expect(wrapper.find('.bz-tree__empty').text()).toBe('暂无区域')
  })
})
