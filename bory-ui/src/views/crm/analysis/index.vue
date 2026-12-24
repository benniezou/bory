<script setup lang="ts" name="CrmAnalysis">
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import * as echarts from 'echarts'

import GadRefLabel from '@/components/gad/common/GadRefLabel.vue'
import DepartmentSelect from '@/components/gad/common/selector/DepartmentSelect.vue'
import EmployeeSelect from '@/components/gad/common/selector/EmployeeSelect.vue'
import RemoteSelect from '@/components/gad/common/selector/RemoteSelect.vue'

import {
  getAnalysisContract,
  getAnalysisInvoice,
  getAnalysisOverview,
  getAnalysisReceivable,
  getAnalysisSales,
  getAnalysisService,
  listAnalysisCustomers
} from '@/api/crm/analysis'
import { crmCustomerSelectorLoader } from '@/api/crm/service'
import {
  ANALYSIS_CONTRACT_STATUS_OPTIONS,
  ANALYSIS_CUSTOMER_CATEGORY_OPTIONS,
  ANALYSIS_CUSTOMER_LEVEL_OPTIONS,
  ANALYSIS_CUSTOMER_STATUS_OPTIONS,
  ANALYSIS_CUSTOMER_TYPE_OPTIONS,
  ANALYSIS_INVOICE_APPLICATION_STATUS_OPTIONS,
  ANALYSIS_INVOICE_ERP_STATUS_OPTIONS,
  ANALYSIS_PROBLEM_CATEGORY_OPTIONS,
  ANALYSIS_SATISFACTION_LEVEL_OPTIONS,
  ANALYSIS_SERVICE_STATUS_OPTIONS,
  ANALYSIS_SERVICE_TYPE_OPTIONS,
  analysisDictLabel,
  analysisToNumber,
  type AnalysisNumberValue,
  type AnalysisTabKey,
  type CrmAnalysisContractVO,
  type CrmAnalysisCustomerVO,
  type CrmAnalysisDistributionVO,
  type CrmAnalysisInvoiceVO,
  type CrmAnalysisOverviewVO,
  type CrmAnalysisQuery,
  type CrmAnalysisReceivableRowVO,
  type CrmAnalysisReceivableVO,
  type CrmAnalysisSalesGroupVO,
  type CrmAnalysisSalesVO,
  type CrmAnalysisServiceVO
} from '@/types/crm/analysis'
import { formatDateTime } from '@/utils/gad/common/display'
import { normalizeError } from '@/utils/gad/common/error-normalizer'
import { checkPermi } from '@/utils/permission'

/**
 * CRM-09 经营分析（只读驾驶舱）。
 *
 * 对应后端 CrmAnalysisController（基路径 `/crm/analysis`）：
 * - GET /overview 经营概览；/customer 客户分析（分页）；/sales 销售分析；
 *   /contract 合同分析；/receivable 应收分析；/invoice 发票分析；/service 服务分析。
 * - 全部只读，权限 crm:analysis:view；后端已做数据范围过滤，前端不做金额重算、不造数。
 * - 概览与各维度请求相互独立（各自 loading / error / 重试），切换 Tab 时若口径已变更自动拉取。
 */

const PERM = {
  view: 'crm:analysis:view'
} as const

const {
  crm_contract_status: contractStatusDict,
  crm_invoice_application_status: invoiceApplicationStatusDict,
  crm_invoice_status: invoiceErpStatusDict,
  crm_service_ticket_status: serviceStatusDict,
  crm_service_ticket_type: serviceTypeDict,
  crm_service_problem_category: problemCategoryDict,
  crm_satisfaction_level: satisfactionDict,
  crm_customer_status: customerStatusDict,
  crm_customer_type: customerTypeDict,
  crm_customer_category: customerCategoryDict,
  crm_customer_level: customerLevelDict
} = useDict(
  'crm_contract_status',
  'crm_invoice_application_status',
  'crm_invoice_status',
  'crm_service_ticket_status',
  'crm_service_ticket_type',
  'crm_service_problem_category',
  'crm_satisfaction_level',
  'crm_customer_status',
  'crm_customer_type',
  'crm_customer_category',
  'crm_customer_level'
)

function hasViewPerm(): boolean {
  return checkPermi([PERM.view])
}

function errorMessage(error: unknown): string {
  const normalized = normalizeError(error)
  return normalized.traceId ? `${normalized.message}（traceId: ${normalized.traceId}）` : normalized.message
}

/* ==================== 文案与格式（不重算金额） ==================== */

function customerStatusLabel(value?: string | null): string {
  return analysisDictLabel(customerStatusDict.value, ANALYSIS_CUSTOMER_STATUS_OPTIONS, value)
}

function customerTypeLabel(value?: string | null): string {
  return analysisDictLabel(customerTypeDict.value, ANALYSIS_CUSTOMER_TYPE_OPTIONS, value)
}

function customerCategoryLabel(value?: string | null): string {
  return analysisDictLabel(customerCategoryDict.value, ANALYSIS_CUSTOMER_CATEGORY_OPTIONS, value)
}

function customerLevelLabel(value?: string | null): string {
  return analysisDictLabel(customerLevelDict.value, ANALYSIS_CUSTOMER_LEVEL_OPTIONS, value)
}

function contractStatusLabel(value?: string | null): string {
  return analysisDictLabel(contractStatusDict.value, ANALYSIS_CONTRACT_STATUS_OPTIONS, value)
}

function invoiceAppStatusLabel(value?: string | null): string {
  return analysisDictLabel(
    invoiceApplicationStatusDict.value,
    ANALYSIS_INVOICE_APPLICATION_STATUS_OPTIONS,
    value
  )
}

function invoiceErpStatusLabel(value?: string | null): string {
  return analysisDictLabel(invoiceErpStatusDict.value, ANALYSIS_INVOICE_ERP_STATUS_OPTIONS, value)
}

function serviceStatusLabel(value?: string | null): string {
  return analysisDictLabel(serviceStatusDict.value, ANALYSIS_SERVICE_STATUS_OPTIONS, value)
}

function serviceTypeLabel(value?: string | null): string {
  return analysisDictLabel(serviceTypeDict.value, ANALYSIS_SERVICE_TYPE_OPTIONS, value)
}

function problemCategoryLabel(value?: string | null): string {
  return analysisDictLabel(problemCategoryDict.value, ANALYSIS_PROBLEM_CATEGORY_OPTIONS, value)
}

function satisfactionLevelLabel(value?: string | null): string {
  return analysisDictLabel(satisfactionDict.value, ANALYSIS_SATISFACTION_LEVEL_OPTIONS, value)
}

function customerStatusTagType(value?: string | null): 'success' | 'info' {
  return value === 'ACTIVE' ? 'success' : 'info'
}

function formatCount(value: AnalysisNumberValue): string {
  if (value === null || value === undefined || value === '') return '—'
  const num = Number(value)
  if (!Number.isFinite(num)) return String(value)
  return num.toLocaleString('zh-CN')
}

function formatAmount(value: AnalysisNumberValue): string {
  if (value === null || value === undefined || value === '') return '—'
  const num = Number(value)
  if (!Number.isFinite(num)) return String(value)
  return num.toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}

function formatScore(value: AnalysisNumberValue): string {
  if (value === null || value === undefined || value === '') return '—'
  const num = Number(value)
  if (!Number.isFinite(num)) return String(value)
  return num.toFixed(2)
}

function formatText(value?: string | number | null): string {
  if (value === null || value === undefined) return '—'
  const text = String(value).trim()
  return text === '' ? '—' : text
}

function flagLabel(value: AnalysisNumberValue): string {
  if (value === null || value === undefined || value === '') return '—'
  return Number(value) === 1 ? '是' : '否'
}

/** 公共选择器回调值可能是 Id | Id[] | null，这里统一归一化为单个字符串 ID */
function normalizeSingleId(value: unknown): string | null {
  if (value === null || value === undefined) return null
  if (Array.isArray(value)) {
    return value.length > 0 ? String(value[0]) : null
  }
  const text = String(value).trim()
  return text === '' ? null : text
}

/* ==================== 筛选条件（查询时快照为 appliedFilter） ==================== */

interface AnalysisFilterForm {
  customerId: string | null
  ownerEmployeeId: string | null
  deptId: string | null
}

interface AnalysisAppliedFilter {
  beginDate: string
  endDate: string
  customerId: string | null
  ownerEmployeeId: string | null
  deptId: string | null
}

const dateRange = ref<string[]>([])
const filterForm = reactive<AnalysisFilterForm>({
  customerId: null,
  ownerEmployeeId: null,
  deptId: null
})
const appliedFilter = reactive<AnalysisAppliedFilter>({
  beginDate: '',
  endDate: '',
  customerId: null,
  ownerEmployeeId: null,
  deptId: null
})

