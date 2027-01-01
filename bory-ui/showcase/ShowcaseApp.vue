<!--
  BZ Design System · Showcase
  验证目标：Light 主题 · 三档密度 · 20 个基础组件（全覆盖）· 6 个 ERP 组件
  所有上传均为本地 Mock，不访问真实后端。
-->
<script setup lang="ts">
import { computed, defineComponent, h, reactive, ref } from 'vue'
import {
  BzAlert,
  BzBadge,
  BzBreadcrumb,
  BzButton,
  BzButtonGroup,
  BzCard,
  BzCheckTag,
  BzCheckbox,
  BzCheckboxGroup,
  BzCollapse,
  BzCollapseItem,
  BzColorPicker,
  BzDatePicker,
  BzDescriptions,
  BzDescriptionsItem,
  BzDialog,
  BzDivider,
  BzDrawer,
  BzDropdown,
  BzEmpty,
  BzForm,
  BzFormItem,
  BzIcon,
  BzIconButton,
  BzImage,
  BzInput,
  BzInputNumber,
  BzLink,
  BzLoading,
  BzMenu,
  BzMenuItem,
  BzMessage,
  BzMessageBox,
  BzNotification,
  BzPagination,
  BzPopover,
  BzProgress,
  BzRadio,
  BzRadioGroup,
  BzResult,
  BzScrollbar,
  BzSelect,
  BzSkeleton,
  BzSlider,
  BzSpace,
  BzStep,
  BzSteps,
  BzSubMenu,
  BzSwitch,
  BzTabPane,
  BzTable,
  BzTableColumn,
  BzTabs,
  BzTag,
  BzText,
  BzTextarea,
  BzTimeline,
  BzTimelineItem,
  BzTimePicker,
  BzTooltip,
  BzTransfer,
  BzTree,
  BzTreeSelect,
  BzUpload,
  // 命令式服务（BZ-COMP/message）：工厂 + 展示件同出口
  closeAllBzMessages,
  getBzMessageCount,
  openBzConfirm,
  openBzLoading,
  openBzMessageBox,
  openBzPrompt,
  showBzMessage,
  showBzNotification,
} from '../src/components/Bz/index.ts'
import {
  ErpDataTable,
  ErpDictTag,
  ErpPagination,
  ErpQueryPanel,
  ErpStatus,
  ErpUpload,
  provideBzStatusProvider,
} from '../src/components/BzErp/index.ts'
import type {
  BzCheckboxGroupValue,
  BzCollapseModelValue,
  BzDateModelValue,
  BzDatePickerModelValue,
  BzDateRangeModelValue,
  BzDropdownOption,
  BzMenuIndex,
  BzFormRules,
  BzRadioGroupValue,
  BzSelectOption,
  BzSelectValue,
  BzTableSortState,
  BzTableRow,
  BzTagTone,
  BzTimeModelValue,
  BzTreeCheckInfo,
  BzTreeData,
  BzTreeNode,
  BzTreeNodeView,
  BzUploadFile,
  BzUploadRequestOptions,
} from '../src/components/Bz/index.ts'
import type {
  ErpDictOption,
  ErpDictProvider,
  ErpPaginationChange,
  ErpTableColumn,
  ErpTableSort,
  ErpUploadFile,
  ErpUploadRequestContext,
} from '../src/components/BzErp/index.ts'
import { BZ_DENSITIES, type BzDensity } from '../src/design-system/types/design-system.ts'
import { applyBzAppearance, clearBzDensity, getBzSnapshot, setBzDensity } from '../src/design-system/runtime/index.ts'

const snapshot = ref(getBzSnapshot())
const inputText = ref('MAT-0001')
const dialogOpen = ref(false)
const nestedOpen = ref(false)
const lastAction = ref('启动态：未初始化')
// 契约验证台：三层弹层、表单内回车/Tab、局部密度容器
const layer1 = ref(false)
const layer2 = ref(false)
const layer3 = ref(false)
const localDensityOpen = ref(false)
const submitCount = ref(0)

/* ---------- 15. 补齐展示：此前未进 Showcase 的 8 个基础件 ---------- */
const switchBasic = ref(true)
const switchAutoPost = ref(false)
const switchLog = ref('待交互')
const textareaNote = ref('来料检验：外观无划伤，尺寸抽检 5 件全数合格。')
const textareaAuto = ref('autosize：继续输入观察高度增长，超过 maxRows 后出现滚动条。')
const numQty = ref<number | null>(12)
const numPrice = ref<number | null>(8.5)
const badgeCount = ref(7)
const popoverOpen = ref(false)
const popoverLog = ref('待交互')
const emptyActionLog = ref('待操作')
const treeValue = ref<string | number | null>('line-2')
const treeMulti = ref<Array<string | number>>(['line-1', 'line-3'])

/* ---------- 17. wave-2 输入件：BzSlider / BzColorPicker / BzCheckTag ---------- */
const spanValue = ref(12)
const rangeValue = ref<[number, number]>([20, 60])
const sliderDisabled = ref(40)
const colorTheme = ref<string | null>('#1d4ed8')
const colorEmpty = ref<string | null>(null)
const colorLog = ref('待确认')
const filterChecked = ref(true)

/* ---------- 19. 数据展示：BzTable / BzTabs / BzDescriptions ---------- */
const bzTableRows = ref<BzTableRow[]>([
  { code: 'MAT-0001', name: '不锈钢板 2.0mm', qty: 120, status: '合格' },
  { code: 'MAT-0002', name: '铝合金型材 40×40', qty: 36, status: '待检' },
  { code: 'MAT-0003', name: '深沟球轴承 6204', qty: 8, status: '不合格' },
])
const tableSelection = ref<BzTableRow[]>([])
const tableSortLog = ref('未排序')
const currentRowLog = ref('未选中行')
const currentTab = ref<string | number>('base')
const tabRemoveLog = ref('未移除')
function rowTone(row: BzTableRow): BzTagTone {
  if (row.status === '合格') return 'success'
  if (row.status === '待检') return 'warning'
  return 'danger'
}

/* ---------- 20. 流程与时间线 ---------- */
const stepActive = ref(1)

/* ---------- 21. 反馈：BzAlert / BzProgress / BzSkeleton ---------- */
const alertLog = ref('待关闭')
const alertVisible = ref(true)
const progressValue = ref(62)
const skeletonLoading = ref(true)

/* ---------- 22. 浮层：BzDrawer / BzDropdown / BzTree ---------- */
const drawerOpen = ref(false)
const drawerLog = ref('待交互')
const dropdownLog = ref('待选择')
const dropdownOptions: BzDropdownOption[] = [
  { command: 'print', label: '打印标签' },
  { command: 'copy', label: '复制编码' },
  { command: 'disable', label: '停用物料', divided: true },
  { command: 'delete', label: '删除物料', disabled: true },
]
const treeNodes: BzTreeData[] = [
  {
    key: 'w1',
    label: '一号车间',
    children: [
      { key: 'l1', label: 'SMT 产线' },
      {
        key: 'l2',
        label: '组装产线',
        children: [
          { key: 's1', label: '工位 A' },
          { key: 's2', label: '工位 B', disabled: true },
        ],
      },
    ],
  },
  { key: 'w2', label: '二号车间' },
]
const treeCheckLog = ref('待勾选')
function onSortChange(state: BzTableSortState): void {
  tableSortLog.value = `${state.prop ?? '无'}:${state.order ?? '默认'}`
}
function onRowCurrent(row: BzTableRow | null): void {
  currentRowLog.value = row ? String(row.code) : '已取消'
}
function onTreeCheck(_data: BzTreeData, info: BzTreeCheckInfo): void {
  treeCheckLog.value = `勾选 ${info.checkedKeys.length} 项 · 半选 ${info.halfCheckedKeys.length} 项`
}
function onTreeNodeClick(_data: BzTreeData, node: BzTreeNodeView): void {
  treeCheckLog.value = `点击 ${node.label}（第 ${node.level} 级）`
}

/* ---------- 23. 命令式服务：Message / Notification / MessageBox / Loading ---------- */
const serviceLog = ref('待触发')
const overlayPreview = ref(false)
function demoMessage(type: 'info' | 'success' | 'warning' | 'error'): void {
  showBzMessage({ message: `物料 MAT-0001 ${type === 'success' ? '已保存' : '校验未通过'}`, type })
  serviceLog.value = `showBzMessage(${type}) · 在屏 ${getBzMessageCount() + 1} 条`
}
function demoNotification(): void {
  showBzNotification({ title: '库存预警', message: '成品 FG-102 低于安全库存 20', type: 'warning' })
  serviceLog.value = 'showBzNotification(warning)'
}
async function demoConfirm(): Promise<void> {
  try {
    await openBzConfirm({ title: '删除确认', message: '该物料被 3 张工单引用，确认删除？', type: 'warning' })
    serviceLog.value = 'openBzConfirm → 确认'
  } catch (error) {
    serviceLog.value = `openBzConfirm → ${(error as Error).message}`
  }
}
async function demoMessageBox(): Promise<void> {
  const ok = await openBzMessageBox({ title: '批量过账', message: '共 12 张单据待过账，是否继续？' })
  serviceLog.value = `openBzMessageBox → ${String(ok)}`
}
async function demoPrompt(): Promise<void> {
  try {
    const { value } = await openBzPrompt({
      title: '调整安全库存',
      message: '请输入新的安全库存数量',
      inputPlaceholder: '例如 20',
      inputPattern: /^[1-9]\d*$/,
      inputErrorMessage: '请输入正整数',
    })
    serviceLog.value = `openBzPrompt → ${value}`
  } catch (error) {
    serviceLog.value = `openBzPrompt → ${(error as Error).message}`
  }
}
function demoLoading(): void {
  const handle = openBzLoading('提交中…')
  setTimeout(() => handle.setText('校验中…'), 600)
  setTimeout(() => {
    handle.close()
    serviceLog.value = 'openBzLoading → 1.5s 后关闭'
  }, 1500)
}

const treeData: BzTreeNode[] = [
  {
    value: 'line-1',
    label: '一号线',
    children: [
      { value: 'line-1-1', label: '冲压工位' },
      { value: 'line-1-2', label: '焊接工位' },
    ],
  },
  {
    value: 'line-2',
    label: '二号线',
    children: [
      { value: 'line-2-1', label: '总装工位' },
      { value: 'line-2-2', label: '检测工位（禁用）', disabled: true },
    ],
  },
  { value: 'line-3', label: '三号线（未启用）', disabled: true },
]
const treeEmpty: BzTreeNode[] = []

/** 真实业务形态（el-tree-select 49 处调用点全部这样写）：字段名与 value/label 不同名，靠 fields 映射 */
const orgTreeData: BzTreeData[] = [
  {
    id: 'east',
    orgName: '华东大区',
    children: [{ id: 'east-sh', orgName: '上海公司' }, { id: 'east-sz', orgName: '苏州公司', off: true }],
  },
  { id: 'north', orgName: '华北大区', children: [{ id: 'north-bj', orgName: '北京公司' }] },
]
const orgTreeFields = { label: 'orgName', value: 'id', children: 'children', disabled: 'off' }
const orgTreeValue = ref<string | number | null>('east-sh')
const orgTreeStrict = ref<string | number | null>('east')

function refresh(): void {
  snapshot.value = getBzSnapshot()
}

function pickDensity(density: BzDensity): void {
  lastAction.value = `setBzDensity('${density}') → ${setBzDensity(density)}`
  refresh()
}

function initLightStandard(): void {
  const result = applyBzAppearance({ theme: 'light', density: 'standard' })
  lastAction.value = `applyBzAppearance({ theme:'light', density:'standard' }) → ${result}`
  refresh()
}

function resetDensity(): void {
  lastAction.value = `clearBzDensity() → ${clearBzDensity()}（进入诊断态）`
  refresh()
}

const densityLabel = computed(() => snapshot.value.density ?? '未初始化（诊断态）')
const diagnosticsVisible = computed(() => snapshot.value.density === null)
const inputInvalid = computed(() => inputText.value.trim().length === 0)

function onDemoSubmit(): void {
  submitCount.value += 1
}

/* ---------- 7. BzSelect ---------- */
const selectOptions: BzSelectOption[] = [
  { label: '草稿', value: 'draft', icon: '○' },
  { label: '待处理', value: 'pending', icon: '◐' },
  { label: '已完成', value: 'done', icon: '●' },
  { label: '已停用（禁用项）', value: 'disabled', disabled: true },
]
const emptySelectOptions: BzSelectOption[] = []
const selectSingle = ref<BzSelectValue | null>('pending')
const selectMulti = ref<BzSelectValue[]>(['draft'])
const selectFilter = ref<BzSelectValue | null>(null)
const selectLoadingValue = ref<BzSelectValue | null>('pending')
const selectLoading = ref(false)
const selectLog = ref('待交互')
const selectEvents = ref<string[]>([])

function logSelect(event: string): void {
  selectLog.value = event
  selectEvents.value = [...selectEvents.value.slice(-4), event]
}

/* ---------- 8. Checkbox / Radio ---------- */
const checkSingle = ref(true)
const checkMixed = ref(false)
const checkControlled = ref(true)
const checkGroup = ref<BzCheckboxGroupValue[]>(['incoming'])
const checkGroupDisabled = ref<BzCheckboxGroupValue[]>(['incoming'])
const radioValue = ref<BzRadioGroupValue>('standard')
const radioDisabledValue = ref<BzRadioGroupValue>('standard')
const radioLog = ref('待交互')

/* ---------- 9. Tooltip / Tag ---------- */
const tooltipLog = ref('待交互')
const tagItems = ref<Array<{ id: number; label: string; tone: BzTagTone }>>([
  { id: 1, label: '草稿', tone: 'neutral' },
  { id: 2, label: '进行中', tone: 'primary' },
  { id: 3, label: '已完成', tone: 'success' },
  { id: 4, label: '待复核', tone: 'warning' },
  { id: 5, label: '已驳回', tone: 'danger' },
  { id: 6, label: '参考', tone: 'info' },
])
const tagLog = ref('待交互')

function removeTag(id: number): void {
  const removed = tagItems.value.find((tag) => tag.id === id)
  tagItems.value = tagItems.value.filter((tag) => tag.id !== id)
  tagLog.value = `close: ${removed?.label ?? id}`
}

/* ---------- 10. BzForm / BzFormItem ---------- */
interface DemoFormModel {
  code: string
  batch: string
  asyncCode: string
  [key: string]: unknown
}

const formRef = ref<InstanceType<typeof BzForm> | null>(null)
const formModel = reactive<DemoFormModel>({ code: '', batch: '', asyncCode: '' })
const formRules: BzFormRules = {
  code: [
    { required: true, message: '请输入物料编码', trigger: 'blur' },
    { pattern: /^MAT-\d{4}$/, message: '物料编码格式应为 MAT-1234', trigger: 'blur' },
  ],
  batch: [
    { required: true, message: '请输入批次号', trigger: 'blur' },
    { min: 2, max: 6, message: '批次号长度需在 2-6 位之间', trigger: 'blur' },
  ],
  asyncCode: [
    { required: true, message: '请输入异步校验编码', trigger: 'blur' },
    {
      validator: async (value: unknown) => {
        await new Promise((resolve) => setTimeout(resolve, 320))
        if (String(value).toUpperCase() === 'TAKEN') return '该编码已被占用'
        return true
      },
    },
  ],
}
const formLog = ref('待交互')
const formErrors = ref<Record<string, string>>({})

function onFormSubmit(model: Record<string, unknown>): void {
  formErrors.value = {}
  formLog.value = `submit: ${JSON.stringify(model)}`
}

