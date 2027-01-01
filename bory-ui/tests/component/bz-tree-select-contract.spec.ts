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
 *  · 普查（限定 `<el-tree-select ...>` 标签内部口径，src/**.vue 实测复算 49 实例 / 40 文件）：
 *    `:props` 49、`:data` 49、`v-model` 48、`check-strictly` 49、`placeholder` 44、`node-key` 33、
 *    `filterable` 28、`default-expand-all` 9、`value-key` 15、`multiple` 2、`#default` 1；
 *    `show-checkbox` / `lazy` / `accordion` / `render-after-expand` / `cache-data` / `check-on-click-node` 均 0。
 *    （旧版本此处登记为「filterable 等均 0 处」属失实，`filterable` 是真缺口，本批补齐。）
 * 键盘导航与三态勾选由 BzTree 自身门禁覆盖（tests/component/bz-tree.spec.ts），本文件不重复钉。
 */
import { describe, it, expect, afterEach } from 'vitest'
import { h } from 'vue'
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

  /**
   * 有意分歧（不是 EP 等价断言）：EP `tree.mjs:66-68` 把传给树的 `expand-on-click-node`
   * 取反为 `!checkStrictly && 用户值`，但 `tree.mjs:93-101 onNodeClick` 的 else 分支用的是
   * **原始 prop**（默认 true），因此 `show-checkbox + check-strictly` 下点击行仍会调
   * `e.proxy.handleExpandIconClick()` 展开（el-tree 内部 :102 走取反值不展开，二者不冲突）。
   * BZ 侧只接线一次（`rowClickExpands`），故严格模式下点击行不展开、仅箭头可展开。
   * 裁定：保留 BZ 行为——严格模式下父子勾选互不相关，误触整行展开会破坏「只勾父节点」的选择路径；
   * 该分歧仅影响 `multiple`（BZ 隐含复选框）与显式 `show-checkbox` 调用点，`check-strictly` 单选不受影响。
   */
  it('【有意分歧·非 EP 等价】check-strictly + 复选框：行点击不展开，仅箭头展开（EP tree.mjs:101 会展开）', async () => {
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
  /**
   * 【有意分歧】`multiple` 隐含 `show-checkbox` 是 BZ 侧便利性设计，**EP 无此推导**：
   * `tree.mjs` 全包中 `showCheckbox` 只出现在 :12 / :95 / :96 / :104，均为直接读 prop，
   * 没有任何 `multiple → showCheckbox` 的写法；EP 下 multiple 不开 show-checkbox 实际拿不到复选框。
   * 普查 `multiple` 共 2 处调用点（`src/components/gad/common/selector/RemoteSelect.vue:139`、
   * `src/components/gad/selector/RemoteSelect.vue:136`，均写 `:multiple="multiple"`），本行为影响这 2 处。
   * 裁定：保留便利性，禁止再以「EP 行为」名义登记。
   */
  it('【有意分歧·非 EP 既有行为】multiple 自动出现复选框；非严格模式只有叶子键入模', async () => {
    const wrapper = mountShell({ modelValue: [], data: orgData(), fields: FIELDS, multiple: true })
    await open(wrapper)
    expect(checkboxOf(wrapper, 1)).toBeTruthy()
    // 显式关掉也不推导：便利性只走 showCheckbox || multiple 一条路
    const off = mountShell({ modelValue: null, data: orgData(), fields: FIELDS, showCheckbox: true })
    await open(off)
    expect(checkboxOf(off, 1)).toBeTruthy()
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

  /**
   * 原用例把「再点取消」建立在**不回写 modelValue** 的挂载上，恰好绕开缺陷⑤：
   * EP `tree.mjs:116-119` 的取消判定基准是**点击前的 modelValue**，父组件不回写时 EP 自己也会
   * 反复取到同一个叶子（`11 → 11 → 11`），所以「不回写」根本不在 EP 契约内。
   * 此处按真实 v-model 用法补一次回写，断言目标（再点即取消）不变、不放宽。
   */
  it('显式 show-checkbox 的单选：勾父节点取其下第一个可用叶子，受控回写后再点取消', async () => {
    const wrapper = mountShell({ modelValue: null, data: orgData(), fields: FIELDS, showCheckbox: true })
    await open(wrapper)
    await clickRow(wrapper, 1)
    await clickCheckbox(wrapper, 1)
    expect(wrapper.emitted('update:modelValue')!.at(-1)).toEqual([11])
    // 模拟父组件 v-model 回写（EP 判定基准）
    await wrapper.setProps({ modelValue: 11 })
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

/* ------------------------------------------------ 缺陷① filterable（真缺口） */

/** EP 默认判定权威：tree.mjs:88-92 `new RegExp(escapeStringRegexp(value), "i").test(label || "")` */
function latinData() {
  return [
    {
      id: 1,
      orgName: 'Root One',
      children: [
        { id: 11, orgName: 'alpha' },
        { id: 12, orgName: 'Beta' },
      ],
    },
    { id: 2, orgName: 'Gamma Zone', children: [{ id: 21, orgName: 'delta' }] },
  ]
}

function visibleLabels(wrapper: ReturnType<typeof mountShell>): string[] {
  return wrapper.findAll('[role="treeitem"]').map((row) => row.text())
}

function searchInput(wrapper: ReturnType<typeof mountShell>) {
  const input = wrapper.find('.bz-tree-select__search')
  if (!input.exists()) throw new Error('filterable 开启后未渲染搜索输入框')
  return input
}

async function typeQuery(wrapper: ReturnType<typeof mountShell>, text: string) {
  await searchInput(wrapper).setValue(text)
  await wrapper.vm.$nextTick()
}

describe('BzTreeSelect · filterable（EP tree.mjs:88-92 + select.mjs:12-16；限定标签口径 28 处调用点）', () => {
  it('默认关闭：不渲染搜索输入框', async () => {
    const wrapper = mountShell({ modelValue: null, data: latinData(), fields: FIELDS })
    await open(wrapper)
    expect(wrapper.find('.bz-tree-select__search').exists()).toBe(false)
  })

  it('开启后渲染输入框，且打开面板即聚焦搜索框', async () => {
    const wrapper = mountShell({ modelValue: null, data: latinData(), fields: FIELDS, filterable: true })
    await open(wrapper)
    expect(searchInput(wrapper).exists()).toBe(true)
    expect(document.activeElement).toBe(searchInput(wrapper).element)
  })

  it('命中节点连同祖先路径保留，未命中分支整体隐藏', async () => {
    const wrapper = mountShell({ modelValue: null, data: latinData(), fields: FIELDS, filterable: true })
    await open(wrapper)
    await typeQuery(wrapper, 'alph')
    expect(visibleLabels(wrapper)).toEqual(['Root One', 'alpha'])
  })

  it('大小写不敏感（EP 用 "i" 标志）', async () => {
    const wrapper = mountShell({ modelValue: null, data: latinData(), fields: FIELDS, filterable: true })
    await open(wrapper)
    await typeQuery(wrapper, 'ZONE')
    expect(visibleLabels(wrapper)).toEqual(['Gamma Zone'])
    await typeQuery(wrapper, 'bEtA')
    expect(visibleLabels(wrapper)).toEqual(['Root One', 'Beta'])
  })

  it('正则元字符按字面匹配且不抛错（必须转义用户输入，禁止直接编译）', async () => {
    const data = [
      { id: 1, orgName: 'A(B) *x?' },
      { id: 2, orgName: 'AB' },
      { id: 3, orgName: 'axx' },
    ]
    const wrapper = mountShell({ modelValue: null, data, fields: FIELDS, filterable: true })
    await open(wrapper)
    // 「(」若未转义，new RegExp('(') 直接 SyntaxError
    await typeQuery(wrapper, '(')
    expect(visibleLabels(wrapper)).toEqual(['A(B) *x?'])
    await typeQuery(wrapper, '*x?')
    expect(visibleLabels(wrapper)).toEqual(['A(B) *x?'])
    await typeQuery(wrapper, '[')
    expect(visibleLabels(wrapper)).toEqual([])
  })

  it('data 变化后按当前查询重新过滤（EP select.mjs:12-16 的 nextTick 重过滤）', async () => {
    const wrapper = mountShell({ modelValue: null, data: latinData(), fields: FIELDS, filterable: true })
    await open(wrapper)
    await typeQuery(wrapper, 'gamma')
    expect(visibleLabels(wrapper)).toEqual(['Gamma Zone'])
    await wrapper.setProps({ data: [...latinData(), { id: 3, orgName: 'gamma other' }] })
    await wrapper.vm.$nextTick()
    const labels = visibleLabels(wrapper)
    expect(labels).toContain('Gamma Zone')
    expect(labels).toContain('gamma other')
    // 不命中项仍不得回流
    expect(labels).not.toContain('alpha')
  })

  it('清空查询复位全树', async () => {
    const wrapper = mountShell({ modelValue: null, data: latinData(), fields: FIELDS, filterable: true })
    await open(wrapper)
    await typeQuery(wrapper, 'alpha')
    expect(visibleLabels(wrapper)).toEqual(['Root One', 'alpha'])
    await typeQuery(wrapper, '')
    expect(visibleLabels(wrapper)).toContain('Gamma Zone')
  })

  it('关闭面板后查询复位：重开显示完整树且输入框为空', async () => {
    const wrapper = mountShell({ modelValue: 11, data: latinData(), fields: FIELDS, filterable: true })
    await open(wrapper)
    await typeQuery(wrapper, 'alpha')
    await wrapper.find('.bz-tree-select__trigger').trigger('click')
    expect(wrapper.find('.bz-tree-select__panel').exists()).toBe(false)
    await open(wrapper)
    expect((searchInput(wrapper).element as HTMLInputElement).value).toBe('')
    expect(visibleLabels(wrapper)).toContain('Gamma Zone')
  })

  it('filterNodeMethod 透传优先于默认判定', async () => {
    const wrapper = mountShell({
      modelValue: null,
      data: latinData(),
      fields: FIELDS,
      filterable: true,
      filterNodeMethod: (query: string, data: Record<string, unknown>) =>
        query === 'x' && data.orgName === 'Beta',
    })
    await open(wrapper)
    await typeQuery(wrapper, 'alpha')
    expect(visibleLabels(wrapper)).toEqual([])
    await typeQuery(wrapper, 'x')
    expect(visibleLabels(wrapper)).toEqual(['Root One', 'Beta'])
  })
})

/* ------------------------------------------------ 缺陷② change 相等性守卫 */

describe('BzTreeSelect · change 守卫（EP tree.mjs:55-57：值未变不发 change）', () => {
  it('入值与 modelValue 相同：仍发 update:modelValue，但不发 change', async () => {
    // modelValue=11 时「已选值的父链」自动展开，节点 11 直接可见（不再点父节点，否则会把它折叠）
    const wrapper = mountShell({ modelValue: 11, data: orgData(), fields: FIELDS })
    await open(wrapper)
    await clickRow(wrapper, 11)
    expect(wrapper.emitted('update:modelValue')).toHaveLength(1)
    expect(wrapper.emitted('update:modelValue')![0]).toEqual([11])
    expect(wrapper.emitted('change')).toBeUndefined()
  })

  it('check-strictly 单选重复点同一父节点：change 只发一次（值真的变化那次）', async () => {
    const wrapper = mountShell({ modelValue: null, data: orgData(), fields: FIELDS, checkStrictly: true })
    await open(wrapper)
    await clickRow(wrapper, 1)
    expect(wrapper.emitted('change')).toHaveLength(1)
    await open(wrapper)
    await clickRow(wrapper, 1)
    // 未受控回写，modelValue 仍为 null → 第二次同样算变化；此处只钉「值相同不发 change」的受控面
    expect(wrapper.emitted('update:modelValue')).toHaveLength(2)
    const controlled = mountShell({ modelValue: 1, data: orgData(), fields: FIELDS, checkStrictly: true })
    await open(controlled)
    await clickRow(controlled, 1)
    expect(controlled.emitted('update:modelValue')).toHaveLength(1)
    expect(controlled.emitted('change')).toBeUndefined()
  })

  it('受控回写后重复选同一叶子：change 只发一次（EP 同值不发 change）', async () => {
    const wrapper = mountShell({ modelValue: null, data: orgData(), fields: FIELDS })
    await open(wrapper)
    await clickRow(wrapper, 1)
    await clickRow(wrapper, 11)
    expect(wrapper.emitted('change')).toHaveLength(1)
    // 模拟父组件回写 modelValue 后再选同一个节点：值没变，不得再发 change
    await wrapper.setProps({ modelValue: 11 })
    await open(wrapper)
    await clickRow(wrapper, 11) // 父链已自动展开，叶子直接可见
    expect(wrapper.emitted('update:modelValue')).toHaveLength(2)
    expect(wrapper.emitted('change')).toHaveLength(1)
  })
})

/* ------------------------------------------------ 缺陷⑤ 取消语义 + cachedKeys */

describe('BzTreeSelect · 取消语义与历史键（EP tree.mjs:109 / :116-119 用点击前 modelValue）', () => {
  it('非严格单选受控：已选 11 时点父节点复选框 → 置空，且只发一次 change', async () => {
    const wrapper = mountShell({ modelValue: 11, data: orgData(), fields: FIELDS, showCheckbox: true })
    await open(wrapper)
    // 复选框在父节点行上即可操作（子级是否展开不影响 EP :116-119 的判定口径）
    await clickCheckbox(wrapper, 1)
    expect(wrapper.emitted('update:modelValue')).toHaveLength(1)
    expect(wrapper.emitted('update:modelValue')![0]).toEqual([null])
    expect(wrapper.emitted('change')).toHaveLength(1)
  })

  it('非严格单选受控：modelValue 不在该子树内时取第一个可用叶子（EP hasCheckedChild 为假）', async () => {
    const wrapper = mountShell({ modelValue: 21, data: orgData(), fields: FIELDS, showCheckbox: true })
    await open(wrapper)
    await clickRow(wrapper, 1)
    await clickCheckbox(wrapper, 1)
    expect(wrapper.emitted('update:modelValue')!.at(-1)).toEqual([11])
  })

  it('multiple 保留树上已不存在的历史键（EP :109 cachedKeys）', async () => {
    const wrapper = mountShell({
      modelValue: [999, 11],
      data: orgData(),
      fields: FIELDS,
      multiple: true,
    })
    await open(wrapper)
    // 11 在 modelValue 里 → 父链自动展开，直接点它的复选框取消
    expect(checkboxOf(wrapper, 11).checked).toBe(true)
    await clickCheckbox(wrapper, 11) // 取消唯一在树上的键
    expect(wrapper.emitted('update:modelValue')!.at(-1)).toEqual([[999]])
  })

  it('check-strictly + multiple 同样保留树上不存在的历史键', async () => {
    const wrapper = mountShell({
      modelValue: [999],
      data: orgData(),
      fields: FIELDS,
      multiple: true,
      checkStrictly: true,
    })
    await open(wrapper)
    await clickCheckbox(wrapper, 1)
    const next = wrapper.emitted('update:modelValue')!.at(-1)![0] as number[]
    expect(next.slice().sort((a, b) => a - b)).toEqual([1, 999])
  })
})

/* ------------------------------------------------ 缺陷⑥ 关闭回焦 */

describe('BzTreeSelect · 回焦一致性', () => {
  it('单选入值关闭面板后焦点回到触发框（与 Esc 路径一致）', async () => {
    const wrapper = mountShell({ modelValue: null, data: orgData(), fields: FIELDS })
    await open(wrapper)
    await clickRow(wrapper, 1)
    await clickRow(wrapper, 11)
    expect(wrapper.find('.bz-tree-select__panel').exists()).toBe(false)
    const trigger = wrapper.find('.bz-tree-select__trigger').element
    expect(document.activeElement).toBe(trigger)
  })

  it('check-strictly 单选入值关闭后同样回焦', async () => {
    const wrapper = mountShell({ modelValue: null, data: orgData(), fields: FIELDS, checkStrictly: true })
    await open(wrapper)
    await clickRow(wrapper, 2)
    expect(document.activeElement).toBe(wrapper.find('.bz-tree-select__trigger').element)
  })

  it('Esc 关闭回焦（既有路径不回归）', async () => {
    const wrapper = mountShell({ modelValue: null, data: orgData(), fields: FIELDS })
    await open(wrapper)
    await wrapper.find('.bz-tree-select__panel').trigger('keydown', { key: 'Escape' })
    expect(wrapper.find('.bz-tree-select__panel').exists()).toBe(false)
    expect(document.activeElement).toBe(wrapper.find('.bz-tree-select__trigger').element)
  })
})

/* ------------------------------------------------ 缺陷④ #default 插槽透传 */

describe('BzTreeSelect · 默认插槽透传（EP tree.mjs:72-87 renderContent → slots.default）', () => {
  it('#default 拿到节点数据渲染自定义内容，未提供的节点仍走标签兜底', async () => {
    const wrapper = mount(BzTreeSelect, {
      props: { modelValue: null, data: orgData(), fields: FIELDS },
      slots: {
        default: (scope: { data: Record<string, unknown> }) =>
          h('span', { class: 'node-custom' }, `#${String(scope.data.orgName)}`),
      },
      global: { stubs: teleportStub },
      attachTo: document.body,
    })
    await open(wrapper)
    const rows = wrapper.findAll('[role="treeitem"]')
    expect(rows).toHaveLength(2)
    expect(rows[0].find('.node-custom').text()).toBe('#华东大区')
    expect(rows[1].find('.node-custom').text()).toBe('#华北大区')
  })

  it('不传插槽时保持原样文本渲染（兜底不被空插槽吞掉）', async () => {
    const wrapper = mountShell({ modelValue: null, data: orgData(), fields: FIELDS })
    await open(wrapper)
    expect(wrapper.findAll('[role="treeitem"]').map((r) => r.text())).toEqual(['华东大区', '华北大区'])
  })
})