/** 已应用条件版本号：变更后各维度 loadedVersion 不一致，切换 Tab 时自动重新拉取 */
const appliedVersion = ref(0)
const refreshing = ref(false)

const appliedFilterText = computed(() => {
  const parts: string[] = []
  if (appliedFilter.beginDate || appliedFilter.endDate) {
    parts.push(`${appliedFilter.beginDate || '不限'} ~ ${appliedFilter.endDate || '不限'}`)
  } else {
    parts.push('全部日期')
  }
  if (appliedFilter.customerId) parts.push('指定客户')
  if (appliedFilter.ownerEmployeeId) parts.push('指定负责人')
  if (appliedFilter.deptId) parts.push('指定部门')
  return `统计口径：${parts.join(' / ')}`
})

function buildQuery(): CrmAnalysisQuery {
  return {
    beginDate: appliedFilter.beginDate || undefined,
    endDate: appliedFilter.endDate || undefined,
    customerId: appliedFilter.customerId || undefined,
    ownerEmployeeId: appliedFilter.ownerEmployeeId || undefined,
    deptId: appliedFilter.deptId || undefined
  }
}

function syncAppliedFilter(): void {
  const range = dateRange.value || []
  appliedFilter.beginDate = range[0] || ''
  appliedFilter.endDate = range[1] || ''
  appliedFilter.customerId = filterForm.customerId || null
  appliedFilter.ownerEmployeeId = filterForm.ownerEmployeeId || null
  appliedFilter.deptId = filterForm.deptId || null
}

function handleFilterCustomerChange(value: unknown): void {
  filterForm.customerId = normalizeSingleId(value)
}

function handleFilterOwnerChange(value: unknown): void {
  filterForm.ownerEmployeeId = normalizeSingleId(value)
}

function handleFilterDeptChange(value: unknown): void {
  filterForm.deptId = normalizeSingleId(value)
}

/* ==================== 维度状态（概览与各维度独立加载/报错） ==================== */

interface DimensionState<T> {
  data: T | null
  loading: boolean
  error: string
  loadedVersion: number
}

function createDimensionState<T>(): DimensionState<T> {
  return { data: null, loading: false, error: '', loadedVersion: -1 }
}

type DimensionKey = 'overview' | 'customer' | 'sales' | 'contract' | 'receivable' | 'invoice' | 'service'

const dimensionSeqs: Record<DimensionKey, number> = {
  overview: 0,
  customer: 0,
  sales: 0,
  contract: 0,
  receivable: 0,
  invoice: 0,
  service: 0
}

const overviewState = reactive<DimensionState<CrmAnalysisOverviewVO>>(
  createDimensionState<CrmAnalysisOverviewVO>()
)
const customerState = reactive<DimensionState<CrmAnalysisCustomerVO[]>>(
  createDimensionState<CrmAnalysisCustomerVO[]>()
)
const salesState = reactive<DimensionState<CrmAnalysisSalesVO>>(
  createDimensionState<CrmAnalysisSalesVO>()
)
const contractState = reactive<DimensionState<CrmAnalysisContractVO>>(
  createDimensionState<CrmAnalysisContractVO>()
)
const receivableState = reactive<DimensionState<CrmAnalysisReceivableVO>>(
  createDimensionState<CrmAnalysisReceivableVO>()
)
const invoiceState = reactive<DimensionState<CrmAnalysisInvoiceVO>>(
  createDimensionState<CrmAnalysisInvoiceVO>()
)
const serviceState = reactive<DimensionState<CrmAnalysisServiceVO>>(
  createDimensionState<CrmAnalysisServiceVO>()
)

const activeTab = ref<AnalysisTabKey>('customer')

async function loadDimension<T>(
  key: DimensionKey,
  state: DimensionState<T>,
  loader: () => Promise<T>
): Promise<void> {
  if (!hasViewPerm()) {
    state.data = null
    state.loading = false
    state.error = ''
    state.loadedVersion = appliedVersion.value
    return
  }
  const seq = ++dimensionSeqs[key]
  const version = appliedVersion.value
  state.loading = true
  state.error = ''
  try {
    const data = await loader()
    if (seq !== dimensionSeqs[key]) return
    state.data = data
    state.loadedVersion = version
  } catch (error) {
    if (seq !== dimensionSeqs[key]) return
    state.data = null
    state.loadedVersion = version
    state.error = errorMessage(error)
  } finally {
    if (seq === dimensionSeqs[key]) state.loading = false
  }
}

async function loadOverview(): Promise<void> {
  await loadDimension('overview', overviewState, () => getAnalysisOverview(buildQuery()))
}

const customerPaging = reactive({
  pageNum: 1,
  pageSize: 10,
  total: 0
})

async function loadCustomer(): Promise<void> {
  if (!hasViewPerm()) {
    customerState.data = null
    customerState.loading = false
    customerState.error = ''
    customerState.loadedVersion = appliedVersion.value
    return
  }
  const seq = ++dimensionSeqs.customer
  const version = appliedVersion.value
  customerState.loading = true
  customerState.error = ''
  try {
    const page = await listAnalysisCustomers({
      ...buildQuery(),
      pageNum: customerPaging.pageNum,
      pageSize: customerPaging.pageSize
    })
    if (seq !== dimensionSeqs.customer) return
    customerState.data = page.rows || []
    customerPaging.total = page.total || 0
    customerState.loadedVersion = version
  } catch (error) {
    if (seq !== dimensionSeqs.customer) return
    customerState.data = null
    customerPaging.total = 0
    customerState.loadedVersion = version
    customerState.error = errorMessage(error)
  } finally {
    if (seq === dimensionSeqs.customer) customerState.loading = false
  }
}

async function loadSales(): Promise<void> {
  await loadDimension('sales', salesState, () => getAnalysisSales(buildQuery()))
  if (activeTab.value === 'sales') scheduleRenderCharts()
}

async function loadContract(): Promise<void> {
  await loadDimension('contract', contractState, () => getAnalysisContract(buildQuery()))
  if (activeTab.value === 'contract') scheduleRenderCharts()
}

async function loadReceivable(): Promise<void> {
  await loadDimension('receivable', receivableState, () => getAnalysisReceivable(buildQuery()))
  if (activeTab.value === 'receivable') scheduleRenderCharts()
}

async function loadInvoice(): Promise<void> {
  await loadDimension('invoice', invoiceState, () => getAnalysisInvoice(buildQuery()))
  if (activeTab.value === 'invoice') scheduleRenderCharts()
}

async function loadService(): Promise<void> {
  await loadDimension('service', serviceState, () => getAnalysisService(buildQuery()))
  if (activeTab.value === 'service') scheduleRenderCharts()
}

function isAnalysisTabKey(value: string): value is AnalysisTabKey {
  return (
    value === 'customer' ||
    value === 'sales' ||
    value === 'contract' ||
    value === 'receivable' ||
    value === 'invoice' ||
    value === 'service'
  )
}

function loadTabByKey(tab: AnalysisTabKey): Promise<void> {
  switch (tab) {
    case 'customer':
      return loadCustomer()
    case 'sales':
      return loadSales()
    case 'contract':
      return loadContract()
    case 'receivable':
      return loadReceivable()
    case 'invoice':
      return loadInvoice()
    case 'service':
      return loadService()
    default:
      return Promise.resolve()
  }
}

function ensureTabLoaded(tab: AnalysisTabKey): void {
  if (!hasViewPerm()) return
  const version = appliedVersion.value
  if (tab === 'customer') {
    if (customerState.loadedVersion !== version) void loadCustomer()
    return
  }
  if (tab === 'sales') {
    if (salesState.loadedVersion !== version) void loadSales()
    else scheduleRenderCharts()
    return
  }
  if (tab === 'contract') {
    if (contractState.loadedVersion !== version) void loadContract()
    else scheduleRenderCharts()
    return
  }
  if (tab === 'receivable') {
    if (receivableState.loadedVersion !== version) void loadReceivable()
    else scheduleRenderCharts()
    return
  }
  if (tab === 'invoice') {
    if (invoiceState.loadedVersion !== version) void loadInvoice()
    else scheduleRenderCharts()
    return
  }
  if (serviceState.loadedVersion !== version) void loadService()
  else scheduleRenderCharts()
}

function handleTabChange(name: string | number): void {
  const key = String(name)
  if (!isAnalysisTabKey(key) || key === activeTab.value) return
  activeTab.value = key
}

function handleSearch(): void {
  syncAppliedFilter()
  appliedVersion.value += 1
  customerPaging.pageNum = 1
  void refreshCurrent()
}

function handleReset(): void {
  dateRange.value = []
  filterForm.customerId = null
  filterForm.ownerEmployeeId = null
  filterForm.deptId = null
  syncAppliedFilter()
  appliedVersion.value += 1
  customerPaging.pageNum = 1
  void refreshCurrent()
}

function handleRefresh(): void {
  appliedVersion.value += 1
  customerPaging.pageNum = 1
  void refreshCurrent()
}