function onFormInvalid(errors: Record<string, string>): void {
  formErrors.value = errors
  formLog.value = `invalid: ${Object.keys(errors).join(', ')}（已聚焦首个错误控件）`
}

function fillValidForm(): void {
  formModel.code = 'MAT-2026'
  formModel.batch = 'A1'
  formModel.asyncCode = 'OK-01'
}

function fillTakenForm(): void {
  formModel.code = 'MAT-2026'
  formModel.batch = 'A1'
  formModel.asyncCode = 'TAKEN'
}

async function runFormValidate(): Promise<void> {
  const ok = await formRef.value?.validate()
  formLog.value = `validate() → ${String(ok)}`
}

function runClearValidate(): void {
  formRef.value?.clearValidate()
  formErrors.value = {}
  formLog.value = 'clearValidate()：已清除全部错误'
}

function runResetFields(): void {
  formRef.value?.resetFields()
  formErrors.value = {}
  formLog.value = 'resetFields()：已还原初始值'
}

/* ---------- 11. ErpStatus / ErpDictTag ---------- */
const statusKeys = ['draft', 'pending', 'approved', 'completed', 'rejected', 'cancelled'] as const
const dictOptions: ErpDictOption[] = [
  { label: '启用', value: 'enabled', tone: 'success' },
  { label: '停用', value: 'disabled', tone: 'danger' },
  { label: '零值', value: 0, tone: 'info' },
  { label: '否值', value: false, tone: 'warning' },
]
const dictProvider: ErpDictProvider = {
  get: (dictType) =>
    dictType === 'order_status'
      ? [{ label: '已完成', value: 'done', tone: 'success' }]
      : undefined,
}

const ScopedStatusDemo = defineComponent({
  name: 'ScopedStatusDemo',
  setup(_, { slots }) {
    provideBzStatusProvider({
      get: (status, domain) =>
        domain === 'purchase' && status === 'approved'
          ? { label: '已审批', tone: 'success' as const, icon: '✓' }
          : undefined,
    })
    return () => h('div', { class: 'sc__row' }, slots.default?.())
  },
})

/* ---------- 12. ErpDataTable / ErpPagination ---------- */
type TableRow = {
  id: number
  code: string
  name: string
  qty: number
  amount: number
  date: string
  status: string
  score: number
  locked: boolean
}

const tableSource = ref<TableRow[]>([
  { id: 1, code: 'MAT-1001', name: '不锈钢螺丝 M4', qty: 120, amount: 360.5, date: '2026-12-01', status: 'approved', score: 88, locked: false },
  { id: 2, code: 'MAT-1002', name: '铝合金外壳', qty: 8, amount: 1840, date: '2026-12-02', status: 'pending', score: 92, locked: false },
  { id: 3, code: 'MAT-1003', name: '伺服电机 750W', qty: 3, amount: 6750, date: '2026-12-03', status: 'draft', score: 71, locked: false },
  { id: 4, code: '', name: '无编码临时件', qty: 25, amount: 125.75, date: '2026-12-04', status: 'rejected', score: 60, locked: true },
  { id: 5, code: 'MAT-1005', name: '导轨滑块', qty: 40, amount: 2280, date: '2026-12-05', status: 'approved', score: 95, locked: false },
  { id: 6, code: 'MAT-1006', name: '密封圈', qty: 500, amount: 450, date: '2026-12-06', status: 'completed', score: 78, locked: false },
  { id: 7, code: 'MAT-1007', name: '控制线束', qty: 16, amount: 928.4, date: '2026-12-07', status: 'pending', score: 84, locked: false },
  { id: 8, code: 'MAT-1008', name: '触摸屏 7寸', qty: 4, amount: 3120, date: '2026-12-08', status: 'approved', score: 90, locked: false },
  { id: 9, code: 'MAT-1009', name: '急停按钮', qty: 18, amount: 594, date: '2026-12-09', status: 'draft', score: 66, locked: false },
  { id: 10, code: 'MAT-1010', name: '气动接头', qty: 90, amount: 315, date: '2026-12-10', status: 'completed', score: 82, locked: false },
  { id: 11, code: 'MAT-1011', name: '气缸 Φ32', qty: 12, amount: 2160, date: '2026-12-11', status: 'pending', score: 89, locked: false },
  { id: 12, code: 'MAT-1012', name: '光电传感器', qty: 30, amount: 1350, date: '2026-12-12', status: 'rejected', score: 74, locked: false },
])

const tableColumns: ErpTableColumn<TableRow>[] = [
  { key: 'index', title: '序号', type: 'index', width: 64 },
  { key: 'code', title: '物料编码', type: 'code', sortable: true, minWidth: 130 },
  { key: 'name', title: '物料名称', sortable: true, minWidth: 150 },
  { key: 'qty', title: '数量', type: 'number', sortable: true, align: 'right' },
  { key: 'amount', title: '金额', type: 'money', sortable: true, align: 'right' },
  { key: 'date', title: '入库日期', type: 'date', sortable: true },
  {
    key: 'status',
    title: '状态',
    type: 'status',
    statusMap: {
      draft: { label: '草稿', tone: 'neutral' },
      pending: { label: '待处理', tone: 'warning' },
      approved: { label: '已审批', tone: 'success', icon: '✓' },
      completed: { label: '已完成', tone: 'success', icon: '✓' },
      rejected: { label: '已驳回', tone: 'danger', icon: '✕' },
    },
  },
  { key: 'score', title: '外部评分', type: 'number', sortable: 'custom', align: 'right' },
]

const tablePage = ref(1)
const tablePageSize = ref(4)
const tableLoading = ref(false)
const tableError = ref<string | null>(null)
const showEmptyTable = ref(false)
const paginationDisabled = ref(false)
const selectedKeys = ref<Array<string | number>>([2])
const tableLog = ref('待交互')
const pageChangeCount = ref(0)
const tableTotal = computed(() => (showEmptyTable.value ? 0 : tableSource.value.length))
const tableRows = computed<TableRow[]>(() => {
  if (showEmptyTable.value) return []
  const start = (tablePage.value - 1) * tablePageSize.value
  return tableSource.value.slice(start, start + tablePageSize.value)
})
const rowSelectable = (row: TableRow): boolean => !row.locked

function onTableRowClick(row: TableRow, index: number): void {
  tableLog.value = `row-click: ${row.code || `#${row.id}`}（排序后行索引 ${index}）`
}

function onTableSelectionChange(keys: Array<string | number>): void {
  tableLog.value = `selection-change: [${keys.join(', ')}]`
}

function onTableSelectedKeys(keys: Array<string | number>): void {
  selectedKeys.value = keys
}

function onTableSortChange(sort: ErpTableSort): void {
  tableLog.value = `sort-change: ${sort.key} / ${sort.order ?? 'none'}`
}

function onTableRetry(): void {
  tableError.value = null
  tableLog.value = 'retry: 已清除错误并恢复数据'
}

function toggleTableLoading(): void {
  tableLoading.value = !tableLoading.value
  tableLog.value = `loading = ${String(tableLoading.value)}`
}

function toggleTableError(): void {
  tableError.value = tableError.value ? null : '模拟加载失败（本地数据，无网络请求）'
  tableLog.value = `error = ${tableError.value ?? 'null'}`
}

function toggleTableEmpty(): void {
  showEmptyTable.value = !showEmptyTable.value
  tablePage.value = 1
  tableLog.value = `空数据 = ${String(showEmptyTable.value)}，页码重置为 1`
}

function onTablePageUpdate(page: number): void {
  tablePage.value = page
}

function onTablePageSizeUpdate(size: number): void {
  tablePageSize.value = size
}

function onTablePageChange(payload: ErpPaginationChange): void {
  pageChangeCount.value += 1
  tableLog.value = `change: page=${payload.page}, pageSize=${payload.pageSize}`
}

/* ---------- 13. ErpQueryPanel ---------- */
const queryCode = ref('')
const queryKeyword = ref('')
const queryStatus = ref<BzSelectValue | null>(null)
const queryRemark = ref('')
const queryLoading = ref(false)
const querySearchCount = ref(0)
const queryResetCount = ref(0)
const queryLog = ref('待交互')
const queryOptions: BzSelectOption[] = [
  { label: '草稿', value: 'draft' },
  { label: '待处理', value: 'pending' },
  { label: '已完成', value: 'done' },
]

function onQuerySearch(): void {
  if (queryLoading.value) return
  queryLoading.value = true
  querySearchCount.value += 1
  queryLog.value = `search #${querySearchCount.value}: 工单号=${queryCode.value || '（空）'}，状态=${String(queryStatus.value ?? '（空）')}，备注=${JSON.stringify(queryRemark.value)}`
  window.setTimeout(() => {
    queryLoading.value = false
  }, 700)
}

function onQueryReset(): void {
  queryCode.value = ''
  queryKeyword.value = ''
  queryStatus.value = null
  queryRemark.value = ''
  queryResetCount.value += 1
  queryLog.value = `reset #${queryResetCount.value}: 父级已清空全部查询条件`
}

function onQueryExpand(expanded: boolean): void {
  queryLog.value = `expand-change: ${String(expanded)}`
}

/* ---------- 14. ErpUpload（全本地 Mock） ---------- */
const uploadFiles = ref<ErpUploadFile[]>([])
const manualFiles = ref<ErpUploadFile[]>([])
const uploadLog = ref('待交互')
const mainUploadRef = ref<InstanceType<typeof ErpUpload> | null>(null)
const manualUploadRef = ref<InstanceType<typeof ErpUpload> | null>(null)

function logUpload(message: string): void {
  uploadLog.value = message
}

function mockUploadRequest({ file, onProgress, signal }: ErpUploadRequestContext): Promise<unknown> {
  return new Promise((resolve, reject) => {
    if (signal.aborted) {
      reject(new Error('已取消上传'))
      return
    }
    const shouldFail = file.name.toLowerCase().includes('fail')
    let percent = 0
    const timer = window.setInterval(() => {
      percent = Math.min(100, percent + 25)
      onProgress(percent)
      if (shouldFail && percent >= 50) {
        window.clearInterval(timer)
        reject(new Error('模拟上传失败：服务端 500'))
        return
      }
      if (percent >= 100) {
        window.clearInterval(timer)
        resolve({
          url: `data:text/plain;charset=utf-8,${encodeURIComponent(`mock-upload:${file.name}`)}`,
        })
      }
    }, 280)
    signal.addEventListener(
      'abort',
      () => {
        window.clearInterval(timer)
        reject(new Error('已取消上传'))
      },
      { once: true },
    )
  })
}

function uploadBeforeUpload(file: File, files: File[]): boolean {
  logUpload(`beforeUpload: ${file.name}（本批 ${files.length} 个）`)
  if (file.name.includes('blocked')) {
    logUpload(`beforeUpload 拒绝：${file.name}`)
    return false
  }
  return true
}

function uploadBeforeRemove(file: ErpUploadFile): boolean {
  logUpload(`beforeRemove: ${file.name}`)
  if (file.name.includes('keep')) {
    logUpload(`beforeRemove 拒绝移除：${file.name}`)
    return false
  }
  return true
}

function onUploadSuccess(file: ErpUploadFile, response: unknown): void {
  logUpload(`success: ${file.name}，url=${String((response as { url?: string }).url ?? file.url ?? '无')}`)
}

function onUploadError(file: ErpUploadFile, error: unknown): void {
  const message = error instanceof Error ? error.message : String(error)
  logUpload(`error: ${file.name} → ${file.error ?? message}`)
}

function onUploadRemove(file: ErpUploadFile): void {
  logUpload(`remove: ${file.name}`)
}

function onUploadExceed(files: File[], current: ErpUploadFile[]): void {
  logUpload(`exceed: ${files.map((file) => file.name).join('、')}（当前 ${current.length} 个）`)
}

function createMockFile(name: string, type: string, sizeBytes: number): File {
  return new File([new Uint8Array(sizeBytes)], name, { type })
}

function uploadRoot(which: 'main' | 'manual'): HTMLElement | null {
  return document.querySelector(`[data-sc-upload="${which}"]`)
}

function simulateUploadDrop(which: 'main' | 'manual', files: File[]): void {
  const dropzone = uploadRoot(which)?.querySelector<HTMLElement>('.bz-erp-upload__dropzone')
  if (!dropzone) return
  if (typeof DataTransfer === 'undefined') {
    logUpload('当前浏览器不支持 DataTransfer，无法模拟拖拽')
    return
  }
  const transfer = new DataTransfer()
  for (const file of files) transfer.items.add(file)
  dropzone.dispatchEvent(new DragEvent('dragover', { bubbles: true, cancelable: true, dataTransfer: transfer }))
  dropzone.dispatchEvent(new DragEvent('drop', { bubbles: true, cancelable: true, dataTransfer: transfer }))
}

function simulateUploadPick(which: 'main' | 'manual', files: File[]): void {
  const input = uploadRoot(which)?.querySelector<HTMLInputElement>('input[type="file"]')
  if (!input) return
  if (typeof DataTransfer === 'undefined') {
    logUpload('当前浏览器不支持 DataTransfer，无法模拟选择文件')
    return
  }
  const transfer = new DataTransfer()
  for (const file of files) transfer.items.add(file)
  input.files = transfer.files
  input.dispatchEvent(new Event('change', { bubbles: true }))
}

function simulatePickValid(): void {
  simulateUploadPick('main', [createMockFile('spec.png', 'image/png', 2048)])
}

function simulateDropFail(): void {
  simulateUploadDrop('main', [createMockFile('fail.pdf', 'application/pdf', 2048)])
}

function simulateDropInvalid(): void {
  simulateUploadDrop('main', [
    createMockFile('bad.exe', 'application/octet-stream', 1024),
    createMockFile('big.txt', 'text/plain', 2 * 1024 * 1024),
  ])
}

function simulatePickKeep(): void {
  simulateUploadPick('main', [createMockFile('protected-keep.txt', 'text/plain', 1024)])
}

function simulateManualPick(): void {
  simulateUploadPick('manual', [
    createMockFile('manual-a.txt', 'text/plain', 1024),
    createMockFile('manual-b.pdf', 'application/pdf', 2048),
  ])
}

async function runManualUploadAll(): Promise<void> {
  if (!manualUploadRef.value) return
  logUpload('uploadAll(): 开始上传 manual 队列')
  await manualUploadRef.value.uploadAll()
}

function abortAllUploads(): void {
  mainUploadRef.value?.abort()
  manualUploadRef.value?.abort()
  logUpload('abort(): 已请求取消全部上传中文件')
}

/* ---------- 24. 折叠与导航：BzCollapse / BzMenu 家族 ---------- */
const demoCollapseActive = ref<BzCollapseModelValue>(['base'])
const demoMenuActive = ref<BzMenuIndex>('dashboard')
const demoMenuCollapse = ref(false)
const demoUniqueOpened = ref(true)
const demoMenuLog = ref('待触发：点击菜单条目')
function onDemoMenuSelect(index: BzMenuIndex, keyPath: BzMenuIndex[]): void {
  demoMenuActive.value = index
  demoMenuLog.value = `select → ${index} · 路径 ${keyPath.join(' / ')}`
}

