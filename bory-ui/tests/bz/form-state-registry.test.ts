/**
 * 表单状态继承登记表（结构性门禁 · 多维度）
 * ---------------------------------------------------------------
 * 病根（同一类，已实测两条）：表单状态 `disabled` / `invalid` 都有两个来源——
 *   1. 控件自身 prop；
 *   2. 祖先 `<BzForm>` → `<BzFormItem>` 经 formItem 上下文下发。
 * 2026-12-31 实测（`7a923877` / `27e42dd0` 树上逐个真实挂载）：
 *   · disabled：8 个控件里 4 个未继承（BzTextarea / BzInputNumber / BzSwitch / BzTreeSelect），
 *     BzSwitch 在禁用表单内点击仍 emit `update:modelValue`；
 *   · invalid ：8 个控件里 2 个未继承（BzTextarea / BzInputNumber），
 *     校验失败后 `aria-invalid=null` —— 表单标红了，控件没标红也没告诉辅助技术。
 * 成因不是某处写错，而是**没有任何地方规定「哪些组件必须消费上下文」**：漏接不红、新增组件也不红。
 * 本门禁把这条规定变成登记表，按维度逐项校验。
 *
 * 第三条维度（2026-12-31 树 `7f421cb7` 实测）：`describedBy` —— formItem 把 errorId / hintId
 * 拼成交互件的 `aria-describedby`，但只有 6 个控件真的引用它。另 5 个（BzSwitch / BzTextarea /
 * BzInputNumber / BzTreeSelect / ErpUpload）校验失败时 `aria-invalid=true` 却 `aria-describedby=null`：
 * 读屏只知道「这个字段错了」，读不到「错在哪」。与 disabled / invalid 同一类漏接，同一套处置。
 * 与那两条的区别：`describedBy` **没有控件 prop 版本**（是纯上下文派生值），因此判据 C 不要求并集
 * 表达式，改要求「引用 formItem.describedBy + 模板真的有 aria-describedby 绑定」，两条缺一即红。
 *
 * 判据（每条维度独立跑一遍）：
 *  A. 零遗漏：凡 types 里声明该状态的组件，必须出现在 consumers 或 exempt 中；
 *     （describedBy 维度没有 prop 版声明，「接入方」定义为 .vue 调用了 useBzFormItemContext 的组件）
 *  B. 零死登记：表里每个名字必须对应真实存在、且真的声明了该状态的组件；
 *  C. 消费侧生效：consumers 的 .vue 必须出现「props.X ∨ formItem?.X」的真实并集表达式；
 *     （describedBy 维度：必须既引用 formItem.describedBy，又在模板里绑定 aria-describedby）
 *  D. 豁免不扩散：exempt 的 .vue 不得消费该维度的 formItem 状态（豁免转消费必须显式改表）；
 *  E. 下限防退化：consumers 数量不得低于登记值；
 *  F. 理由非空：每条登记必须写明为什么继承 / 为什么不继承。
 */
import assert from 'node:assert/strict'
import { existsSync, readFileSync, readdirSync } from 'node:fs'
import { describe, it } from 'node:test'
import { fileURLToPath } from 'node:url'
import { join } from 'node:path'

const ROOT = fileURLToPath(new URL('../../', import.meta.url))
const COMPONENTS = join(ROOT, 'src/components')

interface Layer {
  name: string
  dir: string
}

const LAYERS: Layer[] = [
  { name: 'Bz', dir: join(COMPONENTS, 'Bz') },
  { name: 'BzErp', dir: join(COMPONENTS, 'BzErp') },
]

type StateKey = 'disabled' | 'invalid'

interface Dimension {
  /** 维度名（用于用例标题与错误信息） */
  label: string
  /** 状态名；同时用于「types 里是否声明」与「上下文属性名」 */
  state: StateKey
  /** 必须消费上下文状态的组件 */
  consumers: Record<string, string>
  /** 明确不消费的组件（每项必须写理由） */
  exempt: Record<string, string>
  /** consumers 下限 */
  minConsumers: number
}