async function refreshCurrent(): Promise<void> {
  if (!hasViewPerm()) return
  refreshing.value = true
  try {
    await Promise.all([loadOverview(), loadTabByKey(activeTab.value)])
  } finally {
    refreshing.value = false
  }
}

function handleCustomerPageChange(page: number): void {
  const next = Number(page)
  customerPaging.pageNum = Number.isFinite(next) && next > 0 ? Math.floor(next) : 1
  void loadCustomer()
}

function handleCustomerSizeChange(size: number): void {
  const next = Number(size)
  customerPaging.pageSize = Number.isFinite(next) && next > 0 ? Math.floor(next) : 10
  customerPaging.pageNum = 1
  void loadCustomer()
}

/* ==================== 概览指标（全部来自 overview 接口真实字段） ==================== */

interface OverviewMetric {
  label: string
  value: string
}

interface OverviewGroup {
  title: string
  metrics: OverviewMetric[]
}

const overviewData = computed<CrmAnalysisOverviewVO | null>(() => overviewState.data)

const overviewGroups = computed<OverviewGroup[]>(() => {
  const data = overviewState.data
  if (!data) return []
  return [
    {
      title: '客户与跟进',
      metrics: [
        { label: '客户总数', value: formatCount(data.totalCustomerCount) },
        { label: '活跃客户数', value: formatCount(data.activeCustomerCount) },
        { label: '新增客户数', value: formatCount(data.newCustomerCount) },
        { label: '跟进计划数', value: formatCount(data.followupPlanCount) },
        { label: '待跟进计划数', value: formatCount(data.pendingFollowupPlanCount) },
        { label: '客户活动数', value: formatCount(data.activityCount) }
      ]
    },
    {
      title: '报价与合同',
      metrics: [
        { label: '报价数', value: formatCount(data.quoteCount) },
        { label: '已确认报价数', value: formatCount(data.confirmedQuoteCount) },
        { label: '已确认报价金额', value: formatAmount(data.confirmedQuoteAmount) },
        { label: '合同数', value: formatCount(data.contractCount) },
        { label: '生效合同数', value: formatCount(data.activeContractCount) },
        { label: '生效合同金额', value: formatAmount(data.activeContractAmount) }
      ]
    },
    {
      title: '应收与回款',
      metrics: [
        { label: '应收计划金额', value: formatAmount(data.receivablePlanAmount) },
        { label: '已申报回款', value: formatAmount(data.declaredPaymentAmount) },
        { label: '已确认回款', value: formatAmount(data.receivedAmount) },
        { label: '逾期应收金额', value: formatAmount(data.overdueReceivableAmount) }
      ]
    },
    {
      title: '发票',
      metrics: [
        { label: '开票申请数', value: formatCount(data.invoiceApplicationCount) },
        { label: '开票申请金额', value: formatAmount(data.invoiceApplicationAmount) },
        { label: 'ERP 开票金额', value: formatAmount(data.erpInvoiceAmount) }
      ]
    },
    {
      title: '客户服务',
      metrics: [
        { label: '服务工单数', value: formatCount(data.serviceTicketCount) },
        { label: '未关闭服务工单数', value: formatCount(data.openServiceTicketCount) }
      ]
    }
  ]
})

/* ==================== 各维度数据 ==================== */

interface DistributionRow {
  code: string
  label: string
  count: number
  amount: number
}

function buildDistributionRows(
  rows: CrmAnalysisDistributionVO[] | undefined,
  labelOf: (code: string) => string
): DistributionRow[] {
  return (rows || []).map((row) => {
    const rawCode = row && row.code !== null && row.code !== undefined ? String(row.code) : ''
    const code = rawCode === '' ? 'UNKNOWN' : rawCode
    return {
      code,
      label: labelOf(code),
      count: analysisToNumber(row ? row.count : undefined),
      amount: analysisToNumber(row ? row.amount : undefined)
    }
  })
}

const customerRows = computed<CrmAnalysisCustomerVO[]>(() => customerState.data || [])

const salesData = computed<CrmAnalysisSalesVO | null>(() => salesState.data)
const salesMonthlyRows = computed(() => salesState.data?.monthly || [])
const salesOwnerRows = computed(() => salesState.data?.byOwner || [])
const salesCustomerRows = computed(() => salesState.data?.byCustomer || [])

const contractData = computed<CrmAnalysisContractVO | null>(() => contractState.data)
const contractRankingRows = computed(() => contractState.data?.customerRanking || [])
const contractStatusRows = computed<DistributionRow[]>(() =>
  buildDistributionRows(contractState.data?.statusDistribution, contractStatusLabel)
)

const receivableData = computed<CrmAnalysisReceivableVO | null>(() => receivableState.data)
const receivableByCustomerRows = computed(() => receivableState.data?.byCustomer || [])
const receivableByMonthRows = computed(() => receivableState.data?.byMonth || [])

const invoiceData = computed<CrmAnalysisInvoiceVO | null>(() => invoiceState.data)
const invoiceAppRows = computed<DistributionRow[]>(() =>
  buildDistributionRows(invoiceState.data?.applicationStatusDistribution, invoiceAppStatusLabel)
)
const invoiceErpRows = computed<DistributionRow[]>(() =>
  buildDistributionRows(invoiceState.data?.erpStatusDistribution, invoiceErpStatusLabel)
)

const serviceData = computed<CrmAnalysisServiceVO | null>(() => serviceState.data)
const serviceStatusRows = computed<DistributionRow[]>(() =>
  buildDistributionRows(serviceState.data?.statusDistribution, serviceStatusLabel)
)
const serviceTypeRows = computed<DistributionRow[]>(() =>
  buildDistributionRows(serviceState.data?.ticketTypeDistribution, serviceTypeLabel)
)
const serviceCategoryRows = computed<DistributionRow[]>(() =>
  buildDistributionRows(serviceState.data?.problemCategoryDistribution, problemCategoryLabel)
)
const serviceSatisfactionRows = computed<DistributionRow[]>(() =>
  buildDistributionRows(serviceState.data?.satisfactionDistribution, satisfactionLevelLabel)
)

/* ==================== ECharts 生命周期与渲染 ==================== */

const salesMonthlyRef = ref<HTMLElement>()
const contractStatusRef = ref<HTMLElement>()
const receivableMonthRef = ref<HTMLElement>()
const invoiceAppRef = ref<HTMLElement>()
const invoiceErpRef = ref<HTMLElement>()
const serviceStatusRef = ref<HTMLElement>()
const serviceTypeRef = ref<HTMLElement>()
const serviceCategoryRef = ref<HTMLElement>()
const serviceSatisfactionRef = ref<HTMLElement>()

type ChartKey =
  | 'salesMonthly'
  | 'contractStatus'
  | 'receivableMonth'
  | 'invoiceApp'
  | 'invoiceErp'
  | 'serviceStatus'
  | 'serviceType'
  | 'serviceCategory'
  | 'serviceSatisfaction'

const chartInstances: Record<ChartKey, echarts.ECharts | null> = {
  salesMonthly: null,
  contractStatus: null,
  receivableMonth: null,
  invoiceApp: null,
  invoiceErp: null,
  serviceStatus: null,
  serviceType: null,
  serviceCategory: null,
  serviceSatisfaction: null
}

function renderChart(
  key: ChartKey,
  el: HTMLElement | undefined,
  option: echarts.EChartsOption,
  hasData: boolean
): void {
  const existing = chartInstances[key]
  if (!el || !hasData) {
    if (existing && !existing.isDisposed()) {
      existing.clear()
    }
    return
  }
  if (existing && !existing.isDisposed() && existing.getDom() !== el) {
    existing.dispose()
    chartInstances[key] = null
  }
  if (el.clientWidth === 0 || el.clientHeight === 0) {
    return
  }
  const current = chartInstances[key]
  const chart = current && !current.isDisposed() ? current : echarts.init(el)
  chart.setOption(option, true)
  chart.resize()
  chartInstances[key] = chart
}

interface BarSeriesInput {
  name: string
  data: number[]
  color?: string
}

function buildPieOption(rows: DistributionRow[]): echarts.EChartsOption {
  const option: echarts.EChartsOption = {
    tooltip: { trigger: 'item' },
    legend: { type: 'scroll', orient: 'vertical', right: 8, top: 16, bottom: 16 },
    series: [
      {
        type: 'pie',
        radius: ['36%', '62%'],
        center: ['34%', '52%'],
        avoidLabelOverlap: true,
        itemStyle: { borderColor: '#ffffff', borderWidth: 1 },
        label: { formatter: '{b}: {c}' },
        data: rows.map((row) => ({ name: row.label, value: row.count }))
      }
    ]
  }
  return option
}