/* ---------- 25. 日期时间：BzDatePicker / BzTimePicker ---------- */
const demoDpDate = ref<BzDatePickerModelValue>('2026-12-26')
const demoDpDateTime = ref<BzDatePickerModelValue>(null)
const demoDpMonth = ref<BzDatePickerModelValue>('2026-12')
const demoDpRange = ref<BzDatePickerModelValue>(['2026-12-01', '2026-12-31'])
const demoDpDateTimeRange = ref<BzDatePickerModelValue>(null)
const demoDpLimited = ref<BzDatePickerModelValue>(null)
const demoDpDisabled = ref<BzDatePickerModelValue>('2026-11-11')
const demoDpReadonly = ref<BzDatePickerModelValue>('2026-11-30')
const demoDpInvalid = ref<BzDatePickerModelValue>(null)
const demoTp = ref<BzTimeModelValue>('08:30:00')
const demoTpMinute = ref<BzTimeModelValue>('14:05')
const demoDpLog = ref('待触发：选择日期或时间')
const disableFuture = (date: Date): boolean => date.getTime() > Date.now()
// ---- 收尾批次（residual）演示态 ----
const demoScrollLog = ref('待触发：滚动 BzScrollbar（rAF 节流，一帧一次）')
const onDemoScroll = (pos: { scrollTop: number; scrollLeft: number }): void => {
  demoScrollLog.value = `scroll → top ${String(pos.scrollTop)} / left ${String(pos.scrollLeft)}`
}
const demoBreadcrumbItems = ref([
  { text: '生产管理', to: '/production' },
  { text: '工单列表', to: '/production/workorder' },
  { text: '工单详情 #WO-2027-0102', noRedirect: false },
])
const demoBreadcrumbLog = ref('待触发：点击层级（BZ 层不触路由，select 交调用方导航）')
function onDemoBreadcrumbSelect(item: { text: string }, index: number): void {
  demoBreadcrumbLog.value = `select[${String(index)}] → ${item.text}`
}
const demoTransferData = ref([
  { key: 'code', label: '物料编码' },
  { key: 'name', label: '物料名称' },
  { key: 'spec', label: '规格型号' },
  { key: 'unit', label: '计量单位', disabled: true },
  { key: 'price', label: '含税单价' },
])
const demoTransferValue = ref<(string | number)[]>(['unit'])
const demoTransferLog = ref('待触发：勾选后点击 → 移入')
function onDemoTransferChange(
  value: (string | number)[],
  direction: 'left' | 'right',
  movedKeys: (string | number)[],
): void {
  demoTransferLog.value = `change ${direction === 'right' ? '移入' : '移出'} ${movedKeys.join('、')} → 右侧 ${value.length} 列`
}
const demoImageUrl = 'data:image/svg+xml;charset=utf-8,%3Csvg xmlns=%22http://www.w3.org/2000/svg%22 width=%22160%22 height=%22120%22%3E%3Crect width=%22160%22 height=%22120%22 fill=%22%23cdd5e0%22/%3E%3Ctext x=%2280%22 y=%2264%22 text-anchor=%22middle%22 font-size=%2214%22 fill=%22%23445%22%3EESOP%3C/text%3E%3C/svg%3E'
const demoImageLog = ref('待触发：点击缩略图开最小预览（蒙层/Esc/× 关闭）')

function onDemoDpChange(value: BzDatePickerModelValue): void {
  const show = (v: BzDateModelValue): string => {
    if (v == null) return '空'
    if (v instanceof Date) return v.toLocaleString('zh-CN', { hour12: false })
    return String(v)
  }
  demoDpLog.value = Array.isArray(value)
    ? `change → ${value.map(show).join(' → ')}`
    : `change → ${show(value)}`
}

/* ---------- 26. 上传：BzUpload（全本地 Mock，零真实网络） ---------- */
const bzFilesText = ref<BzUploadFile[]>([])
const bzFilesPicture = ref<BzUploadFile[]>([])
const bzFilesCard = ref<BzUploadFile[]>([])
const bzFilesDrag = ref<BzUploadFile[]>([])
const bzFilesLimit = ref<BzUploadFile[]>([])
const bzFilesManual = ref<BzUploadFile[]>([])
const bzFilesBig = ref<BzUploadFile[]>([])
const bzUploadLog = ref('待交互：选择/拖入文件观察状态机')
const bzManualUploadRef = ref<InstanceType<typeof BzUpload> | null>(null)

/** 本地 Mock 传输：注入 httpRequest 后组件不发真实请求，进度/成功/失败全部定时器模拟 */
function bzUploadMockRequest(options: BzUploadRequestOptions): { abort: () => void } {
  let percent = 0
  const shouldFail = options.filename.toLowerCase().includes('fail')
  const timer = window.setInterval(() => {
    percent = Math.min(100, percent + 25)
    options.onProgress({ percent })
    if (shouldFail && percent >= 50) {
      window.clearInterval(timer)
      options.onError(new Error('模拟上传失败：服务端 500'))
      return
    }
    if (percent >= 100) {
      window.clearInterval(timer)
      options.onSuccess({ code: 200, data: { url: `mock://${options.filename}` } })
    }
  }, 240)
  return { abort: () => window.clearInterval(timer) }
}

function bzUploadOnChange(file: BzUploadFile): void {
  bzUploadLog.value = `change → ${file.name}（${file.status} · ${file.percentage}%）`
}

function bzUploadOnExceed(files: File[], fileList: BzUploadFile[]): void {
  bzUploadLog.value = `exceed → 本批 ${files.length} 个被整批拒绝（上限 2，当前 ${fileList.length} 个），未入列`
}

/** before-upload：拒绝超过 2MB 的文件（EP 语义：false/reject 直接除名，不进列表） */
function bzUploadBeforeUpload(file: File): boolean {
  if (file.size > 2 * 1024 * 1024) {
    bzUploadLog.value = `before-upload 拒绝 → ${file.name}（${Math.round(file.size / 1024)}KB > 2MB）`
    return false
  }
  return true
}

/** 手动模式：file-list 摘要打印（文件名 · 状态 · 进度） */
const bzManualSummary = computed(() =>
  bzFilesManual.value.length
    ? bzFilesManual.value.map((f) => `${f.name} · ${f.status} · ${f.percentage}%`).join('　|　')
    : '（列表为空：选择文件后点「提交 ready 文件」）',
)

/* ---------- 28. 分页：BzPagination（bz06 专项） ---------- */
const demoPgPage = ref(3)
const demoPgSize = ref(20)
const demoPgBig = ref(1)
const demoPgSize2 = ref(10)
const demoPgPage2 = ref(1)
const demoPgHint = ref('currentPage=3 · pageSize=20')
function onDemoPgChange(payload: { currentPage: number; pageSize: number }): void {
  demoPgHint.value = `currentPage=${payload.currentPage} · pageSize=${payload.pageSize}`
}
</script>