const DIMENSIONS: Dimension[] = [
  {
    label: 'disabled（表单禁用）',
    state: 'disabled',
    consumers: {
      BzInput: '文本输入件：<BzForm disabled> 必须让输入框不可编辑',
      BzTextarea: '多行输入件：同 BzInput，表单整体禁用时必须不可编辑',
      BzInputNumber: '数值输入件：禁用时输入框与步进按钮都必须失效，否则可直接改数值',
      BzSelect: '下拉选择件：禁用时触发器不可展开、选项不可点',
      BzDatePicker: '日期选择件：禁用时触发框不可输入、日历面板不可展开',
      BzTimePicker: '时间选择件：禁用时触发框不可输入、时分秒面板不可展开',
      BzTreeSelect: '树选择件：禁用时触发器不可展开、节点不可选',
      BzSwitch: '开关件：禁用时点击不得翻转并 emit（2026-12-31 实测缺陷点）',
      BzCheckbox: '勾选件：禁用时不得改变选中值',
      BzCheckboxGroup: '勾选组：组禁用必须下发到每个勾选项',
      BzRadio: '单选项：禁用时不得改变选中值',
      BzRadioGroup: '单选组：组禁用必须下发到每个单选项',
      ErpUpload: '上传件：禁用时选择/拖拽/上传/移除全部失效，否则表单禁用仍可改附件',
      BzSlider: '数值输入件：<BzForm disabled> 必须让滑块不可拖拽、不可键盘调值（wave-2）',
      BzColorPicker: '颜色输入件：表单禁用时不得打开取色面板改色（wave-2）',
      BzUpload: '上传件：禁用时选择/拖拽/移除/提交全部失效，否则表单禁用仍可改附件（comp3-upload）',
    },
    exempt: {
      BzButton:
        '动作件而非输入件：禁用表单内仍可能存在"取消/关闭/返回"等应当可用的按钮，整表禁用不应连带禁按钮',
      BzIconButton: 'BzIconButton 是纯图标动作件，理由同 BzButton',
      BzDropdown:
        '操作菜单浮层（同 BzPopover 口径）：不承载表单值；禁用表单内"取消/导出/更多操作"入口仍需可用，组件自身 disabled prop 负责显式禁用',
      BzTree:
        '树浏览件：业务中表单值路径走 BzTreeSelect，BzTree 现无 BzForm 内直接调用点；自身 disabled prop 已阻断全部交互，formItem 继承随 BzTreeSelect 重建批一并裁决',
      BzForm: 'BzForm 本身是禁用的下发方，不消费自己下发的上下文',
      BzPopover: '浮层触发件：查看型浮层不承载数值，表单禁用不应阻断查看',
      BzTag: '展示件：disabled 只表达视觉弱化，不承载交互语义',
      BzCheckTag:
        '筛选片（button[aria-pressed]）：用于列表/看板过滤而非表单字段，整表禁用不应禁掉筛选本身（wave-2 普查结论）',
      BzTooltip: '展示件：提示不承载数值，理由同 BzTag',
      BzLink:
        '导航/动作件（同 BzButton 口径）：整表禁用后「查看帮助/下载模板/关联单据」等链接仍应可点，组件自身 disabled prop 负责显式禁用（wave-2 普查结论）',
      BzTabPane:
        '页签容器：disabled 表达「该页暂不可进入」的作者意图，不是表单值状态。禁用表单仍需浏览各页字段，禁切页会把只读内容藏起来（同 BzDrawer 浮层不连带的口径）',
      BzCollapseItem:
        '内容分组件而非输入件：整表禁用时用户仍需展开阅读面板内容，禁用只用于「该分组当前不可用」的调用方语义（自身 prop 即可）',
      BzMenuItem: '导航条目：表单禁用不该让导航瘫痪，disabled 只表达「此入口当前不可进入」',
      BzSubMenu: '导航分组：理由同 BzMenuItem，禁用只关掉本组展开与子项进入',
      ErpPagination: '分页导航不是表单控件，其 disabled 只控制翻页可用性',
      BzPagination:
        '分页导航不是表单控件（同 ErpPagination 口径）：disabled 表达调用方「当前不可翻页」意图，不承载表单值，整表禁用不应连带禁翻页',
      BzTransfer:
        '双列表迁移面板（收尾批次入册）：声明的 disabled 是条目数据字段（BzTransferItem.disabled，逐项授权场景），非控件级 prop；现网调用点（RightToolbar 列显隐）在弹窗内使用而非 BzForm 字段位，EP el-transfer 同样不消费 formItem.disabled；若将来进入表单字段位再按 consumers 重建接线（批次 bz-residual 裁决）',
    },
    minConsumers: 13,
  },
  {
    label: 'invalid（校验失败标红）',
    state: 'invalid',
    consumers: {
      BzInput: '文本输入件：校验失败必须描红并暴露 aria-invalid',
      BzTextarea: '多行输入件：校验失败必须描红并暴露 aria-invalid（2026-12-31 实测缺陷点）',
      BzInputNumber: '数值输入件：校验失败必须描红并暴露 aria-invalid（2026-12-31 实测缺陷点）',
      BzSelect: '下拉选择件：校验失败必须让触发器描红',
      BzDatePicker: '日期选择件：校验失败必须让触发框描红并暴露 aria-invalid（批次 bz-datepicker）',
      BzTimePicker: '时间选择件：校验失败必须让触发框描红并暴露 aria-invalid（批次 bz-datepicker）',
      BzCheckbox: '勾选件：校验失败必须让勾选框描红',
      BzCheckboxGroup: '勾选组：组级校验失败必须下发到组',
      BzRadio: '单选项：校验失败必须让单选点描红',
      BzRadioGroup: '单选组：组级校验失败必须下发到组',
    },
    /**
     * 这一维度没有豁免项：声明 invalid 的组件全部是输入件，必须继承。
     * （BzForm 并不声明 invalid prop——它只是把 `invalid` 作为 emit 事件抛出，
     *   因此不在本维度登记；若将来 BzForm 真的加了 invalid prop，A 判据要求重新登记。）
     */
    exempt: {},
    minConsumers: 8,
  },
]

