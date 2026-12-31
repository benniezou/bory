<script setup lang="ts" name="CrmInvoice">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
/**
 * CRM 销售发票管理（开票申请 / ERP 发票同步只读 / 发票业务关联只读）
 *
 * 后端契约（CrmInvoiceController / CrmInvoiceDtos / CrmInvoiceVO）：
 * - 权限：开票申请查询、新增、修改、提交为 crm:invoice:list；审批、驳回为 crm:invoice:approve。
 * - 开票申请仅 DRAFT 允许修改与提交，提交必须携带乐观锁 version；仅 SUBMITTED 允许审批/驳回（version 必填），
 *   驳回原因必填；已驳回、已批准、已取消状态不可再次提交或审批（与服务端状态机一致）。
 * - 开票明细金额、税额、行号、合计金额均由服务端计算，前端仅提交数量、单价、税率等输入项；
 *   列表与详情仅展示服务端金额字段，录入弹窗中的金额为前端预估并明确标注以服务端为准。
 * - 编辑时所属客户与合同不可变更（服务端强校验），明细、抬头快照等可编辑。
 * - ERP 发票同步、发票业务关联为只读服务端视图，不提供任何写操作。
 * - 客户/合同/ERP 发票同步选项由本模块封装的真实列表接口获取，接口不可用时表单降级为手工输入 ID。
 */
import { computed, getCurrentInstance, nextTick, onMounted, reactive, ref, watch } from 'vue'
import { ElMessageBox } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import { normalizeError } from '@/utils/gad/common/error-normalizer'
import { formatDateTime } from '@/utils/gad/common/display'
import EmployeeSelect from '@/components/gad/common/selector/EmployeeSelect.vue'
import {
  approveInvoiceApplication,
  createInvoiceApplication,
  getInvoiceApplication,
  listInvoiceApplications,
  listInvoiceContractOptions,
  listInvoiceCustomerOptions,
  listInvoiceRelations,
  listInvoiceSyncOptions,
  listInvoiceSyncs,
  rejectInvoiceApplication,
  submitInvoiceApplication,
  updateInvoiceApplication,
  getInvoiceCustomerBrief
} from '@/api/crm/invoice'
import type {
  InvoiceApplicationItemPayload,
  InvoiceApplicationQuery,
  InvoiceApplicationSavePayload,
  InvoiceApplicationVO,
  InvoiceRelationQuery,
  InvoiceRelationSyncVO,
  InvoiceSyncOption,
  InvoiceSyncQuery,
  InvoiceSyncVO
} from '@/types/crm/invoice'
import type { CrmContractOption, CrmCustomerOption } from '@/types/crm/receivable'

const { proxy } = getCurrentInstance() as any

/* ==================== 字典与本地兜底文案 ==================== */

type TagType = 'primary' | 'success' | 'info' | 'warning' | 'danger'

interface DictItem {
  label: string
  value: string
  elTagType?: string
  elTagClass?: string
}

interface FallbackEntry {
  label: string
  type: TagType
}

const APPLICATION_TYPE_FALLBACK: Record<string, FallbackEntry> = {
  NORMAL: { label: '正常开票', type: 'primary' },
  RED: { label: '红字申请', type: 'danger' },
  OTHER: { label: '其他', type: 'info' }
}

const INVOICE_TYPE_FALLBACK: Record<string, FallbackEntry> = {
  VAT_SPECIAL: { label: '增值税专用发票', type: 'primary' },
  VAT_NORMAL: { label: '增值税普通发票', type: 'info' },
  VAT_E_SPECIAL: { label: '电子增值税专用发票', type: 'success' },
  VAT_E_NORMAL: { label: '电子增值税普通发票', type: 'info' },
  OTHER: { label: '其他', type: 'info' }
}

const TITLE_TYPE_FALLBACK: Record<string, FallbackEntry> = {
  COMPANY: { label: '企业单位', type: 'primary' },
  PERSON: { label: '个人', type: 'info' }
}

const APPLICATION_STATUS_FALLBACK: Record<string, FallbackEntry> = {
  DRAFT: { label: '草稿', type: 'info' },
  SUBMITTED: { label: '已提交', type: 'warning' },
  APPROVED: { label: '已批准', type: 'success' },
  REJECTED: { label: '已驳回', type: 'danger' },
  CANCELLED: { label: '已取消', type: 'danger' }
}

const INVOICE_DIRECTION_FALLBACK: Record<string, FallbackEntry> = {
  NORMAL: { label: '蓝字发票', type: 'primary' },
  RED: { label: '红字发票', type: 'danger' }
}

const INVOICE_STATUS_FALLBACK: Record<string, FallbackEntry> = {
  ISSUED: { label: '已开具', type: 'success' },
  RED_ISSUED: { label: '已红冲', type: 'danger' },
  VOIDED: { label: '已作废', type: 'warning' },
  CANCELLED: { label: '已取消', type: 'danger' }
}

const SYNC_STATUS_FALLBACK: Record<string, FallbackEntry> = {
  PENDING: { label: '待同步', type: 'warning' },
  SUCCESS: { label: '同步成功', type: 'success' },
  FAILED: { label: '同步失败', type: 'danger' }
}

const APPROVAL_ACTION_FALLBACK: Record<string, FallbackEntry> = {
  SUBMIT: { label: '提交', type: 'primary' },
  APPROVE: { label: '审批通过', type: 'success' },
  REJECT: { label: '驳回', type: 'danger' },
  WITHDRAW: { label: '撤回', type: 'info' }
}

const {
  crm_invoice_application_type,
  crm_invoice_type,
  crm_invoice_title_type,
  crm_invoice_application_status,
  crm_invoice_direction,
  crm_invoice_status,
  crm_sync_status
} = useDict(
  'crm_invoice_application_type',
  'crm_invoice_type',
  'crm_invoice_title_type',
  'crm_invoice_application_status',
  'crm_invoice_direction',
  'crm_invoice_status',
  'crm_sync_status'
)

function dictList(options: unknown): DictItem[] {
  if (!Array.isArray(options)) return []
  const result: DictItem[] = []
  options.forEach((raw) => {
    if (typeof raw !== 'object' || raw === null) return
    const record = raw as { label?: unknown; value?: unknown; elTagType?: unknown; elTagClass?: unknown }
    if (typeof record.label !== 'string' || record.value === undefined || record.value === null) return
    result.push({
      label: record.label,
      value: String(record.value),
      elTagType: typeof record.elTagType === 'string' ? record.elTagType : undefined,
      elTagClass: typeof record.elTagClass === 'string' ? record.elTagClass : undefined
    })
  })
  return result
}

function dictLabel(options: unknown, fallback: Record<string, FallbackEntry>, value?: string | null): string {
  if (!value) return '-'
  const hit = dictList(options).find((item) => item.value === value)
  if (hit) return hit.label
  return fallback[value]?.label ?? value
}

function dictTagType(options: unknown, fallback: Record<string, FallbackEntry>, value?: string | null): TagType {
  if (!value) return 'info'
  const hit = dictList(options).find((item) => item.value === value)
  const raw = hit?.elTagType
  if (raw === 'primary' || raw === 'success' || raw === 'info' || raw === 'warning' || raw === 'danger') {
    return raw
  }
  return fallback[value]?.type ?? 'info'
}

function dictSelectOptions(
  options: unknown,
  fallback: Record<string, FallbackEntry>
): Array<{ label: string; value: string }> {
  const list = dictList(options)
  if (list.length > 0) {
    return list.map((item) => ({ label: item.label, value: item.value }))
  }
  return Object.entries(fallback).map(([value, meta]) => ({ value, label: meta.label }))
}

const applicationTypeOptions = computed(() =>
  dictSelectOptions(crm_invoice_application_type.value, APPLICATION_TYPE_FALLBACK)
)
const invoiceTypeOptions = computed(() => dictSelectOptions(crm_invoice_type.value, INVOICE_TYPE_FALLBACK))
const titleTypeOptions = computed(() => dictSelectOptions(crm_invoice_title_type.value, TITLE_TYPE_FALLBACK))
const applicationStatusOptions = computed(() =>
  dictSelectOptions(crm_invoice_application_status.value, APPLICATION_STATUS_FALLBACK)
)
const directionOptions = computed(() => dictSelectOptions(crm_invoice_direction.value, INVOICE_DIRECTION_FALLBACK))
const invoiceStatusOptions = computed(() => dictSelectOptions(crm_invoice_status.value, INVOICE_STATUS_FALLBACK))
const syncStatusOptions = computed(() => dictSelectOptions(crm_sync_status.value, SYNC_STATUS_FALLBACK))

/* ==================== 展示格式化 ==================== */

function formatAmount(value?: string | number | null): string {
  if (value === null || value === undefined || value === '') return '-'
  const num = typeof value === 'number' ? value : Number(value)
  if (!Number.isFinite(num)) return String(value)
  return num.toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 6 })
}

function formatQuantity(value?: string | number | null): string {
  if (value === null || value === undefined || value === '') return '-'
  const num = typeof value === 'number' ? value : Number(value)
  if (!Number.isFinite(num)) return String(value)
  return num.toLocaleString('zh-CN', { minimumFractionDigits: 0, maximumFractionDigits: 6 })
}

function formatRatio(value?: string | number | null): string {
  if (value === null || value === undefined || value === '') return '-'
  const num = typeof value === 'number' ? value : Number(value)
  if (!Number.isFinite(num)) return String(value)
  return `${(num * 100).toFixed(2).replace(/\.?0+$/, '')}%`
}

function dateLabel(value?: string | null): string {
  if (!value) return '-'
  return String(value).slice(0, 10)
}

function dateTimeLabel(value?: string | null): string {
  if (!value) return '-'
  return formatDateTime(value)
}

function textOrDash(value?: string | number | null): string {
  if (value === null || value === undefined) return '-'
  const text = String(value).trim()
  return text === '' ? '-' : text
}

function taxIncludedLabel(value?: number | string | null): string {
  if (value === null || value === undefined || value === '') return '-'
  const num = Number(value)
  if (num === 1) return '含税'
  if (num === 0) return '不含税'
  return String(value)
}

function approvalActionLabel(value?: string | null): string {
  if (!value) return '-'
  return APPROVAL_ACTION_FALLBACK[value]?.label ?? value
}

function approvalActionTag(value?: string | null): TagType {
  if (!value) return 'info'
  return APPROVAL_ACTION_FALLBACK[value]?.type ?? 'info'
}

function toNumberOrUndefined(value?: string | number | null): number | undefined {
  if (value === null || value === undefined || value === '') return undefined
  const num = typeof value === 'number' ? value : Number(value)
  return Number.isFinite(num) ? num : undefined
}

/** 下拉清空时可能得到 undefined，统一转成安全字符串再 trim */
function safeText(value: unknown): string {
  if (typeof value === 'string') return value
  if (value === null || value === undefined) return ''
  return String(value)
}

function isMissingNumber(value: number | null | undefined): value is null | undefined {
  return value === undefined || value === null
}

/** 日期范围组件清空时可能回传 null，统一安全解析为起止字符串 */
function rangeValues(range: unknown): [string | undefined, string | undefined] {
  if (!Array.isArray(range)) return [undefined, undefined]
  const start = typeof range[0] === 'string' && range[0] !== '' ? range[0] : undefined
  const end = typeof range[1] === 'string' && range[1] !== '' ? range[1] : undefined
  return [start, end]
}

function resolveTaxIncluded(value: unknown): number {
  return Number(value) === 0 ? 0 : 1
}