<template>
  <main class="bz-root sc">
    <header class="sc__header">
      <div>
        <h1 class="sc__title">BZ Design System · Showcase</h1>
        <p class="sc__subtitle">Industrial Professional · Light · Adaptive Density</p>
      </div>
      <div class="sc__snapshot">
        <span class="sc__pill">主题：{{ snapshot.theme ?? '未设置' }}</span>
        <span class="sc__pill">密度：{{ densityLabel }}</span>
      </div>
    </header>

    <section class="sc__panel">
      <h2 class="sc__h2">1. 密度切换（Light 主题）</h2>
      <div class="sc__row">
        <BzButton
          v-for="density in BZ_DENSITIES"
          :key="density"
          :variant="snapshot.density === density ? 'primary' : 'secondary'"
          @click="pickDensity(density)"
        >
          {{ density }}
        </BzButton>
        <BzButton variant="text" @click="initLightStandard">applyBzAppearance(Light + standard)</BzButton>
        <BzButton variant="danger" @click="resetDensity">重置为未初始化</BzButton>
      </div>
      <p class="sc__hint">最近一次调用：{{ lastAction }}</p>
      <p v-if="diagnosticsVisible" class="sc__warn">
        当前密度未初始化：控件高度走 40px 诊断性兜底，并描红虚线边框（CSS 结构性诊断）。打开浏览器控制台可见一次
        console.error 提示。
      </p>
    </section>

    <section class="sc__panel">
      <h2 class="sc__h2">2. BzButton</h2>
      <div class="sc__row">
        <BzButton variant="primary" @click="lastAction = 'primary'">primary</BzButton>
        <BzButton variant="secondary" @click="lastAction = 'secondary'">secondary</BzButton>
        <BzButton variant="text" @click="lastAction = 'text'">text</BzButton>
        <BzButton variant="danger" @click="lastAction = 'danger'">danger</BzButton>
      </div>
      <div class="sc__row">
        <BzButton variant="primary">primary（主操作）</BzButton>
        <BzButton>默认（secondary）</BzButton>
        <BzButton variant="text">text（次级）</BzButton>
      </div>
      <div class="sc__row">
        <BzButton disabled>disabled</BzButton>
        <BzButton loading>loading</BzButton>
        <BzButton variant="secondary" loading>loading(secondary)</BzButton>
        <BzButton variant="primary" block>block（占满）</BzButton>
      </div>
      <div class="sc__row">
        <BzButton variant="success">success</BzButton>
        <BzButton variant="warning">warning</BzButton>
        <BzButton variant="info">info</BzButton>
      </div>
      <div class="sc__row">
        <BzButton variant="primary" appearance="plain">plain primary</BzButton>
        <BzButton variant="danger" appearance="plain">plain danger</BzButton>
        <BzButton appearance="plain">plain secondary</BzButton>
        <BzButton variant="primary" appearance="link">link primary</BzButton>
        <BzButton variant="danger" appearance="link">link danger</BzButton>
      </div>
      <div class="sc__row">
        <BzButtonGroup aria-label="表格工具栏">
          <BzButton>新增</BzButton>
          <BzButton>编辑</BzButton>
          <BzButton variant="danger">删除</BzButton>
        </BzButtonGroup>
        <BzIconButton label="刷新" variant="secondary" shape="circle">
          <template #icon><span aria-hidden="true">↻</span></template>
        </BzIconButton>
        <BzIconButton label="缩小" variant="secondary" shape="circle">
          <template #icon><span aria-hidden="true">−</span></template>
        </BzIconButton>
      </div>
      <div class="sc__row">
        <BzButtonGroup block aria-label="底部动作">
          <BzButton variant="secondary">取消</BzButton>
          <BzButton variant="primary">保存</BzButton>
        </BzButtonGroup>
      </div>
      <p class="sc__hint">键盘：Tab 聚焦后 Enter/Space 触发；focus-visible 显示焦点环；loading 时移出 Tab 序列且不可重复触发。</p>
    </section>

    <section class="sc__panel">
      <h2 class="sc__h2">3. BzInput</h2>
      <div class="sc__grid">
        <BzInput id="showcase-input-code" name="showcaseInputCode" v-model="inputText" placeholder="料号" clearable />
        <BzInput id="showcase-input-disabled" name="showcaseInputDisabled" :model-value="inputText" placeholder="disabled" disabled />
        <BzInput id="showcase-input-readonly" name="showcaseInputReadonly" :model-value="inputText" placeholder="readonly" readonly />
        <BzInput id="showcase-input-invalid" name="showcaseInputInvalid" v-model="inputText" :invalid="inputInvalid" placeholder="清空即进入错误态" clearable />
        <BzInput id="showcase-input-maxlength" name="showcaseInputMaxlength" v-model="inputText" :maxlength="20" placeholder="maxlength=20" clearable />
        <BzInput id="showcase-input-autocomplete" name="showcaseInputAutocomplete" v-model="inputText" placeholder="autocomplete=off" autocomplete="off" clearable />
      </div>
      <div class="sc__row">
        <BzInput id="showcase-input-affix" name="showcaseInputAffix" v-model="inputText" placeholder="带前后缀">
          <template #prefix><span class="sc__affix">料号</span></template>
          <template #suffix><span class="sc__affix">单位</span></template>
        </BzInput>
      </div>
      <p class="sc__hint">当前值：{{ inputText || '（空）' }}。尺寸随密度档位（compact 28px / standard 32px / comfortable 36px），BzInput 无独立 size prop。</p>
    </section>

    <section class="sc__panel">
      <h2 class="sc__h2">4. BzDialog（真交互）</h2>
      <div class="sc__row">
        <BzButton variant="primary" @click="dialogOpen = true">打开 Dialog</BzButton>
      </div>
      <p class="sc__hint">
        Teleport 固定挂载到 body；打开时捕获触发点最近的 data-bz-density / data-bz-theme 并复制到弹层根节点。
        ESC / 遮罩 / 关闭按钮 / 焦点恢复均可验证，close 事件携带关闭原因。
      </p>
      <BzDialog
        v-model="dialogOpen"
        title="供应商准入确认"
        size="lg"
        @open="lastAction = 'dialog open'"
        @close="lastAction = 'dialog close: ' + $event"
        @closed="lastAction = 'dialog closed'"
      >
        <p class="sc__body">
          这是一个真实可交互的对话框：打开后若面板内存在 [autofocus]，首焦落在首个可见的 [autofocus] 元素；
          否则焦点落在面板自身（不会默认落到「关闭」按钮）。关闭后同步回到触发按钮；
          打开期间 html 与 body 内联 overflow=hidden，多层共享引用计数，关掉所有弹层才精确还原。
        </p>
        <BzInput
          id="dialog-supplier-field"
          v-model="inputText"
          name="dialogSupplier"
          placeholder="在弹窗里继续输入（原生 autofocus 转发到此输入框）"
          clearable
          autofocus
        />
        <template #footer>
          <BzButton variant="secondary" @click="nestedOpen = true">再开一层</BzButton>
          <BzButton variant="secondary" @click="dialogOpen = false">取消</BzButton>
          <BzButton variant="primary" @click="dialogOpen = false">确定</BzButton>
        </template>
      </BzDialog>
      <BzDialog
        v-model="nestedOpen"
        title="第二层（嵌套）"
        size="sm"
        @open="lastAction = 'nested open'"
        @close="lastAction = 'nested close: ' + $event"
        @closed="lastAction = 'nested closed'"
      >
        <p class="sc__body">
          多层验证：z-index 按栈 order 递增；按一次 ESC 只关这一层，下层保持打开；本层未声明 [autofocus]，
          因此打开时焦点落在面板自身；关闭后焦点回到下层内的「再开一层」按钮。
        </p>
        <template #footer>
          <BzButton variant="primary" @click="nestedOpen = false">关闭本层</BzButton>
        </template>
      </BzDialog>
    </section>

    <section class="sc__panel">
      <h2 class="sc__h2">5. 契约验证台（每次重构后跑一遍）</h2>

      <div class="sc__row">
        <BzButton variant="primary" @click="layer1 = true">打开第一层 Dialog（逐层打开至 3 层）</BzButton>
        <BzButton variant="secondary" @click="localDensityOpen = true">在全局密度下打开弹层（对照）</BzButton>
      </div>
      <p class="sc__hint">
        三层：每层 z-index 递增；一次 ESC 只关栈顶；关闭后焦点回到上一层内的触发按钮。
        compact 容器：弹层 Teleport 到 body 后会继承触发点所在容器的 data-bz-density（局部密度覆盖）。
      </p>

      <div class="sc__local" data-bz-density="compact">
        <span class="sc__hint">这个容器自带 data-bz-density="compact"（全局密度不同也不受影响）</span>
        <div class="sc__row">
          <BzButton variant="secondary" @click="localDensityOpen = true">在 compact 容器内打开弹层</BzButton>
          <BzInput id="local-compact-field" v-model="inputText" name="localCompact" placeholder="容器内输入（紧凑高度）" clearable />
        </div>
      </div>

      <form class="sc__form" @submit.prevent="onDemoSubmit">
        <BzInput
          id="demo-form-field"
          v-model="inputText"
          name="demoFormField"
          placeholder="表单内输入（单字段回车会触发隐式 submit）"
          clearable
        />
        <BzButton>默认 nativeType=button（点击不提交）</BzButton>
        <BzButton variant="text" @click="submitCount = 0">清零计数</BzButton>
        <span class="sc__hint">submit 事件次数：{{ submitCount }}</span>
      </form>
      <p class="sc__hint">
        滚动锁定：打开任意弹层后 html 与 body 的内联 overflow 置为 hidden（模块级引用计数，多层共享计数），
        限制 html/body 滚动；关掉最后一层时精确还原打开前原始 inline overflow（空串用 removeProperty）。
        不写 data-* / class 标记，不做 paddingRight 滚条补偿。
      </p>
      <p class="sc__hint">
        判读口径（实测得出，勿混淆两个契约）：点击 BzButton 永不提交（原生 button，无 submit 语义）；
        但在「表单内只有一个字段、且没有 submit 按钮」时，浏览器会做隐式提交（HTML 规范行为），
        回车依然会触发 submit。表单场景的 Enter 语义属于业务决定，BZ 不代为决定。
      </p>
      <p class="sc__hint">
        Tab 顺序：控制条 → 三个按钮 → 输入框 → 弹层内控件；弹层打开后焦点只在栈顶弹层的可聚焦元素间循环，
        首尾回卷，Shift+Tab 反向循环。
      </p>

      <!-- 三层栈 -->
      <BzDialog v-model="layer1" title="第一层" size="lg">
        <p class="sc__body">栈深 0。</p>
        <template #footer>
          <BzButton variant="secondary" @click="layer2 = true">打开第二层</BzButton>
          <BzButton variant="primary" @click="layer1 = false">关闭第一层</BzButton>
        </template>
      </BzDialog>
      <BzDialog v-model="layer2" title="第二层" size="md">
        <p class="sc__body">栈深 1：按 ESC 只会关掉这一层。</p>
        <template #footer>
          <BzButton variant="secondary" @click="layer3 = true">打开第三层</BzButton>
          <BzButton variant="primary" @click="layer2 = false">关闭第二层</BzButton>
        </template>
      </BzDialog>
      <BzDialog v-model="layer3" title="第三层" size="sm">
        <p class="sc__body">栈深 2：栈顶。关闭后焦点回到第二层的「打开第三层」按钮。</p>
        <template #footer>
          <BzButton variant="primary" @click="layer3 = false">关闭第三层</BzButton>
        </template>
      </BzDialog>

      <!-- 局部密度容器内的弹层 -->
      <BzDialog v-model="localDensityOpen" title="继承 compact 的弹层" size="md">
        <p class="sc__body">
          本弹层挂在 body 上，但打开时捕获了触发点的 data-bz-density="compact"，根节点同步该属性，因此控件走 28px 档。
        </p>
        <BzInput id="compact-dialog-field" v-model="inputText" name="compactDialog" placeholder="紧凑输入" clearable />
        <template #footer>
          <BzButton variant="primary" @click="localDensityOpen = false">关闭</BzButton>
        </template>
      </BzDialog>
    </section>

    <section class="sc__panel">
      <h2 class="sc__h2">6. 状态语义隔离对照（业务状态 vs 交互状态）</h2>
      <p class="sc__hint">
        两条轴刻意不共用令牌：<b>业务状态</b>（草稿 / 待审核 / 已过账 / 已冲销）只从
        <code>--bz-biz-status-*</code> 取值；<b>交互状态</b>（disabled / loading / invalid / readonly）
        只从 <code>--bz-comp-*</code> 与 <code>--bz-color-*</code> 取值。把「待审核」画成黄色控件、
        或把「禁用」当成一种业务状态，都是把两条轴混成一条。
      </p>
      <div class="sc__row">
        <span class="sc__state sc__state--draft">草稿</span>
        <span class="sc__state sc__state--pending">待审核</span>
        <span class="sc__state sc__state--posted">已过账</span>
        <span class="sc__state sc__state--reversed">已冲销</span>
      </div>
      <div class="sc__row">
        <BzButton disabled>disabled（交互态）</BzButton>
        <BzButton loading>loading（交互态）</BzButton>
        <BzInput id="showcase-state-invalid" name="showcaseStateInvalid" :model-value="inputText" :invalid="true" placeholder="invalid（交互态）" />
        <BzInput id="showcase-state-readonly" name="showcaseStateReadonly" :model-value="inputText" readonly placeholder="readonly（交互态）" />
      </div>
    </section>

    <section class="sc__panel">
      <h2 class="sc__h2">7. BzSelect（单选 / 多选 / 可搜索 / 状态）</h2>
      <div class="sc__grid">
        <div class="sc__field">
          <span class="sc__field-label">单选 + clearable</span>
          <BzSelect
            v-model="selectSingle"
            :options="selectOptions"
            clearable
            placeholder="请选择状态"
            @open="logSelect('open')"
            @close="logSelect('close')"
            @clear="logSelect('clear')"
            @change="logSelect('change: ' + String($event))"
          />
        </div>
        <div class="sc__field">
          <span class="sc__field-label">多选 + clearable + filterable</span>
          <BzSelect
            v-model="selectMulti"
            :options="selectOptions"
            multiple
            filterable
            clearable
            placeholder="搜索并多选（最多展示 2 个 chip）"
            @search="logSelect('search: ' + $event)"
            @change="logSelect('multi change: ' + JSON.stringify($event))"
          />
        </div>
        <div class="sc__field">
          <span class="sc__field-label">filterable + 空选项</span>
          <BzSelect
            v-model="selectFilter"
            :options="emptySelectOptions"
            filterable
            clearable
            empty-text="无匹配选项（本地空列表）"
            placeholder="空选项演示"
            @search="logSelect('search(empty): ' + $event)"
          />
        </div>
        <div class="sc__field">
          <span class="sc__field-label">loading（切换按钮）</span>
          <div class="sc__row">
            <BzSelect v-model="selectLoadingValue" :options="selectOptions" :loading="selectLoading" />
            <BzButton  variant="secondary" @click="selectLoading = !selectLoading">
              {{ selectLoading ? '结束 loading' : '模拟 loading' }}
            </BzButton>
          </div>
        </div>
        <div class="sc__field">
          <span class="sc__field-label">disabled</span>
          <BzSelect :model-value="'draft'" :options="selectOptions" disabled />
        </div>
        <div class="sc__field">
          <span class="sc__field-label">readonly</span>
          <BzSelect :model-value="'pending'" :options="selectOptions" readonly />
        </div>
        <div class="sc__field">
          <span class="sc__field-label">invalid</span>
          <BzSelect :model-value="null" :options="selectOptions" invalid placeholder="错误态" />
        </div>
        <div class="sc__field">
          <span class="sc__field-label">option / empty / prefix 插槽</span>
          <BzSelect v-model="selectFilter" :options="selectOptions" placeholder="插槽演示">
            <template #prefix><span class="sc__affix">筛</span></template>
            <template #option="{ option, selected }">
              <span class="sc__select-slot">{{ selected ? '✓ ' : '' }}{{ option.label }}</span>
            </template>
            <template #empty><span>自定义空态</span></template>
          </BzSelect>
        </div>
      </div>
      <p class="sc__hint">最近事件：{{ selectLog }}；历史：{{ selectEvents.join(' | ') || '（无）' }}</p>
      <p class="sc__hint">
        键盘：聚焦 combobox 后 Enter/Space/ArrowDown 打开；↑↓ 循环（跳过禁用项），Home/End 首尾，Enter 选择，Esc 关闭并保持触发器焦点；filterable 打开后焦点进入搜索框。
      </p>
    </section>

    <section class="sc__panel">
      <h2 class="sc__h2">8. BzCheckbox / BzCheckboxGroup / BzRadio / BzRadioGroup</h2>
      <div class="sc__row">
        <BzCheckbox v-model="checkSingle">独立复选框（{{ checkSingle ? '已选' : '未选' }}）</BzCheckbox>
        <BzCheckbox v-model="checkMixed" :indeterminate="true">半选态 indeterminate</BzCheckbox>
        <BzCheckbox v-model="checkControlled">受控同步（{{ checkControlled }}）</BzCheckbox>
        <BzCheckbox :model-value="true" disabled>disabled 已选</BzCheckbox>
        <BzCheckbox :model-value="false" invalid>invalid 错误态</BzCheckbox>
      </div>
      <h3 class="sc__h3">BzCheckboxGroup（role=group，组内自动联动）</h3>
      <div class="sc__row">
        <BzCheckboxGroup v-model="checkGroup" name="inspection">
          <BzCheckbox value="incoming">来料检验</BzCheckbox>
          <BzCheckbox value="process">过程检验</BzCheckbox>
          <BzCheckbox value="final">终检</BzCheckbox>
        </BzCheckboxGroup>
        <span class="sc__hint">选中：{{ checkGroup.join(', ') || '（空）' }}</span>
      </div>
      <div class="sc__row">
        <BzCheckboxGroup v-model="checkGroupDisabled" disabled>
          <BzCheckbox value="incoming">组禁用</BzCheckbox>
          <BzCheckbox value="process">全部不可操作</BzCheckbox>
        </BzCheckboxGroup>
      </div>
      <h3 class="sc__h3">BzRadioGroup（共享 name，方向键跳过 disabled 循环）</h3>
      <div class="sc__row">
        <BzRadioGroup v-model="radioValue" @change="radioLog = 'change: ' + String($event)">
          <BzRadio value="draft">草稿</BzRadio>
          <BzRadio value="standard">标准</BzRadio>
          <BzRadio value="strict" disabled>严格（禁用跳过）</BzRadio>
          <BzRadio value="loose">宽松</BzRadio>
        </BzRadioGroup>
        <span class="sc__hint">选中：{{ String(radioValue) }}；事件：{{ radioLog }}</span>
      </div>
      <div class="sc__row">
        <BzRadioGroup v-model="radioDisabledValue" disabled>
          <BzRadio value="standard">组禁用</BzRadio>
          <BzRadio value="loose">不可操作</BzRadio>
        </BzRadioGroup>
      </div>
      <p class="sc__hint">键盘：Tab 聚焦组内可选项，↑↓←→ 循环移动并选中，Home/End 到首尾；Space 可切换当前项。</p>
    </section>

    <section class="sc__panel">
      <h2 class="sc__h2">9. BzTooltip / BzTag</h2>
      <div class="sc__row">
        <BzTooltip
          content="悬停或聚焦查看提示（hover trigger）"
          :delay="120"
          @open="tooltipLog = 'open(hover)'"
          @close="tooltipLog = 'close(hover)'"
        >
          <span class="sc__tip-target">悬停 / 聚焦查看提示</span>
        </BzTooltip>
        <BzTooltip
          content="仅聚焦与点击触发的提示"
          trigger="focus"
          placement="bottom"
          :delay="0"
          @open="tooltipLog = 'open(focus)'"
          @close="tooltipLog = 'close(focus)'"
        >
          <span class="sc__tip-target">focus trigger</span>
        </BzTooltip>
        <BzTooltip
          content="点击切换，外部点击或 Escape 关闭"
          trigger="click"
          placement="right"
          @open="tooltipLog = 'open(click)'"
          @close="tooltipLog = 'close(click)'"
        >
          <span class="sc__tip-target">click trigger</span>
        </BzTooltip>
        <BzTooltip trigger="click" interactive placement="left" :delay="100">
          <template #content>
            <span>
              可交互 content 插槽
              <BzButton  @click="tooltipLog = '浮层按钮点击'">浮层按钮</BzButton>
            </span>
          </template>
          <span class="sc__tip-target">可交互提示（content slot）</span>
        </BzTooltip>
        <BzTooltip content="禁用时不显示" disabled>
          <span class="sc__tip-target">disabled tooltip</span>
        </BzTooltip>
      </div>
      <p class="sc__hint">最近事件：{{ tooltipLog }}。浮层 Teleport 到 body 并继承触发点外观；Escape 关闭并阻止冒泡。</p>

      <h3 class="sc__h3">BzTag（六种 tone / closable / disabled）</h3>
      <div class="sc__row">
        <BzTag v-for="tag in tagItems" :key="tag.id" :tone="tag.tone" closable @close="removeTag(tag.id)">
          {{ tag.label }}
        </BzTag>
        <BzTag tone="primary" close-label="删除主标签" @close="tagLog = 'close: 自定义 closeLabel'">
          自定义 closeLabel
        </BzTag>
        <BzTag tone="neutral" closable disabled>disabled（不渲染关闭按钮）</BzTag>
      </div>
      <p class="sc__hint">最近事件：{{ tagLog }}。关闭按钮点击阻止冒泡；disabled 时 aria-disabled=true 且无关闭按钮。</p>
    </section>

    <section class="sc__panel">
      <h2 class="sc__h2">10. BzForm / BzFormItem（同步 + 异步校验）</h2>
      <div class="sc__row">
        <BzButton  variant="secondary" @click="fillValidForm">填入合法值</BzButton>
        <BzButton  variant="secondary" @click="fillTakenForm">填入 TAKEN（异步冲突）</BzButton>
        <BzButton  variant="secondary" @click="runFormValidate">外部 validate()</BzButton>
        <BzButton  variant="secondary" @click="runClearValidate">clearValidate()</BzButton>
        <BzButton  variant="secondary" @click="runResetFields">resetFields()</BzButton>
      </div>
      <BzForm
        ref="formRef"
        :model="formModel"
        :rules="formRules"
        label-width="110px"
        @submit="onFormSubmit"
        @invalid="onFormInvalid"
      >
        <BzFormItem prop="code" label="物料编码" hint="必填 + pattern：MAT-1234（失焦 / 提交校验）">
          <BzInput id="form-code" v-model="formModel.code" name="code" placeholder="MAT-0001" clearable />
        </BzFormItem>
        <BzFormItem prop="batch" label="批次号" hint="必填 + 长度 2-6 位（min / max）">
          <BzInput id="form-batch" v-model="formModel.batch" name="batch" placeholder="A1" clearable />
        </BzFormItem>
        <BzFormItem prop="asyncCode" label="异步编码" hint="validator 320ms 异步校验；输入 TAKEN 返回冲突，快速改值可验证竞态保护">
          <BzInput id="form-async-code" v-model="formModel.asyncCode" name="asyncCode" placeholder="OK-01 / TAKEN" clearable />
        </BzFormItem>
        <div class="sc__row">
          <BzButton variant="primary" native-type="submit">提交表单</BzButton>
          <BzButton variant="secondary" @click="runResetFields">resetFields（按钮）</BzButton>
        </div>
      </BzForm>
      <p class="sc__log">formLog：{{ formLog }}</p>
      <p class="sc__hint">error keys：{{ Object.keys(formErrors).join(', ') || '无' }}</p>
      <p class="sc__hint">
        非法提交：聚焦首个错误控件并 emit invalid(errors)；合法提交：emit submit(model)。
        失焦产生错误后输入框 aria-invalid=true 且 aria-describedby 指向错误节点；clearValidate 清除错误，resetFields 还原挂载时初始值。
      </p>
    </section>

    <section class="sc__panel">
      <h2 class="sc__h2">11. ErpStatus / ErpDictTag</h2>
      <div class="sc__row">
        <span v-for="status in statusKeys" :key="status" class="sc__status-item">
          <ErpStatus :status="status" />
          <span class="sc__field-label">{{ status }}</span>
        </span>
        <ErpStatus status="custom_state" />
        <ErpStatus status="approved" domain="purchase" />
        <ErpStatus status="completed" label="验收完成" />
      </div>
      <ScopedStatusDemo>
        <ErpStatus status="approved" domain="purchase" />
      </ScopedStatusDemo>
      <p class="sc__hint">
        默认注册表：draft/pending/approved/completed/rejected/cancelled；approved 固定 info tone；
        未知状态 neutral 并显示原值；非 common 域不回退默认注册表（domain=purchase 显示原值 + neutral）；
        label 覆盖只改文案不改 tone；上方最后一项由局部 provider 接管为「已审批 / success / ✓」。
      </p>
      <h3 class="sc__h3">ErpDictTag（options / separator / 0 / false / provider / 空值）</h3>
      <div class="sc__row">
        <ErpDictTag value="enabled,disabled" :options="dictOptions" />
        <ErpDictTag :value="['enabled', 0, false]" :options="dictOptions" />
        <ErpDictTag value="enabled|disabled|ghost|phantom" separator="|" :options="dictOptions" />
        <ErpDictTag value="enabled|disabled" separator="" :options="dictOptions" />
        <ErpDictTag value="enabled,ghost" :options="dictOptions" :show-value="false" />
        <ErpDictTag :value="0" :options="dictOptions" />
        <ErpDictTag :value="false" :options="dictOptions" />
        <ErpDictTag value="done" dict-type="order_status" :provider="dictProvider" />
        <ErpDictTag :value="null" :options="dictOptions" />
      </div>
      <p class="sc__hint">
        未匹配项合并为一个 neutral 标签；showValue=false 时不输出未匹配项；separator 空串不拆分；
        options 优先于 provider；0/false 为有效值；空值不渲染标签。
      </p>
    </section>

    <section class="sc__panel">
      <h2 class="sc__h2">12. ErpDataTable / ErpPagination</h2>
      <div class="sc__row">
        <BzButton  variant="secondary" @click="toggleTableLoading">
          {{ tableLoading ? '结束 loading' : '切换 loading' }}
        </BzButton>
        <BzButton  variant="secondary" @click="toggleTableError">
          {{ tableError ? '清除 error' : '切换 error' }}
        </BzButton>
        <BzButton  variant="secondary" @click="toggleTableEmpty">
          {{ showEmptyTable ? '恢复数据' : '切换空数据' }}
        </BzButton>
        <BzButton  variant="secondary" @click="paginationDisabled = !paginationDisabled">
          {{ paginationDisabled ? '启用分页' : '禁用分页' }}
        </BzButton>
      </div>
      <p class="sc__hint">
        最后操作：{{ tableLog }}；已选行：{{ selectedKeys.join(', ') || '（无）' }}；
        分页 change 次数：{{ pageChangeCount }}；当前 page={{ tablePage }} / pageSize={{ tablePageSize }}
      </p>
      <ErpDataTable
        aria-label="物料库存演示表"
        :data="tableRows"
        :columns="tableColumns"
        :loading="tableLoading"
        :error="tableError"
        :selectable="true"
        :selected-row-keys="selectedKeys"
        :row-selectable="rowSelectable"
        row-key="id"
        loading-text="正在加载库存…"
        error-text="加载失败"
        retry-text="重新加载"
        empty-text="暂无库存数据"
        @update:selectedRowKeys="onTableSelectedKeys"
        @selection-change="onTableSelectionChange"
        @sort-change="onTableSortChange"
        @row-click="onTableRowClick"
        @retry="onTableRetry"
      >
        <template #header-amount>金额（含税）</template>
        <template #cell-name="{ value }"><span class="sc__cell-strong">{{ value }}</span></template>
      </ErpDataTable>
      <div class="sc__pagination">
        <ErpPagination
          :total="tableTotal"
          :page="tablePage"
          :page-size="tablePageSize"
          :page-sizes="[4, 8, 20]"
          :show-total="true"
          :show-jumper="true"
          :loading="tableLoading"
          :disabled="paginationDisabled"
          @update:page="onTablePageUpdate"
          @update:pageSize="onTablePageSizeUpdate"
          @change="onTablePageChange"
        />
      </div>
      <p class="sc__hint">
        点击「物料编码 / 物料名称 / 数量 / 金额 / 入库日期」排序按钮循环 asc→desc→none（本地排序，aria-sort 同步）；
        「外部评分」为 sortable:'custom'，点击只 emit sort-change 并更新 aria-sort，不改变当前页本地顺序。
        row-click 参数为排序后行索引；第 4 行 locked=true 不可选，全选会自动排除它并呈半选态。
        pageSize 变更会回到第 1 页且只触发一次 change；跳页输入非法值失焦/Enter 会恢复当前页。
      </p>
    </section>

    <section class="sc__panel">
      <h2 class="sc__h2">13. ErpQueryPanel</h2>
      <ErpQueryPanel
        :loading="queryLoading"
        :columns="3"
        title="生产工单查询"
        @search="onQuerySearch"
        @reset="onQueryReset"
        @expand-change="onQueryExpand"
      >
        <div class="sc__field">
          <span class="sc__field-label">工单号</span>
          <BzInput id="query-code" v-model="queryCode" name="queryCode" placeholder="如 WO-0001" clearable />
        </div>
        <div class="sc__field">
          <span class="sc__field-label">物料 / 关键字</span>
          <BzInput id="query-keyword" v-model="queryKeyword" name="queryKeyword" placeholder="单行输入 Enter 触发查询" clearable />
        </div>
        <div class="sc__field">
          <span class="sc__field-label">负责人（仅前端占位）</span>
          <BzInput id="query-owner" model-value="" name="queryOwner" placeholder="无绑定演示" readonly />
        </div>
        <template #advanced>
          <div class="sc__field">
            <span class="sc__field-label">状态</span>
            <BzSelect v-model="queryStatus" :options="queryOptions" clearable placeholder="请选择状态" />
          </div>
          <div class="sc__field">
            <span class="sc__field-label">备注（textarea：Enter 换行不提交）</span>
            <textarea
              id="query-remark"
              v-model="queryRemark"
              name="queryRemark"
              class="sc__textarea"
              rows="2"
              placeholder="输入备注后按 Enter 换行，不应触发查询"
            ></textarea>
          </div>
          <div class="sc__field">
            <span class="sc__field-label">扩展条件占位</span>
            <BzInput id="query-extra" model-value="" name="queryExtra" placeholder="仅演示高级区展开" readonly />
          </div>
        </template>
        <template #actions>
          <BzButton variant="text"  @click="queryLog = 'actions slot 点击（本地占位）'">列设置（占位）</BzButton>
        </template>
      </ErpQueryPanel>
      <p class="sc__log">queryLog：{{ queryLog }}</p>
      <p class="sc__hint">
        search #{{ querySearchCount }} / reset #{{ queryResetCount }}。查询按钮 loading 期间再次点击或回车不会重复发起；
        reset 仅 emit reset，由父级清空查询条件；展开/收起会 emit expand-change 并维护 aria-expanded / aria-controls。
        高级区默认折叠，展开后进行单行输入 Enter 与 textarea Enter 对比。
      </p>
    </section>

    <section class="sc__panel">
      <h2 class="sc__h2">14. ErpUpload（全本地 Mock 上传）</h2>
      <div class="sc__row">
        <BzButton  variant="secondary" @click="simulatePickValid">模拟选择 spec.png</BzButton>
        <BzButton  variant="secondary" @click="simulateDropFail">模拟拖入 fail.pdf（失败）</BzButton>
        <BzButton  variant="secondary" @click="simulateDropInvalid">模拟超限 / 类型不符</BzButton>
        <BzButton  variant="secondary" @click="simulatePickKeep">模拟选择 keep 文件（拒绝移除）</BzButton>
        <BzButton  variant="secondary" @click="abortAllUploads">abort() 全部取消</BzButton>
      </div>
      <p class="sc__hint">
        以上按钮通过浏览器 DataTransfer + File 构造并派发真实 change/drop DOM 事件；request 为本地 Promise（无 fetch / XMLHttpRequest / 网络请求）。
      </p>
      <div data-sc-upload="main">
        <ErpUpload
          ref="mainUploadRef"
          v-model="uploadFiles"
          accept=".txt,.pdf,.png"
          multiple
          :max-count="3"
          :max-size-mb="1"
          :request="mockUploadRequest"
          :before-upload="uploadBeforeUpload"
          :before-remove="uploadBeforeRemove"
          @success="onUploadSuccess"
          @error="onUploadError"
          @remove="onUploadRemove"
          @exceed="onUploadExceed"
        />
      </div>
      <p class="sc__hint">主区 auto-upload=true：modelValue 数量 {{ uploadFiles.length }}；上传中可点击文件行「取消」或上方 abort()。</p>

      <div class="sc__row">
        <BzButton  variant="secondary" @click="simulateManualPick">manual：模拟选择 2 个文件</BzButton>
        <BzButton variant="primary" @click="runManualUploadAll">manual：uploadAll()</BzButton>
        <BzButton  variant="secondary" @click="abortAllUploads">manual：abort()</BzButton>
      </div>
      <div data-sc-upload="manual">
        <ErpUpload
          ref="manualUploadRef"
          v-model="manualFiles"
          accept=".txt,.pdf,.png"
          multiple
          :auto-upload="false"
          :request="mockUploadRequest"
        />
      </div>
      <p class="sc__hint">manual 区 auto-upload=false：选择后为「待上传」，调用 uploadAll() 后才开始；modelValue 数量 {{ manualFiles.length }}。</p>

      <div class="sc__row">
        <ErpUpload disabled :show-file-list="false" />
      </div>
      <p class="sc__log">uploadEvent：{{ uploadLog }}</p>
      <p class="sc__hint">
        键盘：Tab 聚焦拖拽区（role=button），Enter/Space 打开文件选择；支持真实拖拽高亮 dropzone。
        文件校验：accept / maxSizeMb / maxCount 不合法时显示 aria-live=assertive 提示并 emit exceed；
        beforeUpload 返回 false 跳过；beforeRemove 拒绝时不移除；取消后不再触发 success。
        成功链接 target=_blank 且 rel=noopener noreferrer，URL 使用 data: 本地占位。
      </p>
    </section>

    <section class="sc__panel">
      <h2 class="sc__h2">15. 补齐展示：BzSwitch / BzTextarea / BzInputNumber / BzBadge / BzIcon / BzIconButton / BzPopover / BzTreeSelect</h2>
      <p class="sc__hint">
        本节的唯一目的是把此前未进 Showcase 的 8 个基础件补齐，使 Showcase 覆盖 20/20；不新增任何组件能力。
      </p>

      <h3 class="sc__h3">BzSwitch（原生 button[role=switch]，无第三方依赖）</h3>
      <div class="sc__row">
        <BzSwitch v-model="switchBasic">启用</BzSwitch>
        <BzSwitch v-model="switchAutoPost" @change="switchLog = 'change: ' + String($event)">审核后自动过账</BzSwitch>
        <BzSwitch :model-value="true" disabled>disabled 已开</BzSwitch>
        <span class="sc__hint">值：{{ switchBasic }} · 事件：{{ switchLog }}</span>
      </div>
      <p class="sc__hint">键盘：Tab 聚焦，Space / Enter 切换；role=switch 与 aria-checked 同步；disabled 不进 Tab 序列。</p>

      <h3 class="sc__h3">BzTextarea（autosize 用原生 scrollHeight，不引第三方自适应库）</h3>
      <div class="sc__row">
        <BzTextarea v-model="textareaNote" :rows="3" aria-label="检验备注" placeholder="检验备注" />
        <BzTextarea v-model="textareaAuto" :autosize="{ minRows: 2, maxRows: 5 }" aria-label="自动增高" placeholder="多行自动增高" />
      </div>
      <div class="sc__row">
        <BzTextarea :model-value="'只读内容：可见不可改'" readonly :rows="2" aria-label="只读态" />
        <BzTextarea :model-value="'禁用内容'" disabled :rows="2" aria-label="禁用态" />
      </div>
      <p class="sc__hint">三档密度只影响字号与内距，不改变行数；只读与禁用都不接受输入，但语义不同（readonly 仍可复制、可聚焦）。</p>

      <h3 class="sc__h3">BzInputNumber（控件高度与内距同 BzInput / BzButton，随密度三档）</h3>
      <div class="sc__row">
        <BzInputNumber v-model="numQty" :min="0" :max="999" :step="1" aria-label="数量" />
        <BzInputNumber v-model="numPrice" :precision="2" :step="0.5" :min="0" aria-label="单价" />
        <BzInputNumber :model-value="5" disabled aria-label="禁用态" />
        <span class="sc__hint">数量：{{ numQty ?? 'null' }} · 单价：{{ numPrice ?? 'null' }}</span>
      </div>
      <p class="sc__hint">边界：min / max 在失焦与步进时钳制，precision 走四舍五入；清空提交 null 而不是 0。</p>

      <h3 class="sc__h3">BzBadge（默认装饰 aria-hidden；给 label 才朗读）</h3>
      <div class="sc__row">
        <span class="sc__badge-cell"><BzBadge :value="badgeCount"><BzButton variant="secondary">待办审批</BzButton></BzBadge></span>
        <span class="sc__badge-cell"><BzBadge :value="120" :max="99"><BzButton variant="secondary">超上限钳制</BzButton></BzBadge></span>
        <span class="sc__badge-cell"><BzBadge is-dot><BzButton variant="secondary">有更新</BzButton></BzBadge></span>
        <span class="sc__badge-cell"><BzBadge :value="3" label="3 条未读"><BzButton variant="secondary">可朗读</BzButton></BzBadge></span>
      </div>
      <p class="sc__hint">尺寸全部来自 --bz-comp-tag-* 与间距令牌，因此三档密度下徽章不会与宿主控件高度脱节；is-dot 与 value 同时给出时以点为先。</p>

      <h3 class="sc__h3">BzIcon / BzIconButton（字形库 BLOCKED_BY EP-10-03，本批只落「图标位」）</h3>
      <div class="sc__row">
        <BzIcon name="search" />
        <BzIcon name="refresh" :size="20" />
        <BzIcon name="info" :decorative="false" label="提示" />
        <BzIconButton name="search" label="搜索" variant="secondary" />
        <BzIconButton name="refresh" label="刷新" variant="primary" />
        <BzIconButton name="delete" label="删除" variant="danger" disabled />
      </div>
      <p class="sc__hint">
        BzIcon 只输出占位与 data-icon-name / data-blocked-by，不渲染真实字形（EP-10-03 已否决合并，字形库未定案）；
        BzIconButton 是 BzButton 的 iconOnly 形态薄壳，可访问名 label 是必填 prop，不含第二份可访问性逻辑。
      </p>

      <h3 class="sc__h3">BzPopover（非模态 panel role=dialog：点击外部 / Esc 关闭）</h3>
      <div class="sc__row">
        <BzPopover v-model="popoverOpen" placement="bottom" aria-label="批量操作">
          <template #reference>
            <BzButton variant="secondary">批量操作</BzButton>
          </template>
          <div class="sc__row">
            <BzButton variant="text" @click="popoverLog = '导出所选'">导出所选</BzButton>
            <BzButton variant="text" @click="popoverLog = '打印标签'">打印标签</BzButton>
          </div>
        </BzPopover>
        <BzPopover trigger="hover" placement="top" aria-label="悬停说明">
          <template #reference>
            <span class="sc__tip-target">悬停触发</span>
          </template>
          <p class="sc__hint">hover 触发的可交互面板</p>
        </BzPopover>
        <span class="sc__hint">受控开合：{{ popoverOpen }} · 最近动作：{{ popoverLog }}</span>
      </div>
      <p class="sc__hint">
        与 BzTooltip 的分工：tooltip 是非交互说明文本，popover 承载可交互内容；panel 不做焦点陷阱与滚动锁（非模态），
        Esc 关闭并把焦点还给触发器。
      </p>

      <h3 class="sc__h3">BzTreeSelect（选择器壳 + BzTree 面板：逐层展开渲染，取值键 fields.value &gt; node-key &gt; value-key）</h3>
      <div class="sc__row">
        <BzTreeSelect v-model="treeValue" :data="treeData" placeholder="选择产线 / 工位" />
        <BzTreeSelect v-model="treeMulti" :data="treeData" multiple placeholder="多选工位" />
        <BzTreeSelect :data="treeEmpty" empty-text="该车间暂无工位" placeholder="空数据" />
        <BzTreeSelect v-model="orgTreeValue" :data="orgTreeData" :fields="orgTreeFields" placeholder="字段重映射（EP :props 同形）" />
        <BzTreeSelect
          v-model="orgTreeStrict"
          :data="orgTreeData"
          :fields="orgTreeFields"
          check-strictly
          placeholder="check-strictly：父节点可独立入值"
        />
        <span class="sc__hint">
          单选：{{ String(treeValue ?? 'null') }} · 多选：{{ treeMulti.join(', ') || '（空）' }} · 映射：{{ String(orgTreeValue ?? 'null') }} · 严格：{{ String(orgTreeStrict ?? 'null') }}
        </span>
      </div>
      <p class="sc__hint">
        键盘：↑↓ 移动、→ / ← 展开收拢、Home / End 到首尾、Enter 取当前行、Esc 关闭并把焦点还给触发框。
        未开复选框时只有叶子可入值，点父节点行只展开（EP onNodeClick 同口径）；check-strictly 下父节点可独立入值且行点击不再展开。
        打开面板会自动展开「已选值的父链」，折叠层级里的选中项照样回显标签。
      </p>
    </section>

    <footer class="sc__footer">
      <span>BZ 组件零 Element Plus 依赖：本页未引入其组件、指令与样式（详见隔离扫描门禁）。</span>
      <span>当前外观：{{ snapshot.theme ?? '—' }} / {{ densityLabel }}</span>
    </footer>
  </main>

    <section class="sc__panel">
      <h2 class="sc__h2">16. BzEmpty（ARCH-01-01：把「空」当状态，不当加载态）</h2>
      <p class="sc__hint">
        四类空状态：默认空数据 / 搜索无结果 / 无权限 / 异常。插图边长只是展示尺寸，不是尺寸档位：
        缺省值随三档密度派生（compact 60 / standard 72 / comfortable 80，来自 --bz-comp-empty-image-size），
        显式 image-size 只作上限，实际渲染 = min(imageSize, density 上限)。
        加载态不在此列——现网 62 处 description="加载中…" 属历史误用，迁移时改为真正的加载表达。
      </p>

      <h3 class="sc__h3">案例 1–2：默认密度派生（compact / comfortable 切换后观察插图与间距）</h3>
      <div class="sc__row">
        <BzEmpty class="sc__empty-cell" description="还没有任何工艺路线" />
        <BzEmpty class="sc__empty-cell" description="当前密度下的默认插图边长" />
      </div>

      <h3 class="sc__h3">案例 3：搜索无结果（state=search，文案与图标语义由状态决定）</h3>
      <div class="sc__row">
        <BzEmpty class="sc__empty-cell" state="search" description="换个料号或清空筛选再试" />
      </div>

      <h3 class="sc__h3">案例 4：无权限（state=forbidden，标题进入可访问名称）</h3>
      <div class="sc__row">
        <BzEmpty class="sc__empty-cell" state="forbidden" description="请联系系统管理员分配角色" />
      </div>

      <h3 class="sc__h3">案例 5：异常 + 操作区（action 事件，插槽优先）</h3>
      <div class="sc__row">
        <BzEmpty
          class="sc__empty-cell"
          state="error"
          description="工单明细加载失败，可重试"
          action-text="重新加载"
          @action="emptyActionLog = 'action: 重新加载'"
        />
        <span class="sc__hint">最近动作：{{ emptyActionLog }}</span>
      </div>

      <h3 class="sc__h3">案例 6：显式上限（image-size=48 不得超过显式值，也不得突破密度上限）</h3>
      <div class="sc__row">
        <BzEmpty class="sc__empty-cell" description="image-size=48 的上限效果" :image-size="48" />
        <BzEmpty class="sc__empty-cell" description="不传 image-size，走当前密度缺省" />
      </div>

      <h3 class="sc__h3">案例 7：插槽（icon / title / description / action 四段各自可替换）</h3>
      <div class="sc__row">
        <BzEmpty class="sc__empty-cell" state="search">
          <template #icon><span class="sc__hint">[自定义插图位]</span></template>
          <template #title>自定义标题</template>
          <template #description>description 插槽优先于 prop</template>
          <template #action>
            <BzButton variant="secondary" @click="emptyActionLog = 'action: 插槽按钮'">清空筛选</BzButton>
          </template>
        </BzEmpty>
      </div>
      <p class="sc__hint">
        无业务 API、无浏览器全局依赖、无 IO；容器 role=status，插图 aria-hidden，操作区只在给了 action-text 或 action 插槽时渲染。
      </p>
    </section>

    <section class="sc__panel">
      <h2 class="sc__h2">17. wave-2 输入件：BzSlider / BzColorPicker / BzCheckTag</h2>
      <p class="sc__hint">
        替代 EP 实测用量的三个输入件：el-slider（构建器 span 配置）、el-color-picker（主题色 / 开关色 / 打印元素色）、
        el-check-tag（ESOP 异常筛选片）。均为零第三方依赖、纯令牌驱动，键盘与读屏语义见各组件头注释。
      </p>

      <h3 class="sc__h3">BzSlider（role=slider，方向键 ±step、PgUp/PgDn ±10%、Home/End 直达极值）</h3>
      <div class="sc__row">
        <span class="sc__hint" style="width: 6em">栅格 span {{ spanValue }}</span>
        <BzSlider v-model="spanValue" :min="1" :max="24" :marks="[12]" aria-label="布局跨度" style="flex: 1" />
      </div>
      <div class="sc__row">
        <span class="sc__hint" style="width: 6em">区间 {{ rangeValue }}</span>
        <BzSlider v-model="rangeValue" range :aria-label="['区间下限', '区间上限']" style="flex: 1" />
      </div>
      <div class="sc__row">
        <span class="sc__hint" style="width: 6em">禁用</span>
        <BzSlider v-model="sliderDisabled" disabled aria-label="禁用滑块" style="flex: 1" />
      </div>

      <h3 class="sc__h3">BzColorPicker（原生取色 + 预设板；change 仅确认时触发）</h3>
      <div class="sc__row">
        <BzColorPicker v-model="colorTheme" :predefine="['#1D4ED8', '#1E40AF', '#3B82F6', '#059669', '#D97706', '#DC2626']" @change="colorLog = 'change: ' + String($event)" />
        <BzColorPicker v-model="colorEmpty" aria-label="主题强调色" />
        <BzColorPicker model-value="#3b82f6" disabled />
        <span class="sc__hint">最近确认：{{ colorLog }}</span>
      </div>

      <h3 class="sc__h3">BzCheckTag（button[aria-pressed] 筛选片；选中态 = 勾选图标 + 字重 + 主色边框，不只靠颜色）</h3>
      <div class="sc__row">
        <BzCheckTag v-model:checked="filterChecked">仅看异常</BzCheckTag>
        <BzCheckTag :checked="true">已选中标签</BzCheckTag>
        <BzCheckTag>未选中</BzCheckTag>
        <BzCheckTag :checked="true" disabled>禁用选中</BzCheckTag>
      </div>
    </section>

    <section class="sc__panel">
      <h2 class="sc__h2">18. 布局与文本：BzSpace / BzDivider / BzCard / BzText / BzLink</h2>
      <p class="sc__hint">
        间距一律来自 --bz-space-* 档位（size 三档），不允许业务页写 margin/padding 字面值；文本件只表达语义色调，
        业务状态色仍走 --bz-biz-status-*。
      </p>

      <h3 class="sc__h3">BzSpace（size=tight / normal / loose，wrap + separator）</h3>
      <BzSpace wrap size="normal" separator="/">
        <BzButton variant="primary">查询</BzButton>
        <BzButton variant="secondary">重置</BzButton>
        <BzButton variant="text">高级</BzButton>
      </BzSpace>
      <div class="sc__row">
        <BzSpace direction="vertical" alignment="start" size="tight">
          <BzText tone="info">纵向紧凑档：表单右侧辅助说明</BzText>
          <BzText tone="info">第二行仍保持 tight 间距</BzText>
        </BzSpace>
      </div>

      <h3 class="sc__h3">BzDivider（横向带文案 / 竖向分隔行内元素）</h3>
      <BzDivider content-position="left">基础信息</BzDivider>
      <div class="sc__row">
        <BzText>编辑</BzText>
        <BzDivider direction="vertical" />
        <BzText>复制</BzText>
        <BzDivider direction="vertical" />
        <BzText tone="danger">删除</BzText>
      </div>
      <BzDivider dashed />

      <h3 class="sc__h3">BzCard（header / footer 插槽；shadow=always / hover / never）</h3>
      <div class="sc__row">
        <BzCard header="物料概览" shadow="always" style="flex: 1; min-width: 16em">
          <BzText>MAT-0001 · 不锈钢板 2.0mm</BzText>
          <template #footer>
            <BzSpace size="tight">
              <BzButton variant="text">查看库存</BzButton>
              <BzButton variant="text">编辑</BzButton>
            </BzSpace>
          </template>
        </BzCard>
        <BzCard header="悬停才投影" shadow="hover" style="flex: 1; min-width: 16em">
          <BzText tone="info">hover 投影适合卡片列表，never 适合嵌套在表格单元格内。</BzText>
        </BzCard>
      </div>

      <h3 class="sc__h3">BzText / BzLink（语义色 + 截断 + 外链可达语义）</h3>
      <div class="sc__row">
        <BzText tone="normal">正文</BzText>
        <BzText tone="primary">主色</BzText>
        <BzText tone="success">成功</BzText>
        <BzText tone="warning">警告</BzText>
        <BzText tone="danger">危险</BzText>
        <BzText tone="info">次要</BzText>
        <BzText bold size="lg">大号加粗</BzText>
      </div>
      <div class="sc__row">
        <BzText truncated style="max-width: 18em">
          超长物料名称：不锈钢板 2.0×1220×2440 表面 2B 处理 分条料 附材质证明书与炉号追溯码
        </BzText>
      </div>
      <div class="sc__row">
        <BzText :line-clamp="2" style="max-width: 24em">
          多行截断演示：工艺路线说明会在两行后折叠，避免出现半行文字被裁切。工艺路线说明会在两行后折叠。
        </BzText>
      </div>
      <div class="sc__row">
        <BzLink href="#bz-link-target" @click="popoverLog = 'BzLink 点击'">站内锚点</BzLink>
        <BzLink tone="primary" href="https://vuejs.org" external>外部文档（新标签 + rel 安全）</BzLink>
        <BzLink tone="danger" underline="never" disabled>禁用链接</BzLink>
      </div>
    </section>

    <section class="sc__panel">
      <h2 class="sc__h2">19. 数据展示：BzTable / BzTableColumn / BzTabs / BzDescriptions</h2>
      <p class="sc__hint">
        BzTable 覆盖 el-table 实测高频属性（data / border / stripe / loading / empty-text / row-key / height /
        highlight-current-row / show-summary）与 el-table-column 的 type=selection|index|expand；
        刻意不做 size（D17：尺寸单轴由 data-bz-density 提供）。
      </p>

      <h3 class="sc__h3">BzTable（选择列 + 排序 + 单元格插槽 + 当前行高亮）</h3>
      <BzTable
        :data="bzTableRows"
        row-key="code"
        border
        stripe
        highlight-current-row
        max-height="260"
        @selection-change="tableSelection = $event"
        @current-change="onRowCurrent"
        @sort-change="onSortChange"
      >
        <BzTableColumn type="selection" width="46" />
        <BzTableColumn prop="code" label="物料编码" min-width="130" />
        <BzTableColumn prop="name" label="物料名称" min-width="180" show-overflow-tooltip />
        <BzTableColumn prop="qty" label="库存" width="100" align="right" sortable />
        <BzTableColumn label="质检状态" width="110">
          <template #default="{ row }">
            <BzTag :tone="rowTone(row)">{{ String(row.status) }}</BzTag>
          </template>
        </BzTableColumn>
      </BzTable>
      <p class="sc__hint">
        选中 {{ tableSelection.length }} 行 · 排序 {{ tableSortLog }} · 当前行 {{ currentRowLog }}
      </p>

      <h3 class="sc__h3">BzTabs（variant=line / card / border-card，closable + lazy）</h3>
      <BzTabs v-model="currentTab" variant="border-card" closable @tab-remove="tabRemoveLog = String($event)">
        <BzTabPane label="基本信息" name="base">
          <BzText>名称、编码、单位等主档字段。</BzText>
        </BzTabPane>
        <BzTabPane label="工艺参数" name="craft">
          <BzText>工序、工时、BOM 快照。</BzText>
        </BzTabPane>
        <BzTabPane label="质检记录" name="qc" lazy>
          <BzText>懒挂载：首次激活才渲染。</BzText>
        </BzTabPane>
        <BzTabPane label="禁用页" name="off" disabled>
          <BzText>不可达</BzText>
        </BzTabPane>
      </BzTabs>
      <p class="sc__hint">当前页 {{ currentTab }} · 最近移除 {{ tabRemoveLog }}</p>

      <h3 class="sc__h3">BzDescriptions（border / 垂直方向 / span 跨列 / 空值占位）</h3>
      <BzDescriptions title="物料主档" :column="3" border label-width="7em">
        <BzDescriptionsItem label="物料编码">MAT-0001</BzDescriptionsItem>
        <BzDescriptionsItem label="规格">2.0×1220×2440</BzDescriptionsItem>
        <BzDescriptionsItem label="单位">张</BzDescriptionsItem>
        <BzDescriptionsItem label="供应商" :span="2">宁波材料集团有限公司</BzDescriptionsItem>
        <BzDescriptionsItem label="备注" />
      </BzDescriptions>
      <div style="height: var(--bz-space-gap-base)"></div>
      <BzDescriptions :column="2" direction="vertical">
        <BzDescriptionsItem label="创建人">张伟</BzDescriptionsItem>
        <BzDescriptionsItem label="最后更新">2026-12-30 14:22</BzDescriptionsItem>
      </BzDescriptions>
    </section>

    <section class="sc__panel">
      <h2 class="sc__h2">20. 流程与时间线：BzSteps / BzStep / BzTimeline / BzTimelineItem</h2>
      <p class="sc__hint">
        步骤状态由 BzSteps 的 active 推导（finish / process / wait），也允许单项显式 status 覆盖（error / success）；
        时间线节点色走 --bz-biz-status-* 语义轴，不引入新色值。
      </p>

      <h3 class="sc__h3">BzSteps（横向，active 可控）</h3>
      <BzSteps :active="stepActive" align-center>
        <BzStep title="创建" description="提交申请" />
        <BzStep title="审核" description="部门主管" />
        <BzStep title="过账" description="财务凭证" />
        <BzStep title="完成" />
      </BzSteps>
      <div class="sc__row">
        <BzButton variant="secondary" @click="stepActive = Math.max(0, stepActive - 1)">上一步</BzButton>
        <BzButton variant="primary" @click="stepActive = Math.min(4, stepActive + 1)">下一步</BzButton>
        <span class="sc__hint">active = {{ stepActive }}</span>
      </div>

      <h3 class="sc__h3">BzSteps（垂直 + 异常态）</h3>
      <BzSteps direction="vertical" :active="1" finish-status="success">
        <BzStep title="拣货完成" description="库位 A-03" />
        <BzStep title="质检未通过" status="error" description="尺寸超差 0.12mm" />
        <BzStep title="入库过账" />
      </BzSteps>

      <h3 class="sc__h3">BzTimeline（timestamp 位置 + 空心节点 + 大节点）</h3>
      <BzTimeline aria-label="单据流转记录">
        <BzTimelineItem timestamp="2026-12-30 09:10" placement="top" tone="primary">创建采购申请 PR-2026-0142</BzTimelineItem>
        <BzTimelineItem timestamp="2026-12-30 10:05" tone="success">部门主管审批通过</BzTimelineItem>
        <BzTimelineItem timestamp="2026-12-30 11:30" hollow>供应商确认交期</BzTimelineItem>
        <BzTimelineItem timestamp="2026-12-31 08:40" tone="warning" size="large">到货验收：待检 36 件</BzTimelineItem>
      </BzTimeline>
    </section>

    <section class="sc__panel">
      <h2 class="sc__h2">21. 反馈：BzAlert / BzProgress / BzResult / BzSkeleton</h2>
      <p class="sc__hint">
        BzAlert 词汇沿用 info / success / warning / error（与 BzMessage 同轴，不引入 danger 别名）；
        BzProgress 的 percentage 越界由 progressMath 收敛，避免出现负值或超 100 的宽度计算。
      </p>

      <h3 class="sc__h3">BzAlert（四型 + 可关闭 + 无图标 + 居中）</h3>
      <BzSpace direction="vertical" alignment="stretch" size="tight" style="width: 100%">
        <BzAlert type="info" title="提示" description="该物料启用批次追溯，收货时须录入炉号。" />
        <BzAlert type="success" title="保存成功" :closable="false" />
        <BzAlert type="warning" title="库存低于安全线" close-label="知道了" @close="alertVisible = false; alertLog = 'warning 已关闭'">
          当前 8 张，安全库存 20 张。
        </BzAlert>
        <BzAlert type="error" title="过账失败" show-icon center :closable="false" />
      </BzSpace>
      <p class="sc__hint">
        {{ alertVisible ? '警告条在屏' : '警告条已关闭' }} · {{ alertLog }}
      </p>

      <h3 class="sc__h3">BzProgress（线形 / 内嵌文案 / 状态 / 条纹 / 不定长）</h3>
      <BzSpace direction="vertical" alignment="stretch" size="tight" style="width: 100%">
        <BzProgress :percentage="progressValue" label="导入进度" />
        <BzProgress :percentage="45" text-inside :stroke-width="16" />
        <BzProgress :percentage="100" status="success" label="完成" />
        <BzProgress :percentage="72" status="warning" :format="(p) => `${p}%（部分失败）`" />
        <BzProgress :percentage="30" status="exception" striped striped-flow />
        <BzProgress :percentage="60" indeterminate :show-text="false" />
      </BzSpace>
      <div class="sc__row">
        <BzButton variant="secondary" @click="progressValue = Math.min(100, progressValue + 10)">推进 +10</BzButton>
        <span class="sc__hint">percentage = {{ progressValue }}</span>
      </div>

      <h3 class="sc__h3">BzResult（四态 + extra 操作区）</h3>
      <div class="sc__row">
        <BzResult icon="success" title="提交成功" sub-title="单据号 PO-2026-0087，已进入审核队列">
          <template #extra>
            <BzSpace size="tight">
              <BzButton variant="primary">查看单据</BzButton>
              <BzButton variant="secondary">继续新建</BzButton>
            </BzSpace>
          </template>
        </BzResult>
        <BzResult icon="warning" title="部分行校验未通过" sub-title="3 行需要修正后重新提交" />
      </div>

      <h3 class="sc__h3">BzSkeleton（loading 切换，默认插槽为真实内容）</h3>
      <div class="sc__row">
        <BzButton variant="secondary" @click="skeletonLoading = !skeletonLoading">
          {{ skeletonLoading ? '加载完成' : '重新加载' }}
        </BzButton>
        <span class="sc__hint">animated + count=2 适合卡片列表首屏</span>
      </div>
      <BzSkeleton :loading="skeletonLoading" :rows="3" :count="1">
        <BzCard header="批次追溯">
          <BzText>炉号 H-20391 · 批次 B-2612-0043 · 质检结论 合格</BzText>
        </BzCard>
      </BzSkeleton>
    </section>

    <section class="sc__panel">
      <h2 class="sc__h2">22. 浮层：BzDrawer / BzDropdown / BzTree</h2>
      <p class="sc__hint">
        BzDrawer 复用 BzDialog 的栈基建（滚动锁、背景 inert、焦点陷阱、Esc 归栈顶），因此嵌套与页脚按钮顺序一致；
        BzTree 是层级数据契约底座，BzTreeSelect 已改造为「选择器壳 + BzTree 面板」，自身不再维护第二套行渲染。
      </p>

      <h3 class="sc__h3">BzDrawer（四向 + 遮罩/Esc 开关 + beforeClose）</h3>
      <div class="sc__row">
        <BzButton variant="primary" @click="drawerOpen = true">打开明细抽屉</BzButton>
        <span class="sc__hint">{{ drawerLog }}</span>
      </div>
      <BzDrawer v-model="drawerOpen" title="物料明细 · MAT-0001" direction="rtl" size="32em" @close="drawerLog = `关闭：${$event}`">
        <BzDescriptions :column="1" border>
          <BzDescriptionsItem label="规格">2.0×1220×2440</BzDescriptionsItem>
          <BzDescriptionsItem label="单位">张</BzDescriptionsItem>
          <BzDescriptionsItem label="安全库存">20</BzDescriptionsItem>
        </BzDescriptions>
        <template #footer>
          <BzSpace size="tight">
            <BzButton variant="secondary" @click="drawerOpen = false">取消</BzButton>
            <BzButton variant="primary" @click="drawerOpen = false; drawerLog = '已保存'">保存</BzButton>
          </BzSpace>
        </template>
      </BzDrawer>

      <h3 class="sc__h3">BzDropdown（options 数据驱动 / hover 触发 / split-button）</h3>
      <div class="sc__row">
        <BzDropdown :options="dropdownOptions" @command="dropdownLog = `command: ${$event}`">
          <BzButton variant="secondary">行操作 ▾</BzButton>
        </BzDropdown>
        <BzDropdown :options="dropdownOptions" trigger="hover" placement="bottom" aria-label="悬停操作菜单">
          <BzButton variant="text">悬停展开</BzButton>
        </BzDropdown>
        <BzDropdown :options="dropdownOptions" split-button aria-label="批量操作" @command="dropdownLog = `split: ${$event}`" @click="dropdownLog = '主按钮点击'">
          <BzButton variant="primary">批量导出</BzButton>
        </BzDropdown>
        <span class="sc__hint">{{ dropdownLog }}</span>
      </div>

      <h3 class="sc__h3">BzTree（三态勾选 + 手风琴 + 禁用节点 + 自定义插槽）</h3>
      <div class="sc__row">
        <BzTree
          :data="treeNodes"
          node-key="key"
          show-checkbox
          highlight-current
          default-expand-all
          aria-label="组织架构树"
          @check="onTreeCheck"
          @node-click="onTreeNodeClick"
          style="flex: 1; min-width: 18em"
        />
        <BzTree :data="treeNodes" node-key="key" accordion :default-expanded-keys="['w1']" aria-label="手风琴树" style="flex: 1; min-width: 18em" />
      </div>
      <p class="sc__hint">{{ treeCheckLog }}</p>
    </section>

    <section class="sc__panel">
      <h2 class="sc__h2">23. 命令式服务：BzMessage / BzNotification / BzMessageBox / BzLoading</h2>
      <p class="sc__hint">
        门面默认注册已切到 BZ 原生适配器（installBzServiceBridge()，批准动作②）；传 'bridge' 可一行回退到既有桥接适配器。
        两套结算语义互不顶替：openBzMessageBox 取消 → resolve(false)；openBzConfirm / openBzPrompt 取消 → reject('cancel:原因')。
      </p>

      <h3 class="sc__h3">服务触发</h3>
      <div class="sc__row">
        <BzButton variant="secondary" @click="demoMessage('info')">info 提示</BzButton>
        <BzButton variant="secondary" @click="demoMessage('success')">success 提示</BzButton>
        <BzButton variant="secondary" @click="demoMessage('warning')">warning 提示</BzButton>
        <BzButton variant="secondary" @click="demoMessage('error')">error 提示</BzButton>
        <BzButton variant="text" @click="closeAllBzMessages()">closeAll</BzButton>
      </div>
      <div class="sc__row">
        <BzButton variant="secondary" @click="demoNotification()">通知</BzButton>
        <BzButton variant="secondary" @click="demoConfirm()">confirm（取消 reject）</BzButton>
        <BzButton variant="secondary" @click="demoMessageBox()">messageBox（取消 resolve(false)）</BzButton>
        <BzButton variant="secondary" @click="demoPrompt()">prompt（带校验）</BzButton>
        <BzButton variant="secondary" @click="demoLoading()">遮罩 1.5s</BzButton>
      </div>
      <p class="sc__hint">{{ serviceLog }}</p>

      <h3 class="sc__h3">展示件静态预览（真实渲染，可脱离服务单独评审视觉）</h3>
      <div class="sc__row">
        <BzMessage message="物料 MAT-0001 已保存" type="success" />
        <BzMessage message="退场中的提示" type="warning" closing />
      </div>
      <div class="sc__row">
        <BzNotification title="库存预警" message="成品 FG-102 低于安全库存 20" type="warning" />
      </div>
      <div class="sc__row">
        <BzCheckbox v-model="overlayPreview">钉入浮层预览（脱层渲染，仅用于视觉比对）</BzCheckbox>
      </div>
      <div v-if="overlayPreview" class="sc__overlay-preview">
        <BzMessageBox
          title="删除确认"
          message="该物料被 3 张工单引用，确认删除？"
          type="warning"
          @confirm="overlayPreview = false"
          @dismiss="overlayPreview = false"
        />
        <BzLoading text="提交中…" />
      </div>
    </section>

    <section class="sc__panel">
      <h2 class="sc__h2">24. 折叠与导航：BzCollapse / BzCollapseItem / BzMenu / BzMenuItem / BzSubMenu</h2>
      <p class="sc__hint">
        折叠动画走 grid-template-rows 0fr→1fr（不用 EP 的 scrollHeight + max-height hack），因此动态子项与容器 Resize 都不会失准。
        菜单不支持 EP 的 background-color / text-color / active-text-color 三个传色值 API，换肤统一覆写 --bz-comp-menu-* 令牌。
      </p>

      <h3 class="sc__h3">折叠 · 多选受控</h3>
      <div class="sc__panel">
        <BzCollapse v-model="demoCollapseActive" @change="demoMenuLog = `折叠 change → ${String(demoCollapseActive)}`">
          <BzCollapseItem name="base" title="基础信息与计量单位">
            物料编码、名称、规格型号、默认计量单位与含税单价口径。
          </BzCollapseItem>
          <BzCollapseItem name="stock">
            <template #title>
              <BzIcon name="box" />
              库存与安全水位
            </template>
            安全库存、最低库存补起点、批次追溯与库存五态映射。
          </BzCollapseItem>
          <BzCollapseItem name="locked" title="扩展属性（当前不可编辑）" disabled>
            禁用条目即使被点名在 v-model 里也不会展开。
          </BzCollapseItem>
        </BzCollapse>
      </div>

      <h3 class="sc__h3">折叠 · 手风琴（同时最多一项）</h3>
      <div class="sc__panel">
        <BzCollapse accordion :model-value="'one'">
          <BzCollapseItem name="one" title="工艺路线">受控示例：父组件不改值，点击只抛事件。</BzCollapseItem>
          <BzCollapseItem name="two" title="质检方案">未展开项保持收起。</BzCollapseItem>
        </BzCollapse>
      </div>

      <h3 class="sc__h3">纵向菜单 · 可折叠为图标条</h3>
      <div class="sc__row">
        <BzCheckbox v-model="demoMenuCollapse">折叠菜单（collapse）</BzCheckbox>
        <BzCheckbox v-model="demoUniqueOpened">同层只展开一个（unique-opened）</BzCheckbox>
      </div>
      <div class="sc__panel">
        <BzMenu
          mode="vertical"
          :active-index="demoMenuActive"
          :collapse="demoMenuCollapse"
          :unique-opened="demoUniqueOpened"
          @select="onDemoMenuSelect"
        >
          <BzMenuItem index="dashboard">
            <template #icon><BzIcon name="home" /></template>
            经营看板
          </BzMenuItem>
          <BzSubMenu index="erp" title="供应链">
            <BzMenuItem index="purchase">
              <template #icon><BzIcon name="cart" /></template>
              采购订单
            </BzMenuItem>
            <BzMenuItem index="inventory">库存事务</BzMenuItem>
            <BzSubMenu index="mes" title="制造">
              <BzMenuItem index="workorder">生产工单</BzMenuItem>
              <BzMenuItem index="esop">电子作业指导</BzMenuItem>
            </BzSubMenu>
          </BzSubMenu>
          <BzMenuItem index="help" href="https://help.example.com" target="_blank">
            <template #icon><BzIcon name="question" /></template>
            外部帮助（真实 a 标签）
          </BzMenuItem>
          <BzMenuItem index="archived" disabled>归档单据（禁用不可达）</BzMenuItem>
        </BzMenu>
      </div>

      <h3 class="sc__h3">横向菜单（role=menubar）</h3>
      <div class="sc__panel">
        <BzMenu mode="horizontal" :active-index="demoMenuActive" @select="onDemoMenuSelect">
          <BzMenuItem index="dashboard">概览</BzMenuItem>
          <BzSubMenu index="erp">
            <template #title>
              <BzIcon name="layers" />
              业务模块
            </template>
            <BzMenuItem index="purchase">采购</BzMenuItem>
            <BzMenuItem index="inventory">库存</BzMenuItem>
          </BzSubMenu>
          <BzSubMenu index="system" title="系统管理">
            <BzMenuItem index="user">用户</BzMenuItem>
            <BzMenuItem index="role">角色</BzMenuItem>
          </BzSubMenu>
        </BzMenu>
      </div>
      <p class="sc__hint">{{ demoMenuLog }}</p>
    </section>

    <section class="sc__panel">
      <h2 class="sc__h2">25. 日期时间：BzDatePicker / BzTimePicker</h2>
      <p class="sc__hint">
        日历格子、面板宽度与滚轮列宽都由 --bz-comp-control-height 派生，三档密度切换不会裁切文字。
        firstDayOfWeek 默认 1（周一，贴合中文业务习惯），传 0 可复刻 Element Plus 的周日起始。
        value-format 传字符串则回填字符串、不传则按 EP 语义输出 Date 对象，业务侧无需二次转换。
      </p>

      <h3 class="sc__h3">单值：date / datetime / month</h3>
      <div class="sc__row">
        <BzDatePicker v-model="demoDpDate" type="date" value-format="YYYY-MM-DD" placeholder="选择日期" @change="onDemoDpChange" />
        <BzDatePicker v-model="demoDpDateTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" placeholder="选择到货时间" @change="onDemoDpChange" />
        <BzDatePicker v-model="demoDpMonth" type="month" value-format="YYYY-MM" placeholder="选择账期" @change="onDemoDpChange" />
      </div>

      <h3 class="sc__h3">范围：daterange / datetimerange</h3>
      <div class="sc__row">
        <BzDatePicker v-model="demoDpRange" type="daterange" start-placeholder="开工日期" end-placeholder="完工日期" range-separator="至" @change="onDemoDpChange" />
        <BzDatePicker v-model="demoDpDateTimeRange" type="datetimerange" unlink-panels start-placeholder="开始" end-placeholder="结束" @change="onDemoDpChange" />
      </div>

      <h3 class="sc__h3">约束与状态</h3>
      <div class="sc__row">
        <BzDatePicker v-model="demoDpLimited" type="date" :disabled-date="disableFuture" placeholder="仅可选今天及以前" />
        <BzDatePicker v-model="demoDpDisabled" type="date" disabled placeholder="禁用态" />
        <BzDatePicker v-model="demoDpReadonly" type="date" readonly placeholder="只读态" />
        <BzDatePicker v-model="demoDpInvalid" type="date" invalid placeholder="校验失败描红" />
      </div>

      <h3 class="sc__h3">时间：BzTimePicker</h3>
      <div class="sc__row">
        <BzTimePicker v-model="demoTp" value-format="HH:mm:ss" placeholder="班次开始时间" @change="onDemoDpChange" />
        <BzTimePicker v-model="demoTpMinute" format="HH:mm" value-format="HH:mm" placeholder="不含秒时秒列自动隐藏" @change="onDemoDpChange" />
      </div>

      <p class="sc__log">{{ demoDpLog }}</p>
    </section>

    <section class="sc__panel">
      <h2 class="sc__h2">26. 上传：BzUpload（原生件 · 零 Element Plus）</h2>
      <p class="sc__hint">
        状态机与 props/回调逐条对齐 Element Plus el-upload（迁移时 on-* 回调一字之差可切换）；
        传输层经 http-request 注入完全解耦，本节全部走本地 Mock，不发真实网络请求。
        不声明 size prop，尺寸随三档密度（data-bz-density）自动切换；accept 仅前端提示，服务端必须再校验。
      </p>

      <h3 class="sc__h3">list-type 三形态：text / picture / picture-card</h3>
      <div class="sc__row">
        <BzUpload v-model:file-list="bzFilesText" :http-request="bzUploadMockRequest" multiple :on-change="bzUploadOnChange">
          <BzButton>text 列表上传</BzButton>
        </BzUpload>
        <BzUpload v-model:file-list="bzFilesPicture" list-type="picture" :http-request="bzUploadMockRequest" :on-change="bzUploadOnChange">
          <BzButton>picture 缩略图</BzButton>
        </BzUpload>
        <BzUpload v-model:file-list="bzFilesCard" list-type="picture-card" :http-request="bzUploadMockRequest" :on-change="bzUploadOnChange">
          <BzButton>+ 卡片</BzButton>
        </BzUpload>
      </div>

      <h3 class="sc__h3">拖拽区（drag，支持键盘 Enter/Space 打开选择器）</h3>
      <div class="sc__row">
        <BzUpload v-model:file-list="bzFilesDrag" drag accept=".png,.jpg,.jpeg,.pdf" :http-request="bzUploadMockRequest" :on-change="bzUploadOnChange">
          <div>将文件拖到此处，或点击选择（accept 仅提示 .png/.jpg/.pdf）</div>
        </BzUpload>
      </div>

      <h3 class="sc__h3">数量上限 limit=2 + on-exceed（超限整批拒绝，一个不入列）</h3>
      <div class="sc__row">
        <BzUpload v-model:file-list="bzFilesLimit" :limit="2" :http-request="bzUploadMockRequest" multiple :on-change="bzUploadOnChange" :on-exceed="bzUploadOnExceed">
          <BzButton>最多 2 个</BzButton>
        </BzUpload>
      </div>

      <h3 class="sc__h3">手动模式：auto-upload=false，选完文件点 submit()</h3>
      <div class="sc__row">
        <BzUpload ref="bzManualUploadRef" v-model:file-list="bzFilesManual" :auto-upload="false" :http-request="bzUploadMockRequest" multiple :on-change="bzUploadOnChange" />
        <BzButton @click="bzManualUploadRef?.submit()">提交 ready 文件</BzButton>
        <BzButton @click="bzManualUploadRef?.clearFiles()">清空列表</BzButton>
      </div>
      <p class="sc__hint">file-list 摘要：{{ bzManualSummary }}</p>

      <h3 class="sc__h3">before-upload 拒绝超大文件（&gt;2MB 直接除名不进列表；文件名含 fail 可模拟失败态）</h3>
      <div class="sc__row">
        <BzUpload v-model:file-list="bzFilesBig" :before-upload="bzUploadBeforeUpload" :http-request="bzUploadMockRequest" multiple :on-change="bzUploadOnChange">
          <BzButton>限 2MB 以内</BzButton>
        </BzUpload>
      </div>

      <p class="sc__log">{{ bzUploadLog }}</p>
    </section>

    <section class="sc__panel">
      <h2 class="sc__h2">27. 收尾批次：BzScrollbar / BzImage / BzTransfer / BzBreadcrumb</h2>
      <p class="sc__hint">
        EP 标签普查的最后四件。BzScrollbar 与 el-scrollbar 同构（根 &gt; wrap &gt; view + 自绘轨道），
        轨道复用 --bz-comp-scrollbar-* 令牌，不溢出时轨道不出现；@scroll 为 rAF 节流语义。
        BzTransfer 的 modelValue 即右侧键集合；BzBreadcrumb 项走 items 数组，不建独立子件。
      </p>

      <h3 class="sc__h3">BzScrollbar（wrap-class / max-height / @scroll 节流）</h3>
      <div class="sc__field">
        <BzScrollbar max-height="160px" @scroll="onDemoScroll">
          <div class="sc-scrollbar-demo">
            <p v-for="n in 8" :key="n">第 {{ n }} 行：滚轮滚动会触发节流后的 scroll 事件，一帧只抛一次。</p>
          </div>
        </BzScrollbar>
        <p class="sc__hint">{{ demoScrollLog }}</p>
      </div>

      <h3 class="sc__h3">BzImage（fit=cover + 最小预览查看器）</h3>
      <div class="sc__row">
        <BzImage :src="demoImageUrl" fit="cover" alt="ESOP 示意图" :preview-src-list="[demoImageUrl]" preview-teleported @error="demoImageLog = 'error：图片加载失败，走 #error 兜底'" style="width: 120px; height: 90px" />
        <p class="sc__hint">{{ demoImageLog }}</p>
      </div>

      <h3 class="sc__h3">BzTransfer（RightToolbar 列显隐同款）</h3>
      <div class="sc__field">
        <BzTransfer v-model="demoTransferValue" :data="demoTransferData" :titles="['显示', '隐藏']" @change="onDemoTransferChange" />
        <p class="sc__hint">{{ demoTransferLog }}</p>
      </div>

      <h3 class="sc__h3">BzBreadcrumb（separator + items）</h3>
      <div class="sc__field">
        <BzBreadcrumb separator="/" :items="demoBreadcrumbItems" @select="onDemoBreadcrumbSelect" />
        <p class="sc__hint">{{ demoBreadcrumbLog }}</p>
      </div>
    </section>

    <section class="sc__panel">
      <h2 class="sc__h2">28. 分页：BzPagination（bz06 专项 · 原生分页，零 Element Plus）</h2>
      <p class="sc__hint">
        对齐 Element Plus 分页语义（layout / pager-count 省略号 / 钳制 / 事件族），sizes 用原生 select、
        密度由上方三档切换驱动（D17：无 size 属性）。change 载荷为对象 { currentPage, pageSize }。
        当前状态：{{ demoPgHint }}
      </p>

      <h3 class="sc__h3">业务主形态：total, sizes, prev, pager, next, jumper（v-model 双绑）</h3>
      <div class="sc__row">
        <BzPagination
          v-model:current-page="demoPgPage"
          v-model:page-size="demoPgSize"
          :total="95"
          layout="total, sizes, prev, pager, next, jumper"
          background
          @change="onDemoPgChange"
        />
      </div>

      <h3 class="sc__h3">大页数收敛：pager-count 省略号 + 快速跳转（total=2000 ×10/页）</h3>
      <div class="sc__row">
        <BzPagination
          v-model:current-page="demoPgBig"
          :page-size="10"
          :total="2000"
          layout="prev, pager, next, jumper"
          @change="onDemoPgChange"
        />
      </div>

      <h3 class="sc__h3">jumper + sizes 联动：改每页条数后当前页自动钳制</h3>
      <div class="sc__row">
        <BzPagination
          v-model:current-page="demoPgPage2"
          v-model:page-size="demoPgSize2"
          :total="180"
          :page-sizes="[10, 20, 30, 60]"
          layout="sizes, prev, pager, next, jumper"
          @change="onDemoPgChange"
        />
      </div>

      <h3 class="sc__h3">hide-on-single-page 与 disabled</h3>
      <div class="sc__row">
        <BzPagination :total="8" :page-size="10" hide-on-single-page layout="prev, pager, next" />
        <span v-if="demoPgHint" class="sc__hint">（上例 total=8 单页被隐藏）</span>
        <BzPagination :total="95" :page-size="10" :current-page="2" disabled layout="total, prev, pager, next, jumper" />
      </div>

      <h3 class="sc__h3">受控不回写 + 自定义 prev/next 文案</h3>
      <div class="sc__row">
        <BzPagination :total="60" :page-size="10" :current-page="1" prev-text="上一页" next-text="下一页" layout="prev, pager, next, total" @change="onDemoPgChange" />
      </div>
    </section>