/**
 * 纯上下文维度：值只来自 formItem（无控件 prop 版本），所以「是否声明」不能靠 types 判断，
 * 只能以「是否接入 useBzFormItemContext」作为登记全集。
 */
interface ContextOnlyDimension {
  label: string
  field: string
  /** 对应的 ARIA 属性名（显式声明，不做驼峰↔连字符的字符串推导：describedBy → aria-describedby 不是规则变换） */
  ariaAttr: string
  consumers: Record<string, string>
  exempt: Record<string, string>
  minConsumers: number
}

const CONTEXT_ONLY_DIMENSIONS: ContextOnlyDimension[] = [
  {
    label: 'describedBy（错误/提示文案的 ARIA 关联）',
    field: 'describedBy',
    ariaAttr: 'aria-describedby',
    consumers: {
      BzInput: '文本输入件：错误/提示文案必须被 aria-describedby 引用（既有实现，本维度基线）',
      BzTextarea: '多行输入件：校验失败时 aria-invalid 已生效，文案不关联则读屏读不到错在哪（本轮修复）',
      BzInputNumber: '数值输入件：同 BzTextarea，且数值类错误文案最需要被读到（本轮修复）',
      BzSwitch: '开关件：布尔字段的错误文案必须能被读出，否则只知"错了"不知"错在哪"（本轮修复）',
      BzSelect: '下拉选择件：触发器是 div[role=combobox]，文案只能靠 aria-describedby（既有实现）',
      BzDatePicker: '日期选择件：错误/提示文案必须关联到承载 aria-expanded 的输入框（批次 bz-datepicker）',
      BzTimePicker: '时间选择件：同 BzDatePicker，文案只挂在输入框上（批次 bz-datepicker）',
      BzTreeSelect: '树选择件：同 BzSelect，触发器无原生控件语义，必须显式关联（本轮修复）',
      BzCheckbox: '勾选件：既有实现，与 BzRadio 同族保持一致',
      BzCheckboxGroup: '勾选组：组级错误/提示必须关联到 role=group 容器（既有实现）',
      BzRadio: '单选项：既有实现，与 BzCheckbox 同族保持一致',
      BzRadioGroup: '单选组：组级错误/提示必须关联到 role=radiogroup 容器（既有实现）',
      BzSlider: '滑块件：校验失败/提示文案必须关联到 role=slider 本体，否则读屏不知错在哪（wave-2）',
      BzColorPicker: '颜色件：触发器是 button，错误/提示文案只能靠 aria-describedby 关联（wave-2）',
      ErpUpload: '上传件：上传失败/校验失败文案必须关联到 role=button 投放区（本轮修复）',
      BzUpload: '上传件：校验失败/提示文案必须关联到 role=button 触发区，否则读屏只知字段错了不知错在哪（comp3-upload）',
    },
    /**
     * 这一维度没有豁免：凡接了 formItem 上下文的组件都是「用户要读文案的字段」。
     * 若将来出现纯展示件也接上下文，必须在此写明理由（A 判据会要求登记）。
     */
    exempt: {},
    minConsumers: 13,
  },
]