/* ==================== Tab 与公共状态 ==================== */

const activeTab = ref('application')
const actionError = ref('')

function clearActionError(): void {
  actionError.value = ''
}

/* ==================== 公共选项（客户 / 合同 / ERP 发票同步） ==================== */

const customerOptions = ref<CrmCustomerOption[]>([])
const customerOptionsLoading = ref(false)
const contractOptions = ref<CrmContractOption[]>([])
const contractOptionsLoading = ref(false)
const syncOptions = ref<InvoiceSyncOption[]>([])
const syncOptionsLoading = ref(false)

async function loadCustomerOptions(): Promise<void> {
  customerOptionsLoading.value = true
  try {
    customerOptions.value = await listInvoiceCustomerOptions()
  } finally {
    customerOptionsLoading.value = false
  }
}

async function loadContractOptions(): Promise<void> {
  contractOptionsLoading.value = true
  try {
    contractOptions.value = await listInvoiceContractOptions()
  } finally {
    contractOptionsLoading.value = false
  }
}

async function loadSyncOptions(): Promise<void> {
  syncOptionsLoading.value = true
  try {
    syncOptions.value = await listInvoiceSyncOptions()
  } finally {
    syncOptionsLoading.value = false
  }
}

async function loadReferenceOptions(): Promise<void> {
  await Promise.all([loadCustomerOptions(), loadContractOptions()])
}

function customerDisplay(customerId?: string | null): string {
  const id = safeText(customerId).trim()
  if (!id) return '-'
  const hit = customerOptions.value.find((item: CrmCustomerOption) => item.id === id)
  return hit ? hit.label : id
}

function contractDisplay(contractId?: string | null): string {
  const id = safeText(contractId).trim()
  if (!id) return '-'
  const hit =
    contractOptions.value.find((item: CrmContractOption) => item.id === id) ||
    formContractList.value.find((item: CrmContractOption) => item.id === id)
  return hit ? hit.label : id
}

/* ==================== 通用校验器 ==================== */

function validateTaxIncluded(_rule: any, value: unknown, callback: (error?: Error) => void): void {
  const num = Number(value)
  if (num === 0 || num === 1) {
    callback()
    return
  }
  callback(new Error('请选择是否含税'))
}

/* ==================== 开票申请列表 ==================== */

const applicationRows = ref<InvoiceApplicationVO[]>([])
const applicationTotal = ref(0)
const applicationLoading = ref(false)
const applicationError = ref('')
const submittedRange = ref<string[]>([])
const submittingId = ref('')

const applicationQuery = reactive<InvoiceApplicationQuery>({
  pageNum: 1,
  pageSize: 10,
  keyword: undefined,
  applicationNo: undefined,
  customerId: undefined,
  contractId: undefined,
  applicationType: undefined,
  invoiceType: undefined,
  invoiceTitleType: undefined,
  applicationStatus: undefined,
  currencyCode: undefined,
  ownerEmployeeId: undefined,
  submittedFrom: undefined,
  submittedTo: undefined
})

function isDraft(row: InvoiceApplicationVO): boolean {
  return row.applicationStatus === 'DRAFT'
}

function isSubmitted(row: InvoiceApplicationVO): boolean {
  return row.applicationStatus === 'SUBMITTED'
}

async function getApplicationList(): Promise<void> {
  const [submittedFrom, submittedTo] = rangeValues(submittedRange.value)
  applicationQuery.submittedFrom = submittedFrom
  applicationQuery.submittedTo = submittedTo
  applicationLoading.value = true
  applicationError.value = ''
  try {
    const page = await listInvoiceApplications({ ...applicationQuery })
    applicationRows.value = page.rows
    applicationTotal.value = page.total
  } catch (error) {
    applicationRows.value = []
    applicationTotal.value = 0
    applicationError.value = normalizeError(error).message
  } finally {
    applicationLoading.value = false
  }
}

function handleApplicationQuery(): void {
  applicationQuery.pageNum = 1
  void getApplicationList()
}

function resetApplicationQuery(): void {
  applicationQuery.keyword = undefined
  applicationQuery.applicationNo = undefined
  applicationQuery.customerId = undefined
  applicationQuery.contractId = undefined
  applicationQuery.applicationType = undefined
  applicationQuery.invoiceType = undefined
  applicationQuery.invoiceTitleType = undefined
  applicationQuery.applicationStatus = undefined
  applicationQuery.currencyCode = undefined
  applicationQuery.ownerEmployeeId = undefined
  applicationQuery.pageNum = 1
  submittedRange.value = []
  void getApplicationList()
}

/* ==================== 开票申请详情抽屉 ==================== */

const applicationDetailVisible = ref(false)
const applicationDetailLoading = ref(false)
const applicationDetailError = ref('')
const applicationDetail = ref<InvoiceApplicationVO | null>(null)
const applicationDetailId = ref('')

async function loadApplicationDetail(): Promise<void> {
  if (!applicationDetailId.value) return
  applicationDetailLoading.value = true
  applicationDetailError.value = ''
  try {
    applicationDetail.value = await getInvoiceApplication(applicationDetailId.value)
  } catch (error) {
    applicationDetail.value = null
    applicationDetailError.value = normalizeError(error).message
  } finally {
    applicationDetailLoading.value = false
  }
}

function openApplicationDetail(row: InvoiceApplicationVO): void {
  applicationDetailId.value = row.id
  applicationDetail.value = null
  applicationDetailError.value = ''
  applicationDetailVisible.value = true
  void loadApplicationDetail()
}

async function refreshAfterMutation(saved?: InvoiceApplicationVO): Promise<void> {
  if (activeTab.value === 'application') {
    await getApplicationList()
  }
  if (saved && applicationDetailVisible.value && applicationDetailId.value === saved.id) {
    applicationDetail.value = saved
    applicationDetailError.value = ''
  }
}

/* ==================== 开票申请表单（新增 / 编辑草稿） ==================== */

interface InvoiceItemFormRow {
  key: number
  productId: string
  productCode: string
  productName: string
  specification: string
  unitCode: string
  quantity: number | undefined
  unitPrice: number | undefined
  taxRate: number | undefined
  invoiceItemCategory: string
  remarks: string
}

/** 是否含税单选绑定类型：Element Plus radio-group 发射 string | number | boolean | undefined */
type TaxIncludedBinding = string | number | boolean | undefined

interface InvoiceApplicationFormState {
  id: string
  applicationNo: string
  customerId: string
  contractId: string
  applicationType: string
  originalInvoiceId: string
  customerNameSnapshot: string
  taxpayerNoSnapshot: string
  invoiceAddressSnapshot: string
  invoicePhoneSnapshot: string
  bankNameSnapshot: string
  bankAccountSnapshot: string
  invoiceType: string
  invoiceTitleType: string
  currencyCode: string
  taxIncluded: TaxIncludedBinding
  applicationReason: string
  remarks: string
  items: InvoiceItemFormRow[]
  version: number | undefined
}

interface ItemAmountPreview {
  untaxed: number | null
  tax: number | null
  total: number | null
}

let itemRowSeed = 0

function nextItemKey(): number {
  itemRowSeed += 1
  return itemRowSeed
}

function createEmptyItemRow(): InvoiceItemFormRow {
  return {
    key: nextItemKey(),
    productId: '',
    productCode: '',
    productName: '',
    specification: '',
    unitCode: '',
    quantity: undefined,
    unitPrice: undefined,
    taxRate: undefined,
    invoiceItemCategory: '',
    remarks: ''
  }
}

function createEmptyApplicationForm(): InvoiceApplicationFormState {
  return {
    id: '',
    applicationNo: '',
    customerId: '',
    contractId: '',
    applicationType: 'NORMAL',
    originalInvoiceId: '',
    customerNameSnapshot: '',
    taxpayerNoSnapshot: '',
    invoiceAddressSnapshot: '',
    invoicePhoneSnapshot: '',
    bankNameSnapshot: '',
    bankAccountSnapshot: '',
    invoiceType: '',
    invoiceTitleType: '',
    currencyCode: 'CNY',
    taxIncluded: 1,
    applicationReason: '',
    remarks: '',
    items: [],
    version: undefined
  }
}

const applicationDialogVisible = ref(false)
const applicationFormMode = ref<'create' | 'edit'>('create')
const applicationFormRef = ref<FormInstance>()
const applicationForm = reactive<InvoiceApplicationFormState>(createEmptyApplicationForm())
const applicationSubmitting = ref(false)
const applicationSubmitError = ref('')
const applicationItemsError = ref('')
const applicationDialogLoading = ref(false)
const applicationDialogLoadError = ref('')
const editingApplicationId = ref('')

const formContractList = ref<CrmContractOption[]>([])
const formContractLoading = ref(false)
const formContractLoadedForCustomer = ref('')

async function loadFormContractOptions(customerId?: string): Promise<void> {
  const normalized = safeText(customerId).trim()
  formContractLoading.value = true
  try {
    const fetched = await listInvoiceContractOptions({ customerId: normalized || undefined })
    formContractList.value = fetched
    formContractLoadedForCustomer.value = normalized
  } finally {
    formContractLoading.value = false
  }
}

const formContractOptions = computed<CrmContractOption[]>(() => {
  const customerId = safeText(applicationForm.customerId).trim()
  const base = formContractList.value
  const matched =
    customerId && formContractLoadedForCustomer.value !== customerId
      ? base.filter((item: CrmContractOption) => !item.customerId || item.customerId === customerId)
      : base
  const currentId = safeText(applicationForm.contractId).trim()
  if (currentId && !matched.some((item: CrmContractOption) => item.id === currentId)) {
    const current = base.find((item: CrmContractOption) => item.id === currentId) || contractOptions.value.find((item: CrmContractOption) => item.id === currentId)
    if (current) return [...matched, current]
  }
  return matched
})

const previewCurrency = computed(() => safeText(applicationForm.currencyCode).trim().toUpperCase() || '-')

const applicationRules: FormRules = {
  customerId: [{ required: true, message: '请选择或输入客户', trigger: ['blur', 'change'] }],
  contractId: [{ required: true, message: '请选择或输入合同', trigger: ['blur', 'change'] }],
  invoiceType: [{ required: true, message: '请选择发票类型', trigger: ['blur', 'change'] }],
  currencyCode: [
    { required: true, message: '请输入币种', trigger: ['blur', 'change'] },
    { max: 12, message: '币种不能超过12个字符', trigger: ['blur', 'change'] }
  ],
  taxIncluded: [{ validator: validateTaxIncluded, trigger: 'change' }],
  customerNameSnapshot: [{ max: 200, message: '客户名称不能超过200个字符', trigger: 'blur' }],
  taxpayerNoSnapshot: [{ max: 64, message: '纳税人识别号不能超过64个字符', trigger: 'blur' }],
  invoiceAddressSnapshot: [{ max: 500, message: '开票地址不能超过500个字符', trigger: 'blur' }],
  invoicePhoneSnapshot: [{ max: 64, message: '开票电话不能超过64个字符', trigger: 'blur' }],
  bankNameSnapshot: [{ max: 200, message: '开户行不能超过200个字符', trigger: 'blur' }],
  bankAccountSnapshot: [{ max: 100, message: '开户账号不能超过100个字符', trigger: 'blur' }],
  applicationReason: [{ max: 1000, message: '申请原因不能超过1000个字符', trigger: 'blur' }],
  remarks: [{ max: 1000, message: '备注不能超过1000个字符', trigger: 'blur' }]
}