</template>

<style scoped>
.sc {
  max-width: 960px;
  margin: 0 auto;
  padding: var(--bz-space-page-pad);
  font-family: var(--bz-font-family-sans);
  color: var(--bz-color-text-primary);
}

.sc__header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--bz-space-gap-loose);
  padding-bottom: var(--bz-space-stack-base);
}

.sc__title {
  margin: 0;
  font-size: var(--bz-font-size-title);
  font-weight: 600;
}

.sc__subtitle {
  margin: var(--bz-space-inline-xs) 0 0;
  color: var(--bz-color-text-tertiary);
  font-size: var(--bz-font-size-sm);
}

.sc__snapshot {
  display: flex;
  gap: var(--bz-space-inline-sm);
}

.sc__pill {
  padding: 2px var(--bz-space-inline-sm);
  border: var(--bz-border-width) solid var(--bz-color-border-default);
  border-radius: var(--bz-radius-pill);
  background: var(--bz-color-surface-card);
  font-size: var(--bz-font-size-sm);
  color: var(--bz-color-text-secondary);
}

.sc__panel {
  margin-bottom: var(--bz-space-stack-base);
  padding: var(--bz-comp-panel-padding);
  background: var(--bz-color-surface-card);
  border: var(--bz-border-width) solid var(--bz-color-border-default);
  border-radius: var(--bz-comp-panel-radius);
}