function componentDirs(dir: string): string[] {
  return readdirSync(dir)
    .filter((name) => !name.startsWith('_') && !name.startsWith('.'))
    .filter((name) => existsSync(join(dir, name, `${name}.types.ts`)))
}

function declares(layer: Layer, state: StateKey): string[] {
  const pattern = new RegExp(`${state}\\??\\s*:`)
  return componentDirs(layer.dir).filter((name) => {
    const text = readFileSync(join(layer.dir, name, `${name}.types.ts`), 'utf8')
    return pattern.test(text)
  })
}

function allDeclaring(state: StateKey): string[] {
  return LAYERS.flatMap((layer) => declares(layer, state))
}

function vueText(name: string): string {
  const layer = LAYERS.find((item) => existsSync(join(item.dir, name, `${name}.vue`)))
  assert.ok(layer, `${name} 找不到所属层目录`)
  return readFileSync(join(layer!.dir, name, `${name}.vue`), 'utf8')
}

/** 「props.X ∨ formItem?.X」的真实并集表达式（不锁变量名，只锁语义） */
function mergePattern(state: StateKey): RegExp {
  return new RegExp(`props\\.${state}\\s*\\|\\|[^\\n]*formItem\\?\\.${state}`)
}

for (const dim of DIMENSIONS) {
  describe(`[${dim.label}] A. 零遗漏：声明 ${dim.state} 的组件必须登记`, () => {
    it('无未登记组件', () => {
      const unregistered = allDeclaring(dim.state).filter(
        (name) => !(name in dim.consumers) && !(name in dim.exempt),
      )
      assert.deepEqual(
        unregistered,
        [],
        `这些组件声明了 ${dim.state} 却没登记继承策略：${unregistered.join(', ')}` +
          '\n请显式决定：消费 <BzForm> 的该状态（登记进 consumers 并接 useBzFormItemContext），或在 exempt 里写明理由。',
      )
    })
  })

  describe(`[${dim.label}] B. 零死登记`, () => {
    it('登记项都能落到真实组件与 types 声明', () => {
      const declaring = new Set(allDeclaring(dim.state))
      const dead = [...Object.keys(dim.consumers), ...Object.keys(dim.exempt)].filter(
        (name) => !declaring.has(name),
      )
      assert.deepEqual(dead, [], `这些登记项没有对应组件或未声明 ${dim.state}：${dead.join(', ')}`)
    })
  })

  describe(`[${dim.label}] C. 消费侧生效`, () => {
    for (const name of Object.keys(dim.consumers)) {
      it(`${name} 把 formItem.${dim.state} 并入`, () => {
        const text = vueText(name)
        assert.ok(text.includes('useBzFormItemContext'), `${name} 没有引用 formItem 上下文`)
        assert.ok(
          mergePattern(dim.state).test(text),
          `${name} 没有把 formItem.${dim.state} 与 props.${dim.state} 取并集` +
            `（只信 prop 会导致祖先 <BzForm> 的 ${dim.state} 不生效）`,
        )
      })
    }
  })

  describe(`[${dim.label}] D. 豁免不扩散`, () => {
    for (const name of Object.keys(dim.exempt)) {
      it(`${name} 未消费该维度上下文`, () => {
        const text = vueText(name)
        const consumed = new RegExp(`formItem\\?\\.${dim.state}`).test(text)
        assert.ok(
          !consumed,
          `${name} 已被登记为豁免却消费了 formItem.${dim.state}——请改表（豁免转消费必须显式登记）`,
        )
      })
    }
  })

  describe(`[${dim.label}] E. 下限防退化`, () => {
    it(`consumers ≥ ${dim.minConsumers}`, () => {
      assert.ok(
        Object.keys(dim.consumers).length >= dim.minConsumers,
        `consumers 只剩 ${Object.keys(dim.consumers).length} 项（下限 ${dim.minConsumers}）`,
      )
    })
  })

  describe(`[${dim.label}] F. 理由非空`, () => {
    it('每条登记理由 ≥ 8 字符', () => {
      for (const [name, reason] of [...Object.entries(dim.consumers), ...Object.entries(dim.exempt)]) {
        assert.ok(reason.trim().length >= 8, `${dim.state} / ${name} 登记理由过短：${JSON.stringify(reason)}`)
      }
    })
  })
}

