<script setup lang="ts" name="CrmReceivable">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
/**
 * CRM 应收与回款（应收计划 / 计划调整 / 付款申报 / 催收跟进 / 逾期账款 / ERP 到账 / 到账分配只读）
 *
 * 后端契约（CrmReceivableController / CrmReceivableDtos / CrmReceivableVO）：
 * - 权限：查询类接口 crm:receivable:list；计划新增/修改、调整申请/审批/应用 crm:receivable:adjust；
 *   付款申报、催收跟进按后端 @PreAuthorize 使用 crm:receivable:list。
 * - 应收计划仅未同步 ERP 且状态为草稿/生效时允许修改与发起调整；调整前金额/日期由服务端快照；
 *   调整单创建后进入 PENDING_APPROVAL，仅 APPROVED 可应用（服务端校验计划是否已变化与乐观锁）。
 * - 付款申报、催收跟进仅创建 + 列表，无修改/删除接口；付款方式/跟进方式/状态使用字典（无字典时走本地兜底文案）。
 * - 逾期账款、ERP 到账、到账分配为只读服务端视图，不提供任何写操作；金额仅展示服务端字段，前端不计算最终值。
 * - 客户/合同/应收计划选项通过本模块封装的真实列表接口获取，接口不可用时表单降级为手工输入 ID。
 */