.sc__h2 {
  margin: 0 0 var(--bz-space-stack-sm);
  font-size: var(--bz-font-size-base);
  font-weight: 600;
}

.sc__row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--bz-comp-control-gap);
}

.sc__grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--bz-comp-control-gap);
}

.sc__hint {
  margin: var(--bz-space-stack-sm) 0 0;
  font-size: var(--bz-font-size-sm);
  color: var(--bz-color-text-tertiary);
}

.sc__warn {
  margin: var(--bz-space-stack-sm) 0 0;
  padding: var(--bz-space-inline-sm);
  border-radius: var(--bz-radius-control);
  background: var(--bz-color-tone-bad-bg);
  border: var(--bz-border-width) solid var(--bz-color-tone-bad-border);
  color: var(--bz-color-status-danger);
  font-size: var(--bz-font-size-sm);
}

.sc__affix {
  font-size: var(--bz-font-size-sm);
  color: var(--bz-color-text-tertiary);
}

.sc__body {
  margin: 0 0 var(--bz-space-stack-sm);
  font-size: var(--bz-font-size-base);
  color: var(--bz-color-text-secondary);
}

.sc__field {
  display: flex;
  flex-direction: column;
  gap: var(--bz-space-stack-sm);
  min-width: 0;
}

  .sc-scrollbar-demo {
  padding: var(--bz-space-inline-sm);
  color: var(--bz-color-text-secondary);
  font-size: var(--bz-font-size-sm);
}