/** 接入 formItem 上下文的组件全集（describedBy 维度的「应登记」定义） */
function contextUsers(): string[] {
  return LAYERS.flatMap((layer) =>
    componentDirs(layer.dir).filter((name) =>
      readFileSync(join(layer.dir, name, `${name}.vue`), 'utf8').includes('useBzFormItemContext'),
    ),
  )
}

for (const dim of CONTEXT_ONLY_DIMENSIONS) {
  const contextPattern = new RegExp(`formItem\\?\\.${dim.field}`)
  /**
   * 「真的把属性写给 DOM」的两种合法写法（仓内都出现过）：
   *   ① 模板直接绑定：`:aria-describedby="x"` / ` aria-describedby="x"`；
   *   ② 脚本组装 attrs 后整体 v-bind：`out['aria-describedby'] = x` / `'aria-describedby': x`
   * 只认这两种精确形态，避免「文本里随便出现一次 aria-describedby 就算绑定」的弱判据。
   */
  const bindingPatterns = [
    new RegExp(`:${dim.ariaAttr}="`),
    new RegExp(`\\s${dim.ariaAttr}="`),
    new RegExp(`\\['${dim.ariaAttr}'\\]\\s*=`),
    new RegExp(`'${dim.ariaAttr}'\\s*:`),
  ]

  describe(`[${dim.label}] A. 零遗漏：接入 formItem 上下文的组件必须登记`, () => {
    it('无未登记组件', () => {
      const unregistered = contextUsers().filter(
        (name) => !(name in dim.consumers) && !(name in dim.exempt),
      )
      assert.deepEqual(
        unregistered,
        [],
        `这些组件接了 formItem 上下文却没登记 ${dim.field} 策略：${unregistered.join(', ')}` +
          `\n请显式决定：把 ${dim.field} 关联到交互元素（登记进 consumers），或在 exempt 里写明理由。`,
      )
    })
  })

  describe(`[${dim.label}] B. 零死登记`, () => {
    it('登记项都能落到真实组件且真的接了上下文', () => {
      const users = new Set(contextUsers())
      const dead = [...Object.keys(dim.consumers), ...Object.keys(dim.exempt)].filter(
        (name) => !users.has(name),
      )
      assert.deepEqual(dead, [], `这些登记项不存在或未接 formItem 上下文：${dead.join(', ')}`)
    })
  })

  describe(`[${dim.label}] C. 消费侧生效`, () => {
    for (const name of Object.keys(dim.consumers)) {
      it(`${name} 引用并绑定 ${dim.field}`, () => {
        const text = vueText(name)
        assert.ok(
          contextPattern.test(text),
          `${name} 没有引用 formItem.${dim.field}` +
            `（校验失败时 aria-invalid 会生效，但错误文案读不到）`,
        )
        assert.ok(
          bindingPatterns.some((pattern) => pattern.test(text)),
          `${name} 引用了 formItem.${dim.field} 却没把 ${dim.ariaAttr} 写给 DOM（悬空引用）：` +
            `模板 :${dim.ariaAttr}="…" 或脚本 attrs['${dim.ariaAttr}'] = … 二者至少要有一处`,
        )
      })
    }
  })

  describe(`[${dim.label}] D. 豁免不扩散`, () => {
    for (const name of Object.keys(dim.exempt)) {
      it(`${name} 未消费该字段`, () => {
        const text = vueText(name)
        assert.ok(
          !contextPattern.test(text),
          `${name} 已被登记为豁免却消费了 formItem.${dim.field}——请改表（豁免转消费必须显式登记）`,
        )
      })
    }
  })

  describe(`[${dim.label}] E. 下限防退化`, () => {
    it(`consumers ≥ ${dim.minConsumers}`, () => {
      assert.ok(
        Object.keys(dim.consumers).length >= dim.minConsumers,
        `consumers 只剩 ${Object.keys(dim.consumers).length} 项（下限 ${dim.minConsumers}）`,
      )
    })
  })

  describe(`[${dim.label}] F. 理由非空`, () => {
    it('每条登记理由 ≥ 8 字符', () => {
      for (const [name, reason] of [...Object.entries(dim.consumers), ...Object.entries(dim.exempt)]) {
        assert.ok(reason.trim().length >= 8, `${dim.field} / ${name} 登记理由过短：${JSON.stringify(reason)}`)
      }
    })
  })
}