async function applyCustomerSnapshot(customerId: string): Promise<void> {
  const normalized = safeText(customerId).trim()
  if (!normalized) return
  const option = customerOptions.value.find((item: CrmCustomerOption) => item.id === normalized)
  if (option) {
    if (option.customerName) applicationForm.customerNameSnapshot = option.customerName
    if (option.taxpayerNo) applicationForm.taxpayerNoSnapshot = option.taxpayerNo
    if (option.mainPhone) applicationForm.invoicePhoneSnapshot = option.mainPhone
    if (option.currencyCode) applicationForm.currencyCode = option.currencyCode
  }
  const brief = await getInvoiceCustomerBrief(normalized)
  if (brief && safeText(applicationForm.customerId).trim() === normalized) {
    if (brief.customerName) applicationForm.customerNameSnapshot = brief.customerName
    if (brief.taxpayerNo) applicationForm.taxpayerNoSnapshot = brief.taxpayerNo
    if (brief.mainPhone) applicationForm.invoicePhoneSnapshot = brief.mainPhone
    if (brief.currencyCode) applicationForm.currencyCode = brief.currencyCode
  }
}

function handleApplicationCustomerChange(): void {
  applicationForm.contractId = ''
  applicationForm.originalInvoiceId = ''
  const customerId = safeText(applicationForm.customerId).trim()
  if (!customerId) return
  void loadFormContractOptions(customerId)
  void applyCustomerSnapshot(customerId)
}

function handleApplicationContractChange(): void {
  const contract = formContractOptions.value.find((item: CrmContractOption) => item.id === applicationForm.contractId)
  if (!contract) return
  if (contract.currencyCode) applicationForm.currencyCode = contract.currencyCode
  const customerId = safeText(applicationForm.customerId).trim()
  if (contract.customerId && contract.customerId !== customerId) {
    applicationForm.customerId = contract.customerId
    void applyCustomerSnapshot(contract.customerId)
  }
}

function handleApplicationTypeChange(): void {
  const type = safeText(applicationForm.applicationType).trim()
  if (type === 'RED') {
    if (syncOptions.value.length === 0) void loadSyncOptions()
  } else {
    applicationForm.originalInvoiceId = ''
  }
}

function fillApplicationForm(detail: InvoiceApplicationVO): void {
  Object.assign(applicationForm, {
    id: detail.id,
    applicationNo: detail.applicationNo ?? '',
    customerId: detail.customerId ?? '',
    contractId: detail.contractId ?? '',
    applicationType: detail.applicationType || 'NORMAL',
    originalInvoiceId: detail.originalInvoiceId ?? '',
    customerNameSnapshot: detail.customerNameSnapshot ?? '',
    taxpayerNoSnapshot: detail.taxpayerNoSnapshot ?? '',
    invoiceAddressSnapshot: detail.invoiceAddressSnapshot ?? '',
    invoicePhoneSnapshot: detail.invoicePhoneSnapshot ?? '',
    bankNameSnapshot: detail.bankNameSnapshot ?? '',
    bankAccountSnapshot: detail.bankAccountSnapshot ?? '',
    invoiceType: detail.invoiceType ?? '',
    invoiceTitleType: detail.invoiceTitleType ?? '',
    currencyCode: detail.currencyCode || 'CNY',
    taxIncluded: Number(detail.taxIncluded) === 0 ? 0 : 1,
    applicationReason: detail.applicationReason ?? '',
    remarks: detail.remarks ?? '',
    version: detail.version
  })
  const sortedItems = Array.isArray(detail.items)
    ? [...detail.items].sort((a, b) => (a.lineNo ?? 0) - (b.lineNo ?? 0))
    : []
  applicationForm.items = sortedItems.map((item) => ({
    key: nextItemKey(),
    productId: item.productId ?? '',
    productCode: item.productCode ?? '',
    productName: item.productName ?? '',
    specification: item.specification ?? '',
    unitCode: item.unitCode ?? '',
    quantity: toNumberOrUndefined(item.quantity),
    unitPrice: toNumberOrUndefined(item.unitPrice),
    taxRate: toNumberOrUndefined(item.taxRate),
    invoiceItemCategory: item.invoiceItemCategory ?? '',
    remarks: item.remarks ?? ''
  }))
  if (applicationForm.items.length === 0) {
    applicationForm.items.push(createEmptyItemRow())
  }
}

function openApplicationCreate(): void {
  editingApplicationId.value = ''
  applicationFormMode.value = 'create'
  Object.assign(applicationForm, createEmptyApplicationForm())
  applicationForm.items = [createEmptyItemRow()]
  applicationSubmitError.value = ''
  applicationItemsError.value = ''
  applicationDialogLoadError.value = ''
  applicationDialogLoading.value = false
  applicationDialogVisible.value = true
  formContractList.value = [...contractOptions.value]
  formContractLoadedForCustomer.value = ''
  void loadFormContractOptions('')
  void loadReferenceOptions()
  void nextTick(() => applicationFormRef.value?.clearValidate())
}

async function loadEditDetail(id: string): Promise<void> {
  applicationDialogLoading.value = true
  applicationDialogLoadError.value = ''
  try {
    const detail = await getInvoiceApplication(id)
    fillApplicationForm(detail)
    const customerId = safeText(detail.customerId).trim()
    void loadFormContractOptions(customerId || undefined)
    if (detail.applicationType === 'RED' && syncOptions.value.length === 0) {
      void loadSyncOptions()
    }
  } catch (error) {
    applicationDialogLoadError.value = normalizeError(error).message
  } finally {
    applicationDialogLoading.value = false
  }
}

function openApplicationEdit(row: InvoiceApplicationVO): void {
  if (row.applicationStatus !== 'DRAFT') {
    actionError.value = '仅草稿状态的开票申请可以修改'
    return
  }
  editingApplicationId.value = row.id
  applicationFormMode.value = 'edit'
  Object.assign(applicationForm, createEmptyApplicationForm())
  applicationForm.items = []
  applicationSubmitError.value = ''
  applicationItemsError.value = ''
  applicationDialogLoadError.value = ''
  applicationDialogVisible.value = true
  formContractList.value = [...contractOptions.value]
  formContractLoadedForCustomer.value = ''
  void loadEditDetail(row.id)
  void nextTick(() => applicationFormRef.value?.clearValidate())
}

function retryApplicationEdit(): void {
  if (!editingApplicationId.value) return
  void loadEditDetail(editingApplicationId.value)
}

function handleAddItemRow(): void {
  applicationForm.items.push(createEmptyItemRow())
  applicationItemsError.value = ''
}

function removeItemRow(index: number): void {
  if (applicationForm.items.length <= 1) {
    applicationItemsError.value = '至少保留一条开票明细'
    return
  }
  applicationForm.items.splice(index, 1)
  applicationItemsError.value = ''
}

function roundAmount(value: number): number {
  return Math.round((value + Number.EPSILON) * 100) / 100
}

/** 仅用于录入时的前端预估，保存后金额以服务端计算为准 */
function previewItemAmounts(row: InvoiceItemFormRow): ItemAmountPreview {
  const quantity = row.quantity
  const unitPrice = row.unitPrice
  const taxRate = row.taxRate
  if (isMissingNumber(quantity) || isMissingNumber(unitPrice) || isMissingNumber(taxRate)) {
    return { untaxed: null, tax: null, total: null }
  }
  if (
    !Number.isFinite(quantity) ||
    !Number.isFinite(unitPrice) ||
    !Number.isFinite(taxRate) ||
    quantity <= 0 ||
    unitPrice < 0 ||
    taxRate < 0 ||
    taxRate > 1
  ) {
    return { untaxed: null, tax: null, total: null }
  }
  const base = roundAmount(quantity * unitPrice)
  if (resolveTaxIncluded(applicationForm.taxIncluded) === 1) {
    const untaxed = roundAmount(base / (1 + taxRate))
    const tax = roundAmount(base - untaxed)
    return { untaxed, tax, total: base }
  }
  const tax = roundAmount(base * taxRate)
  const total = roundAmount(base + tax)
  return { untaxed: base, tax, total }
}

const itemPreviewTotals = computed<ItemAmountPreview>(() => {
  const rows = applicationForm.items
  if (rows.length === 0) return { untaxed: null, tax: null, total: null }
  let untaxed = 0
  let tax = 0
  let total = 0
  for (const row of rows) {
    const preview = previewItemAmounts(row)
    if (preview.untaxed === null || preview.tax === null || preview.total === null) {
      return { untaxed: null, tax: null, total: null }
    }
    untaxed = roundAmount(untaxed + preview.untaxed)
    tax = roundAmount(tax + preview.tax)
    total = roundAmount(total + preview.total)
  }
  return { untaxed, tax, total }
})

function formatPreviewAmount(value: number | null): string {
  return value === null ? '-' : formatAmount(value)
}

function validateItemRows(): { items: InvoiceApplicationItemPayload[]; error: string } {
  if (applicationForm.items.length === 0) {
    return { items: [], error: '请至少添加一条开票明细' }
  }
  const payloadItems: InvoiceApplicationItemPayload[] = []
  for (let index = 0; index < applicationForm.items.length; index += 1) {
    const row = applicationForm.items[index]
    const lineLabel = `第 ${index + 1} 行明细`
    const productName = safeText(row.productName).trim()
    if (!productName) {
      return { items: [], error: `${lineLabel}：商品名称不能为空` }
    }
    if (productName.length > 200) {
      return { items: [], error: `${lineLabel}：商品名称不能超过200个字符` }
    }
    if (safeText(row.productCode).trim().length > 64) {
      return { items: [], error: `${lineLabel}：商品编码不能超过64个字符` }
    }
    if (safeText(row.specification).trim().length > 500) {
      return { items: [], error: `${lineLabel}：规格型号不能超过500个字符` }
    }
    if (safeText(row.unitCode).trim().length > 32) {
      return { items: [], error: `${lineLabel}：单位不能超过32个字符` }
    }
    if (safeText(row.invoiceItemCategory).trim().length > 64) {
      return { items: [], error: `${lineLabel}：开票项目类别不能超过64个字符` }
    }
    if (safeText(row.remarks).trim().length > 500) {
      return { items: [], error: `${lineLabel}：备注不能超过500个字符` }
    }
    const quantity = row.quantity
    if (isMissingNumber(quantity) || !Number.isFinite(quantity) || quantity <= 0) {
      return { items: [], error: `${lineLabel}：数量必须大于0` }
    }
    const unitPrice = row.unitPrice
    if (isMissingNumber(unitPrice) || !Number.isFinite(unitPrice) || unitPrice < 0) {
      return { items: [], error: `${lineLabel}：单价必须为不小于0的数值` }
    }
    const taxRate = row.taxRate
    if (isMissingNumber(taxRate) || !Number.isFinite(taxRate) || taxRate < 0 || taxRate > 1) {
      return { items: [], error: `${lineLabel}：税率必须在0到1之间（如 0.13 表示 13%）` }
    }
    payloadItems.push({
      productId: safeText(row.productId).trim() || null,
      productCode: safeText(row.productCode).trim() || null,
      productName,
      specification: safeText(row.specification).trim() || null,
      unitCode: safeText(row.unitCode).trim() || null,
      quantity,
      unitPrice,
      taxRate,
      invoiceItemCategory: safeText(row.invoiceItemCategory).trim() || null,
      remarks: safeText(row.remarks).trim() || null
    })
  }
  return { items: payloadItems, error: '' }
}