function buildBarOption(
  categories: string[],
  seriesList: BarSeriesInput[],
  horizontal = false
): echarts.EChartsOption {
  const legendData = seriesList.map((item) => item.name)
  if (horizontal) {
    const option: echarts.EChartsOption = {
      tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
      legend: { show: seriesList.length > 1, data: legendData, top: 0 },
      grid: { left: 132, right: 24, top: 36, bottom: 24 },
      xAxis: { type: 'value' },
      yAxis: { type: 'category', data: categories, axisLabel: { interval: 0 } },
      series: seriesList.map((item) => ({
        name: item.name,
        type: 'bar' as const,
        barMaxWidth: 24,
        itemStyle: { color: item.color },
        data: item.data
      }))
    }
    return option
  }
  const option: echarts.EChartsOption = {
    tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
    legend: { show: seriesList.length > 1, data: legendData, top: 0 },
    grid: { left: 72, right: 24, top: 36, bottom: 48 },
    xAxis: {
      type: 'category',
      data: categories,
      axisLabel: { interval: 0, rotate: categories.length > 6 ? 30 : 0 }
    },
    yAxis: { type: 'value' },
    series: seriesList.map((item) => ({
      name: item.name,
      type: 'bar' as const,
      barMaxWidth: 28,
      itemStyle: { color: item.color },
      data: item.data
    }))
  }
  return option
}

function buildReceivableMonthOption(rows: CrmAnalysisReceivableRowVO[]): echarts.EChartsOption {
  const option: echarts.EChartsOption = {
    tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
    legend: {
      data: ['应收计划金额', '逾期应收金额', '已申报回款', '已确认回款'],
      top: 0
    },
    grid: { left: 80, right: 24, top: 36, bottom: 36 },
    xAxis: { type: 'category', data: rows.map((row) => row.month || '—') },
    yAxis: { type: 'value' },
    series: [
      {
        name: '应收计划金额',
        type: 'bar' as const,
        barMaxWidth: 26,
        itemStyle: { color: '#1d4ed8' },
        data: rows.map((row) => analysisToNumber(row.planAmount))
      },
      {
        name: '逾期应收金额',
        type: 'bar' as const,
        barMaxWidth: 26,
        itemStyle: { color: '#f56c6c' },
        data: rows.map((row) => analysisToNumber(row.overdueAmount))
      },
      {
        name: '已申报回款',
        type: 'line' as const,
        smooth: true,
        itemStyle: { color: '#e6a23c' },
        data: rows.map((row) => analysisToNumber(row.declaredPaymentAmount))
      },
      {
        name: '已确认回款',
        type: 'line' as const,
        smooth: true,
        itemStyle: { color: '#67c23a' },
        data: rows.map((row) => analysisToNumber(row.confirmedPaymentAmount))
      }
    ]
  }
  return option
}

function renderSalesCharts(): void {
  const rows = salesMonthlyRows.value
  renderChart(
    'salesMonthly',
    salesMonthlyRef.value,
    buildBarOption(
      rows.map((row: CrmAnalysisSalesGroupVO) => row.groupKey || row.groupName || '—'),
      [
        {
          name: '确认报价金额',
          data: rows.map((row: CrmAnalysisSalesGroupVO) => analysisToNumber(row.confirmedQuoteAmount)),
          color: '#1d4ed8'
        },
        {
          name: '合同金额',
          data: rows.map((row: CrmAnalysisSalesGroupVO) => analysisToNumber(row.contractAmount)),
          color: '#e6a23c'
        }
      ]
    ),
    rows.length > 0
  )
}

function renderContractCharts(): void {
  const rows = contractStatusRows.value
  renderChart('contractStatus', contractStatusRef.value, buildPieOption(rows), rows.length > 0)
}

function renderReceivableCharts(): void {
  const rows = receivableByMonthRows.value
  renderChart(
    'receivableMonth',
    receivableMonthRef.value,
    buildReceivableMonthOption(rows),
    rows.length > 0
  )
}

function renderInvoiceCharts(): void {
  const appRows = invoiceAppRows.value
  renderChart('invoiceApp', invoiceAppRef.value, buildPieOption(appRows), appRows.length > 0)
  const erpRows = invoiceErpRows.value
  renderChart('invoiceErp', invoiceErpRef.value, buildPieOption(erpRows), erpRows.length > 0)
}

function renderServiceCharts(): void {
  const statusRows = serviceStatusRows.value
  renderChart('serviceStatus', serviceStatusRef.value, buildPieOption(statusRows), statusRows.length > 0)

  const typeRows = serviceTypeRows.value
  renderChart(
    'serviceType',
    serviceTypeRef.value,
    buildBarOption(
      typeRows.map((row: DistributionRow) => row.label),
      [{ name: '工单数', data: typeRows.map((row: DistributionRow) => row.count), color: '#1d4ed8' }]
    ),
    typeRows.length > 0
  )

  const categoryRows = serviceCategoryRows.value
  renderChart(
    'serviceCategory',
    serviceCategoryRef.value,
    buildBarOption(
      categoryRows.map((row: DistributionRow) => row.label),
      [{ name: '工单数', data: categoryRows.map((row: DistributionRow) => row.count), color: '#409eff' }],
      true
    ),
    categoryRows.length > 0
  )

  const satisfactionRows = serviceSatisfactionRows.value
  renderChart(
    'serviceSatisfaction',
    serviceSatisfactionRef.value,
    buildPieOption(satisfactionRows),
    satisfactionRows.length > 0
  )
}

function renderChartsForTab(tab: AnalysisTabKey): void {
  switch (tab) {
    case 'sales':
      renderSalesCharts()
      return
    case 'contract':
      renderContractCharts()
      return
    case 'receivable':
      renderReceivableCharts()
      return
    case 'invoice':
      renderInvoiceCharts()
      return
    case 'service':
      renderServiceCharts()
      return
    default:
      return
  }
}

function scheduleRenderCharts(): void {
  const tab = activeTab.value
  void nextTick(() => {
    if (tab !== activeTab.value) return
    renderChartsForTab(tab)
  })
}

function handleWindowResize(): void {
  renderChartsForTab(activeTab.value)
}

function disposeCharts(): void {
  ;(Object.keys(chartInstances) as ChartKey[]).forEach((key) => {
    const chart = chartInstances[key]
    if (chart && !chart.isDisposed()) {
      chart.dispose()
    }
    chartInstances[key] = null
  })
}

watch(activeTab, (tab: AnalysisTabKey) => {
  ensureTabLoaded(tab)
})

onMounted(() => {
  window.addEventListener('resize', handleWindowResize)
  void refreshCurrent()
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleWindowResize)
  disposeCharts()
})
</script>