.sc__field-label {
  font-size: var(--bz-font-size-sm);
  color: var(--bz-color-text-secondary);
}

.sc__h3 {
  margin: var(--bz-space-stack-base) 0 var(--bz-space-stack-sm);
  font-size: var(--bz-font-size-sm);
  font-weight: 600;
}

.sc__tip-target {
  display: inline-flex;
  align-items: center;
  min-height: var(--bz-control-height);
  padding: 0 var(--bz-space-inline-sm);
  border: var(--bz-border-width) dashed var(--bz-color-border-strong);
  border-radius: var(--bz-radius-control);
  font-size: var(--bz-font-size-sm);
}

.sc__select-slot {
  display: block;
}

.sc__status-item {
  display: inline-flex;
  align-items: center;
  gap: var(--bz-space-stack-sm);
}

.sc__pagination {
  margin-top: var(--bz-space-stack-sm);
}

.sc__cell-strong {
  font-weight: 600;
}

.sc__log {
  margin: var(--bz-space-stack-sm) 0 0;
  font-size: var(--bz-font-size-sm);
  color: var(--bz-color-text-secondary);
  word-break: break-all;
}

.sc__textarea {
  box-sizing: border-box;
  width: 100%;
  padding: var(--bz-space-inline-sm);
  border: var(--bz-border-width) solid var(--bz-color-border-default);
  border-radius: var(--bz-radius-control);
  background: var(--bz-color-surface-card);
  font: inherit;
  font-size: var(--bz-font-size-sm);
}