async function submitApplicationForm(): Promise<void> {
  if (applicationDialogLoading.value || applicationDialogLoadError.value) return
  const form = applicationFormRef.value
  if (!form) return
  applicationSubmitError.value = ''
  const valid = await form.validate().catch(() => false)
  if (!valid) return
  if (applicationFormMode.value === 'edit' && isMissingNumber(applicationForm.version)) {
    applicationSubmitError.value = '缺少版本号，请关闭后重新打开编辑'
    return
  }
  const { items, error } = validateItemRows()
  applicationItemsError.value = error
  if (error) return
  const applicationType = safeText(applicationForm.applicationType).trim()
  const payload: InvoiceApplicationSavePayload = {
    customerId: safeText(applicationForm.customerId).trim(),
    contractId: safeText(applicationForm.contractId).trim(),
    applicationType: applicationType || null,
    originalInvoiceId:
      applicationType === 'RED' ? safeText(applicationForm.originalInvoiceId).trim() || null : null,
    customerNameSnapshot: safeText(applicationForm.customerNameSnapshot).trim() || null,
    taxpayerNoSnapshot: safeText(applicationForm.taxpayerNoSnapshot).trim() || null,
    invoiceAddressSnapshot: safeText(applicationForm.invoiceAddressSnapshot).trim() || null,
    invoicePhoneSnapshot: safeText(applicationForm.invoicePhoneSnapshot).trim() || null,
    bankNameSnapshot: safeText(applicationForm.bankNameSnapshot).trim() || null,
    bankAccountSnapshot: safeText(applicationForm.bankAccountSnapshot).trim() || null,
    invoiceType: safeText(applicationForm.invoiceType).trim(),
    invoiceTitleType: safeText(applicationForm.invoiceTitleType).trim() || null,
    currencyCode: safeText(applicationForm.currencyCode).trim().toUpperCase(),
    taxIncluded: resolveTaxIncluded(applicationForm.taxIncluded),
    applicationReason: safeText(applicationForm.applicationReason).trim() || null,
    remarks: safeText(applicationForm.remarks).trim() || null,
    items,
    version: applicationFormMode.value === 'edit' ? applicationForm.version : undefined
  }
  applicationSubmitting.value = true
  try {
    const saved =
      applicationFormMode.value === 'edit'
        ? await updateInvoiceApplication(applicationForm.id, payload)
        : await createInvoiceApplication(payload)
    proxy?.$modal.msgSuccess(
      applicationFormMode.value === 'edit'
        ? `开票申请 ${saved.applicationNo} 已保存`
        : `开票申请 ${saved.applicationNo} 已创建为草稿`
    )
    applicationDialogVisible.value = false
    await refreshAfterMutation(saved)
  } catch (error) {
    applicationSubmitError.value = normalizeError(error).message
  } finally {
    applicationSubmitting.value = false
  }
}

/* ==================== 提交申请 ==================== */