<template>
  <div class="crm-analysis-page">
    <el-result
      v-if="!hasViewPerm()"
      icon="warning"
      title="无权访问"
      sub-title="当前账号缺少经营分析查看权限（crm:analysis:view）"
    />
    <template v-else>
      <!-- 筛选区 -->
      <el-card shadow="never" class="filter-card">
        <el-form :model="filterForm" label-width="72px" class="filter-form" @submit.prevent>
          <el-row :gutter="12">
            <el-col :xs="24" :sm="12" :md="7" :lg="7">
              <el-form-item label="统计日期">
                <el-date-picker
                  v-model="dateRange"
                  type="daterange"
                  value-format="YYYY-MM-DD"
                  range-separator="-"
                  start-placeholder="开始日期"
                  end-placeholder="结束日期"
                  style="width: 100%"
                />
              </el-form-item>
            </el-col>
            <el-col :xs="24" :sm="12" :md="6" :lg="6">
              <el-form-item label="客户">
                <RemoteSelect
                  :model-value="filterForm.customerId || null"
                  :loader="crmCustomerSelectorLoader"
                  placeholder="全部客户（可搜索）"
                  @update:model-value="handleFilterCustomerChange"
                />
              </el-form-item>
            </el-col>
            <el-col :xs="24" :sm="12" :md="5" :lg="5">
              <el-form-item label="负责人">
                <EmployeeSelect
                  :model-value="filterForm.ownerEmployeeId || null"
                  placeholder="全部负责人"
                  @update:model-value="handleFilterOwnerChange"
                />
              </el-form-item>
            </el-col>
            <el-col :xs="24" :sm="12" :md="6" :lg="6">
              <el-form-item label="部门">
                <DepartmentSelect
                  :model-value="filterForm.deptId || null"
                  placeholder="全部部门"
                  @update:model-value="handleFilterDeptChange"
                />
              </el-form-item>
            </el-col>
          </el-row>
          <div class="filter-actions">
            <el-button type="primary" icon="Search" :loading="refreshing" @click="handleSearch">
              查询
            </el-button>
            <el-button icon="RefreshLeft" :disabled="refreshing" @click="handleReset">重置</el-button>
            <el-button icon="Refresh" :loading="refreshing" @click="handleRefresh">刷新</el-button>
            <span class="filter-summary">{{ appliedFilterText }}</span>
          </div>
        </el-form>
      </el-card>

      <!-- 经营概览 -->
      <el-card shadow="never" class="overview-card">
        <div class="section-header">
          <span class="section-title">经营概览</span>
          <span class="section-desc">所有指标为后端按当前口径实时聚合的只读结果</span>
          <div class="section-extra">
            <el-button
              icon="Refresh"
              size="small"
              :loading="overviewState.loading"
              @click="loadOverview"
            >
              刷新概览
            </el-button>
          </div>
        </div>
        <el-alert
          v-if="overviewState.error"
          type="error"
          :closable="false"
          show-icon
          class="inline-error"
        >
          <template #title>
            <span class="error-text">经营概览加载失败：{{ overviewState.error }}</span>
            <el-button type="danger" link size="small" @click="loadOverview">重试</el-button>
          </template>
        </el-alert>
        <div v-loading="overviewState.loading" class="overview-body">
          <el-empty
            v-if="!overviewData && !overviewState.loading && !overviewState.error"
            description="暂无概览数据"
            :image-size="64"
          />
          <div v-else-if="overviewData" class="overview-groups">
            <div v-for="group in overviewGroups" :key="group.title" class="metric-group">
              <div class="metric-group-title">{{ group.title }}</div>
              <el-row :gutter="12">
                <el-col
                  v-for="metric in group.metrics"
                  :key="metric.label"
                  :xs="12"
                  :sm="8"
                  :md="6"
                  :lg="4"
                >
                  <div class="metric-card">
                    <div class="metric-label">{{ metric.label }}</div>
                    <div class="metric-value" :title="metric.value">{{ metric.value }}</div>
                  </div>
                </el-col>
              </el-row>
            </div>
          </div>
        </div>
      </el-card>

      <!-- 维度分析 -->
      <el-card shadow="never" class="tabs-card">
        <el-tabs :model-value="activeTab" @tab-change="handleTabChange">
          <!-- 客户分析 -->
          <el-tab-pane label="客户分析" name="customer">
            <div class="tab-body">
              <el-alert
                v-if="customerState.error"
                type="error"
                :closable="false"
                show-icon
                class="inline-error"
              >
                <template #title>
                  <span class="error-text">客户分析加载失败：{{ customerState.error }}</span>
                  <el-button type="danger" link size="small" @click="loadCustomer">重试</el-button>
                </template>
              </el-alert>
              <div v-loading="customerState.loading" class="tab-content">
                <template v-if="customerState.data">
                  <el-table
                    :data="customerRows"
                    size="small"
                    border
                    empty-text="暂无客户分析数据"
                  >
                    <el-table-column label="客户名称" min-width="170" fixed="left" show-overflow-tooltip>
                      <template #default="{ row }">{{ formatText(row.customerName) }}</template>
                    </el-table-column>
                    <el-table-column label="客户编码" min-width="130" show-overflow-tooltip>
                      <template #default="{ row }">{{ formatText(row.customerCode) }}</template>
                    </el-table-column>
                    <el-table-column label="客户类型" min-width="110">
                      <template #default="{ row }">{{ customerTypeLabel(row.customerType) }}</template>
                    </el-table-column>
                    <el-table-column label="客户分类" min-width="100">
                      <template #default="{ row }">{{ customerCategoryLabel(row.customerCategory) }}</template>
                    </el-table-column>
                    <el-table-column label="客户等级" min-width="110">
                      <template #default="{ row }">{{ customerLevelLabel(row.customerLevel) }}</template>
                    </el-table-column>
                    <el-table-column label="客户状态" min-width="90" align="center">
                      <template #default="{ row }">
                        <el-tag size="small" :type="customerStatusTagType(row.customerStatus)">
                          {{ customerStatusLabel(row.customerStatus) }}
                        </el-tag>
                      </template>
                    </el-table-column>
                    <el-table-column label="重点客户" min-width="90" align="center">
                      <template #default="{ row }">{{ flagLabel(row.isKeyCustomer) }}</template>
                    </el-table-column>
                    <el-table-column label="负责人" min-width="120">
                      <template #default="{ row }">
                        <GadRefLabel kind="employee" :value="row.ownerEmployeeId" />
                      </template>
                    </el-table-column>
                    <el-table-column label="所属部门" min-width="130">
                      <template #default="{ row }">
                        <GadRefLabel kind="department" :value="row.deptId" />
                      </template>
                    </el-table-column>
                    <el-table-column label="创建时间" min-width="160">
                      <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
                    </el-table-column>
                    <el-table-column label="跟进计划数" min-width="100" align="right">
                      <template #default="{ row }">{{ formatCount(row.followupPlanCount) }}</template>
                    </el-table-column>
                    <el-table-column label="客户活动数" min-width="100" align="right">
                      <template #default="{ row }">{{ formatCount(row.activityCount) }}</template>
                    </el-table-column>
                    <el-table-column label="报价数" min-width="85" align="right">
                      <template #default="{ row }">{{ formatCount(row.quoteCount) }}</template>
                    </el-table-column>
                    <el-table-column label="已确认报价金额" min-width="135" align="right">
                      <template #default="{ row }">{{ formatAmount(row.confirmedQuoteAmount) }}</template>
                    </el-table-column>
                    <el-table-column label="合同数" min-width="85" align="right">
                      <template #default="{ row }">{{ formatCount(row.contractCount) }}</template>
                    </el-table-column>
                    <el-table-column label="生效合同金额" min-width="130" align="right">
                      <template #default="{ row }">{{ formatAmount(row.activeContractAmount) }}</template>
                    </el-table-column>
                    <el-table-column label="应收计划金额" min-width="130" align="right">
                      <template #default="{ row }">{{ formatAmount(row.receivablePlanAmount) }}</template>
                    </el-table-column>
                    <el-table-column label="已申报回款" min-width="125" align="right">
                      <template #default="{ row }">{{ formatAmount(row.declaredPaymentAmount) }}</template>
                    </el-table-column>
                    <el-table-column label="已确认回款" min-width="125" align="right">
                      <template #default="{ row }">{{ formatAmount(row.receivedAmount) }}</template>
                    </el-table-column>
                    <el-table-column label="逾期应收金额" min-width="130" align="right">
                      <template #default="{ row }">{{ formatAmount(row.overdueReceivableAmount) }}</template>
                    </el-table-column>
                    <el-table-column label="开票申请数" min-width="100" align="right">
                      <template #default="{ row }">{{ formatCount(row.invoiceApplicationCount) }}</template>
                    </el-table-column>
                    <el-table-column label="已开票金额" min-width="125" align="right">
                      <template #default="{ row }">{{ formatAmount(row.invoiceAmount) }}</template>
                    </el-table-column>
                    <el-table-column label="服务工单数" min-width="100" align="right">
                      <template #default="{ row }">{{ formatCount(row.serviceTicketCount) }}</template>
                    </el-table-column>
                    <el-table-column label="未关闭工单数" min-width="105" align="right">
                      <template #default="{ row }">{{ formatCount(row.openServiceTicketCount) }}</template>
                    </el-table-column>
                  </el-table>
                  <div class="pagination-wrap">
                    <el-pagination
                      v-model:current-page="customerPaging.pageNum"
                      v-model:page-size="customerPaging.pageSize"
                      :total="customerPaging.total"
                      :page-sizes="[10, 20, 50, 100]"
                      layout="total, sizes, prev, pager, next, jumper"
                      background
                      small
                      @current-change="handleCustomerPageChange"
                      @size-change="handleCustomerSizeChange"
                    />
                  </div>
                </template>
                <el-empty
                  v-else-if="!customerState.loading && !customerState.error"
                  description="暂无客户分析数据"
                  :image-size="64"
                />
              </div>
            </div>
          </el-tab-pane>

          <!-- 销售分析 -->
          <el-tab-pane label="销售分析" name="sales">
            <div class="tab-body">
              <el-alert
                v-if="salesState.error"
                type="error"
                :closable="false"
                show-icon
                class="inline-error"
              >
                <template #title>
                  <span class="error-text">销售分析加载失败：{{ salesState.error }}</span>
                  <el-button type="danger" link size="small" @click="loadSales">重试</el-button>
                </template>
              </el-alert>
              <div v-loading="salesState.loading" class="tab-content">
                <template v-if="salesData">
                  <el-row :gutter="12" class="stat-row">
                    <el-col :xs="12" :sm="8" :lg="4">
                      <div class="stat-mini">
                        <div class="stat-mini-label">报价数</div>
                        <div class="stat-mini-value">{{ formatCount(salesData.quoteCount) }}</div>
                      </div>
                    </el-col>
                    <el-col :xs="12" :sm="8" :lg="5">
                      <div class="stat-mini">
                        <div class="stat-mini-label">已确认报价数</div>
                        <div class="stat-mini-value">{{ formatCount(salesData.confirmedQuoteCount) }}</div>
                      </div>
                    </el-col>
                    <el-col :xs="12" :sm="8" :lg="5">
                      <div class="stat-mini">
                        <div class="stat-mini-label">已确认报价金额</div>
                        <div class="stat-mini-value">{{ formatAmount(salesData.confirmedQuoteAmount) }}</div>
                      </div>
                    </el-col>
                    <el-col :xs="12" :sm="8" :lg="4">
                      <div class="stat-mini">
                        <div class="stat-mini-label">合同数</div>
                        <div class="stat-mini-value">{{ formatCount(salesData.contractCount) }}</div>
                      </div>
                    </el-col>
                    <el-col :xs="12" :sm="8" :lg="6">
                      <div class="stat-mini">
                        <div class="stat-mini-label">合同金额</div>
                        <div class="stat-mini-value">{{ formatAmount(salesData.contractAmount) }}</div>
                      </div>
                    </el-col>
                  </el-row>

                  <div class="chart-card">
                    <div class="chart-header">
                      <span class="chart-title">月度销售趋势</span>
                      <span class="chart-tip">确认报价金额 / 合同金额（按月份 yyyy-MM）</span>
                    </div>
                    <div
                      v-show="salesMonthlyRows.length > 0"
                      ref="salesMonthlyRef"
                      class="chart-box"
                    ></div>
                    <el-empty
                      v-if="salesMonthlyRows.length === 0"
                      description="暂无月度销售数据"
                      :image-size="64"
                    />
                  </div>

                  <el-row :gutter="12">
                    <el-col :xs="24" :lg="12">
                      <div class="table-card">
                        <div class="card-title">按负责人汇总</div>
                        <el-table
                          :data="salesOwnerRows"
                          size="small"
                          border
                          empty-text="暂无负责人维度数据"
                        >
                          <el-table-column label="负责人" min-width="130">
                            <template #default="{ row }">
                              <GadRefLabel kind="employee" :value="row.groupKey || row.groupName" />
                            </template>
                          </el-table-column>
                          <el-table-column label="报价数" min-width="75" align="right">
                            <template #default="{ row }">{{ formatCount(row.quoteCount) }}</template>
                          </el-table-column>
                          <el-table-column label="已确认报价数" min-width="100" align="right">
                            <template #default="{ row }">{{ formatCount(row.confirmedQuoteCount) }}</template>
                          </el-table-column>
                          <el-table-column label="已确认报价金额" min-width="125" align="right">
                            <template #default="{ row }">{{ formatAmount(row.confirmedQuoteAmount) }}</template>
                          </el-table-column>
                          <el-table-column label="合同数" min-width="75" align="right">
                            <template #default="{ row }">{{ formatCount(row.contractCount) }}</template>
                          </el-table-column>
                          <el-table-column label="合同金额" min-width="120" align="right">
                            <template #default="{ row }">{{ formatAmount(row.contractAmount) }}</template>
                          </el-table-column>
                        </el-table>
                      </div>
                    </el-col>
                    <el-col :xs="24" :lg="12">
                      <div class="table-card">
                        <div class="card-title">按客户汇总</div>
                        <el-table
                          :data="salesCustomerRows"
                          size="small"
                          border
                          empty-text="暂无客户维度数据"
                        >
                          <el-table-column label="客户" min-width="150" show-overflow-tooltip>
                            <template #default="{ row }">
                              {{ formatText(row.groupName || row.groupKey) }}
                            </template>
                          </el-table-column>
                          <el-table-column label="报价数" min-width="75" align="right">
                            <template #default="{ row }">{{ formatCount(row.quoteCount) }}</template>
                          </el-table-column>
                          <el-table-column label="已确认报价数" min-width="100" align="right">
                            <template #default="{ row }">{{ formatCount(row.confirmedQuoteCount) }}</template>
                          </el-table-column>
                          <el-table-column label="已确认报价金额" min-width="125" align="right">
                            <template #default="{ row }">{{ formatAmount(row.confirmedQuoteAmount) }}</template>
                          </el-table-column>
                          <el-table-column label="合同数" min-width="75" align="right">
                            <template #default="{ row }">{{ formatCount(row.contractCount) }}</template>
                          </el-table-column>
                          <el-table-column label="合同金额" min-width="120" align="right">
                            <template #default="{ row }">{{ formatAmount(row.contractAmount) }}</template>
                          </el-table-column>
                        </el-table>
                      </div>
                    </el-col>
                  </el-row>
                </template>
                <el-empty
                  v-else-if="!salesState.loading && !salesState.error"
                  description="暂无销售分析数据"
                  :image-size="64"
                />
              </div>
            </div>
          </el-tab-pane>

          <!-- 合同分析 -->
          <el-tab-pane label="合同分析" name="contract">
            <div class="tab-body">
              <el-alert
                v-if="contractState.error"
                type="error"
                :closable="false"
                show-icon
                class="inline-error"
              >
                <template #title>
                  <span class="error-text">合同分析加载失败：{{ contractState.error }}</span>
                  <el-button type="danger" link size="small" @click="loadContract">重试</el-button>
                </template>
              </el-alert>
              <div v-loading="contractState.loading" class="tab-content">
                <template v-if="contractData">
                  <el-row :gutter="12" class="stat-row">
                    <el-col :xs="12" :sm="12" :lg="6">
                      <div class="stat-mini">
                        <div class="stat-mini-label">合同数</div>
                        <div class="stat-mini-value">{{ formatCount(contractData.contractCount) }}</div>
                      </div>
                    </el-col>
                    <el-col :xs="12" :sm="12" :lg="6">
                      <div class="stat-mini">
                        <div class="stat-mini-label">合同总金额</div>
                        <div class="stat-mini-value">{{ formatAmount(contractData.totalAmount) }}</div>
                      </div>
                    </el-col>
                    <el-col :xs="12" :sm="12" :lg="6">
                      <div class="stat-mini">
                        <div class="stat-mini-label">生效合同金额</div>
                        <div class="stat-mini-value">{{ formatAmount(contractData.activeContractAmount) }}</div>
                      </div>
                    </el-col>
                    <el-col :xs="12" :sm="12" :lg="6">
                      <div class="stat-mini">
                        <div class="stat-mini-label">合同变更数</div>
                        <div class="stat-mini-value">{{ formatCount(contractData.changeCount) }}</div>
                      </div>
                    </el-col>
                  </el-row>

                  <el-row :gutter="12">
                    <el-col :xs="24" :lg="12">
                      <div class="chart-card">
                        <div class="chart-header">
                          <span class="chart-title">合同状态分布</span>
                          <span class="chart-tip">按合同数量</span>
                        </div>
                        <div
                          v-show="contractStatusRows.length > 0"
                          ref="contractStatusRef"
                          class="chart-box"
                        ></div>
                        <el-empty
                          v-if="contractStatusRows.length === 0"
                          description="暂无合同状态分布"
                          :image-size="64"
                        />
                      </div>
                    </el-col>
                    <el-col :xs="24" :lg="12">
                      <div class="table-card">
                        <div class="card-title">合同状态明细</div>
                        <el-table
                          :data="contractStatusRows"
                          size="small"
                          border
                          empty-text="暂无合同状态分布"
                        >
                          <el-table-column prop="label" label="合同状态" min-width="120" />
                          <el-table-column label="数量" min-width="90" align="right">
                            <template #default="{ row }">{{ formatCount(row.count) }}</template>
                          </el-table-column>
                          <el-table-column label="合同金额" min-width="130" align="right">
                            <template #default="{ row }">{{ formatAmount(row.amount) }}</template>
                          </el-table-column>
                        </el-table>
                      </div>
                    </el-col>
                  </el-row>

                  <div class="table-card">
                    <div class="card-title">客户合同排行（按合同金额 Top 20）</div>
                    <el-table
                      :data="contractRankingRows"
                      size="small"
                      border
                      empty-text="暂无客户合同排行"
                    >
                      <el-table-column type="index" label="排名" width="70" align="center" />
                      <el-table-column label="客户" min-width="200" show-overflow-tooltip>
                        <template #default="{ row }">
                          {{ formatText(row.customerName || row.customerId) }}
                        </template>
                      </el-table-column>
                      <el-table-column label="合同数" min-width="100" align="right">
                        <template #default="{ row }">{{ formatCount(row.contractCount) }}</template>
                      </el-table-column>
                      <el-table-column label="合同总金额" min-width="140" align="right">
                        <template #default="{ row }">{{ formatAmount(row.totalAmount) }}</template>
                      </el-table-column>
                      <el-table-column label="生效金额" min-width="140" align="right">
                        <template #default="{ row }">{{ formatAmount(row.activeAmount) }}</template>
                      </el-table-column>
                    </el-table>
                  </div>
                </template>
                <el-empty
                  v-else-if="!contractState.loading && !contractState.error"
                  description="暂无合同分析数据"
                  :image-size="64"
                />
              </div>
            </div>
          </el-tab-pane>

          <!-- 应收回款分析 -->
          <el-tab-pane label="应收回款" name="receivable">
            <div class="tab-body">
              <el-alert
                v-if="receivableState.error"
                type="error"
                :closable="false"
                show-icon
                class="inline-error"
              >
                <template #title>
                  <span class="error-text">应收回款分析加载失败：{{ receivableState.error }}</span>
                  <el-button type="danger" link size="small" @click="loadReceivable">重试</el-button>
                </template>
              </el-alert>
              <div v-loading="receivableState.loading" class="tab-content">
                <template v-if="receivableData">
                  <el-row :gutter="12" class="stat-row">
                    <el-col :xs="12" :sm="12" :lg="6">
                      <div class="stat-mini">
                        <div class="stat-mini-label">应收计划金额</div>
                        <div class="stat-mini-value">{{ formatAmount(receivableData.planAmount) }}</div>
                      </div>
                    </el-col>
                    <el-col :xs="12" :sm="12" :lg="6">
                      <div class="stat-mini">
                        <div class="stat-mini-label">逾期应收金额</div>
                        <div class="stat-mini-value">{{ formatAmount(receivableData.overdueAmount) }}</div>
                      </div>
                    </el-col>
                    <el-col :xs="12" :sm="12" :lg="6">
                      <div class="stat-mini">
                        <div class="stat-mini-label">已申报回款</div>
                        <div class="stat-mini-value">
                          {{ formatAmount(receivableData.declaredPaymentAmount) }}
                        </div>
                      </div>
                    </el-col>
                    <el-col :xs="12" :sm="12" :lg="6">
                      <div class="stat-mini">
                        <div class="stat-mini-label">已确认回款</div>
                        <div class="stat-mini-value">
                          {{ formatAmount(receivableData.confirmedPaymentAmount) }}
                        </div>
                      </div>
                    </el-col>
                  </el-row>

                  <div class="chart-card">
                    <div class="chart-header">
                      <span class="chart-title">月度应收与回款</span>
                      <span class="chart-tip">按应收计划月份 / 回款月份（yyyy-MM）</span>
                    </div>
                    <div
                      v-show="receivableByMonthRows.length > 0"
                      ref="receivableMonthRef"
                      class="chart-box"
                    ></div>
                    <el-empty
                      v-if="receivableByMonthRows.length === 0"
                      description="暂无月度应收回款数据"
                      :image-size="64"
                    />
                  </div>

                  <div class="table-card">
                    <div class="card-title">按客户汇总</div>
                    <el-table
                      :data="receivableByCustomerRows"
                      size="small"
                      border
                      empty-text="暂无客户应收数据"
                    >
                      <el-table-column label="客户" min-width="180" show-overflow-tooltip>
                        <template #default="{ row }">
                          {{ formatText(row.customerName || row.customerId) }}
                        </template>
                      </el-table-column>
                      <el-table-column label="应收计划金额" min-width="130" align="right">
                        <template #default="{ row }">{{ formatAmount(row.planAmount) }}</template>
                      </el-table-column>
                      <el-table-column label="逾期应收金额" min-width="130" align="right">
                        <template #default="{ row }">{{ formatAmount(row.overdueAmount) }}</template>
                      </el-table-column>
                      <el-table-column label="已申报回款" min-width="125" align="right">
                        <template #default="{ row }">{{ formatAmount(row.declaredPaymentAmount) }}</template>
                      </el-table-column>
                      <el-table-column label="已确认回款" min-width="125" align="right">
                        <template #default="{ row }">{{ formatAmount(row.confirmedPaymentAmount) }}</template>
                      </el-table-column>
                    </el-table>
                  </div>

                  <div class="table-card">
                    <div class="card-title">按月份明细</div>
                    <el-table
                      :data="receivableByMonthRows"
                      size="small"
                      border
                      empty-text="暂无月份应收数据"
                    >
                      <el-table-column label="月份" min-width="110">
                        <template #default="{ row }">{{ formatText(row.month) }}</template>
                      </el-table-column>
                      <el-table-column label="应收计划金额" min-width="130" align="right">
                        <template #default="{ row }">{{ formatAmount(row.planAmount) }}</template>
                      </el-table-column>
                      <el-table-column label="逾期应收金额" min-width="130" align="right">
                        <template #default="{ row }">{{ formatAmount(row.overdueAmount) }}</template>
                      </el-table-column>
                      <el-table-column label="已申报回款" min-width="125" align="right">
                        <template #default="{ row }">{{ formatAmount(row.declaredPaymentAmount) }}</template>
                      </el-table-column>
                      <el-table-column label="已确认回款" min-width="125" align="right">
                        <template #default="{ row }">{{ formatAmount(row.confirmedPaymentAmount) }}</template>
                      </el-table-column>
                    </el-table>
                  </div>
                </template>
                <el-empty
                  v-else-if="!receivableState.loading && !receivableState.error"
                  description="暂无应收回款数据"
                  :image-size="64"
                />
              </div>
            </div>
          </el-tab-pane>

          <!-- 发票分析 -->
          <el-tab-pane label="发票分析" name="invoice">
            <div class="tab-body">
              <el-alert
                v-if="invoiceState.error"
                type="error"
                :closable="false"
                show-icon
                class="inline-error"
              >
                <template #title>
                  <span class="error-text">发票分析加载失败：{{ invoiceState.error }}</span>
                  <el-button type="danger" link size="small" @click="loadInvoice">重试</el-button>
                </template>
              </el-alert>
              <div v-loading="invoiceState.loading" class="tab-content">
                <template v-if="invoiceData">
                  <el-row :gutter="12" class="stat-row">
                    <el-col :xs="12" :sm="8" :lg="4">
                      <div class="stat-mini">
                        <div class="stat-mini-label">开票申请数</div>
                        <div class="stat-mini-value">{{ formatCount(invoiceData.applicationCount) }}</div>
                      </div>
                    </el-col>
                    <el-col :xs="12" :sm="8" :lg="4">
                      <div class="stat-mini">
                        <div class="stat-mini-label">开票申请金额</div>
                        <div class="stat-mini-value">{{ formatAmount(invoiceData.applicationAmount) }}</div>
                      </div>
                    </el-col>
                    <el-col :xs="12" :sm="8" :lg="4">
                      <div class="stat-mini">
                        <div class="stat-mini-label">已批准申请数</div>
                        <div class="stat-mini-value">{{ formatCount(invoiceData.approvedCount) }}</div>
                      </div>
                    </el-col>
                    <el-col :xs="12" :sm="8" :lg="4">
                      <div class="stat-mini">
                        <div class="stat-mini-label">已批准金额</div>
                        <div class="stat-mini-value">{{ formatAmount(invoiceData.approvedAmount) }}</div>
                      </div>
                    </el-col>
                    <el-col :xs="12" :sm="8" :lg="4">
                      <div class="stat-mini">
                        <div class="stat-mini-label">ERP 发票数</div>
                        <div class="stat-mini-value">{{ formatCount(invoiceData.erpInvoiceCount) }}</div>
                      </div>
                    </el-col>
                    <el-col :xs="12" :sm="8" :lg="4">
                      <div class="stat-mini">
                        <div class="stat-mini-label">ERP 开票金额</div>
                        <div class="stat-mini-value">{{ formatAmount(invoiceData.erpInvoiceAmount) }}</div>
                      </div>
                    </el-col>
                  </el-row>

                  <el-row :gutter="12">
                    <el-col :xs="24" :lg="12">
                      <div class="chart-card">
                        <div class="chart-header">
                          <span class="chart-title">开票申请状态分布</span>
                          <span class="chart-tip">按申请数量</span>
                        </div>
                        <div
                          v-show="invoiceAppRows.length > 0"
                          ref="invoiceAppRef"
                          class="chart-box"
                        ></div>
                        <el-empty
                          v-if="invoiceAppRows.length === 0"
                          description="暂无开票申请状态分布"
                          :image-size="64"
                        />
                      </div>
                    </el-col>
                    <el-col :xs="24" :lg="12">
                      <div class="chart-card">
                        <div class="chart-header">
                          <span class="chart-title">ERP 发票状态分布</span>
                          <span class="chart-tip">按发票数量</span>
                        </div>
                        <div
                          v-show="invoiceErpRows.length > 0"
                          ref="invoiceErpRef"
                          class="chart-box"
                        ></div>
                        <el-empty
                          v-if="invoiceErpRows.length === 0"
                          description="暂无 ERP 发票状态分布"
                          :image-size="64"
                        />
                      </div>
                    </el-col>
                  </el-row>

                  <el-row :gutter="12">
                    <el-col :xs="24" :lg="12">
                      <div class="table-card">
                        <div class="card-title">开票申请状态明细</div>
                        <el-table
                          :data="invoiceAppRows"
                          size="small"
                          border
                          empty-text="暂无开票申请状态分布"
                        >
                          <el-table-column prop="label" label="申请状态" min-width="120" />
                          <el-table-column label="数量" min-width="90" align="right">
                            <template #default="{ row }">{{ formatCount(row.count) }}</template>
                          </el-table-column>
                          <el-table-column label="金额" min-width="130" align="right">
                            <template #default="{ row }">{{ formatAmount(row.amount) }}</template>
                          </el-table-column>
                        </el-table>
                      </div>
                    </el-col>
                    <el-col :xs="24" :lg="12">
                      <div class="table-card">
                        <div class="card-title">ERP 发票状态明细</div>
                        <el-table
                          :data="invoiceErpRows"
                          size="small"
                          border
                          empty-text="暂无 ERP 发票状态分布"
                        >
                          <el-table-column prop="label" label="发票状态" min-width="120" />
                          <el-table-column label="数量" min-width="90" align="right">
                            <template #default="{ row }">{{ formatCount(row.count) }}</template>
                          </el-table-column>
                          <el-table-column label="金额" min-width="130" align="right">
                            <template #default="{ row }">{{ formatAmount(row.amount) }}</template>
                          </el-table-column>
                        </el-table>
                      </div>
                    </el-col>
                  </el-row>
                </template>
                <el-empty
                  v-else-if="!invoiceState.loading && !invoiceState.error"
                  description="暂无发票分析数据"
                  :image-size="64"
                />
              </div>
            </div>
          </el-tab-pane>

          <!-- 客户服务分析 -->
          <el-tab-pane label="客户服务" name="service">
            <div class="tab-body">
              <el-alert
                v-if="serviceState.error"
                type="error"
                :closable="false"
                show-icon
                class="inline-error"
              >
                <template #title>
                  <span class="error-text">客户服务分析加载失败：{{ serviceState.error }}</span>
                  <el-button type="danger" link size="small" @click="loadService">重试</el-button>
                </template>
              </el-alert>
              <div v-loading="serviceState.loading" class="tab-content">
                <template v-if="serviceData">
                  <el-row :gutter="12" class="stat-row">
                    <el-col :xs="12" :sm="8" :lg="4">
                      <div class="stat-mini">
                        <div class="stat-mini-label">服务工单总数</div>
                        <div class="stat-mini-value">{{ formatCount(serviceData.ticketCount) }}</div>
                      </div>
                    </el-col>
                    <el-col :xs="12" :sm="8" :lg="4">
                      <div class="stat-mini">
                        <div class="stat-mini-label">未关闭工单数</div>
                        <div class="stat-mini-value">{{ formatCount(serviceData.openTicketCount) }}</div>
                      </div>
                    </el-col>
                    <el-col :xs="12" :sm="8" :lg="4">
                      <div class="stat-mini">
                        <div class="stat-mini-label">已关闭工单数</div>
                        <div class="stat-mini-value">{{ formatCount(serviceData.closedCount) }}</div>
                      </div>
                    </el-col>
                    <el-col :xs="12" :sm="8" :lg="4">
                      <div class="stat-mini">
                        <div class="stat-mini-label">质量问题工单数</div>
                        <div class="stat-mini-value">{{ formatCount(serviceData.qualityIssueCount) }}</div>
                      </div>
                    </el-col>
                    <el-col :xs="12" :sm="8" :lg="4">
                      <div class="stat-mini">
                        <div class="stat-mini-label">客户反馈数</div>
                        <div class="stat-mini-value">{{ formatCount(serviceData.feedbackCount) }}</div>
                      </div>
                    </el-col>
                    <el-col :xs="12" :sm="8" :lg="4">
                      <div class="stat-mini">
                        <div class="stat-mini-label">平均满意度</div>
                        <div class="stat-mini-value">
                          {{ formatScore(serviceData.avgSatisfactionScore) }}
                        </div>
                      </div>
                    </el-col>
                  </el-row>

                  <el-row :gutter="12">
                    <el-col :xs="24" :lg="12">
                      <div class="chart-card">
                        <div class="chart-header">
                          <span class="chart-title">工单状态分布</span>
                          <span class="chart-tip">按工单数量</span>
                        </div>
                        <div
                          v-show="serviceStatusRows.length > 0"
                          ref="serviceStatusRef"
                          class="chart-box"
                        ></div>
                        <el-empty
                          v-if="serviceStatusRows.length === 0"
                          description="暂无工单状态分布"
                          :image-size="64"
                        />
                      </div>
                    </el-col>
                    <el-col :xs="24" :lg="12">
                      <div class="chart-card">
                        <div class="chart-header">
                          <span class="chart-title">服务类型分布</span>
                          <span class="chart-tip">按工单数量</span>
                        </div>
                        <div
                          v-show="serviceTypeRows.length > 0"
                          ref="serviceTypeRef"
                          class="chart-box"
                        ></div>
                        <el-empty
                          v-if="serviceTypeRows.length === 0"
                          description="暂无服务类型分布"
                          :image-size="64"
                        />
                      </div>
                    </el-col>
                    <el-col :xs="24" :lg="12">
                      <div class="chart-card">
                        <div class="chart-header">
                          <span class="chart-title">问题分类分布</span>
                          <span class="chart-tip">按工单数量</span>
                        </div>
                        <div
                          v-show="serviceCategoryRows.length > 0"
                          ref="serviceCategoryRef"
                          class="chart-box"
                        ></div>
                        <el-empty
                          v-if="serviceCategoryRows.length === 0"
                          description="暂无问题分类分布"
                          :image-size="64"
                        />
                      </div>
                    </el-col>
                    <el-col :xs="24" :lg="12">
                      <div class="chart-card">
                        <div class="chart-header">
                          <span class="chart-title">满意度分布</span>
                          <span class="chart-tip">按反馈数量</span>
                        </div>
                        <div
                          v-show="serviceSatisfactionRows.length > 0"
                          ref="serviceSatisfactionRef"
                          class="chart-box"
                        ></div>
                        <el-empty
                          v-if="serviceSatisfactionRows.length === 0"
                          description="暂无满意度分布"
                          :image-size="64"
                        />
                      </div>
                    </el-col>
                  </el-row>
                </template>
                <el-empty
                  v-else-if="!serviceState.loading && !serviceState.error"
                  description="暂无客户服务分析数据"
                  :image-size="64"
                />
              </div>
            </div>
          </el-tab-pane>
        </el-tabs>
      </el-card>
    </template>
  </div>