.sc__footer {
  display: flex;
  justify-content: space-between;
  gap: var(--bz-space-gap-base);
  padding-top: var(--bz-space-stack-base);
  border-top: var(--bz-border-width) solid var(--bz-color-border-default);
  font-size: var(--bz-font-size-xs);
  color: var(--bz-color-text-tertiary);
}

/* 契约验证台：局部密度容器 + 表单 */
.sc__local {
  display: flex;
  flex-direction: column;
  gap: var(--bz-density-gap);
  padding: var(--bz-comp-panel-padding);
  border: var(--bz-border-width) dashed var(--bz-color-border-strong);
  border-radius: var(--bz-comp-panel-radius);
}

.sc__form {
  display: flex;
  align-items: center;
  gap: var(--bz-space-inline-sm);
  margin-top: var(--bz-space-stack-sm);
}

.sc__state {
  display: inline-flex;
  align-items: center;
  height: var(--bz-control-height);
  padding: 0 var(--bz-space-gap-base);
  border: var(--bz-border-width) solid currentColor;
  border-radius: var(--bz-radius-pill);
  font-size: var(--bz-font-size-sm);
  font-variant-numeric: tabular-nums;
}

.sc__state--draft {
  color: var(--bz-biz-status-draft);
}

.sc__state--pending {
  color: var(--bz-biz-status-pending);
}

.sc__state--posted {
  color: var(--bz-biz-status-posted);
}

.sc__state--reversed {
  color: var(--bz-biz-status-reversed);
}

.sc__badge-cell {
  display: inline-flex;
  padding-top: var(--bz-space-inline-xs);
  padding-right: var(--bz-space-inline-sm);
}

.sc__empty-cell {
  width: 240px;
  border: var(--bz-border-width) dashed var(--bz-color-border-subtle);
  border-radius: var(--bz-radius-panel);
}

/* 浮层展示件默认 fixed 铺满视口，此处脱离层让评审者看到真实边框与间距 */
.sc__overlay-preview :deep(.bz-loading-layer),
.sc__overlay-preview :deep(.bz-message-box-layer) {
  position: static;
  inset: auto;
}
</style>