import { computed, getCurrentInstance, nextTick, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import { normalizeError } from '@/utils/gad/common/error-normalizer'
import { checkPermi } from '@/utils/permission'
import { formatDateTime } from '@/utils/gad/common/display'
import EmployeeSelect from '@/components/gad/common/selector/EmployeeSelect.vue'
import {
  applyReceivableAdjustment,
  approveReceivableAdjustment,
  createCollectionFollowup,
  createReceivableAdjustment,
  createReceivablePlan,
  getReceivableAdjustment,
  getReceivablePlan,
  listCollectionFollowups,
  listErpReceipts,
  listOverdueReceivables,
  listPaymentRecords,
  listReceiptAllocations,
  listReceivableAdjustments,
  listReceivableContractOptions,
  listReceivableCustomerOptions,
  listReceivablePlanOptions,
  listReceivablePlans,
  recordPayment,
  updateReceivablePlan
} from '@/api/crm/receivable'
import type {
  CollectionFollowupQuery,
  CollectionFollowupSavePayload,
  CollectionFollowupVO,
  CrmContractOption,
  CrmCustomerOption,
  CrmReceivablePlanOption,
  ErpReceiptQuery,
  ErpReceiptSyncVO,
  OverdueReceivableQuery,
  OverdueReceivableVO,
  PaymentRecordQuery,
  PaymentRecordSavePayload,
  PaymentRecordVO,
  ReceiptAllocationQuery,
  ReceiptAllocationSyncVO,
  ReceivableAdjustmentCreatePayload,
  ReceivableAdjustmentQuery,
  ReceivableAdjustmentVO,
  ReceivablePlanQuery,
  ReceivablePlanSavePayload,
  ReceivablePlanVO
} from '@/types/crm/receivable'

const { proxy } = getCurrentInstance() as any

const PERM = {
  list: 'crm:receivable:list',
  adjust: 'crm:receivable:adjust'
} as const

const perms = reactive({
  list: checkPermi([PERM.list]),
  adjust: checkPermi([PERM.adjust])
})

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

const PLAN_STATUS_FALLBACK: Record<string, FallbackEntry> = {
  DRAFT: { label: '草稿', type: 'info' },
  ACTIVE: { label: '生效', type: 'success' },
  COMPLETED: { label: '已完成', type: 'primary' },
  CANCELLED: { label: '已取消', type: 'danger' }
}

const ADJUST_STATUS_FALLBACK: Record<string, FallbackEntry> = {
  DRAFT: { label: '草稿', type: 'info' },
  PENDING_APPROVAL: { label: '待审批', type: 'warning' },
  APPROVED: { label: '已批准', type: 'primary' },
  REJECTED: { label: '已驳回', type: 'danger' },
  APPLIED: { label: '已应用', type: 'success' },
  CANCELLED: { label: '已取消', type: 'danger' }
}

const PAYMENT_STATUS_FALLBACK: Record<string, FallbackEntry> = {
  DRAFT: { label: '草稿', type: 'info' },
  SUBMITTED: { label: '已提交', type: 'warning' },
  CONFIRMED: { label: '已确认', type: 'success' },
  REJECTED: { label: '已驳回', type: 'danger' },
  CANCELLED: { label: '已取消', type: 'danger' }
}

const PAYMENT_METHOD_FALLBACK: Record<string, FallbackEntry> = {
  BANK_TRANSFER: { label: '银行转账', type: 'primary' },
  CHEQUE: { label: '支票', type: 'success' },
  BANK_ACCEPTANCE: { label: '银行承兑汇票', type: 'info' },
  COMMERCIAL_ACCEPTANCE: { label: '商业承兑汇票', type: 'warning' },
  CASH: { label: '现金', type: 'info' },
  OTHER: { label: '其他', type: 'info' }
}

const FOLLOWUP_TYPE_FALLBACK: Record<string, FallbackEntry> = {
  PHONE: { label: '电话', type: 'primary' },
  EMAIL: { label: '邮件', type: 'info' },
  VISIT: { label: '上门拜访', type: 'success' },
  ONLINE: { label: '线上沟通', type: 'info' },
  OTHER: { label: '其他', type: 'info' }
}

const FOLLOWUP_STATUS_FALLBACK: Record<string, FallbackEntry> = {
  PENDING: { label: '待跟进', type: 'warning' },
  COMPLETED: { label: '已完成', type: 'success' },
  CANCELLED: { label: '已取消', type: 'danger' }
}

const SYNC_STATUS_FALLBACK: Record<string, FallbackEntry> = {
  PENDING: { label: '待同步', type: 'warning' },
  SUCCESS: { label: '同步成功', type: 'success' },
  FAILED: { label: '同步失败', type: 'danger' }
}

const {
  crm_receivable_plan_status,
  crm_adjustment_status,
  crm_payment_status,
  crm_payment_method,
  crm_collection_followup_type,
  crm_collection_followup_status,
  crm_sync_status
} = useDict(
  'crm_receivable_plan_status',
  'crm_adjustment_status',
  'crm_payment_status',
  'crm_payment_method',
  'crm_collection_followup_type',
  'crm_collection_followup_status',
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

const planStatusOptions = computed(() => dictSelectOptions(crm_receivable_plan_status.value, PLAN_STATUS_FALLBACK))
const adjustStatusOptions = computed(() => dictSelectOptions(crm_adjustment_status.value, ADJUST_STATUS_FALLBACK))
const paymentStatusOptions = computed(() => dictSelectOptions(crm_payment_status.value, PAYMENT_STATUS_FALLBACK))
const paymentMethodOptions = computed(() => dictSelectOptions(crm_payment_method.value, PAYMENT_METHOD_FALLBACK))
const followupTypeOptions = computed(() => dictSelectOptions(crm_collection_followup_type.value, FOLLOWUP_TYPE_FALLBACK))
const followupStatusOptions = computed(() =>
  dictSelectOptions(crm_collection_followup_status.value, FOLLOWUP_STATUS_FALLBACK)
)
const syncStatusOptions = computed(() => dictSelectOptions(crm_sync_status.value, SYNC_STATUS_FALLBACK))

/* ==================== 展示格式化 ==================== */

function formatAmount(value?: string | number | null): string {
  if (value === null || value === undefined || value === '') return '-'
  const num = typeof value === 'number' ? value : Number(value)
  if (!Number.isFinite(num)) return String(value)
  return num.toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 6 })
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

function contractLabel(contractNo?: string | null, contractName?: string | null): string {
  const parts = [contractNo, contractName].filter((part): part is string => Boolean(part && part.trim() !== ''))
  return parts.length > 0 ? parts.join(' / ') : '-'
}

function textOrDash(value?: string | number | null): string {
  if (value === null || value === undefined) return '-'
  const text = String(value).trim()
  return text === '' ? '-' : text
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

function todayDate(): string {
  const now = new Date()
  const month = String(now.getMonth() + 1).padStart(2, '0')
  const day = String(now.getDate()).padStart(2, '0')
  return `${now.getFullYear()}-${month}-${day}`
}

function nowDateTime(): string {
  const now = new Date()
  const hours = String(now.getHours()).padStart(2, '0')
  const minutes = String(now.getMinutes()).padStart(2, '0')
  const seconds = String(now.getSeconds()).padStart(2, '0')
  return `${todayDate()} ${hours}:${minutes}:${seconds}`
}

/* ==================== Tab 与公共状态 ==================== */

const activeTab = ref('plan')
const actionError = ref('')

function clearActionError(): void {
  actionError.value = ''
}

/* ==================== 公共选项（客户 / 合同 / 应收计划） ==================== */

const customerOptions = ref<CrmCustomerOption[]>([])
const customerOptionsLoading = ref(false)
const contractOptions = ref<CrmContractOption[]>([])
const contractOptionsLoading = ref(false)
const planOptions = ref<CrmReceivablePlanOption[]>([])
const planOptionsLoading = ref(false)

async function loadCustomerOptions(): Promise<void> {
  customerOptionsLoading.value = true
  try {
    customerOptions.value = await listReceivableCustomerOptions()
  } finally {
    customerOptionsLoading.value = false
  }
}

async function loadContractOptions(customerId?: string): Promise<void> {
  contractOptionsLoading.value = true
  try {
    contractOptions.value = await listReceivableContractOptions({ customerId })
  } finally {
    contractOptionsLoading.value = false
  }
}

async function loadPlanOptions(customerId?: string, contractId?: string): Promise<void> {
  planOptionsLoading.value = true
  try {
    planOptions.value = await listReceivablePlanOptions({ customerId, contractId })
  } finally {
    planOptionsLoading.value = false
  }
}

async function loadReferenceOptions(): Promise<void> {
  await Promise.all([loadCustomerOptions(), loadContractOptions()])
}

function customerCurrency(customerId?: string): string | undefined {
  if (!customerId) return undefined
  const hit = customerOptions.value.find((item: CrmCustomerOption) => item.id === customerId)
  return hit?.currencyCode ?? undefined
}

function contractCurrency(contractId?: string): string | undefined {
  if (!contractId) return undefined
  const hit = contractOptions.value.find((item: CrmContractOption) => item.id === contractId)
  return hit?.currencyCode ?? undefined
}

function planOptionLabel(item: CrmReceivablePlanOption): string {
  const parts: string[] = []
  if (item.planNo) parts.push(item.planNo)
  if (item.installmentName) {
    parts.push(item.installmentNo != null ? `第${item.installmentNo}期 ${item.installmentName}` : item.installmentName)
  }
  if (item.planAmount != null) {
    parts.push(`${formatAmount(item.planAmount)}${item.currencyCode ? ' ' + item.currencyCode : ''}`)
  }
  if (item.planDate) parts.push(dateLabel(item.planDate))
  return parts.join(' / ') || item.id
}

/* ==================== 通用校验器 ==================== */

function validatePositiveAmount(_rule: any, value: unknown, callback: (error?: Error) => void): void {
  if (value === undefined || value === null || value === '') {
    callback()
    return
  }
  const num = typeof value === 'number' ? value : Number(value)
  if (!Number.isFinite(num) || num <= 0) {
    callback(new Error('金额必须大于0'))
    return
  }
  callback()
}

function validatePositiveInt(_rule: any, value: unknown, callback: (error?: Error) => void): void {
  if (value === undefined || value === null || value === '') {
    callback()
    return
  }
  const num = typeof value === 'number' ? value : Number(value)
  if (!Number.isInteger(num) || num < 1) {
    callback(new Error('必须为大于0的整数'))
    return
  }
  callback()
}

function validatePlanRatio(_rule: any, value: unknown, callback: (error?: Error) => void): void {
  if (value === undefined || value === null || value === '') {
    callback()
    return
  }
  const num = typeof value === 'number' ? value : Number(value)
  if (!Number.isFinite(num) || num <= 0 || num > 1) {
    callback(new Error('计划付款比例必须大于0且不超过1'))
    return
  }
  callback()
}

/* ==================== 应收计划 ==================== */

const planRows = ref<ReceivablePlanVO[]>([])
const planTotal = ref(0)
const planLoading = ref(false)
const planError = ref('')
const planDateRange = ref<string[]>([])

const planQuery = reactive<ReceivablePlanQuery>({
  pageNum: 1,
  pageSize: 10,
  keyword: undefined,
  planNo: undefined,
  customerId: undefined,
  contractId: undefined,
  planStatus: undefined,
  erpSynced: undefined,
  planDateFrom: undefined,
  planDateTo: undefined
})

function isPlanMutable(row: ReceivablePlanVO): boolean {
  return !row.erpSynced && (row.planStatus === 'DRAFT' || row.planStatus === 'ACTIVE')
}

async function getPlanList(): Promise<void> {
  if (!perms.list) {
    ElMessage.warning('当前用户没有应收查询权限')
    return
  }
  const [planDateFrom, planDateTo] = rangeValues(planDateRange.value)
  planQuery.planDateFrom = planDateFrom
  planQuery.planDateTo = planDateTo
  planLoading.value = true
  planError.value = ''
  try {
    const page = await listReceivablePlans({ ...planQuery })
    planRows.value = page.rows
    planTotal.value = page.total
  } catch (error) {
    planRows.value = []
    planTotal.value = 0
    planError.value = normalizeError(error).message
  } finally {
    planLoading.value = false
  }
}

function handlePlanQuery(): void {
  planQuery.pageNum = 1
  void getPlanList()
}

function resetPlanQuery(): void {
  planQuery.keyword = undefined
  planQuery.planNo = undefined
  planQuery.customerId = undefined
  planQuery.contractId = undefined
  planQuery.planStatus = undefined
  planQuery.erpSynced = undefined
  planQuery.pageNum = 1
  planDateRange.value = []
  void getPlanList()
}

/* ---------- 应收计划详情抽屉 ---------- */

const planDetailVisible = ref(false)
const planDetailLoading = ref(false)
const planDetailError = ref('')
const planDetail = ref<ReceivablePlanVO | null>(null)
const planDetailId = ref('')

async function loadPlanDetail(): Promise<void> {
  if (!perms.list) {
    ElMessage.warning('当前用户没有应收计划详情查看权限')
    return
  }
  if (!planDetailId.value) return
  planDetailLoading.value = true
  planDetailError.value = ''
  try {
    planDetail.value = await getReceivablePlan(planDetailId.value)
  } catch (error) {
    planDetail.value = null
    planDetailError.value = normalizeError(error).message
  } finally {
    planDetailLoading.value = false
  }
}

function openPlanDetail(row: ReceivablePlanVO): void {
  if (!perms.list) {
    ElMessage.warning('当前用户没有应收计划详情查看权限')
    return
  }
  planDetailId.value = row.id
  planDetail.value = null
  planDetailError.value = ''
  planDetailVisible.value = true
  void loadPlanDetail()
}

/* ---------- 应收计划新增 / 修改 ---------- */

interface PlanFormState {
  id: string
  planNo: string
  customerId: string
  contractId: string
  contractChangeId: string | null
  installmentNo: number | undefined
  installmentName: string
  paymentCondition: string
  planRatio: number | undefined
  currencyCode: string
  planAmount: number | undefined
  planDate: string
  remarks: string
  version: number | undefined
}

function createEmptyPlanForm(): PlanFormState {
  return {
    id: '',
    planNo: '',
    customerId: '',
    contractId: '',
    contractChangeId: null,
    installmentNo: undefined,
    installmentName: '',
    paymentCondition: '',
    planRatio: undefined,
    currencyCode: 'CNY',
    planAmount: undefined,
    planDate: '',
    remarks: '',
    version: undefined
  }
}

const planDialogVisible = ref(false)
const planFormMode = ref<'create' | 'edit'>('create')
const planFormRef = ref<FormInstance>()
const planForm = reactive<PlanFormState>(createEmptyPlanForm())
const planSubmitting = ref(false)
const planSubmitError = ref('')

const planRules: FormRules = {
  customerId: [{ required: true, message: '请选择或输入客户', trigger: ['blur', 'change'] }],
  contractId: [{ required: true, message: '请选择或输入合同', trigger: ['blur', 'change'] }],
  installmentNo: [
    { required: true, message: '请输入分期期次', trigger: ['blur', 'change'] },
    { validator: validatePositiveInt, trigger: ['blur', 'change'] }
  ],
  installmentName: [
    { required: true, message: '请输入分期名称', trigger: 'blur' },
    { max: 100, message: '分期名称不能超过100个字符', trigger: 'blur' }
  ],
  paymentCondition: [{ max: 500, message: '付款条件不能超过500个字符', trigger: 'blur' }],
  planRatio: [{ validator: validatePlanRatio, trigger: ['blur', 'change'] }],
  currencyCode: [
    { required: true, message: '请输入币种', trigger: ['blur', 'change'] },
    { max: 12, message: '币种不能超过12个字符', trigger: ['blur', 'change'] }
  ],
  planAmount: [
    { required: true, message: '请输入计划应收金额', trigger: ['blur', 'change'] },
    { validator: validatePositiveAmount, trigger: ['blur', 'change'] }
  ],
  planDate: [{ required: true, message: '请选择计划应收日期', trigger: ['blur', 'change'] }],
  remarks: [{ max: 1000, message: '备注不能超过1000个字符', trigger: 'blur' }]
}

const filteredContractOptions = computed<CrmContractOption[]>(() => {
  const customerId = safeText(planForm.customerId).trim()
  if (!customerId) return contractOptions.value
  const matched = contractOptions.value.filter((item: CrmContractOption) => !item.customerId || item.customerId === customerId)
  if (planForm.contractId && !matched.some((item: CrmContractOption) => item.id === planForm.contractId)) {
    const current = contractOptions.value.find((item: CrmContractOption) => item.id === planForm.contractId)
    if (current) return [...matched, current]
  }
  return matched
})

function handlePlanCustomerChange(): void {
  planForm.contractId = ''
  const customerId = safeText(planForm.customerId).trim()
  const currency = customerCurrency(customerId)
  if (currency) planForm.currencyCode = currency
  void loadContractOptions(customerId || undefined)
}

function handlePlanContractChange(): void {
  const contract = contractOptions.value.find((item: CrmContractOption) => item.id === planForm.contractId)
  if (!contract) return
  if (contract.currencyCode) planForm.currencyCode = contract.currencyCode
  if (contract.customerId && contract.customerId !== planForm.customerId) {
    planForm.customerId = contract.customerId
  }
}

function openPlanCreate(): void {
  if (!perms.adjust) {
    ElMessage.warning('当前用户没有应收调整权限')
    return
  }
  planFormMode.value = 'create'
  Object.assign(planForm, createEmptyPlanForm())
  planSubmitError.value = ''
  planDialogVisible.value = true
  void loadReferenceOptions()
  void nextTick(() => planFormRef.value?.clearValidate())
}

function openPlanEdit(row: ReceivablePlanVO): void {
  if (!perms.adjust) {
    ElMessage.warning('当前用户没有应收调整权限')
    return
  }
  planFormMode.value = 'edit'
  Object.assign(planForm, {
    id: row.id,
    planNo: row.planNo,
    customerId: row.customerId,
    contractId: row.contractId,
    contractChangeId: row.contractChangeId ?? null,
    installmentNo: row.installmentNo,
    installmentName: row.installmentName ?? '',
    paymentCondition: row.paymentCondition ?? '',
    planRatio: toNumberOrUndefined(row.planRatio),
    currencyCode: row.currencyCode ?? 'CNY',
    planAmount: toNumberOrUndefined(row.planAmount),
    planDate: (row.planDate ?? '').slice(0, 10),
    remarks: row.remarks ?? '',
    version: row.version
  })
  planSubmitError.value = ''
  planDialogVisible.value = true
  void loadReferenceOptions()
  void nextTick(() => planFormRef.value?.clearValidate())
}

async function submitPlan(): Promise<void> {
  if (!perms.adjust) {
    ElMessage.warning('当前用户没有应收调整权限')
    return
  }
  const form = planFormRef.value
  if (!form) return
  const valid = await form.validate().catch(() => false)
  if (!valid) return
  const installmentNo = planForm.installmentNo
  const planAmount = planForm.planAmount
  if (isMissingNumber(installmentNo) || isMissingNumber(planAmount)) return
  const payload: ReceivablePlanSavePayload = {
    customerId: safeText(planForm.customerId).trim(),
    contractId: safeText(planForm.contractId).trim(),
    contractChangeId: planForm.contractChangeId,
    installmentNo,
    installmentName: safeText(planForm.installmentName).trim(),
    paymentCondition: safeText(planForm.paymentCondition).trim() || undefined,
    planRatio: planForm.planRatio ?? null,
    currencyCode: safeText(planForm.currencyCode).trim().toUpperCase(),
    planAmount,
    planDate: planForm.planDate,
    remarks: safeText(planForm.remarks).trim() || undefined,
    version: planFormMode.value === 'edit' ? planForm.version : undefined
  }
  planSubmitting.value = true
  planSubmitError.value = ''
  try {
    const saved =
      planFormMode.value === 'edit'
        ? await updateReceivablePlan(planForm.id, payload)
        : await createReceivablePlan(payload)
    proxy?.$modal.msgSuccess(`应收计划 ${saved.planNo} 已保存`)
    planDialogVisible.value = false
    await getPlanList()
  } catch (error) {
    planSubmitError.value = normalizeError(error).message
  } finally {
    planSubmitting.value = false
  }
}

/* ---------- 应收计划调整申请（由计划行发起） ---------- */

const adjustDialogVisible = ref(false)
const adjustTargetPlan = ref<ReceivablePlanVO | null>(null)
const adjustFormRef = ref<FormInstance>()
const adjustForm = reactive<{ afterAmount: number | undefined; afterDate: string; adjustReason: string }>({
  afterAmount: undefined,
  afterDate: '',
  adjustReason: ''
})
const adjustSubmitting = ref(false)
const adjustSubmitError = ref('')

const adjustRules: FormRules = {
  afterAmount: [
    { required: true, message: '请输入调整后计划金额', trigger: ['blur', 'change'] },
    { validator: validatePositiveAmount, trigger: ['blur', 'change'] }
  ],
  afterDate: [{ required: true, message: '请选择调整后计划日期', trigger: ['blur', 'change'] }],
  adjustReason: [
    { required: true, message: '请输入调整原因', trigger: 'blur' },
    { max: 1000, message: '调整原因不能超过1000个字符', trigger: 'blur' }
  ]
}

function openAdjustCreate(row: ReceivablePlanVO): void {
  if (!perms.adjust) {
    ElMessage.warning('当前用户没有应收调整权限')
    return
  }
  adjustTargetPlan.value = row
  adjustForm.afterAmount = undefined
  adjustForm.afterDate = (row.planDate ?? '').slice(0, 10)
  adjustForm.adjustReason = ''
  adjustSubmitError.value = ''
  adjustDialogVisible.value = true
  void nextTick(() => adjustFormRef.value?.clearValidate())
}

async function submitAdjustment(): Promise<void> {
  if (!perms.adjust) {
    ElMessage.warning('当前用户没有应收调整权限')
    return
  }
  const target = adjustTargetPlan.value
  const form = adjustFormRef.value
  if (!target || !form) return
  const valid = await form.validate().catch(() => false)
  if (!valid) return
  const afterAmount = adjustForm.afterAmount
  if (isMissingNumber(afterAmount)) return
  const payload: ReceivableAdjustmentCreatePayload = {
    afterAmount,
    afterDate: adjustForm.afterDate,
    adjustReason: safeText(adjustForm.adjustReason).trim(),
    contractChangeId: target.contractChangeId ?? null
  }
  adjustSubmitting.value = true
  adjustSubmitError.value = ''
  try {
    const saved = await createReceivableAdjustment(target.id, payload)
    proxy?.$modal.msgSuccess(`调整单 ${saved.adjustmentNo} 已创建，等待审批`)
    adjustDialogVisible.value = false
    if (activeTab.value === 'adjustment') {
      await getAdjustmentList()
    } else {
      activeTab.value = 'adjustment'
    }
  } catch (error) {
    adjustSubmitError.value = normalizeError(error).message
  } finally {
    adjustSubmitting.value = false
  }
}

/* ==================== 计划调整 ==================== */

const adjustmentRows = ref<ReceivableAdjustmentVO[]>([])
const adjustmentTotal = ref(0)
const adjustmentLoading = ref(false)
const adjustmentError = ref('')

const adjustmentQuery = reactive<ReceivableAdjustmentQuery>({
  pageNum: 1,
  pageSize: 10,
  keyword: undefined,
  adjustmentNo: undefined,
  receivablePlanId: undefined,
  contractId: undefined,
  adjustStatus: undefined
})

async function getAdjustmentList(): Promise<void> {
  if (!perms.list) {
    ElMessage.warning('当前用户没有应收查询权限')
    return
  }
  adjustmentLoading.value = true
  adjustmentError.value = ''
  try {
    const page = await listReceivableAdjustments({ ...adjustmentQuery })
    adjustmentRows.value = page.rows
    adjustmentTotal.value = page.total
  } catch (error) {
    adjustmentRows.value = []
    adjustmentTotal.value = 0
    adjustmentError.value = normalizeError(error).message
  } finally {
    adjustmentLoading.value = false
  }
}

function handleAdjustmentQuery(): void {
  adjustmentQuery.pageNum = 1
  void getAdjustmentList()
}

function resetAdjustmentQuery(): void {
  adjustmentQuery.keyword = undefined
  adjustmentQuery.adjustmentNo = undefined
  adjustmentQuery.contractId = undefined
  adjustmentQuery.adjustStatus = undefined
  adjustmentQuery.pageNum = 1
  void getAdjustmentList()
}

/* ---------- 调整详情抽屉 ---------- */

const adjustmentDetailVisible = ref(false)
const adjustmentDetailLoading = ref(false)
const adjustmentDetailError = ref('')
const adjustmentDetail = ref<ReceivableAdjustmentVO | null>(null)
const adjustmentDetailId = ref('')

async function loadAdjustmentDetail(): Promise<void> {
  if (!perms.list) {
    ElMessage.warning('当前用户没有计划调整详情查看权限')
    return
  }
  if (!adjustmentDetailId.value) return
  adjustmentDetailLoading.value = true
  adjustmentDetailError.value = ''
  try {
    adjustmentDetail.value = await getReceivableAdjustment(adjustmentDetailId.value)
  } catch (error) {
    adjustmentDetail.value = null
    adjustmentDetailError.value = normalizeError(error).message
  } finally {
    adjustmentDetailLoading.value = false
  }
}

function openAdjustmentDetail(row: ReceivableAdjustmentVO): void {
  if (!perms.list) {
    ElMessage.warning('当前用户没有计划调整详情查看权限')
    return
  }
  adjustmentDetailId.value = row.id
  adjustmentDetail.value = null
  adjustmentDetailError.value = ''
  adjustmentDetailVisible.value = true
  void loadAdjustmentDetail()
}

/* ---------- 调整审批 ---------- */

const approveDialogVisible = ref(false)
const approveTarget = ref<ReceivableAdjustmentVO | null>(null)
const approveDecision = ref('approve')
const approveSubmitting = ref(false)
const approveSubmitError = ref('')

function openAdjustmentApprove(row: ReceivableAdjustmentVO): void {
  if (!perms.adjust) {
    ElMessage.warning('当前用户没有应收调整权限')
    return
  }
  approveTarget.value = row
  approveDecision.value = 'approve'
  approveSubmitError.value = ''
  approveDialogVisible.value = true
}

async function submitAdjustmentApprove(): Promise<void> {
  if (!perms.adjust) {
    ElMessage.warning('当前用户没有应收调整权限')
    return
  }
  const target = approveTarget.value
  if (!target) return
  approveSubmitting.value = true
  approveSubmitError.value = ''
  try {
    const saved = await approveReceivableAdjustment(target.id, {
      approved: approveDecision.value === 'approve',
      version: target.version
    })
    proxy?.$modal.msgSuccess(
      approveDecision.value === 'approve' ? `调整单 ${saved.adjustmentNo} 已批准` : `调整单 ${saved.adjustmentNo} 已驳回`
    )
    approveDialogVisible.value = false
    await getAdjustmentList()
  } catch (error) {
    approveSubmitError.value = normalizeError(error).message
  } finally {
    approveSubmitting.value = false
  }
}

/* ---------- 调整应用 ---------- */

const applyingId = ref('')

async function handleApplyAdjustment(row: ReceivableAdjustmentVO): Promise<void> {
  if (!perms.adjust) {
    ElMessage.warning('当前用户没有应收调整权限')
    return
  }
  try {
    await ElMessageBox.confirm(
      `确认应用调整单「${row.adjustmentNo}」？应用后应收计划金额与日期将回写为调整后值，且不可撤销。`,
      '应用调整',
      { type: 'warning', confirmButtonText: '确认应用', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  applyingId.value = row.id
  actionError.value = ''
  try {
    const saved = await applyReceivableAdjustment(row.id)
    proxy?.$modal.msgSuccess(`调整单 ${saved.adjustmentNo} 已应用`)
    await getAdjustmentList()
  } catch (error) {
    actionError.value = normalizeError(error).message
  } finally {
    applyingId.value = ''
  }
}

/* ==================== 客户付款申报 ==================== */

const paymentRows = ref<PaymentRecordVO[]>([])
const paymentTotal = ref(0)
const paymentLoading = ref(false)
const paymentError = ref('')
const paymentDateRange = ref<string[]>([])

const paymentQuery = reactive<PaymentRecordQuery>({
  pageNum: 1,
  pageSize: 10,
  keyword: undefined,
  paymentNo: undefined,
  customerId: undefined,
  contractId: undefined,
  receivablePlanId: undefined,
  paymentStatus: undefined,
  paymentMethod: undefined,
  paymentDateFrom: undefined,
  paymentDateTo: undefined
})

async function getPaymentList(): Promise<void> {
  if (!perms.list) {
    ElMessage.warning('当前用户没有应收查询权限')
    return
  }
  const [paymentDateFrom, paymentDateTo] = rangeValues(paymentDateRange.value)
  paymentQuery.paymentDateFrom = paymentDateFrom
  paymentQuery.paymentDateTo = paymentDateTo
  paymentLoading.value = true
  paymentError.value = ''
  try {
    const page = await listPaymentRecords({ ...paymentQuery })
    paymentRows.value = page.rows
    paymentTotal.value = page.total
  } catch (error) {
    paymentRows.value = []
    paymentTotal.value = 0
    paymentError.value = normalizeError(error).message
  } finally {
    paymentLoading.value = false
  }
}

function handlePaymentQuery(): void {
  paymentQuery.pageNum = 1
  void getPaymentList()
}

function resetPaymentQuery(): void {
  paymentQuery.keyword = undefined
  paymentQuery.paymentNo = undefined
  paymentQuery.customerId = undefined
  paymentQuery.contractId = undefined
  paymentQuery.paymentStatus = undefined
  paymentQuery.paymentMethod = undefined
  paymentQuery.pageNum = 1
  paymentDateRange.value = []
  void getPaymentList()
}

interface PaymentFormState {
  customerId: string
  contractId: string
  receivablePlanId: string
  paymentDate: string
  paymentAmount: number | undefined
  currencyCode: string
  payerName: string
  paymentReference: string
  paymentMethod: string
  remarks: string
}

function createEmptyPaymentForm(): PaymentFormState {
  return {
    customerId: '',
    contractId: '',
    receivablePlanId: '',
    paymentDate: todayDate(),
    paymentAmount: undefined,
    currencyCode: 'CNY',
    payerName: '',
    paymentReference: '',
    paymentMethod: 'BANK_TRANSFER',
    remarks: ''
  }
}

const paymentDialogVisible = ref(false)
const paymentFormRef = ref<FormInstance>()
const paymentForm = reactive<PaymentFormState>(createEmptyPaymentForm())
const paymentSubmitting = ref(false)
const paymentSubmitError = ref('')

const paymentRules: FormRules = {
  customerId: [{ required: true, message: '请选择或输入客户', trigger: ['blur', 'change'] }],
  contractId: [{ required: true, message: '请选择或输入合同', trigger: ['blur', 'change'] }],
  paymentDate: [{ required: true, message: '请选择付款日期', trigger: ['blur', 'change'] }],
  paymentAmount: [
    { required: true, message: '请输入付款金额', trigger: ['blur', 'change'] },
    { validator: validatePositiveAmount, trigger: ['blur', 'change'] }
  ],
  currencyCode: [
    { required: true, message: '请输入币种', trigger: ['blur', 'change'] },
    { max: 12, message: '币种不能超过12个字符', trigger: ['blur', 'change'] }
  ],
  payerName: [{ max: 200, message: '付款方名称不能超过200个字符', trigger: 'blur' }],
  paymentReference: [{ max: 100, message: '付款参考号不能超过100个字符', trigger: 'blur' }],
  remarks: [{ max: 1000, message: '备注不能超过1000个字符', trigger: 'blur' }]
}

const paymentContractOptions = computed<CrmContractOption[]>(() => {
  const customerId = safeText(paymentForm.customerId).trim()
  if (!customerId) return contractOptions.value
  const matched = contractOptions.value.filter((item: CrmContractOption) => !item.customerId || item.customerId === customerId)
  if (paymentForm.contractId && !matched.some((item: CrmContractOption) => item.id === paymentForm.contractId)) {
    const current = contractOptions.value.find((item: CrmContractOption) => item.id === paymentForm.contractId)
    if (current) return [...matched, current]
  }
  return matched
})

function handlePaymentCustomerChange(): void {
  paymentForm.contractId = ''
  paymentForm.receivablePlanId = ''
  const customerId = safeText(paymentForm.customerId).trim()
  const currency = customerCurrency(customerId)
  if (currency) paymentForm.currencyCode = currency
  void loadContractOptions(customerId || undefined)
  void loadPlanOptions(customerId || undefined, undefined)
}

function handlePaymentContractChange(): void {
  paymentForm.receivablePlanId = ''
  const contract = contractOptions.value.find((item: CrmContractOption) => item.id === paymentForm.contractId)
  if (contract) {
    if (contract.currencyCode) paymentForm.currencyCode = contract.currencyCode
    if (contract.customerId && contract.customerId !== paymentForm.customerId) {
      paymentForm.customerId = contract.customerId
    }
  }
  void loadPlanOptions(safeText(paymentForm.customerId).trim() || undefined, safeText(paymentForm.contractId).trim() || undefined)
}

function handlePaymentPlanChange(): void {
  const plan = planOptions.value.find((item: CrmReceivablePlanOption) => item.id === paymentForm.receivablePlanId)
  if (!plan) return
  if (plan.currencyCode) paymentForm.currencyCode = plan.currencyCode
  if (plan.customerId && !safeText(paymentForm.customerId).trim()) paymentForm.customerId = plan.customerId
  if (plan.contractId && !safeText(paymentForm.contractId).trim()) paymentForm.contractId = plan.contractId
}

function openPaymentCreate(): void {
  if (!perms.list) {
    ElMessage.warning('当前用户没有付款申报权限')
    return
  }
  Object.assign(paymentForm, createEmptyPaymentForm())
  paymentSubmitError.value = ''
  paymentDialogVisible.value = true
  void loadReferenceOptions()
  void loadPlanOptions()
  void nextTick(() => paymentFormRef.value?.clearValidate())
}

async function submitPayment(): Promise<void> {
  if (!perms.list) {
    ElMessage.warning('当前用户没有付款申报权限')
    return
  }
  const form = paymentFormRef.value
  if (!form) return
  const valid = await form.validate().catch(() => false)
  if (!valid) return
  const paymentAmount = paymentForm.paymentAmount
  if (isMissingNumber(paymentAmount)) return
  const payload: PaymentRecordSavePayload = {
    customerId: safeText(paymentForm.customerId).trim(),
    contractId: safeText(paymentForm.contractId).trim(),
    receivablePlanId: safeText(paymentForm.receivablePlanId).trim() || null,
    paymentDate: paymentForm.paymentDate,
    paymentAmount,
    currencyCode: safeText(paymentForm.currencyCode).trim().toUpperCase(),
    payerName: safeText(paymentForm.payerName).trim() || undefined,
    paymentReference: safeText(paymentForm.paymentReference).trim() || undefined,
    paymentMethod: safeText(paymentForm.paymentMethod) || undefined,
    remarks: safeText(paymentForm.remarks).trim() || undefined
  }
  paymentSubmitting.value = true
  paymentSubmitError.value = ''
  try {
    const saved = await recordPayment(payload)
    proxy?.$modal.msgSuccess(`付款申报 ${saved.paymentNo} 已创建`)
    paymentDialogVisible.value = false
    await getPaymentList()
  } catch (error) {
    paymentSubmitError.value = normalizeError(error).message
  } finally {
    paymentSubmitting.value = false
  }
}

/* ==================== 催收跟进 ==================== */

const followupRows = ref<CollectionFollowupVO[]>([])
const followupTotal = ref(0)
const followupLoading = ref(false)
const followupError = ref('')
const followupAtRange = ref<string[]>([])

const followupQuery = reactive<CollectionFollowupQuery>({
  pageNum: 1,
  pageSize: 10,
  keyword: undefined,
  followupNo: undefined,
  customerId: undefined,
  contractId: undefined,
  receivablePlanId: undefined,
  ownerEmployeeId: undefined,
  followupType: undefined,
  followupStatus: undefined,
  followupAtFrom: undefined,
  followupAtTo: undefined
})

async function getFollowupList(): Promise<void> {
  if (!perms.list) {
    ElMessage.warning('当前用户没有应收查询权限')
    return
  }
  followupQuery.followupAtFrom = rangeValues(followupAtRange.value)[0]
  followupQuery.followupAtTo = rangeValues(followupAtRange.value)[1]
  followupLoading.value = true
  followupError.value = ''
  try {
    const page = await listCollectionFollowups({ ...followupQuery })
    followupRows.value = page.rows
    followupTotal.value = page.total
  } catch (error) {
    followupRows.value = []
    followupTotal.value = 0
    followupError.value = normalizeError(error).message
  } finally {
    followupLoading.value = false
  }
}

function handleFollowupQuery(): void {
  followupQuery.pageNum = 1
  void getFollowupList()
}

function resetFollowupQuery(): void {
  followupQuery.keyword = undefined
  followupQuery.followupNo = undefined
  followupQuery.customerId = undefined
  followupQuery.followupType = undefined
  followupQuery.followupStatus = undefined
  followupQuery.pageNum = 1
  followupAtRange.value = []
  void getFollowupList()
}

interface FollowupFormState {
  customerId: string
  contractId: string
  receivablePlanId: string
  ownerEmployeeId: string
  followupType: string
  followupAt: string
  contactPerson: string
  followupResult: string
  nextFollowupAt: string | null
  remarks: string
}

function createEmptyFollowupForm(): FollowupFormState {
  return {
    customerId: '',
    contractId: '',
    receivablePlanId: '',
    ownerEmployeeId: '',
    followupType: 'PHONE',
    followupAt: nowDateTime(),
    contactPerson: '',
    followupResult: '',
    nextFollowupAt: null,
    remarks: ''
  }
}

const followupDialogVisible = ref(false)
const followupFormRef = ref<FormInstance>()
const followupForm = reactive<FollowupFormState>(createEmptyFollowupForm())
const followupSubmitting = ref(false)
const followupSubmitError = ref('')

function validateNextFollowupAt(_rule: any, value: unknown, callback: (error?: Error) => void): void {
  if (typeof value === 'string' && value && followupForm.followupAt && value < followupForm.followupAt) {
    callback(new Error('下次跟进时间不能早于本次跟进时间'))
    return
  }
  callback()
}

const followupRules: FormRules = {
  customerId: [{ required: true, message: '请选择或输入客户', trigger: ['blur', 'change'] }],
  contractId: [{ required: true, message: '请选择或输入合同', trigger: ['blur', 'change'] }],
  ownerEmployeeId: [{ required: true, message: '请选择跟进负责人', trigger: ['blur', 'change'] }],
  followupType: [{ required: true, message: '请选择跟进方式', trigger: ['blur', 'change'] }],
  followupAt: [{ required: true, message: '请选择跟进时间', trigger: ['blur', 'change'] }],
  contactPerson: [{ max: 100, message: '联系人不能超过100个字符', trigger: 'blur' }],
  followupResult: [
    { required: true, message: '请输入跟进结果', trigger: 'blur' },
    { max: 2000, message: '跟进结果不能超过2000个字符', trigger: 'blur' }
  ],
  nextFollowupAt: [{ validator: validateNextFollowupAt, trigger: ['blur', 'change'] }],
  remarks: [{ max: 1000, message: '备注不能超过1000个字符', trigger: 'blur' }]
}

const followupContractOptions = computed<CrmContractOption[]>(() => {
  const customerId = safeText(followupForm.customerId).trim()
  if (!customerId) return contractOptions.value
  const matched = contractOptions.value.filter((item: CrmContractOption) => !item.customerId || item.customerId === customerId)
  if (followupForm.contractId && !matched.some((item: CrmContractOption) => item.id === followupForm.contractId)) {
    const current = contractOptions.value.find((item: CrmContractOption) => item.id === followupForm.contractId)
    if (current) return [...matched, current]
  }
  return matched
})

function handleFollowupCustomerChange(): void {
  followupForm.contractId = ''
  followupForm.receivablePlanId = ''
  const customerId = safeText(followupForm.customerId).trim()
  void loadContractOptions(customerId || undefined)
  void loadPlanOptions(customerId || undefined, undefined)
}

function handleFollowupContractChange(): void {
  followupForm.receivablePlanId = ''
  const contract = contractOptions.value.find((item: CrmContractOption) => item.id === followupForm.contractId)
  if (contract?.customerId && contract.customerId !== followupForm.customerId) {
    followupForm.customerId = contract.customerId
  }
  void loadPlanOptions(safeText(followupForm.customerId).trim() || undefined, safeText(followupForm.contractId).trim() || undefined)
}

function handleFollowupOwnerChange(value: string | string[] | null): void {
  followupForm.ownerEmployeeId = typeof value === 'string' ? value : ''
}

function handleFollowupPlanChange(): void {
  const plan = planOptions.value.find((item: CrmReceivablePlanOption) => item.id === followupForm.receivablePlanId)
  if (!plan) return
  if (plan.customerId && !safeText(followupForm.customerId).trim()) followupForm.customerId = plan.customerId
  if (plan.contractId && !safeText(followupForm.contractId).trim()) followupForm.contractId = plan.contractId
}

function openFollowupCreate(): void {
  if (!perms.list) {
    ElMessage.warning('当前用户没有催收跟进权限')
    return
  }
  Object.assign(followupForm, createEmptyFollowupForm())
  followupSubmitError.value = ''
  followupDialogVisible.value = true
  void loadReferenceOptions()
  void loadPlanOptions()
  void nextTick(() => followupFormRef.value?.clearValidate())
}

async function submitFollowup(): Promise<void> {
  if (!perms.list) {
    ElMessage.warning('当前用户没有催收跟进权限')
    return
  }
  const form = followupFormRef.value
  if (!form) return
  const valid = await form.validate().catch(() => false)
  if (!valid) return
  const payload: CollectionFollowupSavePayload = {
    customerId: safeText(followupForm.customerId).trim(),
    contractId: safeText(followupForm.contractId).trim(),
    receivablePlanId: safeText(followupForm.receivablePlanId).trim() || null,
    ownerEmployeeId: safeText(followupForm.ownerEmployeeId).trim(),
    followupType: followupForm.followupType,
    followupAt: followupForm.followupAt,
    contactPerson: safeText(followupForm.contactPerson).trim() || undefined,
    followupResult: safeText(followupForm.followupResult).trim(),
    nextFollowupAt: followupForm.nextFollowupAt || null,
    remarks: safeText(followupForm.remarks).trim() || undefined
  }
  followupSubmitting.value = true
  followupSubmitError.value = ''
  try {
    const saved = await createCollectionFollowup(payload)
    proxy?.$modal.msgSuccess(`跟进记录 ${saved.followupNo} 已创建`)
    followupDialogVisible.value = false
    await getFollowupList()
  } catch (error) {
    followupSubmitError.value = normalizeError(error).message
  } finally {
    followupSubmitting.value = false
  }
}

/* ==================== 逾期账款（只读） ==================== */

const overdueRows = ref<OverdueReceivableVO[]>([])
const overdueTotal = ref(0)
const overdueLoading = ref(false)
const overdueError = ref('')

const overdueQuery = reactive<OverdueReceivableQuery>({
  pageNum: 1,
  pageSize: 10,
  keyword: undefined,
  planNo: undefined,
  customerId: undefined,
  contractId: undefined
})

async function getOverdueList(): Promise<void> {
  if (!perms.list) {
    ElMessage.warning('当前用户没有应收查询权限')
    return
  }
  overdueLoading.value = true
  overdueError.value = ''
  try {
    const page = await listOverdueReceivables({ ...overdueQuery })
    overdueRows.value = page.rows
    overdueTotal.value = page.total
  } catch (error) {
    overdueRows.value = []
    overdueTotal.value = 0
    overdueError.value = normalizeError(error).message
  } finally {
    overdueLoading.value = false
  }
}

function handleOverdueQuery(): void {
  overdueQuery.pageNum = 1
  void getOverdueList()
}

function resetOverdueQuery(): void {
  overdueQuery.keyword = undefined
  overdueQuery.planNo = undefined
  overdueQuery.customerId = undefined
  overdueQuery.contractId = undefined
  overdueQuery.pageNum = 1
  void getOverdueList()
}

/* ==================== ERP 到账同步（只读） ==================== */

const receiptRows = ref<ErpReceiptSyncVO[]>([])
const receiptTotal = ref(0)
const receiptLoading = ref(false)
const receiptError = ref('')
const receiptDateRange = ref<string[]>([])

const receiptQuery = reactive<ErpReceiptQuery>({
  pageNum: 1,
  pageSize: 10,
  keyword: undefined,
  customerId: undefined,
  contractId: undefined,
  syncStatus: undefined,
  erpStatus: undefined,
  writeoffStatus: undefined,
  receiptDateFrom: undefined,
  receiptDateTo: undefined
})

async function getReceiptList(): Promise<void> {
  if (!perms.list) {
    ElMessage.warning('当前用户没有应收查询权限')
    return
  }
  const [receiptDateFrom, receiptDateTo] = rangeValues(receiptDateRange.value)
  receiptQuery.receiptDateFrom = receiptDateFrom
  receiptQuery.receiptDateTo = receiptDateTo
  receiptLoading.value = true
  receiptError.value = ''
  try {
    const page = await listErpReceipts({ ...receiptQuery })
    receiptRows.value = page.rows
    receiptTotal.value = page.total
  } catch (error) {
    receiptRows.value = []
    receiptTotal.value = 0
    receiptError.value = normalizeError(error).message
  } finally {
    receiptLoading.value = false
  }
}

function handleReceiptQuery(): void {
  receiptQuery.pageNum = 1
  void getReceiptList()
}

function resetReceiptQuery(): void {
  receiptQuery.keyword = undefined
  receiptQuery.customerId = undefined
  receiptQuery.contractId = undefined
  receiptQuery.syncStatus = undefined
  receiptQuery.erpStatus = undefined
  receiptQuery.writeoffStatus = undefined
  receiptQuery.pageNum = 1
  receiptDateRange.value = []
  void getReceiptList()
}

/* ==================== ERP 到账分配同步（只读） ==================== */

const allocationRows = ref<ReceiptAllocationSyncVO[]>([])
const allocationTotal = ref(0)
const allocationLoading = ref(false)
const allocationError = ref('')
const allocationDateRange = ref<string[]>([])

const allocationQuery = reactive<ReceiptAllocationQuery>({
  pageNum: 1,
  pageSize: 10,
  keyword: undefined,
  customerId: undefined,
  erpReceiptId: undefined,
  erpReceivableId: undefined,
  receiptSyncId: undefined,
  receivableSyncId: undefined,
  syncStatus: undefined,
  allocationDateFrom: undefined,
  allocationDateTo: undefined
})

async function getAllocationList(): Promise<void> {
  if (!perms.list) {
    ElMessage.warning('当前用户没有应收查询权限')
    return
  }
  const [allocationDateFrom, allocationDateTo] = rangeValues(allocationDateRange.value)
  allocationQuery.allocationDateFrom = allocationDateFrom
  allocationQuery.allocationDateTo = allocationDateTo
  allocationLoading.value = true
  allocationError.value = ''
  try {
    const page = await listReceiptAllocations({ ...allocationQuery })
    allocationRows.value = page.rows
    allocationTotal.value = page.total
  } catch (error) {
    allocationRows.value = []
    allocationTotal.value = 0
    allocationError.value = normalizeError(error).message
  } finally {
    allocationLoading.value = false
  }
}

function handleAllocationQuery(): void {
  allocationQuery.pageNum = 1
  void getAllocationList()
}

function resetAllocationQuery(): void {
  allocationQuery.keyword = undefined
  allocationQuery.customerId = undefined
  allocationQuery.erpReceiptId = undefined
  allocationQuery.erpReceivableId = undefined
  allocationQuery.syncStatus = undefined
  allocationQuery.pageNum = 1
  allocationDateRange.value = []
  void getAllocationList()
}

/* ==================== 生命周期 ==================== */

function loadTab(tab: string): void {
  if (tab === 'plan') void getPlanList()
  else if (tab === 'adjustment') void getAdjustmentList()
  else if (tab === 'payment') void getPaymentList()
  else if (tab === 'followup') void getFollowupList()
  else if (tab === 'overdue') void getOverdueList()
  else if (tab === 'receipt') void getReceiptList()
  else void getAllocationList()
}

watch(activeTab, (tab: string) => {
  clearActionError()
  loadTab(tab)
})

onMounted(() => {
  void getPlanList()
  void loadReferenceOptions()
})
</script>

<template>
  <div class="app-container">
    <el-card shadow="never">
      <el-alert v-if="actionError" :title="actionError" type="error" show-icon class="crm-alert" @close="clearActionError" />

      <el-tabs v-model="activeTab" class="crm-tabs">
        <!-- ==================== 应收计划 ==================== -->
        <el-tab-pane label="应收计划" name="plan">
          <el-form :inline="true" :model="planQuery" class="crm-search">
            <el-form-item label="关键字">
              <el-input v-model="planQuery.keyword" placeholder="计划编号/客户/合同" clearable style="width: 180px" @keyup.enter="handlePlanQuery" />
            </el-form-item>
            <el-form-item label="计划编号">
              <el-input v-model="planQuery.planNo" placeholder="计划编号" clearable style="width: 150px" @keyup.enter="handlePlanQuery" />
            </el-form-item>
            <el-form-item label="客户">
              <el-select v-model="planQuery.customerId" placeholder="全部" clearable filterable :loading="customerOptionsLoading" style="width: 180px">
                <el-option v-for="item in customerOptions" :key="item.id" :label="item.label" :value="item.id" />
              </el-select>
            </el-form-item>
            <el-form-item label="合同">
              <el-select v-model="planQuery.contractId" placeholder="全部" clearable filterable :loading="contractOptionsLoading" style="width: 200px">
                <el-option v-for="item in contractOptions" :key="item.id" :label="item.label" :value="item.id" />
              </el-select>
            </el-form-item>
            <el-form-item label="计划状态">
              <el-select v-model="planQuery.planStatus" placeholder="全部" clearable style="width: 120px">
                <el-option v-for="item in planStatusOptions" :key="item.value" :label="item.label" :value="item.value" />
              </el-select>
            </el-form-item>
            <el-form-item label="ERP同步">
              <el-select v-model="planQuery.erpSynced" placeholder="全部" clearable style="width: 110px">
                <el-option label="未同步" :value="0" />
                <el-option label="已同步" :value="1" />
              </el-select>
            </el-form-item>
            <el-form-item label="计划日期">
              <el-date-picker v-model="planDateRange" type="daterange" value-format="YYYY-MM-DD" range-separator="-" start-placeholder="开始日期" end-placeholder="结束日期" style="width: 230px" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" icon="Search" @click="handlePlanQuery">搜索</el-button>
              <el-button icon="Refresh" @click="resetPlanQuery">重置</el-button>
            </el-form-item>
          </el-form>

          <el-alert v-if="planError" :title="planError" type="error" show-icon :closable="false" class="crm-alert">
            <template #default>
              <el-button link type="primary" @click="getPlanList">点击重试</el-button>
            </template>
          </el-alert>

          <el-row :gutter="10" class="mb8">
            <el-col :span="1.5">
              <el-button type="primary" plain icon="Plus" v-hasPermi="['crm:receivable:adjust']" @click="openPlanCreate">新增计划</el-button>
            </el-col>
            <el-col :span="1.5">
              <el-button plain icon="Refresh" :loading="planLoading" @click="getPlanList">刷新</el-button>
            </el-col>
          </el-row>

          <el-table v-loading="planLoading" :data="planRows" border size="small" empty-text="暂无数据">
            <el-table-column prop="planNo" label="计划编号" width="150" />
            <el-table-column label="客户" min-width="150" show-overflow-tooltip>
              <template #default="{ row }">{{ textOrDash(row.customerName) }}</template>
            </el-table-column>
            <el-table-column label="合同" min-width="180" show-overflow-tooltip>
              <template #default="{ row }">{{ contractLabel(row.contractNo, row.contractName) }}</template>
            </el-table-column>
            <el-table-column prop="installmentNo" label="期次" width="65" align="center" />
            <el-table-column prop="installmentName" label="分期名称" min-width="140" show-overflow-tooltip />
            <el-table-column label="计划金额" width="140" align="right">
              <template #default="{ row }">{{ formatAmount(row.planAmount) }} {{ row.currencyCode }}</template>
            </el-table-column>
            <el-table-column label="付款比例" width="90" align="right">
              <template #default="{ row }">{{ formatRatio(row.planRatio) }}</template>
            </el-table-column>
            <el-table-column label="计划日期" width="105" align="center">
              <template #default="{ row }">{{ dateLabel(row.planDate) }}</template>
            </el-table-column>
            <el-table-column label="计划状态" width="90" align="center">
              <template #default="{ row }">
                <el-tag size="small" :type="dictTagType(crm_receivable_plan_status, PLAN_STATUS_FALLBACK, row.planStatus)">
                  {{ dictLabel(crm_receivable_plan_status, PLAN_STATUS_FALLBACK, row.planStatus) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="ERP同步" width="90" align="center">
              <template #default="{ row }">
                <el-tag size="small" :type="row.erpSynced ? 'success' : 'info'">{{ row.erpSynced ? '已同步' : '未同步' }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="ERP应收编号" width="150" show-overflow-tooltip>
              <template #default="{ row }">{{ textOrDash(row.erpReceivableCode) }}</template>
            </el-table-column>
            <el-table-column label="逾期" width="75" align="center">
              <template #default="{ row }">
                <el-tag v-if="row.overdue" size="small" type="danger">逾期</el-tag>
                <span v-else>-</span>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="220" fixed="right" align="center">
              <template #default="{ row }">
                <el-button link type="primary" icon="View" v-hasPermi="['crm:receivable:list']" @click="openPlanDetail(row)">详情</el-button>
                <el-button v-if="isPlanMutable(row)" link type="primary" icon="Edit" v-hasPermi="['crm:receivable:adjust']" @click="openPlanEdit(row)">修改</el-button>
                <el-button v-if="isPlanMutable(row)" link type="warning" icon="Promotion" v-hasPermi="['crm:receivable:adjust']" @click="openAdjustCreate(row)">调整申请</el-button>
              </template>
            </el-table-column>
          </el-table>
          <el-pagination
            v-show="planTotal > 0"
            v-model:current-page="planQuery.pageNum"
            v-model:page-size="planQuery.pageSize"
            :total="planTotal"
            :page-sizes="[10, 20, 50, 100]"
            layout="total, sizes, prev, pager, next"
            class="crm-pagination"
            @size-change="handlePlanQuery"
            @current-change="getPlanList"
          />
        </el-tab-pane>

        <!-- ==================== 计划调整 ==================== -->
        <el-tab-pane label="计划调整" name="adjustment">
          <el-form :inline="true" :model="adjustmentQuery" class="crm-search">
            <el-form-item label="关键字">
              <el-input v-model="adjustmentQuery.keyword" placeholder="调整编号/计划编号/客户" clearable style="width: 180px" @keyup.enter="handleAdjustmentQuery" />
            </el-form-item>
            <el-form-item label="调整编号">
              <el-input v-model="adjustmentQuery.adjustmentNo" placeholder="调整编号" clearable style="width: 150px" @keyup.enter="handleAdjustmentQuery" />
            </el-form-item>
            <el-form-item label="合同">
              <el-select v-model="adjustmentQuery.contractId" placeholder="全部" clearable filterable :loading="contractOptionsLoading" style="width: 200px">
                <el-option v-for="item in contractOptions" :key="item.id" :label="item.label" :value="item.id" />
              </el-select>
            </el-form-item>
            <el-form-item label="调整状态">
              <el-select v-model="adjustmentQuery.adjustStatus" placeholder="全部" clearable style="width: 130px">
                <el-option v-for="item in adjustStatusOptions" :key="item.value" :label="item.label" :value="item.value" />
              </el-select>
            </el-form-item>
            <el-form-item>
              <el-button type="primary" icon="Search" @click="handleAdjustmentQuery">搜索</el-button>
              <el-button icon="Refresh" @click="resetAdjustmentQuery">重置</el-button>
            </el-form-item>
          </el-form>

          <el-alert v-if="adjustmentError" :title="adjustmentError" type="error" show-icon :closable="false" class="crm-alert">
            <template #default>
              <el-button link type="primary" @click="getAdjustmentList">点击重试</el-button>
            </template>
          </el-alert>

          <el-row :gutter="10" class="mb8">
            <el-col :span="1.5">
              <el-button plain icon="Refresh" :loading="adjustmentLoading" @click="getAdjustmentList">刷新</el-button>
            </el-col>
          </el-row>

          <el-table v-loading="adjustmentLoading" :data="adjustmentRows" border size="small" empty-text="暂无数据">
            <el-table-column prop="adjustmentNo" label="调整编号" width="150" />
            <el-table-column label="应收计划" min-width="140" show-overflow-tooltip>
              <template #default="{ row }">{{ textOrDash(row.planNo) }}</template>
            </el-table-column>
            <el-table-column label="客户" min-width="140" show-overflow-tooltip>
              <template #default="{ row }">{{ textOrDash(row.customerName) }}</template>
            </el-table-column>
            <el-table-column label="合同" min-width="170" show-overflow-tooltip>
              <template #default="{ row }">{{ contractLabel(row.contractNo, row.contractName) }}</template>
            </el-table-column>
            <el-table-column label="调整前金额" width="130" align="right">
              <template #default="{ row }">{{ formatAmount(row.beforeAmount) }}</template>
            </el-table-column>
            <el-table-column label="调整后金额" width="130" align="right">
              <template #default="{ row }">{{ formatAmount(row.afterAmount) }}</template>
            </el-table-column>
            <el-table-column label="调整前日期" width="105" align="center">
              <template #default="{ row }">{{ dateLabel(row.beforeDate) }}</template>
            </el-table-column>
            <el-table-column label="调整后日期" width="105" align="center">
              <template #default="{ row }">{{ dateLabel(row.afterDate) }}</template>
            </el-table-column>
            <el-table-column prop="adjustReason" label="调整原因" min-width="180" show-overflow-tooltip />
            <el-table-column label="调整状态" width="95" align="center">
              <template #default="{ row }">
                <el-tag size="small" :type="dictTagType(crm_adjustment_status, ADJUST_STATUS_FALLBACK, row.adjustStatus)">
                  {{ dictLabel(crm_adjustment_status, ADJUST_STATUS_FALLBACK, row.adjustStatus) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="审批时间" width="150" align="center">
              <template #default="{ row }">{{ dateTimeLabel(row.approvedAt) }}</template>
            </el-table-column>
            <el-table-column label="应用时间" width="150" align="center">
              <template #default="{ row }">{{ dateTimeLabel(row.appliedAt) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="210" fixed="right" align="center">
              <template #default="{ row }">
                <el-button link type="primary" icon="View" v-hasPermi="['crm:receivable:list']" @click="openAdjustmentDetail(row)">详情</el-button>
                <el-button v-if="row.adjustStatus === 'PENDING_APPROVAL'" link type="primary" icon="CircleCheck" v-hasPermi="['crm:receivable:adjust']" @click="openAdjustmentApprove(row)">审批</el-button>
                <el-button v-if="row.adjustStatus === 'APPROVED'" link type="warning" icon="RefreshRight" :loading="applyingId === row.id" v-hasPermi="['crm:receivable:adjust']" @click="handleApplyAdjustment(row)">应用</el-button>
              </template>
            </el-table-column>
          </el-table>
          <el-pagination
            v-show="adjustmentTotal > 0"
            v-model:current-page="adjustmentQuery.pageNum"
            v-model:page-size="adjustmentQuery.pageSize"
            :total="adjustmentTotal"
            :page-sizes="[10, 20, 50, 100]"
            layout="total, sizes, prev, pager, next"
            class="crm-pagination"
            @size-change="handleAdjustmentQuery"
            @current-change="getAdjustmentList"
          />
        </el-tab-pane>

        <!-- ==================== 付款申报 ==================== -->
        <el-tab-pane label="付款申报" name="payment">
          <el-form :inline="true" :model="paymentQuery" class="crm-search">
            <el-form-item label="关键字">
              <el-input v-model="paymentQuery.keyword" placeholder="付款编号/客户/付款方" clearable style="width: 180px" @keyup.enter="handlePaymentQuery" />
            </el-form-item>
            <el-form-item label="付款编号">
              <el-input v-model="paymentQuery.paymentNo" placeholder="付款编号" clearable style="width: 150px" @keyup.enter="handlePaymentQuery" />
            </el-form-item>
            <el-form-item label="客户">
              <el-select v-model="paymentQuery.customerId" placeholder="全部" clearable filterable :loading="customerOptionsLoading" style="width: 180px">
                <el-option v-for="item in customerOptions" :key="item.id" :label="item.label" :value="item.id" />
              </el-select>
            </el-form-item>
            <el-form-item label="合同">
              <el-select v-model="paymentQuery.contractId" placeholder="全部" clearable filterable :loading="contractOptionsLoading" style="width: 200px">
                <el-option v-for="item in contractOptions" :key="item.id" :label="item.label" :value="item.id" />
              </el-select>
            </el-form-item>
            <el-form-item label="申报状态">
              <el-select v-model="paymentQuery.paymentStatus" placeholder="全部" clearable style="width: 120px">
                <el-option v-for="item in paymentStatusOptions" :key="item.value" :label="item.label" :value="item.value" />
              </el-select>
            </el-form-item>
            <el-form-item label="付款方式">
              <el-select v-model="paymentQuery.paymentMethod" placeholder="全部" clearable style="width: 140px">
                <el-option v-for="item in paymentMethodOptions" :key="item.value" :label="item.label" :value="item.value" />
              </el-select>
            </el-form-item>
            <el-form-item label="付款日期">
              <el-date-picker v-model="paymentDateRange" type="daterange" value-format="YYYY-MM-DD" range-separator="-" start-placeholder="开始日期" end-placeholder="结束日期" style="width: 230px" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" icon="Search" @click="handlePaymentQuery">搜索</el-button>
              <el-button icon="Refresh" @click="resetPaymentQuery">重置</el-button>
            </el-form-item>
          </el-form>

          <el-alert v-if="paymentError" :title="paymentError" type="error" show-icon :closable="false" class="crm-alert">
            <template #default>
              <el-button link type="primary" @click="getPaymentList">点击重试</el-button>
            </template>
          </el-alert>

          <el-row :gutter="10" class="mb8">
            <el-col :span="1.5">
              <el-button type="primary" plain icon="Plus" v-hasPermi="['crm:receivable:list']" @click="openPaymentCreate">付款申报</el-button>
            </el-col>
            <el-col :span="1.5">
              <el-button plain icon="Refresh" :loading="paymentLoading" @click="getPaymentList">刷新</el-button>
            </el-col>
          </el-row>

          <el-table v-loading="paymentLoading" :data="paymentRows" border size="small" empty-text="暂无数据">
            <el-table-column prop="paymentNo" label="付款编号" width="150" />
            <el-table-column label="客户" min-width="140" show-overflow-tooltip>
              <template #default="{ row }">{{ textOrDash(row.customerName) }}</template>
            </el-table-column>
            <el-table-column label="合同" min-width="170" show-overflow-tooltip>
              <template #default="{ row }">{{ contractLabel(row.contractNo, row.contractName) }}</template>
            </el-table-column>
            <el-table-column label="应收计划" width="150" show-overflow-tooltip>
              <template #default="{ row }">{{ textOrDash(row.planNo) }}</template>
            </el-table-column>
            <el-table-column label="付款日期" width="105" align="center">
              <template #default="{ row }">{{ dateLabel(row.paymentDate) }}</template>
            </el-table-column>
            <el-table-column label="付款金额" width="140" align="right">
              <template #default="{ row }">{{ formatAmount(row.paymentAmount) }} {{ row.currencyCode }}</template>
            </el-table-column>
            <el-table-column label="付款方" min-width="130" show-overflow-tooltip>
              <template #default="{ row }">{{ textOrDash(row.payerName) }}</template>
            </el-table-column>
            <el-table-column label="付款方式" width="120" align="center">
              <template #default="{ row }">
                <el-tag v-if="row.paymentMethod" size="small" :type="dictTagType(crm_payment_method, PAYMENT_METHOD_FALLBACK, row.paymentMethod)">
                  {{ dictLabel(crm_payment_method, PAYMENT_METHOD_FALLBACK, row.paymentMethod) }}
                </el-tag>
                <span v-else>-</span>
              </template>
            </el-table-column>
            <el-table-column label="申报状态" width="90" align="center">
              <template #default="{ row }">
                <el-tag size="small" :type="dictTagType(crm_payment_status, PAYMENT_STATUS_FALLBACK, row.paymentStatus)">
                  {{ dictLabel(crm_payment_status, PAYMENT_STATUS_FALLBACK, row.paymentStatus) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="付款参考号" width="140" show-overflow-tooltip>
              <template #default="{ row }">{{ textOrDash(row.paymentReference) }}</template>
            </el-table-column>
            <el-table-column label="ERP到账ID" width="150" show-overflow-tooltip>
              <template #default="{ row }">{{ textOrDash(row.erpReceiptId) }}</template>
            </el-table-column>
            <el-table-column label="核实备注" min-width="150" show-overflow-tooltip>
              <template #default="{ row }">{{ textOrDash(row.verificationRemark) }}</template>
            </el-table-column>
            <el-table-column label="提交时间" width="150" align="center">
              <template #default="{ row }">{{ dateTimeLabel(row.submittedAt) }}</template>
            </el-table-column>
            <el-table-column label="核实时间" width="150" align="center">
              <template #default="{ row }">{{ dateTimeLabel(row.verifiedAt) }}</template>
            </el-table-column>
            <el-table-column label="备注" min-width="150" show-overflow-tooltip>
              <template #default="{ row }">{{ textOrDash(row.remarks) }}</template>
            </el-table-column>
          </el-table>
          <el-pagination
            v-show="paymentTotal > 0"
            v-model:current-page="paymentQuery.pageNum"
            v-model:page-size="paymentQuery.pageSize"
            :total="paymentTotal"
            :page-sizes="[10, 20, 50, 100]"
            layout="total, sizes, prev, pager, next"
            class="crm-pagination"
            @size-change="handlePaymentQuery"
            @current-change="getPaymentList"
          />
        </el-tab-pane>

        <!-- ==================== 催收跟进 ==================== -->
        <el-tab-pane label="催收跟进" name="followup">
          <el-form :inline="true" :model="followupQuery" class="crm-search">
            <el-form-item label="关键字">
              <el-input v-model="followupQuery.keyword" placeholder="跟进编号/客户/联系人" clearable style="width: 180px" @keyup.enter="handleFollowupQuery" />
            </el-form-item>
            <el-form-item label="跟进编号">
              <el-input v-model="followupQuery.followupNo" placeholder="跟进编号" clearable style="width: 150px" @keyup.enter="handleFollowupQuery" />
            </el-form-item>
            <el-form-item label="客户">
              <el-select v-model="followupQuery.customerId" placeholder="全部" clearable filterable :loading="customerOptionsLoading" style="width: 180px">
                <el-option v-for="item in customerOptions" :key="item.id" :label="item.label" :value="item.id" />
              </el-select>
            </el-form-item>
            <el-form-item label="跟进方式">
              <el-select v-model="followupQuery.followupType" placeholder="全部" clearable style="width: 130px">
                <el-option v-for="item in followupTypeOptions" :key="item.value" :label="item.label" :value="item.value" />
              </el-select>
            </el-form-item>
            <el-form-item label="跟进状态">
              <el-select v-model="followupQuery.followupStatus" placeholder="全部" clearable style="width: 120px">
                <el-option v-for="item in followupStatusOptions" :key="item.value" :label="item.label" :value="item.value" />
              </el-select>
            </el-form-item>
            <el-form-item label="跟进时间">
              <el-date-picker v-model="followupAtRange" type="datetimerange" value-format="YYYY-MM-DD HH:mm:ss" range-separator="-" start-placeholder="开始时间" end-placeholder="结束时间" style="width: 340px" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" icon="Search" @click="handleFollowupQuery">搜索</el-button>
              <el-button icon="Refresh" @click="resetFollowupQuery">重置</el-button>
            </el-form-item>
          </el-form>

          <el-alert v-if="followupError" :title="followupError" type="error" show-icon :closable="false" class="crm-alert">
            <template #default>
              <el-button link type="primary" @click="getFollowupList">点击重试</el-button>
            </template>
          </el-alert>

          <el-row :gutter="10" class="mb8">
            <el-col :span="1.5">
              <el-button type="primary" plain icon="Plus" v-hasPermi="['crm:receivable:list']" @click="openFollowupCreate">新增跟进</el-button>
            </el-col>
            <el-col :span="1.5">
              <el-button plain icon="Refresh" :loading="followupLoading" @click="getFollowupList">刷新</el-button>
            </el-col>
          </el-row>

          <el-table v-loading="followupLoading" :data="followupRows" border size="small" empty-text="暂无数据">
            <el-table-column prop="followupNo" label="跟进编号" width="150" />
            <el-table-column label="客户" min-width="140" show-overflow-tooltip>
              <template #default="{ row }">{{ textOrDash(row.customerName) }}</template>
            </el-table-column>
            <el-table-column label="合同" min-width="170" show-overflow-tooltip>
              <template #default="{ row }">{{ contractLabel(row.contractNo, row.contractName) }}</template>
            </el-table-column>
            <el-table-column label="应收计划" width="150" show-overflow-tooltip>
              <template #default="{ row }">{{ textOrDash(row.planNo) }}</template>
            </el-table-column>
            <el-table-column label="跟进方式" width="100" align="center">
              <template #default="{ row }">
                <el-tag size="small" :type="dictTagType(crm_collection_followup_type, FOLLOWUP_TYPE_FALLBACK, row.followupType)">
                  {{ dictLabel(crm_collection_followup_type, FOLLOWUP_TYPE_FALLBACK, row.followupType) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="跟进时间" width="150" align="center">
              <template #default="{ row }">{{ dateTimeLabel(row.followupAt) }}</template>
            </el-table-column>
            <el-table-column label="联系人" width="110" show-overflow-tooltip>
              <template #default="{ row }">{{ textOrDash(row.contactPerson) }}</template>
            </el-table-column>
            <el-table-column prop="followupResult" label="跟进结果" min-width="200" show-overflow-tooltip />
            <el-table-column label="下次跟进" width="150" align="center">
              <template #default="{ row }">{{ dateTimeLabel(row.nextFollowupAt) }}</template>
            </el-table-column>
            <el-table-column label="跟进状态" width="90" align="center">
              <template #default="{ row }">
                <el-tag size="small" :type="dictTagType(crm_collection_followup_status, FOLLOWUP_STATUS_FALLBACK, row.followupStatus)">
                  {{ dictLabel(crm_collection_followup_status, FOLLOWUP_STATUS_FALLBACK, row.followupStatus) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="跟进负责人ID" width="150" show-overflow-tooltip>
              <template #default="{ row }">{{ textOrDash(row.ownerEmployeeId) }}</template>
            </el-table-column>
            <el-table-column label="备注" min-width="150" show-overflow-tooltip>
              <template #default="{ row }">{{ textOrDash(row.remarks) }}</template>
            </el-table-column>
            <el-table-column label="创建时间" width="150" align="center">
              <template #default="{ row }">{{ dateTimeLabel(row.createTime) }}</template>
            </el-table-column>
          </el-table>
          <el-pagination
            v-show="followupTotal > 0"
            v-model:current-page="followupQuery.pageNum"
            v-model:page-size="followupQuery.pageSize"
            :total="followupTotal"
            :page-sizes="[10, 20, 50, 100]"
            layout="total, sizes, prev, pager, next"
            class="crm-pagination"
            @size-change="handleFollowupQuery"
            @current-change="getFollowupList"
          />
        </el-tab-pane>

        <!-- ==================== 逾期账款（只读） ==================== -->
        <el-tab-pane label="逾期账款" name="overdue">
          <el-form :inline="true" :model="overdueQuery" class="crm-search">
            <el-form-item label="关键字">
              <el-input v-model="overdueQuery.keyword" placeholder="计划编号/客户/合同" clearable style="width: 180px" @keyup.enter="handleOverdueQuery" />
            </el-form-item>
            <el-form-item label="计划编号">
              <el-input v-model="overdueQuery.planNo" placeholder="计划编号" clearable style="width: 150px" @keyup.enter="handleOverdueQuery" />
            </el-form-item>
            <el-form-item label="客户">
              <el-select v-model="overdueQuery.customerId" placeholder="全部" clearable filterable :loading="customerOptionsLoading" style="width: 180px">
                <el-option v-for="item in customerOptions" :key="item.id" :label="item.label" :value="item.id" />
              </el-select>
            </el-form-item>
            <el-form-item label="合同">
              <el-select v-model="overdueQuery.contractId" placeholder="全部" clearable filterable :loading="contractOptionsLoading" style="width: 200px">
                <el-option v-for="item in contractOptions" :key="item.id" :label="item.label" :value="item.id" />
              </el-select>
            </el-form-item>
            <el-form-item>
              <el-button type="primary" icon="Search" @click="handleOverdueQuery">搜索</el-button>
              <el-button icon="Refresh" @click="resetOverdueQuery">重置</el-button>
            </el-form-item>
          </el-form>

          <el-alert title="逾期账款为服务端只读视图（按计划状态与计划日期计算逾期天数），本页不提供写操作。" type="info" :closable="false" class="crm-alert" />
          <el-alert v-if="overdueError" :title="overdueError" type="error" show-icon :closable="false" class="crm-alert">
            <template #default>
              <el-button link type="primary" @click="getOverdueList">点击重试</el-button>
            </template>
          </el-alert>

          <el-row :gutter="10" class="mb8">
            <el-col :span="1.5">
              <el-button plain icon="Refresh" :loading="overdueLoading" @click="getOverdueList">刷新</el-button>
            </el-col>
          </el-row>

          <el-table v-loading="overdueLoading" :data="overdueRows" border size="small" empty-text="暂无逾期账款">
            <el-table-column prop="planNo" label="计划编号" width="150" />
            <el-table-column label="客户" min-width="140" show-overflow-tooltip>
              <template #default="{ row }">{{ textOrDash(row.customerName) }}</template>
            </el-table-column>
            <el-table-column label="合同" min-width="170" show-overflow-tooltip>
              <template #default="{ row }">{{ contractLabel(row.contractNo, row.contractName) }}</template>
            </el-table-column>
            <el-table-column prop="installmentNo" label="期次" width="65" align="center" />
            <el-table-column prop="installmentName" label="分期名称" min-width="130" show-overflow-tooltip />
            <el-table-column label="计划金额" width="140" align="right">
              <template #default="{ row }">{{ formatAmount(row.planAmount) }} {{ row.currencyCode }}</template>
            </el-table-column>
            <el-table-column label="计划日期" width="105" align="center">
              <template #default="{ row }">{{ dateLabel(row.planDate) }}</template>
            </el-table-column>
            <el-table-column label="逾期天数" width="90" align="center">
              <template #default="{ row }">
                <el-tag size="small" type="danger">{{ row.overdueDays }} 天</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="计划状态" width="90" align="center">
              <template #default="{ row }">
                <el-tag size="small" :type="dictTagType(crm_receivable_plan_status, PLAN_STATUS_FALLBACK, row.planStatus)">
                  {{ dictLabel(crm_receivable_plan_status, PLAN_STATUS_FALLBACK, row.planStatus) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="ERP应收编号" width="150" show-overflow-tooltip>
              <template #default="{ row }">{{ textOrDash(row.erpReceivableCode) }}</template>
            </el-table-column>
            <el-table-column label="付款条件" min-width="150" show-overflow-tooltip>
              <template #default="{ row }">{{ textOrDash(row.paymentCondition) }}</template>
            </el-table-column>
            <el-table-column label="备注" min-width="150" show-overflow-tooltip>
              <template #default="{ row }">{{ textOrDash(row.remarks) }}</template>
            </el-table-column>
          </el-table>
          <el-pagination
            v-show="overdueTotal > 0"
            v-model:current-page="overdueQuery.pageNum"
            v-model:page-size="overdueQuery.pageSize"
            :total="overdueTotal"
            :page-sizes="[10, 20, 50, 100]"
            layout="total, sizes, prev, pager, next"
            class="crm-pagination"
            @size-change="handleOverdueQuery"
            @current-change="getOverdueList"
          />
        </el-tab-pane>

        <!-- ==================== ERP 到账（只读） ==================== -->
        <el-tab-pane label="ERP到账" name="receipt">
          <el-form :inline="true" :model="receiptQuery" class="crm-search">
            <el-form-item label="关键字">
              <el-input v-model="receiptQuery.keyword" placeholder="单据编号/客户/合同" clearable style="width: 180px" @keyup.enter="handleReceiptQuery" />
            </el-form-item>
            <el-form-item label="客户">
              <el-select v-model="receiptQuery.customerId" placeholder="全部" clearable filterable :loading="customerOptionsLoading" style="width: 180px">
                <el-option v-for="item in customerOptions" :key="item.id" :label="item.label" :value="item.id" />
              </el-select>
            </el-form-item>
            <el-form-item label="合同">
              <el-select v-model="receiptQuery.contractId" placeholder="全部" clearable filterable :loading="contractOptionsLoading" style="width: 180px">
                <el-option v-for="item in contractOptions" :key="item.id" :label="item.label" :value="item.id" />
              </el-select>
            </el-form-item>
            <el-form-item label="同步状态">
              <el-select v-model="receiptQuery.syncStatus" placeholder="全部" clearable style="width: 120px">
                <el-option v-for="item in syncStatusOptions" :key="item.value" :label="item.label" :value="item.value" />
              </el-select>
            </el-form-item>
            <el-form-item label="核销状态">
              <el-input v-model="receiptQuery.writeoffStatus" placeholder="ERP核销状态" clearable style="width: 130px" @keyup.enter="handleReceiptQuery" />
            </el-form-item>
            <el-form-item label="ERP状态">
              <el-input v-model="receiptQuery.erpStatus" placeholder="ERP单据状态" clearable style="width: 130px" @keyup.enter="handleReceiptQuery" />
            </el-form-item>
            <el-form-item label="到账日期">
              <el-date-picker v-model="receiptDateRange" type="daterange" value-format="YYYY-MM-DD" range-separator="-" start-placeholder="开始日期" end-placeholder="结束日期" style="width: 230px" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" icon="Search" @click="handleReceiptQuery">搜索</el-button>
              <el-button icon="Refresh" @click="resetReceiptQuery">重置</el-button>
            </el-form-item>
          </el-form>

          <el-alert title="ERP 到账为同步只读数据，来源 ERP 单据，本页不提供任何写操作。" type="info" :closable="false" class="crm-alert" />
          <el-alert v-if="receiptError" :title="receiptError" type="error" show-icon :closable="false" class="crm-alert">
            <template #default>
              <el-button link type="primary" @click="getReceiptList">点击重试</el-button>
            </template>
          </el-alert>

          <el-row :gutter="10" class="mb8">
            <el-col :span="1.5">
              <el-button plain icon="Refresh" :loading="receiptLoading" @click="getReceiptList">刷新</el-button>
            </el-col>
          </el-row>

          <el-table v-loading="receiptLoading" :data="receiptRows" border size="small" empty-text="暂无到账数据">
            <el-table-column prop="erpDocumentCode" label="ERP单据编号" width="150" />
            <el-table-column prop="erpDocumentId" label="ERP单据ID" width="150" show-overflow-tooltip />
            <el-table-column label="来源系统" width="100" align="center">
              <template #default="{ row }">{{ textOrDash(row.sourceSystem) }}</template>
            </el-table-column>
            <el-table-column label="客户" min-width="140" show-overflow-tooltip>
              <template #default="{ row }">{{ textOrDash(row.customerName) }}</template>
            </el-table-column>
            <el-table-column label="合同" min-width="170" show-overflow-tooltip>
              <template #default="{ row }">{{ contractLabel(row.contractNo, row.contractName) }}</template>
            </el-table-column>
            <el-table-column label="到账日期" width="105" align="center">
              <template #default="{ row }">{{ dateLabel(row.receiptDate) }}</template>
            </el-table-column>
            <el-table-column label="到账金额" width="140" align="right">
              <template #default="{ row }">{{ formatAmount(row.receiptAmount) }} {{ row.currencyCode }}</template>
            </el-table-column>
            <el-table-column label="已分配金额" width="140" align="right">
              <template #default="{ row }">{{ formatAmount(row.allocatedAmount) }}</template>
            </el-table-column>
            <el-table-column label="未分配金额" width="140" align="right">
              <template #default="{ row }">{{ formatAmount(row.unallocatedAmount) }}</template>
            </el-table-column>
            <el-table-column label="ERP状态" width="110" align="center">
              <template #default="{ row }">{{ textOrDash(row.erpStatus) }}</template>
            </el-table-column>
            <el-table-column label="核销状态" width="110" align="center">
              <template #default="{ row }">{{ textOrDash(row.writeoffStatus) }}</template>
            </el-table-column>
            <el-table-column label="同步状态" width="95" align="center">
              <template #default="{ row }">
                <el-tag size="small" :type="dictTagType(crm_sync_status, SYNC_STATUS_FALLBACK, row.syncStatus)">
                  {{ dictLabel(crm_sync_status, SYNC_STATUS_FALLBACK, row.syncStatus) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="最后同步时间" width="150" align="center">
              <template #default="{ row }">{{ dateTimeLabel(row.lastSyncTime) }}</template>
            </el-table-column>
            <el-table-column label="源更新时间" width="150" align="center">
              <template #default="{ row }">{{ dateTimeLabel(row.sourceUpdatedAt) }}</template>
            </el-table-column>
          </el-table>
          <el-pagination
            v-show="receiptTotal > 0"
            v-model:current-page="receiptQuery.pageNum"
            v-model:page-size="receiptQuery.pageSize"
            :total="receiptTotal"
            :page-sizes="[10, 20, 50, 100]"
            layout="total, sizes, prev, pager, next"
            class="crm-pagination"
            @size-change="handleReceiptQuery"
            @current-change="getReceiptList"
          />
        </el-tab-pane>

        <!-- ==================== ERP 到账分配（只读） ==================== -->
        <el-tab-pane label="到账分配" name="allocation">
          <el-form :inline="true" :model="allocationQuery" class="crm-search">
            <el-form-item label="关键字">
              <el-input v-model="allocationQuery.keyword" placeholder="单据编号/客户/ERP单号" clearable style="width: 180px" @keyup.enter="handleAllocationQuery" />
            </el-form-item>
            <el-form-item label="客户">
              <el-select v-model="allocationQuery.customerId" placeholder="全部" clearable filterable :loading="customerOptionsLoading" style="width: 180px">
                <el-option v-for="item in customerOptions" :key="item.id" :label="item.label" :value="item.id" />
              </el-select>
            </el-form-item>
            <el-form-item label="ERP到账ID">
              <el-input v-model="allocationQuery.erpReceiptId" placeholder="ERP到账ID" clearable style="width: 150px" @keyup.enter="handleAllocationQuery" />
            </el-form-item>
            <el-form-item label="ERP应收ID">
              <el-input v-model="allocationQuery.erpReceivableId" placeholder="ERP应收ID" clearable style="width: 150px" @keyup.enter="handleAllocationQuery" />
            </el-form-item>
            <el-form-item label="同步状态">
              <el-select v-model="allocationQuery.syncStatus" placeholder="全部" clearable style="width: 120px">
                <el-option v-for="item in syncStatusOptions" :key="item.value" :label="item.label" :value="item.value" />
              </el-select>
            </el-form-item>
            <el-form-item label="分配日期">
              <el-date-picker v-model="allocationDateRange" type="daterange" value-format="YYYY-MM-DD" range-separator="-" start-placeholder="开始日期" end-placeholder="结束日期" style="width: 230px" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" icon="Search" @click="handleAllocationQuery">搜索</el-button>
              <el-button icon="Refresh" @click="resetAllocationQuery">重置</el-button>
            </el-form-item>
          </el-form>

          <el-alert title="到账分配为 ERP 同步只读数据，本页不提供任何写操作。" type="info" :closable="false" class="crm-alert" />
          <el-alert v-if="allocationError" :title="allocationError" type="error" show-icon :closable="false" class="crm-alert">
            <template #default>
              <el-button link type="primary" @click="getAllocationList">点击重试</el-button>
            </template>
          </el-alert>

          <el-row :gutter="10" class="mb8">
            <el-col :span="1.5">
              <el-button plain icon="Refresh" :loading="allocationLoading" @click="getAllocationList">刷新</el-button>
            </el-col>
          </el-row>

          <el-table v-loading="allocationLoading" :data="allocationRows" border size="small" empty-text="暂无分配数据">
            <el-table-column prop="erpDocumentCode" label="ERP单据编号" width="150" />
            <el-table-column prop="erpReceiptId" label="ERP到账ID" width="150" show-overflow-tooltip />
            <el-table-column prop="erpReceiptItemId" label="ERP到账行ID" width="150" show-overflow-tooltip />
            <el-table-column prop="erpReceivableId" label="ERP应收ID" width="150" show-overflow-tooltip />
            <el-table-column prop="erpReceivableItemId" label="ERP应收行ID" width="150" show-overflow-tooltip />
            <el-table-column label="客户" min-width="140" show-overflow-tooltip>
              <template #default="{ row }">{{ textOrDash(row.customerName) }}</template>
            </el-table-column>
            <el-table-column label="分配金额" width="140" align="right">
              <template #default="{ row }">{{ formatAmount(row.allocatedAmount) }} {{ row.currencyCode }}</template>
            </el-table-column>
            <el-table-column label="分配日期" width="105" align="center">
              <template #default="{ row }">{{ dateLabel(row.allocationDate) }}</template>
            </el-table-column>
            <el-table-column label="ERP状态" width="110" align="center">
              <template #default="{ row }">{{ textOrDash(row.erpStatus) }}</template>
            </el-table-column>
            <el-table-column label="同步状态" width="95" align="center">
              <template #default="{ row }">
                <el-tag size="small" :type="dictTagType(crm_sync_status, SYNC_STATUS_FALLBACK, row.syncStatus)">
                  {{ dictLabel(crm_sync_status, SYNC_STATUS_FALLBACK, row.syncStatus) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="最后同步时间" width="150" align="center">
              <template #default="{ row }">{{ dateTimeLabel(row.lastSyncTime) }}</template>
            </el-table-column>
            <el-table-column label="源更新时间" width="150" align="center">
              <template #default="{ row }">{{ dateTimeLabel(row.sourceUpdatedAt) }}</template>
            </el-table-column>
          </el-table>
          <el-pagination
            v-show="allocationTotal > 0"
            v-model:current-page="allocationQuery.pageNum"
            v-model:page-size="allocationQuery.pageSize"
            :total="allocationTotal"
            :page-sizes="[10, 20, 50, 100]"
            layout="total, sizes, prev, pager, next"
            class="crm-pagination"
            @size-change="handleAllocationQuery"
            @current-change="getAllocationList"
          />
        </el-tab-pane>
      </el-tabs>
    </el-card>

    <!-- ==================== 应收计划详情抽屉 ==================== -->
    <el-drawer v-model="planDetailVisible" title="应收计划详情" size="600px" append-to-body>
      <div v-loading="planDetailLoading" class="crm-drawer-body">
        <el-alert v-if="planDetailError" :title="planDetailError" type="error" show-icon :closable="false" class="mb8">
          <template #default>
            <el-button link type="primary" @click="loadPlanDetail">点击重试</el-button>
          </template>
        </el-alert>
        <el-descriptions v-if="planDetail" :column="2" border size="small">
          <el-descriptions-item label="计划编号">{{ planDetail.planNo }}</el-descriptions-item>
          <el-descriptions-item label="计划状态">
            <el-tag size="small" :type="dictTagType(crm_receivable_plan_status, PLAN_STATUS_FALLBACK, planDetail.planStatus)">
              {{ dictLabel(crm_receivable_plan_status, PLAN_STATUS_FALLBACK, planDetail.planStatus) }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="客户">{{ textOrDash(planDetail.customerName) }}</el-descriptions-item>
          <el-descriptions-item label="合同">{{ contractLabel(planDetail.contractNo, planDetail.contractName) }}</el-descriptions-item>
          <el-descriptions-item label="分期期次">{{ planDetail.installmentNo }}</el-descriptions-item>
          <el-descriptions-item label="分期名称">{{ textOrDash(planDetail.installmentName) }}</el-descriptions-item>
          <el-descriptions-item label="计划应收金额">
            {{ formatAmount(planDetail.planAmount) }} {{ planDetail.currencyCode }}
          </el-descriptions-item>
          <el-descriptions-item label="计划日期">{{ dateLabel(planDetail.planDate) }}</el-descriptions-item>
          <el-descriptions-item label="计划付款比例">{{ formatRatio(planDetail.planRatio) }}</el-descriptions-item>
          <el-descriptions-item label="ERP同步">
            <el-tag size="small" :type="planDetail.erpSynced ? 'success' : 'info'">{{ planDetail.erpSynced ? '已同步' : '未同步' }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="ERP应收ID">{{ textOrDash(planDetail.erpReceivableId) }}</el-descriptions-item>
          <el-descriptions-item label="ERP应收编号">{{ textOrDash(planDetail.erpReceivableCode) }}</el-descriptions-item>
          <el-descriptions-item label="是否逾期">
            <el-tag v-if="planDetail.overdue" size="small" type="danger">逾期</el-tag>
            <span v-else>否</span>
          </el-descriptions-item>
          <el-descriptions-item label="版本号">{{ planDetail.version }}</el-descriptions-item>
          <el-descriptions-item label="付款条件" :span="2">{{ textOrDash(planDetail.paymentCondition) }}</el-descriptions-item>
          <el-descriptions-item label="备注" :span="2">{{ textOrDash(planDetail.remarks) }}</el-descriptions-item>
          <el-descriptions-item label="创建时间">{{ dateTimeLabel(planDetail.createTime) }}</el-descriptions-item>
          <el-descriptions-item label="更新时间">{{ dateTimeLabel(planDetail.updateTime) }}</el-descriptions-item>
        </el-descriptions>
        <el-empty v-else-if="!planDetailLoading && !planDetailError" description="暂无详情数据" />
      </div>
    </el-drawer>

    <!-- ==================== 应收计划表单对话框 ==================== -->
    <el-dialog
      v-model="planDialogVisible"
      :title="planFormMode === 'edit' ? `修改应收计划${planForm.planNo ? '：' + planForm.planNo : ''}` : '新增应收计划'"
      width="720px"
      append-to-body
      :close-on-click-modal="false"
    >
      <el-alert v-if="planSubmitError" :title="planSubmitError" type="error" show-icon :closable="false" class="mb8" />
      <el-form ref="planFormRef" :model="planForm" :rules="planRules" label-width="110px" size="small">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="客户" prop="customerId">
              <el-select
                v-if="customerOptions.length > 0"
                v-model="planForm.customerId"
                filterable
                clearable
                :disabled="planFormMode === 'edit'"
                :loading="customerOptionsLoading"
                placeholder="请选择客户"
                style="width: 100%"
                @change="handlePlanCustomerChange"
              >
                <el-option v-for="item in customerOptions" :key="item.id" :label="item.label" :value="item.id" />
              </el-select>
              <el-input v-else v-model="planForm.customerId" :disabled="planFormMode === 'edit'" placeholder="客户接口不可用，请输入客户ID" clearable />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="合同" prop="contractId">
              <el-select
                v-if="contractOptions.length > 0"
                v-model="planForm.contractId"
                filterable
                clearable
                :disabled="planFormMode === 'edit'"
                :loading="contractOptionsLoading"
                placeholder="请选择合同"
                style="width: 100%"
                @change="handlePlanContractChange"
              >
                <el-option v-for="item in filteredContractOptions" :key="item.id" :label="item.label" :value="item.id" />
              </el-select>
              <el-input v-else v-model="planForm.contractId" :disabled="planFormMode === 'edit'" placeholder="合同接口不可用，请输入合同ID" clearable />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="分期期次" prop="installmentNo">
              <el-input-number v-model="planForm.installmentNo" :min="1" :step="1" :precision="0" :controls="false" placeholder="正整数，如 1" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="分期名称" prop="installmentName">
              <el-input v-model="planForm.installmentName" maxlength="100" placeholder="如：预付款、验收款" clearable />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="计划应收金额" prop="planAmount">
              <el-input-number v-model="planForm.planAmount" :min="0.01" :controls="false" placeholder="必须大于0" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="币种" prop="currencyCode">
              <el-input v-model="planForm.currencyCode" maxlength="12" placeholder="如 CNY" clearable />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="计划应收日期" prop="planDate">
              <el-date-picker v-model="planForm.planDate" type="date" value-format="YYYY-MM-DD" placeholder="请选择计划日期" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="计划付款比例" prop="planRatio">
              <el-input-number v-model="planForm.planRatio" :min="0" :max="1" :step="0.01" :precision="4" :controls="false" placeholder="0~1，如 0.3 表示 30%" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="付款条件" prop="paymentCondition">
              <el-input v-model="planForm.paymentCondition" type="textarea" :rows="2" maxlength="500" show-word-limit placeholder="付款条件说明" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="备注" prop="remarks">
              <el-input v-model="planForm.remarks" type="textarea" :rows="2" maxlength="1000" show-word-limit placeholder="备注" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-alert v-if="planFormMode === 'edit'" type="info" :closable="false" title="编辑时不可变更所属客户与合同；已同步 ERP 或已完成/已取消的计划不允许修改。" />
      </el-form>
      <template #footer>
        <BzButton @click="planDialogVisible = false">取消</BzButton>
        <BzButton variant="primary" :loading="planSubmitting" @click="submitPlan">保存</BzButton>
      </template>
    </el-dialog>

    <!-- ==================== 调整申请对话框 ==================== -->
    <el-dialog v-model="adjustDialogVisible" title="发起应收计划调整" width="620px" append-to-body :close-on-click-modal="false">
      <el-alert v-if="adjustSubmitError" :title="adjustSubmitError" type="error" show-icon :closable="false" class="mb8" />
      <el-alert v-if="adjustTargetPlan" type="info" :closable="false" class="mb8">
        <template #title>
          应收计划 {{ adjustTargetPlan.planNo }}：当前金额 {{ formatAmount(adjustTargetPlan.planAmount) }} {{ adjustTargetPlan.currencyCode }}，当前计划日期 {{ dateLabel(adjustTargetPlan.planDate) }}；调整前金额与日期由服务端快照保存。
        </template>
      </el-alert>
      <el-form ref="adjustFormRef" :model="adjustForm" :rules="adjustRules" label-width="110px" size="small">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="调整后金额" prop="afterAmount">
              <el-input-number v-model="adjustForm.afterAmount" :min="0.01" :controls="false" placeholder="必须大于0" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="调整后日期" prop="afterDate">
              <el-date-picker v-model="adjustForm.afterDate" type="date" value-format="YYYY-MM-DD" placeholder="请选择调整后日期" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="调整原因" prop="adjustReason">
              <el-input v-model="adjustForm.adjustReason" type="textarea" :rows="3" maxlength="1000" show-word-limit placeholder="请说明调整原因" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-alert type="info" :closable="false" title="调整申请创建后进入待审批状态，审批通过后才可应用到应收计划；金额与日期均未变化时服务端会拒绝。" />
      </el-form>
      <template #footer>
        <BzButton @click="adjustDialogVisible = false">取消</BzButton>
        <BzButton variant="primary" :loading="adjustSubmitting" @click="submitAdjustment">提交申请</BzButton>
      </template>
    </el-dialog>

    <!-- ==================== 调整详情抽屉 ==================== -->
    <el-drawer v-model="adjustmentDetailVisible" title="计划调整详情" size="600px" append-to-body>
      <div v-loading="adjustmentDetailLoading" class="crm-drawer-body">
        <el-alert v-if="adjustmentDetailError" :title="adjustmentDetailError" type="error" show-icon :closable="false" class="mb8">
          <template #default>
            <el-button link type="primary" @click="loadAdjustmentDetail">点击重试</el-button>
          </template>
        </el-alert>
        <el-descriptions v-if="adjustmentDetail" :column="2" border size="small">
          <el-descriptions-item label="调整编号">{{ adjustmentDetail.adjustmentNo }}</el-descriptions-item>
          <el-descriptions-item label="调整状态">
            <el-tag size="small" :type="dictTagType(crm_adjustment_status, ADJUST_STATUS_FALLBACK, adjustmentDetail.adjustStatus)">
              {{ dictLabel(crm_adjustment_status, ADJUST_STATUS_FALLBACK, adjustmentDetail.adjustStatus) }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="应收计划">{{ textOrDash(adjustmentDetail.planNo) }}</el-descriptions-item>
          <el-descriptions-item label="客户">{{ textOrDash(adjustmentDetail.customerName) }}</el-descriptions-item>
          <el-descriptions-item label="合同" :span="2">{{ contractLabel(adjustmentDetail.contractNo, adjustmentDetail.contractName) }}</el-descriptions-item>
          <el-descriptions-item label="调整前金额">{{ formatAmount(adjustmentDetail.beforeAmount) }}</el-descriptions-item>
          <el-descriptions-item label="调整后金额">{{ formatAmount(adjustmentDetail.afterAmount) }}</el-descriptions-item>
          <el-descriptions-item label="调整前日期">{{ dateLabel(adjustmentDetail.beforeDate) }}</el-descriptions-item>
          <el-descriptions-item label="调整后日期">{{ dateLabel(adjustmentDetail.afterDate) }}</el-descriptions-item>
          <el-descriptions-item label="调整原因" :span="2">{{ textOrDash(adjustmentDetail.adjustReason) }}</el-descriptions-item>
          <el-descriptions-item label="审批人ID">{{ textOrDash(adjustmentDetail.approvedBy) }}</el-descriptions-item>
          <el-descriptions-item label="审批时间">{{ dateTimeLabel(adjustmentDetail.approvedAt) }}</el-descriptions-item>
          <el-descriptions-item label="应用人ID">{{ textOrDash(adjustmentDetail.appliedBy) }}</el-descriptions-item>
          <el-descriptions-item label="应用时间">{{ dateTimeLabel(adjustmentDetail.appliedAt) }}</el-descriptions-item>
          <el-descriptions-item label="创建时间">{{ dateTimeLabel(adjustmentDetail.createTime) }}</el-descriptions-item>
          <el-descriptions-item label="更新时间">{{ dateTimeLabel(adjustmentDetail.updateTime) }}</el-descriptions-item>
          <el-descriptions-item label="版本号">{{ adjustmentDetail.version }}</el-descriptions-item>
          <el-descriptions-item label="计划ID">{{ adjustmentDetail.receivablePlanId }}</el-descriptions-item>
        </el-descriptions>
        <el-empty v-else-if="!adjustmentDetailLoading && !adjustmentDetailError" description="暂无详情数据" />
      </div>
    </el-drawer>

    <!-- ==================== 调整审批对话框 ==================== -->
    <el-dialog v-model="approveDialogVisible" title="审批计划调整" width="500px" append-to-body :close-on-click-modal="false">
      <el-alert v-if="approveSubmitError" :title="approveSubmitError" type="error" show-icon :closable="false" class="mb8" />
      <el-descriptions v-if="approveTarget" :column="1" border size="small" class="mb8">
        <el-descriptions-item label="调整编号">{{ approveTarget.adjustmentNo }}</el-descriptions-item>
        <el-descriptions-item label="应收计划">{{ textOrDash(approveTarget.planNo) }}</el-descriptions-item>
        <el-descriptions-item label="调整前 → 调整后金额">
          {{ formatAmount(approveTarget.beforeAmount) }} → {{ formatAmount(approveTarget.afterAmount) }}
        </el-descriptions-item>
        <el-descriptions-item label="调整前 → 调整后日期">
          {{ dateLabel(approveTarget.beforeDate) }} → {{ dateLabel(approveTarget.afterDate) }}
        </el-descriptions-item>
        <el-descriptions-item label="调整原因">{{ textOrDash(approveTarget.adjustReason) }}</el-descriptions-item>
      </el-descriptions>
      <el-form label-width="90px" size="small">
        <el-form-item label="审批结论">
          <el-radio-group v-model="approveDecision">
            <el-radio value="approve">同意</el-radio>
            <el-radio value="reject">驳回</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <el-alert type="info" :closable="false" title="审批仅记录审批人与审批时间（后端无审批意见字段）；驳回后该调整单不可再应用。" />
      <template #footer>
        <BzButton @click="approveDialogVisible = false">取消</BzButton>
        <el-button :type="approveDecision === 'approve' ? 'primary' : 'danger'" :loading="approveSubmitting" @click="submitAdjustmentApprove">
          {{ approveDecision === 'approve' ? '确认同意' : '确认驳回' }}
        </el-button>
      </template>
    </el-dialog>

    <!-- ==================== 付款申报对话框 ==================== -->
    <el-dialog v-model="paymentDialogVisible" title="客户付款申报" width="720px" append-to-body :close-on-click-modal="false">
      <el-alert v-if="paymentSubmitError" :title="paymentSubmitError" type="error" show-icon :closable="false" class="mb8" />
      <el-form ref="paymentFormRef" :model="paymentForm" :rules="paymentRules" label-width="110px" size="small">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="客户" prop="customerId">
              <el-select
                v-if="customerOptions.length > 0"
                v-model="paymentForm.customerId"
                filterable
                clearable
                :loading="customerOptionsLoading"
                placeholder="请选择客户"
                style="width: 100%"
                @change="handlePaymentCustomerChange"
              >
                <el-option v-for="item in customerOptions" :key="item.id" :label="item.label" :value="item.id" />
              </el-select>
              <el-input v-else v-model="paymentForm.customerId" placeholder="客户接口不可用，请输入客户ID" clearable />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="合同" prop="contractId">
              <el-select
                v-if="contractOptions.length > 0"
                v-model="paymentForm.contractId"
                filterable
                clearable
                :loading="contractOptionsLoading"
                placeholder="请选择合同"
                style="width: 100%"
                @change="handlePaymentContractChange"
              >
                <el-option v-for="item in paymentContractOptions" :key="item.id" :label="item.label" :value="item.id" />
              </el-select>
              <el-input v-else v-model="paymentForm.contractId" placeholder="合同接口不可用，请输入合同ID" clearable />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="关联应收计划" prop="receivablePlanId">
              <el-select
                v-if="planOptions.length > 0"
                v-model="paymentForm.receivablePlanId"
                filterable
                clearable
                :loading="planOptionsLoading"
                placeholder="可选，选择应收计划"
                style="width: 100%"
                @change="handlePaymentPlanChange"
              >
                <el-option v-for="item in planOptions" :key="item.id" :label="planOptionLabel(item)" :value="item.id" />
              </el-select>
              <el-input v-else v-model="paymentForm.receivablePlanId" placeholder="暂无可选计划（可选）；如接口不可用可手动输入计划ID" clearable />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="付款日期" prop="paymentDate">
              <el-date-picker v-model="paymentForm.paymentDate" type="date" value-format="YYYY-MM-DD" placeholder="请选择付款日期" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="付款金额" prop="paymentAmount">
              <el-input-number v-model="paymentForm.paymentAmount" :min="0.01" :controls="false" placeholder="必须大于0" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="币种" prop="currencyCode">
              <el-input v-model="paymentForm.currencyCode" maxlength="12" placeholder="如 CNY" clearable />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="付款方式" prop="paymentMethod">
              <el-select v-model="paymentForm.paymentMethod" clearable placeholder="请选择付款方式" style="width: 100%">
                <el-option v-for="item in paymentMethodOptions" :key="item.value" :label="item.label" :value="item.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="付款方名称" prop="payerName">
              <el-input v-model="paymentForm.payerName" maxlength="200" placeholder="实际付款方名称" clearable />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="付款参考号" prop="paymentReference">
              <el-input v-model="paymentForm.paymentReference" maxlength="100" placeholder="银行流水号/回单号" clearable />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="备注" prop="remarks">
              <el-input v-model="paymentForm.remarks" type="textarea" :rows="2" maxlength="1000" show-word-limit placeholder="备注" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-alert type="info" :closable="false" title="付款申报创建后由服务端核定收款与核销状态，本页仅创建与查询。" />
      </el-form>
      <template #footer>
        <BzButton @click="paymentDialogVisible = false">取消</BzButton>
        <BzButton variant="primary" :loading="paymentSubmitting" @click="submitPayment">提交申报</BzButton>
      </template>
    </el-dialog>

    <!-- ==================== 催收跟进对话框 ==================== -->
    <el-dialog v-model="followupDialogVisible" title="新增催收跟进" width="740px" append-to-body :close-on-click-modal="false">
      <el-alert v-if="followupSubmitError" :title="followupSubmitError" type="error" show-icon :closable="false" class="mb8" />
      <el-form ref="followupFormRef" :model="followupForm" :rules="followupRules" label-width="110px" size="small">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="客户" prop="customerId">
              <el-select
                v-if="customerOptions.length > 0"
                v-model="followupForm.customerId"
                filterable
                clearable
                :loading="customerOptionsLoading"
                placeholder="请选择客户"
                style="width: 100%"
                @change="handleFollowupCustomerChange"
              >
                <el-option v-for="item in customerOptions" :key="item.id" :label="item.label" :value="item.id" />
              </el-select>
              <el-input v-else v-model="followupForm.customerId" placeholder="客户接口不可用，请输入客户ID" clearable />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="合同" prop="contractId">
              <el-select
                v-if="contractOptions.length > 0"
                v-model="followupForm.contractId"
                filterable
                clearable
                :loading="contractOptionsLoading"
                placeholder="请选择合同"
                style="width: 100%"
                @change="handleFollowupContractChange"
              >
                <el-option v-for="item in followupContractOptions" :key="item.id" :label="item.label" :value="item.id" />
              </el-select>
              <el-input v-else v-model="followupForm.contractId" placeholder="合同接口不可用，请输入合同ID" clearable />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="关联应收计划" prop="receivablePlanId">
              <el-select
                v-if="planOptions.length > 0"
                v-model="followupForm.receivablePlanId"
                filterable
                clearable
                :loading="planOptionsLoading"
                placeholder="可选，选择应收计划"
                style="width: 100%"
                @change="handleFollowupPlanChange"
              >
                <el-option v-for="item in planOptions" :key="item.id" :label="planOptionLabel(item)" :value="item.id" />
              </el-select>
              <el-input v-else v-model="followupForm.receivablePlanId" placeholder="暂无可选计划（可选）；如接口不可用可手动输入计划ID" clearable />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="跟进负责人" prop="ownerEmployeeId">
              <EmployeeSelect
                :model-value="followupForm.ownerEmployeeId || null"
                placeholder="搜索并选择跟进负责人"
                @update:model-value="handleFollowupOwnerChange"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="跟进方式" prop="followupType">
              <el-select v-model="followupForm.followupType" placeholder="请选择跟进方式" style="width: 100%">
                <el-option v-for="item in followupTypeOptions" :key="item.value" :label="item.label" :value="item.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="跟进时间" prop="followupAt">
              <el-date-picker v-model="followupForm.followupAt" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" placeholder="请选择跟进时间" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="下次跟进时间" prop="nextFollowupAt">
              <el-date-picker v-model="followupForm.nextFollowupAt" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" placeholder="可选，下次跟进时间" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="联系人" prop="contactPerson">
              <el-input v-model="followupForm.contactPerson" maxlength="100" placeholder="客户联系人" clearable />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="跟进结果" prop="followupResult">
              <el-input v-model="followupForm.followupResult" type="textarea" :rows="3" maxlength="2000" show-word-limit placeholder="记录本次催收沟通结果" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="备注" prop="remarks">
              <el-input v-model="followupForm.remarks" type="textarea" :rows="2" maxlength="1000" show-word-limit placeholder="备注" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-alert type="info" :closable="false" title="跟进状态、跟进编号由服务端生成；下次跟进时间不能早于本次跟进时间。" />
      </el-form>
      <template #footer>
        <BzButton @click="followupDialogVisible = false">取消</BzButton>
        <BzButton variant="primary" :loading="followupSubmitting" @click="submitFollowup">提交跟进</BzButton>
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
</style>