</template>

<style scoped>
.crm-analysis-page {
  padding: 12px;
}

.filter-card,
.overview-card,
.tabs-card {
  margin-bottom: 12px;
  border-radius: 6px;
}

.filter-form :deep(.el-form-item) {
  margin-bottom: 8px;
}

.filter-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.filter-summary {
  margin-left: 4px;
  color: #909399;
  font-size: 12px;
}

.section-header {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 10px;
}

.section-title {
  font-size: 15px;
  font-weight: 600;
  color: #303133;
}

.section-desc {
  color: #909399;
  font-size: 12px;
}

.section-extra {
  margin-left: auto;
}

.inline-error {
  margin-bottom: 10px;
}

.error-text {
  margin-right: 8px;
}

.overview-body {
  min-height: 80px;
}

.overview-groups {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.metric-group-title {
  margin-bottom: 6px;
  font-size: 13px;
  font-weight: 600;
  color: #606266;
  border-left: 3px solid #409eff;
  padding-left: 6px;
  line-height: 1.2;
}

.metric-card {
  margin-bottom: 10px;
  padding: 8px 10px;
  background: #f7f9fc;
  border: 1px solid #ebeef5;
  border-radius: 4px;
}

.metric-label {
  color: #909399;
  font-size: 12px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.metric-value {
  margin-top: 4px;
  color: #303133;
  font-size: 16px;
  font-weight: 600;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.tab-body {
  padding-top: 4px;
}

.tab-content {
  min-height: 220px;
}

.stat-row {
  margin-bottom: 4px;
}

.stat-mini {
  margin-bottom: 10px;
  padding: 8px 10px;
  background: #f7f9fc;
  border: 1px solid #ebeef5;
  border-radius: 4px;
}

.stat-mini-label {
  color: #909399;
  font-size: 12px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.stat-mini-value {
  margin-top: 4px;
  color: #303133;
  font-size: 16px;
  font-weight: 600;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.chart-card,
.table-card {
  margin-bottom: 12px;
  padding: 10px 12px;
  background: #ffffff;
  border: 1px solid #ebeef5;
  border-radius: 4px;
}

.chart-header {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 6px;
}

.chart-title {
  font-size: 14px;
  font-weight: 600;
  color: #303133;
}

.chart-tip {
  color: #909399;
  font-size: 12px;
}

.chart-box {
  width: 100%;
  height: 280px;
}

.card-title {
  margin-bottom: 8px;
  font-size: 14px;
  font-weight: 600;
  color: #303133;
}

.pagination-wrap {
  display: flex;
  justify-content: flex-end;
  margin-top: 10px;
}
</style>