async function handleSubmitApplication(row: InvoiceApplicationVO): Promise<void> {
  try {
    await ElMessageBox.confirm(
      `确认提交开票申请「${row.applicationNo}」？提交后进入待审批状态，仅可审批或驳回，不可再修改。`,
      '提交申请',
      { type: 'warning', confirmButtonText: '确认提交', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  submittingId.value = row.id
  actionError.value = ''
  try {
    const saved = await submitInvoiceApplication(row.id, { version: row.version })
    proxy?.$modal.msgSuccess(`开票申请 ${saved.applicationNo} 已提交`)
    await refreshAfterMutation(saved)
  } catch (error) {
    actionError.value = normalizeError(error).message
  } finally {
    submittingId.value = ''
  }
}

/* ==================== 审批通过 ==================== */

const approveDialogVisible = ref(false)
const approveTarget = ref<InvoiceApplicationVO | null>(null)
const approveComment = ref('')
const approveApproverId = ref('')
const approveSubmitting = ref(false)
const approveSubmitError = ref('')

function openApplicationApprove(row: InvoiceApplicationVO): void {
  if (row.applicationStatus !== 'SUBMITTED') {
    actionError.value = '仅待审批（已提交）状态的开票申请可以审批'
    return
  }
  approveTarget.value = row
  approveComment.value = ''
  approveApproverId.value = ''
  approveSubmitError.value = ''
  approveDialogVisible.value = true
}

function handleApproveApproverChange(value: string | string[] | null): void {
  approveApproverId.value = typeof value === 'string' ? value : ''
}

async function submitApplicationApprove(): Promise<void> {
  const target = approveTarget.value
  if (!target) return
  approveSubmitting.value = true
  approveSubmitError.value = ''
  try {
    const saved = await approveInvoiceApplication(target.id, {
      approvalComment: safeText(approveComment.value).trim() || undefined,
      approverEmployeeId: safeText(approveApproverId.value).trim() || undefined,
      version: target.version
    })
    proxy?.$modal.msgSuccess(`开票申请 ${saved.applicationNo} 已审批通过`)
    approveDialogVisible.value = false
    await refreshAfterMutation(saved)
  } catch (error) {
    approveSubmitError.value = normalizeError(error).message
  } finally {
    approveSubmitting.value = false
  }
}

/* ==================== 审批驳回 ==================== */

const rejectDialogVisible = ref(false)
const rejectTarget = ref<InvoiceApplicationVO | null>(null)
const rejectReason = ref('')
const rejectApproverId = ref('')
const rejectSubmitting = ref(false)
const rejectSubmitError = ref('')

function openApplicationReject(row: InvoiceApplicationVO): void {
  if (row.applicationStatus !== 'SUBMITTED') {
    actionError.value = '仅待审批（已提交）状态的开票申请可以驳回'
    return
  }
  rejectTarget.value = row
  rejectReason.value = ''
  rejectApproverId.value = ''
  rejectSubmitError.value = ''
  rejectDialogVisible.value = true
}

function handleRejectApproverChange(value: string | string[] | null): void {
  rejectApproverId.value = typeof value === 'string' ? value : ''
}

async function submitApplicationReject(): Promise<void> {
  const target = rejectTarget.value
  if (!target) return
  const reason = safeText(rejectReason.value).trim()
  if (!reason) {
    rejectSubmitError.value = '请输入驳回原因'
    return
  }
  if (reason.length > 1000) {
    rejectSubmitError.value = '驳回原因不能超过1000个字符'
    return
  }
  rejectSubmitting.value = true
  rejectSubmitError.value = ''
  try {
    const saved = await rejectInvoiceApplication(target.id, {
      rejectReason: reason,
      approverEmployeeId: safeText(rejectApproverId.value).trim() || undefined,
      version: target.version
    })
    proxy?.$modal.msgSuccess(`开票申请 ${saved.applicationNo} 已驳回`)
    rejectDialogVisible.value = false
    await refreshAfterMutation(saved)
  } catch (error) {
    rejectSubmitError.value = normalizeError(error).message
  } finally {
    rejectSubmitting.value = false
  }
}

/* ==================== ERP 发票同步（只读） ==================== */

const syncRows = ref<InvoiceSyncVO[]>([])
const syncTotal = ref(0)
const syncLoading = ref(false)
const syncError = ref('')
const syncInvoiceDateRange = ref<string[]>([])

const syncQuery = reactive<InvoiceSyncQuery>({
  pageNum: 1,
  pageSize: 10,
  keyword: undefined,
  applicationId: undefined,
  contractId: undefined,
  customerId: undefined,
  invoiceNumber: undefined,
  invoiceCode: undefined,
  invoiceType: undefined,
  invoiceDirection: undefined,
  invoiceStatus: undefined,
  syncStatus: undefined,
  sourceSystem: undefined,
  erpDocumentId: undefined,
  erpDocumentCode: undefined,
  originalErpInvoiceId: undefined,
  redErpInvoiceId: undefined,
  ownerEmployeeId: undefined,
  invoiceDateFrom: undefined,
  invoiceDateTo: undefined
})

async function getSyncList(): Promise<void> {
  const [invoiceDateFrom, invoiceDateTo] = rangeValues(syncInvoiceDateRange.value)
  syncQuery.invoiceDateFrom = invoiceDateFrom
  syncQuery.invoiceDateTo = invoiceDateTo
  syncLoading.value = true
  syncError.value = ''
  try {
    const page = await listInvoiceSyncs({ ...syncQuery })
    syncRows.value = page.rows
    syncTotal.value = page.total
  } catch (error) {
    syncRows.value = []
    syncTotal.value = 0
    syncError.value = normalizeError(error).message
  } finally {
    syncLoading.value = false
  }
}

function handleSyncQuery(): void {
  syncQuery.pageNum = 1
  void getSyncList()
}

function resetSyncQuery(): void {
  syncQuery.keyword = undefined
  syncQuery.applicationId = undefined
  syncQuery.contractId = undefined
  syncQuery.customerId = undefined
  syncQuery.invoiceNumber = undefined
  syncQuery.invoiceCode = undefined
  syncQuery.invoiceType = undefined
  syncQuery.invoiceDirection = undefined
  syncQuery.invoiceStatus = undefined
  syncQuery.syncStatus = undefined
  syncQuery.sourceSystem = undefined
  syncQuery.erpDocumentId = undefined
  syncQuery.erpDocumentCode = undefined
  syncQuery.originalErpInvoiceId = undefined
  syncQuery.redErpInvoiceId = undefined
  syncQuery.ownerEmployeeId = undefined
  syncQuery.pageNum = 1
  syncInvoiceDateRange.value = []
  void getSyncList()
}

/* ==================== ERP 发票业务关联同步（只读） ==================== */

const relationRows = ref<InvoiceRelationSyncVO[]>([])
const relationTotal = ref(0)
const relationLoading = ref(false)
const relationError = ref('')

const relationQuery = reactive<InvoiceRelationQuery>({
  pageNum: 1,
  pageSize: 10,
  keyword: undefined,
  invoiceSyncId: undefined,
  erpInvoiceId: undefined,
  erpInvoiceItemId: undefined,
  erpReceivableId: undefined,
  erpReceivableItemId: undefined,
  erpDocumentId: undefined,
  contractId: undefined,
  receivablePlanId: undefined,
  customerId: undefined,
  syncStatus: undefined,
  sourceSystem: undefined,
  bizType: undefined,
  ownerEmployeeId: undefined
})

async function getRelationList(): Promise<void> {
  relationLoading.value = true
  relationError.value = ''
  try {
    const page = await listInvoiceRelations({ ...relationQuery })
    relationRows.value = page.rows
    relationTotal.value = page.total
  } catch (error) {
    relationRows.value = []
    relationTotal.value = 0
    relationError.value = normalizeError(error).message
  } finally {
    relationLoading.value = false
  }
}

function handleRelationQuery(): void {
  relationQuery.pageNum = 1
  void getRelationList()
}

function resetRelationQuery(): void {
  relationQuery.keyword = undefined
  relationQuery.invoiceSyncId = undefined
  relationQuery.erpInvoiceId = undefined
  relationQuery.erpInvoiceItemId = undefined
  relationQuery.erpReceivableId = undefined
  relationQuery.erpReceivableItemId = undefined
  relationQuery.erpDocumentId = undefined
  relationQuery.contractId = undefined
  relationQuery.receivablePlanId = undefined
  relationQuery.customerId = undefined
  relationQuery.syncStatus = undefined
  relationQuery.sourceSystem = undefined
  relationQuery.bizType = undefined
  relationQuery.ownerEmployeeId = undefined
  relationQuery.pageNum = 1
  void getRelationList()
}

/* ==================== 生命周期 ==================== */

function loadTab(tab: string): void {
  if (tab === 'sync') void getSyncList()
  else if (tab === 'relation') void getRelationList()
  else void getApplicationList()
}

watch(activeTab, (tab: string) => {
  clearActionError()
  loadTab(tab)
})

onMounted(() => {
  void getApplicationList()
  void loadReferenceOptions()
})
</script>

<template>
  <div class="app-container">
    <el-card shadow="never">
      <el-alert v-if="actionError" :title="actionError" type="error" show-icon class="crm-alert" @close="clearActionError" />

      <el-tabs v-model="activeTab" class="crm-tabs">
        <!-- ==================== 开票申请 ==================== -->
        <el-tab-pane label="开票申请" name="application">
          <el-form :inline="true" :model="applicationQuery" class="crm-search">
            <el-form-item label="关键字">
              <el-input v-model="applicationQuery.keyword" placeholder="申请编号/客户/合同" clearable style="width: 180px" @keyup.enter="handleApplicationQuery" />
            </el-form-item>
            <el-form-item label="申请编号">
              <el-input v-model="applicationQuery.applicationNo" placeholder="申请编号" clearable style="width: 150px" @keyup.enter="handleApplicationQuery" />
            </el-form-item>
            <el-form-item label="客户">
              <el-select v-model="applicationQuery.customerId" placeholder="全部" clearable filterable :loading="customerOptionsLoading" style="width: 180px">
                <el-option v-for="item in customerOptions" :key="item.id" :label="item.label" :value="item.id" />
              </el-select>
            </el-form-item>
            <el-form-item label="合同">
              <el-select v-model="applicationQuery.contractId" placeholder="全部" clearable filterable :loading="contractOptionsLoading" style="width: 200px">
                <el-option v-for="item in contractOptions" :key="item.id" :label="item.label" :value="item.id" />
              </el-select>
            </el-form-item>
            <el-form-item label="申请类型">
              <el-select v-model="applicationQuery.applicationType" placeholder="全部" clearable style="width: 120px">
                <el-option v-for="item in applicationTypeOptions" :key="item.value" :label="item.label" :value="item.value" />
              </el-select>
            </el-form-item>
            <el-form-item label="发票类型">
              <el-select v-model="applicationQuery.invoiceType" placeholder="全部" clearable style="width: 170px">
                <el-option v-for="item in invoiceTypeOptions" :key="item.value" :label="item.label" :value="item.value" />
              </el-select>
            </el-form-item>
            <el-form-item label="申请状态">
              <el-select v-model="applicationQuery.applicationStatus" placeholder="全部" clearable style="width: 120px">
                <el-option v-for="item in applicationStatusOptions" :key="item.value" :label="item.label" :value="item.value" />
              </el-select>
            </el-form-item>
            <el-form-item label="提交时间">
              <el-date-picker v-model="submittedRange" type="datetimerange" value-format="YYYY-MM-DD HH:mm:ss" range-separator="-" start-placeholder="开始时间" end-placeholder="结束时间" style="width: 340px" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" icon="Search" @click="handleApplicationQuery">搜索</el-button>
              <el-button icon="Refresh" @click="resetApplicationQuery">重置</el-button>
            </el-form-item>
          </el-form>

          <el-alert v-if="applicationError" :title="applicationError" type="error" show-icon :closable="false" class="crm-alert">
            <template #default>
              <el-button link type="primary" @click="getApplicationList">点击重试</el-button>
            </template>
          </el-alert>

          <el-row :gutter="10" class="mb8">
            <el-col :span="1.5">
              <el-button type="primary" plain icon="Plus" v-hasPermi="['crm:invoice:list']" @click="openApplicationCreate">新增申请</el-button>
            </el-col>
            <el-col :span="1.5">
              <el-button plain icon="Refresh" :loading="applicationLoading" @click="getApplicationList">刷新</el-button>
            </el-col>
          </el-row>

          <el-table v-loading="applicationLoading" :data="applicationRows" border size="small" empty-text="暂无数据">
            <el-table-column prop="applicationNo" label="申请编号" width="150" />
            <el-table-column label="客户名称" min-width="150" show-overflow-tooltip>
              <template #default="{ row }">{{ textOrDash(row.customerNameSnapshot) }}</template>
            </el-table-column>
            <el-table-column label="合同" min-width="170" show-overflow-tooltip>
              <template #default="{ row }">{{ contractDisplay(row.contractId) }}</template>
            </el-table-column>
            <el-table-column label="申请类型" width="95" align="center">
              <template #default="{ row }">
                <el-tag size="small" :type="dictTagType(crm_invoice_application_type, APPLICATION_TYPE_FALLBACK, row.applicationType)">
                  {{ dictLabel(crm_invoice_application_type, APPLICATION_TYPE_FALLBACK, row.applicationType) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="发票类型" width="150" align="center">
              <template #default="{ row }">
                <el-tag size="small" :type="dictTagType(crm_invoice_type, INVOICE_TYPE_FALLBACK, row.invoiceType)">
                  {{ dictLabel(crm_invoice_type, INVOICE_TYPE_FALLBACK, row.invoiceType) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="抬头类型" width="90" align="center">
              <template #default="{ row }">
                <el-tag v-if="row.invoiceTitleType" size="small" :type="dictTagType(crm_invoice_title_type, TITLE_TYPE_FALLBACK, row.invoiceTitleType)">
                  {{ dictLabel(crm_invoice_title_type, TITLE_TYPE_FALLBACK, row.invoiceTitleType) }}
                </el-tag>
                <span v-else>-</span>
              </template>
            </el-table-column>
            <el-table-column prop="currencyCode" label="币种" width="70" align="center" />
            <el-table-column label="含税" width="75" align="center">
              <template #default="{ row }">{{ taxIncludedLabel(row.taxIncluded) }}</template>
            </el-table-column>
            <el-table-column label="未税金额" width="125" align="right">
              <template #default="{ row }">{{ formatAmount(row.untaxedAmount) }}</template>
            </el-table-column>
            <el-table-column label="税额" width="115" align="right">
              <template #default="{ row }">{{ formatAmount(row.taxAmount) }}</template>
            </el-table-column>
            <el-table-column label="价税合计" width="130" align="right">
              <template #default="{ row }">{{ formatAmount(row.totalAmount) }}</template>
            </el-table-column>
            <el-table-column label="申请状态" width="90" align="center">
              <template #default="{ row }">
                <el-tag size="small" :type="dictTagType(crm_invoice_application_status, APPLICATION_STATUS_FALLBACK, row.applicationStatus)">
                  {{ dictLabel(crm_invoice_application_status, APPLICATION_STATUS_FALLBACK, row.applicationStatus) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="提交时间" width="150" align="center">
              <template #default="{ row }">{{ dateTimeLabel(row.submittedAt) }}</template>
            </el-table-column>
            <el-table-column prop="version" label="版本" width="60" align="center" />
            <el-table-column label="操作" width="270" fixed="right" align="center">
              <template #default="{ row }">
                <el-button link type="primary" icon="View" @click="openApplicationDetail(row)">详情</el-button>
                <el-button v-if="isDraft(row)" link type="primary" icon="Edit" v-hasPermi="['crm:invoice:list']" @click="openApplicationEdit(row)">编辑</el-button>
                <el-button v-if="isDraft(row)" link type="warning" icon="Promotion" :loading="submittingId === row.id" v-hasPermi="['crm:invoice:list']" @click="handleSubmitApplication(row)">提交</el-button>
                <el-button v-if="isSubmitted(row)" link type="success" icon="CircleCheck" v-hasPermi="['crm:invoice:approve']" @click="openApplicationApprove(row)">审批</el-button>
                <el-button v-if="isSubmitted(row)" link type="danger" icon="CircleClose" v-hasPermi="['crm:invoice:approve']" @click="openApplicationReject(row)">驳回</el-button>
              </template>
            </el-table-column>
          </el-table>
          <el-pagination
            v-show="applicationTotal > 0"
            v-model:current-page="applicationQuery.pageNum"
            v-model:page-size="applicationQuery.pageSize"
            :total="applicationTotal"
            :page-sizes="[10, 20, 50, 100]"
            layout="total, sizes, prev, pager, next"
            class="crm-pagination"
            @size-change="handleApplicationQuery"
            @current-change="getApplicationList"
          />
        </el-tab-pane>

        <!-- ==================== ERP 发票同步（只读） ==================== -->
        <el-tab-pane label="ERP 发票" name="sync">
          <el-form :inline="true" :model="syncQuery" class="crm-search">
            <el-form-item label="关键字">
              <el-input v-model="syncQuery.keyword" placeholder="单据编号/发票号/客户" clearable style="width: 180px" @keyup.enter="handleSyncQuery" />
            </el-form-item>
            <el-form-item label="发票号码">
              <el-input v-model="syncQuery.invoiceNumber" placeholder="发票号码" clearable style="width: 140px" @keyup.enter="handleSyncQuery" />
            </el-form-item>
            <el-form-item label="发票代码">
              <el-input v-model="syncQuery.invoiceCode" placeholder="发票代码" clearable style="width: 140px" @keyup.enter="handleSyncQuery" />
            </el-form-item>
            <el-form-item label="客户">
              <el-select v-model="syncQuery.customerId" placeholder="全部" clearable filterable :loading="customerOptionsLoading" style="width: 180px">
                <el-option v-for="item in customerOptions" :key="item.id" :label="item.label" :value="item.id" />
              </el-select>
            </el-form-item>
            <el-form-item label="发票类型">
              <el-select v-model="syncQuery.invoiceType" placeholder="全部" clearable style="width: 170px">
                <el-option v-for="item in invoiceTypeOptions" :key="item.value" :label="item.label" :value="item.value" />
              </el-select>
            </el-form-item>
            <el-form-item label="发票方向">
              <el-select v-model="syncQuery.invoiceDirection" placeholder="全部" clearable style="width: 115px">
                <el-option v-for="item in directionOptions" :key="item.value" :label="item.label" :value="item.value" />
              </el-select>
            </el-form-item>
            <el-form-item label="发票状态">
              <el-select v-model="syncQuery.invoiceStatus" placeholder="全部" clearable style="width: 115px">
                <el-option v-for="item in invoiceStatusOptions" :key="item.value" :label="item.label" :value="item.value" />
              </el-select>
            </el-form-item>
            <el-form-item label="同步状态">
              <el-select v-model="syncQuery.syncStatus" placeholder="全部" clearable style="width: 115px">
                <el-option v-for="item in syncStatusOptions" :key="item.value" :label="item.label" :value="item.value" />
              </el-select>
            </el-form-item>
            <el-form-item label="开票日期">
              <el-date-picker v-model="syncInvoiceDateRange" type="daterange" value-format="YYYY-MM-DD" range-separator="-" start-placeholder="开始日期" end-placeholder="结束日期" style="width: 230px" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" icon="Search" @click="handleSyncQuery">搜索</el-button>
              <el-button icon="Refresh" @click="resetSyncQuery">重置</el-button>
            </el-form-item>
          </el-form>

          <el-alert type="info" :closable="false" class="crm-alert" title="ERP 发票同步数据由接口只读展示，本页不提供新增、修改、删除或同步写操作；金额仅展示服务端字段。" />

          <el-alert v-if="syncError" :title="syncError" type="error" show-icon :closable="false" class="crm-alert">
            <template #default>
              <el-button link type="primary" @click="getSyncList">点击重试</el-button>
            </template>
          </el-alert>

          <el-row :gutter="10" class="mb8">
            <el-col :span="1.5">
              <el-button plain icon="Refresh" :loading="syncLoading" @click="getSyncList">刷新</el-button>
            </el-col>
          </el-row>

          <el-table v-loading="syncLoading" :data="syncRows" border size="small" empty-text="暂无数据">
            <el-table-column prop="erpDocumentCode" label="ERP单据编号" width="140" />
            <el-table-column prop="erpDocumentId" label="ERP单据ID" width="150" show-overflow-tooltip />
            <el-table-column label="发票号码" width="130" show-overflow-tooltip>
              <template #default="{ row }">{{ textOrDash(row.invoiceNumber) }}</template>
            </el-table-column>
            <el-table-column label="发票代码" width="130" show-overflow-tooltip>
              <template #default="{ row }">{{ textOrDash(row.invoiceCode) }}</template>
            </el-table-column>
            <el-table-column label="来源系统" width="90">
              <template #default="{ row }">{{ textOrDash(row.sourceSystem) }}</template>
            </el-table-column>
            <el-table-column label="客户名称" min-width="140" show-overflow-tooltip>
              <template #default="{ row }">{{ textOrDash(row.customerNameSnapshot) }}</template>
            </el-table-column>
            <el-table-column label="纳税人识别号" width="150" show-overflow-tooltip>
              <template #default="{ row }">{{ textOrDash(row.taxpayerNoSnapshot) }}</template>
            </el-table-column>
            <el-table-column label="合同" min-width="160" show-overflow-tooltip>
              <template #default="{ row }">{{ contractDisplay(row.contractId) }}</template>
            </el-table-column>
            <el-table-column label="开票申请ID" width="145" show-overflow-tooltip>
              <template #default="{ row }">{{ textOrDash(row.applicationId) }}</template>
            </el-table-column>
            <el-table-column label="发票类型" width="150" align="center">
              <template #default="{ row }">
                <el-tag size="small" :type="dictTagType(crm_invoice_type, INVOICE_TYPE_FALLBACK, row.invoiceType)">
                  {{ dictLabel(crm_invoice_type, INVOICE_TYPE_FALLBACK, row.invoiceType) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="发票方向" width="95" align="center">
              <template #default="{ row }">
                <el-tag size="small" :type="dictTagType(crm_invoice_direction, INVOICE_DIRECTION_FALLBACK, row.invoiceDirection)">
                  {{ dictLabel(crm_invoice_direction, INVOICE_DIRECTION_FALLBACK, row.invoiceDirection) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="currencyCode" label="币种" width="70" align="center" />
            <el-table-column label="未税金额" width="125" align="right">
              <template #default="{ row }">{{ formatAmount(row.untaxedAmount) }}</template>
            </el-table-column>
            <el-table-column label="税额" width="115" align="right">
              <template #default="{ row }">{{ formatAmount(row.taxAmount) }}</template>
            </el-table-column>
            <el-table-column label="价税合计" width="130" align="right">
              <template #default="{ row }">{{ formatAmount(row.totalAmount) }}</template>
            </el-table-column>
            <el-table-column label="开票日期" width="105" align="center">
              <template #default="{ row }">{{ dateLabel(row.invoiceDate) }}</template>
            </el-table-column>
            <el-table-column label="发票状态" width="90" align="center">
              <template #default="{ row }">
                <el-tag size="small" :type="dictTagType(crm_invoice_status, INVOICE_STATUS_FALLBACK, row.invoiceStatus)">
                  {{ dictLabel(crm_invoice_status, INVOICE_STATUS_FALLBACK, row.invoiceStatus) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="红冲原因" min-width="140" show-overflow-tooltip>
              <template #default="{ row }">{{ textOrDash(row.redReason) }}</template>
            </el-table-column>
            <el-table-column label="ERP状态" width="90" align="center">
              <template #default="{ row }">{{ textOrDash(row.erpStatus) }}</template>
            </el-table-column>
            <el-table-column label="同步状态" width="95" align="center">
              <template #default="{ row }">
                <el-tag size="small" :type="dictTagType(crm_sync_status, SYNC_STATUS_FALLBACK, row.syncStatus)">
                  {{ dictLabel(crm_sync_status, SYNC_STATUS_FALLBACK, row.syncStatus) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="最近同步时间" width="150" align="center">
              <template #default="{ row }">{{ dateTimeLabel(row.lastSyncTime) }}</template>
            </el-table-column>
            <el-table-column label="源数据更新时间" width="150" align="center">
              <template #default="{ row }">{{ dateTimeLabel(row.sourceUpdatedAt) }}</template>
            </el-table-column>
            <el-table-column label="原蓝字发票ID" width="150" show-overflow-tooltip>
              <template #default="{ row }">{{ textOrDash(row.originalErpInvoiceId) }}</template>
            </el-table-column>
            <el-table-column label="红字发票ID" width="150" show-overflow-tooltip>
              <template #default="{ row }">{{ textOrDash(row.redErpInvoiceId) }}</template>
            </el-table-column>
            <el-table-column prop="version" label="版本" width="60" align="center" />
          </el-table>
          <el-pagination
            v-show="syncTotal > 0"
            v-model:current-page="syncQuery.pageNum"
            v-model:page-size="syncQuery.pageSize"
            :total="syncTotal"
            :page-sizes="[10, 20, 50, 100]"
            layout="total, sizes, prev, pager, next"
            class="crm-pagination"
            @size-change="handleSyncQuery"
            @current-change="getSyncList"
          />
        </el-tab-pane>

        <!-- ==================== 发票业务关联（只读） ==================== -->
        <el-tab-pane label="发票业务关联" name="relation">
          <el-form :inline="true" :model="relationQuery" class="crm-search">
            <el-form-item label="关键字">
              <el-input v-model="relationQuery.keyword" placeholder="单据编号/ERP发票/ERP应收" clearable style="width: 200px" @keyup.enter="handleRelationQuery" />
            </el-form-item>
            <el-form-item label="ERP发票ID">
              <el-input v-model="relationQuery.erpInvoiceId" placeholder="ERP发票ID" clearable style="width: 150px" @keyup.enter="handleRelationQuery" />
            </el-form-item>
            <el-form-item label="ERP应收ID">
              <el-input v-model="relationQuery.erpReceivableId" placeholder="ERP应收ID" clearable style="width: 150px" @keyup.enter="handleRelationQuery" />
            </el-form-item>
            <el-form-item label="客户">
              <el-select v-model="relationQuery.customerId" placeholder="全部" clearable filterable :loading="customerOptionsLoading" style="width: 180px">
                <el-option v-for="item in customerOptions" :key="item.id" :label="item.label" :value="item.id" />
              </el-select>
            </el-form-item>
            <el-form-item label="合同">
              <el-select v-model="relationQuery.contractId" placeholder="全部" clearable filterable :loading="contractOptionsLoading" style="width: 200px">
                <el-option v-for="item in contractOptions" :key="item.id" :label="item.label" :value="item.id" />
              </el-select>
            </el-form-item>
            <el-form-item label="同步状态">
              <el-select v-model="relationQuery.syncStatus" placeholder="全部" clearable style="width: 115px">
                <el-option v-for="item in syncStatusOptions" :key="item.value" :label="item.label" :value="item.value" />
              </el-select>
            </el-form-item>
            <el-form-item>
              <el-button type="primary" icon="Search" @click="handleRelationQuery">搜索</el-button>
              <el-button icon="Refresh" @click="resetRelationQuery">重置</el-button>
            </el-form-item>
          </el-form>

          <el-alert type="info" :closable="false" class="crm-alert" title="发票业务关联同步数据（ERP 发票与合同/应收/开票申请关联）为只读展示，不支持本页写操作。" />

          <el-alert v-if="relationError" :title="relationError" type="error" show-icon :closable="false" class="crm-alert">
            <template #default>
              <el-button link type="primary" @click="getRelationList">点击重试</el-button>
            </template>
          </el-alert>

          <el-row :gutter="10" class="mb8">
            <el-col :span="1.5">
              <el-button plain icon="Refresh" :loading="relationLoading" @click="getRelationList">刷新</el-button>
            </el-col>
          </el-row>

          <el-table v-loading="relationLoading" :data="relationRows" border size="small" empty-text="暂无数据">
            <el-table-column prop="erpDocumentCode" label="ERP单据编号" width="140" />
            <el-table-column prop="erpDocumentId" label="ERP单据ID" width="150" show-overflow-tooltip />
            <el-table-column label="来源系统" width="90">
              <template #default="{ row }">{{ textOrDash(row.sourceSystem) }}</template>
            </el-table-column>
            <el-table-column label="发票同步ID" width="150" show-overflow-tooltip>
              <template #default="{ row }">{{ textOrDash(row.invoiceSyncId) }}</template>
            </el-table-column>
            <el-table-column prop="erpInvoiceId" label="ERP发票ID" width="150" show-overflow-tooltip />
            <el-table-column label="ERP发票明细ID" width="150" show-overflow-tooltip>
              <template #default="{ row }">{{ textOrDash(row.erpInvoiceItemId) }}</template>
            </el-table-column>
            <el-table-column label="ERP应收ID" width="150" show-overflow-tooltip>
              <template #default="{ row }">{{ textOrDash(row.erpReceivableId) }}</template>
            </el-table-column>
            <el-table-column label="ERP应收明细ID" width="150" show-overflow-tooltip>
              <template #default="{ row }">{{ textOrDash(row.erpReceivableItemId) }}</template>
            </el-table-column>
            <el-table-column label="合同" min-width="160" show-overflow-tooltip>
              <template #default="{ row }">{{ contractDisplay(row.contractId) }}</template>
            </el-table-column>
            <el-table-column label="应收计划ID" width="150" show-overflow-tooltip>
              <template #default="{ row }">{{ textOrDash(row.receivablePlanId) }}</template>
            </el-table-column>
            <el-table-column label="客户" min-width="150" show-overflow-tooltip>
              <template #default="{ row }">{{ customerDisplay(row.customerId) }}</template>
            </el-table-column>
            <el-table-column prop="currencyCode" label="币种" width="70" align="center" />
            <el-table-column label="关联金额" width="130" align="right">
              <template #default="{ row }">{{ formatAmount(row.relationAmount) }}</template>
            </el-table-column>
            <el-table-column label="同步状态" width="95" align="center">
              <template #default="{ row }">
                <el-tag size="small" :type="dictTagType(crm_sync_status, SYNC_STATUS_FALLBACK, row.syncStatus)">
                  {{ dictLabel(crm_sync_status, SYNC_STATUS_FALLBACK, row.syncStatus) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="最近同步时间" width="150" align="center">
              <template #default="{ row }">{{ dateTimeLabel(row.lastSyncTime) }}</template>
            </el-table-column>
            <el-table-column label="源数据更新时间" width="150" align="center">
              <template #default="{ row }">{{ dateTimeLabel(row.sourceUpdatedAt) }}</template>
            </el-table-column>
            <el-table-column prop="version" label="版本" width="60" align="center" />
          </el-table>
          <el-pagination
            v-show="relationTotal > 0"
            v-model:current-page="relationQuery.pageNum"
            v-model:page-size="relationQuery.pageSize"
            :total="relationTotal"
            :page-sizes="[10, 20, 50, 100]"
            layout="total, sizes, prev, pager, next"
            class="crm-pagination"
            @size-change="handleRelationQuery"
            @current-change="getRelationList"
          />
        </el-tab-pane>
      </el-tabs>
    </el-card>

    <!-- ==================== 开票申请详情抽屉 ==================== -->
    <el-drawer
      v-model="applicationDetailVisible"
      :title="applicationDetail?.applicationNo ? '开票申请详情：' + applicationDetail.applicationNo : '开票申请详情'"
      size="920px"
      append-to-body
    >
      <div v-loading="applicationDetailLoading" class="crm-drawer-body">
        <el-alert v-if="applicationDetailError" :title="applicationDetailError" type="error" show-icon :closable="false" class="mb8">
          <template #default>
            <el-button link type="primary" @click="loadApplicationDetail">点击重试</el-button>
          </template>
        </el-alert>
        <template v-if="applicationDetail">
          <el-descriptions :column="2" border size="small" class="mb8">
            <el-descriptions-item label="申请编号">{{ applicationDetail.applicationNo }}</el-descriptions-item>
            <el-descriptions-item label="申请状态">
              <el-tag size="small" :type="dictTagType(crm_invoice_application_status, APPLICATION_STATUS_FALLBACK, applicationDetail.applicationStatus)">
                {{ dictLabel(crm_invoice_application_status, APPLICATION_STATUS_FALLBACK, applicationDetail.applicationStatus) }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="申请类型">
              <el-tag size="small" :type="dictTagType(crm_invoice_application_type, APPLICATION_TYPE_FALLBACK, applicationDetail.applicationType)">
                {{ dictLabel(crm_invoice_application_type, APPLICATION_TYPE_FALLBACK, applicationDetail.applicationType) }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="发票类型">
              <el-tag size="small" :type="dictTagType(crm_invoice_type, INVOICE_TYPE_FALLBACK, applicationDetail.invoiceType)">
                {{ dictLabel(crm_invoice_type, INVOICE_TYPE_FALLBACK, applicationDetail.invoiceType) }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="抬头类型">
              <el-tag v-if="applicationDetail.invoiceTitleType" size="small" :type="dictTagType(crm_invoice_title_type, TITLE_TYPE_FALLBACK, applicationDetail.invoiceTitleType)">
                {{ dictLabel(crm_invoice_title_type, TITLE_TYPE_FALLBACK, applicationDetail.invoiceTitleType) }}
              </el-tag>
              <span v-else>-</span>
            </el-descriptions-item>
            <el-descriptions-item label="含税标识">{{ taxIncludedLabel(applicationDetail.taxIncluded) }}</el-descriptions-item>
            <el-descriptions-item label="客户名称">{{ textOrDash(applicationDetail.customerNameSnapshot) }}</el-descriptions-item>
            <el-descriptions-item label="客户ID">{{ textOrDash(applicationDetail.customerId) }}</el-descriptions-item>
            <el-descriptions-item label="纳税人识别号">{{ textOrDash(applicationDetail.taxpayerNoSnapshot) }}</el-descriptions-item>
            <el-descriptions-item label="合同">{{ contractDisplay(applicationDetail.contractId) }}</el-descriptions-item>
            <el-descriptions-item label="开票电话">{{ textOrDash(applicationDetail.invoicePhoneSnapshot) }}</el-descriptions-item>
            <el-descriptions-item label="开票地址">{{ textOrDash(applicationDetail.invoiceAddressSnapshot) }}</el-descriptions-item>
            <el-descriptions-item label="开户行">{{ textOrDash(applicationDetail.bankNameSnapshot) }}</el-descriptions-item>
            <el-descriptions-item label="开户账号">{{ textOrDash(applicationDetail.bankAccountSnapshot) }}</el-descriptions-item>
            <el-descriptions-item label="币种">{{ textOrDash(applicationDetail.currencyCode) }}</el-descriptions-item>
            <el-descriptions-item label="原发票同步记录ID">{{ textOrDash(applicationDetail.originalInvoiceId) }}</el-descriptions-item>
            <el-descriptions-item label="未税金额">{{ formatAmount(applicationDetail.untaxedAmount) }}</el-descriptions-item>
            <el-descriptions-item label="税额">{{ formatAmount(applicationDetail.taxAmount) }}</el-descriptions-item>
            <el-descriptions-item label="价税合计">{{ formatAmount(applicationDetail.totalAmount) }}</el-descriptions-item>
            <el-descriptions-item label="版本号">{{ applicationDetail.version }}</el-descriptions-item>
            <el-descriptions-item label="提交时间">{{ dateTimeLabel(applicationDetail.submittedAt) }}</el-descriptions-item>
            <el-descriptions-item label="ERP提交时间">{{ dateTimeLabel(applicationDetail.erpSubmittedAt) }}</el-descriptions-item>
            <el-descriptions-item label="申请原因" :span="2">{{ textOrDash(applicationDetail.applicationReason) }}</el-descriptions-item>
            <el-descriptions-item label="备注" :span="2">{{ textOrDash(applicationDetail.remarks) }}</el-descriptions-item>
            <el-descriptions-item label="创建时间">{{ dateTimeLabel(applicationDetail.createTime) }}</el-descriptions-item>
            <el-descriptions-item label="更新时间">{{ dateTimeLabel(applicationDetail.updateTime) }}</el-descriptions-item>
          </el-descriptions>

          <el-divider content-position="left">开票明细（金额由服务端计算）</el-divider>
          <el-table :data="applicationDetail.items || []" border size="small" empty-text="暂无开票明细" class="mb8">
            <el-table-column prop="lineNo" label="行号" width="55" align="center" />
            <el-table-column label="商品编码" width="120" show-overflow-tooltip>
              <template #default="{ row }">{{ textOrDash(row.productCode) }}</template>
            </el-table-column>
            <el-table-column prop="productName" label="商品名称" min-width="150" show-overflow-tooltip />
            <el-table-column label="规格型号" width="120" show-overflow-tooltip>
              <template #default="{ row }">{{ textOrDash(row.specification) }}</template>
            </el-table-column>
            <el-table-column label="单位" width="65" align="center">
              <template #default="{ row }">{{ textOrDash(row.unitCode) }}</template>
            </el-table-column>
            <el-table-column label="数量" width="95" align="right">
              <template #default="{ row }">{{ formatQuantity(row.quantity) }}</template>
            </el-table-column>
            <el-table-column label="单价" width="110" align="right">
              <template #default="{ row }">{{ formatAmount(row.unitPrice) }}</template>
            </el-table-column>
            <el-table-column label="税率" width="80" align="right">
              <template #default="{ row }">{{ formatRatio(row.taxRate) }}</template>
            </el-table-column>
            <el-table-column label="未税金额" width="120" align="right">
              <template #default="{ row }">{{ formatAmount(row.untaxedAmount) }}</template>
            </el-table-column>
            <el-table-column label="税额" width="110" align="right">
              <template #default="{ row }">{{ formatAmount(row.taxAmount) }}</template>
            </el-table-column>
            <el-table-column label="价税合计" width="120" align="right">
              <template #default="{ row }">{{ formatAmount(row.totalAmount) }}</template>
            </el-table-column>
            <el-table-column label="开票项目类别" width="120" show-overflow-tooltip>
              <template #default="{ row }">{{ textOrDash(row.invoiceItemCategory) }}</template>
            </el-table-column>
            <el-table-column label="备注" min-width="120" show-overflow-tooltip>
              <template #default="{ row }">{{ textOrDash(row.remarks) }}</template>
            </el-table-column>
          </el-table>

          <el-divider content-position="left">审批记录</el-divider>
          <el-table :data="applicationDetail.approvals || []" border size="small" empty-text="暂无审批记录">
            <el-table-column label="轮次" width="65" align="center">
              <template #default="{ row }">{{ textOrDash(row.approvalRound) }}</template>
            </el-table-column>
            <el-table-column label="层级" width="65" align="center">
              <template #default="{ row }">{{ textOrDash(row.approvalLevel) }}</template>
            </el-table-column>
            <el-table-column label="审批动作" width="95" align="center">
              <template #default="{ row }">
                <el-tag size="small" :type="approvalActionTag(row.approvalAction)">{{ approvalActionLabel(row.approvalAction) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="审批人ID" width="150" show-overflow-tooltip>
              <template #default="{ row }">{{ textOrDash(row.approverEmployeeId) }}</template>
            </el-table-column>
            <el-table-column label="审批意见/驳回原因" min-width="200" show-overflow-tooltip>
              <template #default="{ row }">{{ textOrDash(row.approvalComment) }}</template>
            </el-table-column>
            <el-table-column label="审批时间" width="150" align="center">
              <template #default="{ row }">{{ dateTimeLabel(row.approvalAt) }}</template>
            </el-table-column>
          </el-table>
        </template>
        <el-empty v-else-if="!applicationDetailLoading && !applicationDetailError" description="暂无详情数据" />
      </div>
    </el-drawer>

    <!-- ==================== 开票申请表单对话框 ==================== -->
    <el-dialog
      v-model="applicationDialogVisible"
      :title="applicationFormMode === 'edit' ? '修改开票申请' + (applicationForm.applicationNo ? '：' + applicationForm.applicationNo : '') : '新增开票申请'"
      width="1120px"
      top="5vh"
      append-to-body
      :close-on-click-modal="false"
    >
      <div v-loading="applicationDialogLoading">
        <el-alert v-if="applicationDialogLoadError" :title="applicationDialogLoadError" type="error" show-icon :closable="false" class="mb8">
          <template #default>
            <el-button link type="primary" @click="retryApplicationEdit">点击重试</el-button>
          </template>
        </el-alert>
        <el-form v-else ref="applicationFormRef" :model="applicationForm" :rules="applicationRules" label-width="110px" size="small">
          <el-alert v-if="applicationSubmitError" :title="applicationSubmitError" type="error" show-icon :closable="false" class="mb8" />

          <el-divider content-position="left">基本信息</el-divider>
          <el-row :gutter="16">
            <el-col :span="12">
              <el-form-item label="客户" prop="customerId">
                <el-select
                  v-if="customerOptions.length > 0"
                  v-model="applicationForm.customerId"
                  filterable
                  clearable
                  :disabled="applicationFormMode === 'edit'"
                  :loading="customerOptionsLoading"
                  placeholder="请选择客户"
                  style="width: 100%"
                  @change="handleApplicationCustomerChange"
                >
                  <el-option v-for="item in customerOptions" :key="item.id" :label="item.label" :value="item.id" />
                </el-select>
                <el-input v-else v-model="applicationForm.customerId" :disabled="applicationFormMode === 'edit'" placeholder="客户接口不可用，请输入客户ID" clearable />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="合同" prop="contractId">
                <el-select
                  v-if="formContractOptions.length > 0"
                  v-model="applicationForm.contractId"
                  filterable
                  clearable
                  :disabled="applicationFormMode === 'edit'"
                  :loading="formContractLoading"
                  placeholder="请选择合同"
                  style="width: 100%"
                  @change="handleApplicationContractChange"
                >
                  <el-option v-for="item in formContractOptions" :key="item.id" :label="item.label" :value="item.id" />
                </el-select>
                <el-input v-else v-model="applicationForm.contractId" :disabled="applicationFormMode === 'edit'" placeholder="合同接口不可用，请输入合同ID" clearable />
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="申请类型" prop="applicationType">
                <el-select v-model="applicationForm.applicationType" placeholder="请选择申请类型" style="width: 100%" @change="handleApplicationTypeChange">
                  <el-option v-for="item in applicationTypeOptions" :key="item.value" :label="item.label" :value="item.value" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col v-if="applicationForm.applicationType === 'RED'" :span="16">
              <el-form-item label="原发票同步记录" prop="originalInvoiceId">
                <el-select
                  v-if="syncOptions.length > 0"
                  v-model="applicationForm.originalInvoiceId"
                  filterable
                  clearable
                  :loading="syncOptionsLoading"
                  placeholder="可选，选择原 ERP 发票同步记录"
                  style="width: 100%"
                >
                  <el-option v-for="item in syncOptions" :key="item.id" :label="item.label" :value="item.id" />
                </el-select>
                <el-input v-else v-model="applicationForm.originalInvoiceId" placeholder="同步记录接口不可用，请输入原发票同步记录ID（可选）" clearable />
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="发票类型" prop="invoiceType">
                <el-select v-model="applicationForm.invoiceType" placeholder="请选择发票类型" style="width: 100%">
                  <el-option v-for="item in invoiceTypeOptions" :key="item.value" :label="item.label" :value="item.value" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="抬头类型" prop="invoiceTitleType">
                <el-select v-model="applicationForm.invoiceTitleType" clearable placeholder="请选择抬头类型" style="width: 100%">
                  <el-option v-for="item in titleTypeOptions" :key="item.value" :label="item.label" :value="item.value" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="币种" prop="currencyCode">
                <el-input v-model="applicationForm.currencyCode" maxlength="12" placeholder="如 CNY" clearable />
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="是否含税" prop="taxIncluded">
                <el-radio-group v-model="applicationForm.taxIncluded">
                  <el-radio :value="1">含税</el-radio>
                  <el-radio :value="0">不含税</el-radio>
                </el-radio-group>
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="客户名称" prop="customerNameSnapshot">
                <el-input v-model="applicationForm.customerNameSnapshot" maxlength="200" placeholder="开票抬头客户名称（快照）" clearable />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="纳税人识别号" prop="taxpayerNoSnapshot">
                <el-input v-model="applicationForm.taxpayerNoSnapshot" maxlength="64" placeholder="纳税人识别号（快照）" clearable />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="开票电话" prop="invoicePhoneSnapshot">
                <el-input v-model="applicationForm.invoicePhoneSnapshot" maxlength="64" placeholder="开票电话（快照）" clearable />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="开票地址" prop="invoiceAddressSnapshot">
                <el-input v-model="applicationForm.invoiceAddressSnapshot" maxlength="500" placeholder="开票地址（快照）" clearable />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="开户行" prop="bankNameSnapshot">
                <el-input v-model="applicationForm.bankNameSnapshot" maxlength="200" placeholder="开户银行（快照）" clearable />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="开户账号" prop="bankAccountSnapshot">
                <el-input v-model="applicationForm.bankAccountSnapshot" maxlength="100" placeholder="银行账号（快照）" clearable />
              </el-form-item>
            </el-col>
            <el-col :span="24">
              <el-form-item label="申请原因" prop="applicationReason">
                <el-input v-model="applicationForm.applicationReason" type="textarea" :rows="2" maxlength="1000" show-word-limit placeholder="请说明开票申请原因" />
              </el-form-item>
            </el-col>
            <el-col :span="24">
              <el-form-item label="备注" prop="remarks">
                <el-input v-model="applicationForm.remarks" type="textarea" :rows="2" maxlength="1000" show-word-limit placeholder="备注" />
              </el-form-item>
            </el-col>
          </el-row>

          <el-divider content-position="left">开票明细</el-divider>
          <el-row :gutter="10" class="mb8">
            <el-col :span="1.5">
              <el-button type="primary" plain icon="Plus" size="small" @click="handleAddItemRow">添加明细</el-button>
            </el-col>
          </el-row>
          <el-alert v-if="applicationItemsError" :title="applicationItemsError" type="error" show-icon :closable="false" class="crm-alert" />
          <el-table :data="applicationForm.items" border size="small" empty-text="请添加开票明细">
            <el-table-column label="序号" width="55" align="center">
              <template #default="{ $index }">{{ $index + 1 }}</template>
            </el-table-column>
            <el-table-column label="商品编码" width="120">
              <template #default="{ row }">
                <el-input v-model="row.productCode" size="small" maxlength="64" placeholder="编码" />
              </template>
            </el-table-column>
            <el-table-column label="商品名称 *" min-width="150">
              <template #default="{ row }">
                <el-input v-model="row.productName" size="small" maxlength="200" placeholder="必填" />
              </template>
            </el-table-column>
            <el-table-column label="规格型号" width="120">
              <template #default="{ row }">
                <el-input v-model="row.specification" size="small" maxlength="500" placeholder="规格型号" />
              </template>
            </el-table-column>
            <el-table-column label="单位" width="70">
              <template #default="{ row }">
                <el-input v-model="row.unitCode" size="small" maxlength="32" placeholder="单位" />
              </template>
            </el-table-column>
            <el-table-column label="数量 *" width="110">
              <template #default="{ row }">
                <el-input-number v-model="row.quantity" size="small" :min="0" :controls="false" placeholder=">0" style="width: 100%" />
              </template>
            </el-table-column>
            <el-table-column label="单价 *" width="110">
              <template #default="{ row }">
                <el-input-number v-model="row.unitPrice" size="small" :min="0" :controls="false" placeholder="≥0" style="width: 100%" />
              </template>
            </el-table-column>
            <el-table-column label="税率 *" width="115">
              <template #default="{ row }">
                <el-input-number v-model="row.taxRate" size="small" :min="0" :max="1" :step="0.01" :precision="4" :controls="false" placeholder="0~1" style="width: 100%" />
              </template>
            </el-table-column>
            <el-table-column label="预估未税" width="105" align="right">
              <template #default="{ row }">{{ formatPreviewAmount(previewItemAmounts(row).untaxed) }}</template>
            </el-table-column>
            <el-table-column label="预估税额" width="100" align="right">
              <template #default="{ row }">{{ formatPreviewAmount(previewItemAmounts(row).tax) }}</template>
            </el-table-column>
            <el-table-column label="预估合计" width="105" align="right">
              <template #default="{ row }">{{ formatPreviewAmount(previewItemAmounts(row).total) }}</template>
            </el-table-column>
            <el-table-column label="开票项目类别" width="120">
              <template #default="{ row }">
                <el-input v-model="row.invoiceItemCategory" size="small" maxlength="64" placeholder="类别" />
              </template>
            </el-table-column>
            <el-table-column label="备注" width="130">
              <template #default="{ row }">
                <el-input v-model="row.remarks" size="small" maxlength="500" placeholder="备注" />
              </template>
            </el-table-column>
            <el-table-column label="操作" width="75" fixed="right" align="center">
              <template #default="{ row, $index }">
                <el-button link type="danger" icon="Delete" :disabled="applicationForm.items.length <= 1" @click="removeItemRow($index)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>

          <el-alert type="info" :closable="false" class="crm-alert crm-preview-alert">
            <template #title>
              前端预估合计（仅供录入参考，保存后以服务端计算为准）：未税 {{ formatPreviewAmount(itemPreviewTotals.untaxed) }}，税额 {{ formatPreviewAmount(itemPreviewTotals.tax) }}，价税合计 {{ formatPreviewAmount(itemPreviewTotals.total) }} {{ previewCurrency }}
            </template>
          </el-alert>

          <el-alert
            type="info"
            :closable="false"
            title="保存后为草稿状态：仅草稿可修改/提交，提交后仅待审批状态可审批/驳回；金额、税额与行号由服务端计算；编辑时不可变更所属客户与合同。"
          />
        </el-form>
      </div>
      <template #footer>
        <BzButton @click="applicationDialogVisible = false">取消</BzButton>
        <BzButton
          variant="primary"
          :loading="applicationSubmitting"
          :disabled="applicationDialogLoading || Boolean(applicationDialogLoadError)"
          @click="submitApplicationForm"
        >
          {{ applicationFormMode === 'edit' ? '保存修改' : '保存草稿' }}
        </BzButton>
      </template>
    </el-dialog>

    <!-- ==================== 审批通过对话框 ==================== -->
    <el-dialog v-model="approveDialogVisible" title="审批开票申请" width="540px" append-to-body :close-on-click-modal="false">
      <el-alert v-if="approveSubmitError" :title="approveSubmitError" type="error" show-icon :closable="false" class="mb8" />
      <el-descriptions v-if="approveTarget" :column="1" border size="small" class="mb8">
        <el-descriptions-item label="申请编号">{{ approveTarget.applicationNo }}</el-descriptions-item>
        <el-descriptions-item label="客户名称">{{ textOrDash(approveTarget.customerNameSnapshot) }}</el-descriptions-item>
        <el-descriptions-item label="价税合计">{{ formatAmount(approveTarget.totalAmount) }} {{ approveTarget.currencyCode }}</el-descriptions-item>
        <el-descriptions-item label="版本号">{{ approveTarget.version }}</el-descriptions-item>
      </el-descriptions>
      <el-form label-width="90px" size="small">
        <el-form-item label="审批人">
          <EmployeeSelect
            :model-value="approveApproverId || null"
            placeholder="可选，选择审批人"
            @update:model-value="handleApproveApproverChange"
          />
        </el-form-item>
        <el-form-item label="审批意见">
          <el-input v-model="approveComment" type="textarea" :rows="3" maxlength="1000" show-word-limit placeholder="可选，填写审批意见" />
        </el-form-item>
      </el-form>
      <el-alert type="info" :closable="false" title="审批通过后开票申请状态变为已批准，不可再次审批、驳回或提交。" />
      <template #footer>
        <BzButton @click="approveDialogVisible = false">取消</BzButton>
        <BzButton variant="primary" :loading="approveSubmitting" @click="submitApplicationApprove">确认通过</BzButton>
      </template>
    </el-dialog>

    <!-- ==================== 审批驳回对话框 ==================== -->
    <el-dialog v-model="rejectDialogVisible" title="驳回开票申请" width="540px" append-to-body :close-on-click-modal="false">
      <el-alert v-if="rejectSubmitError" :title="rejectSubmitError" type="error" show-icon :closable="false" class="mb8" />
      <el-descriptions v-if="rejectTarget" :column="1" border size="small" class="mb8">
        <el-descriptions-item label="申请编号">{{ rejectTarget.applicationNo }}</el-descriptions-item>
        <el-descriptions-item label="客户名称">{{ textOrDash(rejectTarget.customerNameSnapshot) }}</el-descriptions-item>
        <el-descriptions-item label="价税合计">{{ formatAmount(rejectTarget.totalAmount) }} {{ rejectTarget.currencyCode }}</el-descriptions-item>
        <el-descriptions-item label="版本号">{{ rejectTarget.version }}</el-descriptions-item>
      </el-descriptions>
      <el-form label-width="90px" size="small">
        <el-form-item label="审批人">
          <EmployeeSelect
            :model-value="rejectApproverId || null"
            placeholder="可选，选择审批人"
            @update:model-value="handleRejectApproverChange"
          />
        </el-form-item>
        <el-form-item label="驳回原因" required>
          <el-input v-model="rejectReason" type="textarea" :rows="3" maxlength="1000" show-word-limit placeholder="必填，请说明驳回原因" />
        </el-form-item>
      </el-form>
      <el-alert type="info" :closable="false" title="驳回后开票申请状态变为已驳回，不可再次提交、审批或驳回。" />
      <template #footer>
        <BzButton @click="rejectDialogVisible = false">取消</BzButton>
        <BzButton variant="danger" :loading="rejectSubmitting" @click="submitApplicationReject">确认驳回</BzButton>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.crm-search {
  margin-bottom: 4px;
}

.crm-alert {
  margin-bottom: 10px;
}

.crm-tabs {
  margin-top: -6px;
}

.crm-pagination {
  margin-top: 14px;
  justify-content: flex-end;
}

.crm-drawer-body {
  min-height: 200px;
}

.crm-preview-alert {
  margin-top: 10px;
}
</style>
