<script setup lang="ts" name="CrmQuote">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
import { computed, nextTick, onMounted, reactive, ref, watch } from 'vue'
import {
  ElMessage,
  ElMessageBox,
  type FormInstance,
  type FormRules
} from 'element-plus'

import EmployeeSelect from '@/components/gad/common/selector/EmployeeSelect.vue'
import RemoteSelect from '@/components/gad/common/selector/RemoteSelect.vue'

import {
  confirmQuoteVersion,
  createQuote,
  createQuoteVersion,
  getQuote,
  getQuoteVersionConvertible,
  listQuoteCustomerContacts,
  listQuoteVersionContracts,
  listQuotes,
  quoteCustomerSelectorLoader,
  rejectQuoteVersion,
  resolveEmployeeNames,
  submitQuoteVersion,
  updateQuoteVersion
} from '@/api/crm/quote'
import { createContractFromQuoteVersion } from '@/api/crm/contract'
import {
  QUOTE_CURRENCY_OPTIONS,
  QUOTE_SEND_METHOD_OPTIONS,
  QUOTE_STATUS_OPTIONS,
  QUOTE_VERSION_STATUS_OPTIONS,
  quoteApprovalActionTagType,
  quoteApprovalStatusTagType,
  quoteCustomerFeedbackTagType,
  quoteDictLabel,
  quoteStatusTagType,
  quoteVersionStatusTagType,
  type QuoteApprovalVO,
  type QuoteConvertibleVO,
  type QuoteCreatePayload,
  type QuoteCustomerContactVO,
  type QuoteDetailVO,
  type QuoteItemInput,
  type QuoteItemVO,
  type QuoteOption,
  type QuoteQuery,
  type QuoteSourceContractVO,
  type QuoteVersionCreatePayload,
  type QuoteVersionUpdatePayload,
  type QuoteVersionVO,
  type QuoteVO
} from '@/types/crm/quote'
import {
  CONTRACT_TYPE_OPTIONS,
  contractDictLabel,
  contractStatusTagType,
  type ContractFromQuoteVersionPayload,
  type ContractQuoteItemInput
} from '@/types/crm/contract'
import { formatDateTime } from '@/utils/gad/common/display'
import { normalizeError } from '@/utils/gad/common/error-normalizer'
import { checkPermi } from '@/utils/permission'

/**
 * CRM-03 销售报价列表页（含版本明细抽屉与转合同入口）。
 *
 * 对应后端 CrmQuoteController（基路径 `/crm/quote`）：
 * - 列表/详情/可转额度/来源合同：crm:quote:list
 * - 创建报价 / 新建版本 / 修改草稿 / 提交 / 拒绝：crm:quote:submit
 * - 客户确认：crm:quote:confirm
 * - 转合同调用 CrmContractController（POST /crm/contract/from-quote-version），后端权限 crm:contract:add
 *
 * 说明：后端 CrmQuoteVO 无报价名称与负责人姓名字段（主表仅 quoteNo），
 * 负责人/审批人姓名通过 /hrm/employee/{id} 回填展示；金额均为服务端计算结果，本地仅做预估展示。
 */

const PERM = {
  list: 'crm:quote:list',
  submit: 'crm:quote:submit',
  confirm: 'crm:quote:confirm',
  contractAdd: 'crm:contract:add'
} as const

const {
  crm_quote_status: quoteStatusDict,
  crm_quote_version_status: versionStatusDict,
  crm_quote_customer_feedback: feedbackDict,
  crm_quote_approval_status: approvalStatusDict,
  crm_approval_action: approvalActionDict,
  crm_send_method: sendMethodDict,
  crm_contract_status: contractStatusDict
} = useDict(
  'crm_quote_status',
  'crm_quote_version_status',
  'crm_quote_customer_feedback',
  'crm_quote_approval_status',
  'crm_approval_action',
  'crm_send_method',
  'crm_contract_status'
)

function hasPerm(code: string): boolean {
  return checkPermi([code])
}

const perms = reactive({
  list: hasPerm(PERM.list),
  submit: hasPerm(PERM.submit),
  confirm: hasPerm(PERM.confirm),
  contractAdd: hasPerm(PERM.contractAdd)
})

function errorMessage(error: unknown): string {
  const normalized = normalizeError(error)
  return normalized.traceId ? `${normalized.message}（traceId: ${normalized.traceId}）` : normalized.message
}

function dictDerivedOptions(
  dictRef: { value?: Array<{ label?: string; value?: string }> } | undefined,
  fallback: QuoteOption[]
): QuoteOption[] {
  const dictItems = dictRef?.value || []
  const mapped: QuoteOption[] = []
  dictItems.forEach((item) => {
    if (!item || item.value === undefined || item.value === null) return
    const value = String(item.value)
    if (value === '') return
    mapped.push({ value, label: item.label ? String(item.label) : value })
  })
  return mapped.length > 0 ? mapped : fallback
}

const quoteStatusOptions = computed(() => dictDerivedOptions(quoteStatusDict, QUOTE_STATUS_OPTIONS))
const versionStatusOptions = computed(() => dictDerivedOptions(versionStatusDict, QUOTE_VERSION_STATUS_OPTIONS))
const sendMethodOptions = computed(() => dictDerivedOptions(sendMethodDict, QUOTE_SEND_METHOD_OPTIONS))

const contractTypeOptions = computed(() => dictDerivedOptions(undefined, CONTRACT_TYPE_OPTIONS))

function quoteStatusLabel(value?: string | null): string {
  return quoteDictLabel(quoteStatusDict.value, 'crm_quote_status', value)
}

function versionStatusLabel(value?: string | null): string {
  return quoteDictLabel(versionStatusDict.value, 'crm_quote_version_status', value)
}

function feedbackLabel(value?: string | null): string {
  return quoteDictLabel(feedbackDict.value, 'crm_quote_customer_feedback', value)
}

function approvalStatusLabel(value?: string | null): string {
  return quoteDictLabel(approvalStatusDict.value, 'crm_quote_approval_status', value)
}

function approvalActionLabel(value?: string | null): string {
  return quoteDictLabel(approvalActionDict.value, 'crm_approval_action', value)
}

function contractStatusLabel(value?: string | null): string {
  return contractDictLabel(contractStatusDict.value, 'crm_contract_status', value)
}

function sendMethodLabel(value?: string | null): string {
  return quoteDictLabel(sendMethodDict.value, 'crm_send_method', value)
}

function formatText(value?: string | number | null): string {
  if (value === null || value === undefined) return '—'
  const text = String(value).trim()
  return text === '' ? '—' : text
}

/** 金额保持后端返回的字符串原样展示，避免 Number() 精度丢失 */
function formatAmount(value?: string | number | null, currency?: string | null): string {
  if (value === null || value === undefined || value === '') return '—'
  const text = String(value)
  return currency ? `${text} ${currency}` : text
}

function toInputString(value?: string | number | null): string {
  if (value === null || value === undefined) return ''
  return String(value)
}

function trimOrNull(value?: string | null): string | null {
  if (value === null || value === undefined) return null
  const text = value.trim()
  return text === '' ? null : text
}

function normalizeIdValue(value: unknown): string | null {
  if (value === null || value === undefined) return null
  if (Array.isArray(value)) {
    return value.length > 0 ? String(value[0]) : null
  }
  const text = String(value).trim()
  return text === '' ? null : text
}

/* ==================== 列表 ==================== */

const query = reactive<QuoteQuery>({
  pageNum: 1,
  pageSize: 10,
  keyword: '',
  quoteNo: '',
  customerId: undefined,
  quoteStatus: undefined,
  versionStatus: undefined
})

const createTimeRange = ref<[string, string] | null>(null)
const tableRows = ref<QuoteVO[]>([])
const listLoading = ref(false)
const listError = ref('')
const listTotal = ref(0)
const ownerNameMap = ref<Record<string, string>>({})

async function refreshOwnerNames(ids: Array<string | null | undefined>): Promise<void> {
  const resolved = await resolveEmployeeNames(ids)
  if (Object.keys(resolved).length > 0) {
    ownerNameMap.value = { ...ownerNameMap.value, ...resolved }
  }
}

function ownerLabel(id?: string | null): string {
  if (!id) return '—'
  return ownerNameMap.value[id] || id
}

function buildQueryParams(): QuoteQuery {
  const range = createTimeRange.value
  return {
    ...query,
    keyword: trimOrNull(query.keyword) ?? undefined,
    quoteNo: trimOrNull(query.quoteNo) ?? undefined,
    customerId: query.customerId || undefined,
    quoteStatus: query.quoteStatus || undefined,
    versionStatus: query.versionStatus || undefined,
    createTimeFrom: range && range[0] ? `${range[0]} 00:00:00` : undefined,
    createTimeTo: range && range[1] ? `${range[1]} 23:59:59` : undefined
  }
}

async function loadList(): Promise<void> {
  if (!perms.list) {
    ElMessage.warning('当前用户没有报价查询权限')
    return
  }
  listLoading.value = true
  listError.value = ''
  try {
    const page = await listQuotes(buildQueryParams())
    tableRows.value = page.rows
    listTotal.value = page.total
    if (page.rows.length === 0 && page.total > 0 && query.pageNum > 1) {
      query.pageNum = 1
      await loadList()
      return
    }
    void refreshOwnerNames(page.rows.map((row) => row.ownerEmployeeId))
  } catch (error) {
    tableRows.value = []
    listTotal.value = 0
    listError.value = errorMessage(error)
    ElMessage.error(`报价列表加载失败：${listError.value}`)
  } finally {
    listLoading.value = false
  }
}

function handleQuery(): void {
  query.pageNum = 1
  void loadList()
}

function resetQuery(): void {
  query.pageNum = 1
  query.pageSize = 10
  query.keyword = ''
  query.quoteNo = ''
  query.customerId = undefined
  query.quoteStatus = undefined
  query.versionStatus = undefined
  createTimeRange.value = null
  void loadList()
}

function handlePageChange(page: number): void {
  query.pageNum = page
  void loadList()
}

function handleSizeChange(size: number): void {
  query.pageSize = size
  query.pageNum = 1
  void loadList()
}

function handleQueryCustomerChange(value: unknown): void {
  query.customerId = normalizeIdValue(value) ?? undefined
}

/* ==================== 详情抽屉 ==================== */

const detailVisible = ref(false)
const detailId = ref<string | null>(null)
const detail = ref<QuoteDetailVO | null>(null)
const detailLoading = ref(false)
const detailError = ref('')
const selectedVersionId = ref<string | null>(null)
const activeTab = ref<string>('versions')
const versionApprovalScope = ref<string>('selected')
const sourceContracts = ref<QuoteSourceContractVO[]>([])
const contractsLoading = ref(false)
const contractsError = ref('')

let detailSeq = 0
let contractsSeq = 0

const quoteInfo = computed<QuoteVO | null>(() => detail.value?.quote ?? null)
const versions = computed<QuoteVersionVO[]>(() => detail.value?.versions ?? [])

const detailDrawerTitle = computed(() =>
  quoteInfo.value?.quoteNo ? `报价详情 - ${quoteInfo.value.quoteNo}` : '报价详情'
)

const selectedVersion = computed<QuoteVersionVO | null>(() => {
  const data = detail.value
  if (!data) return null
  if (selectedVersionId.value) {
    const hit = data.versions.find((item: QuoteVersionVO) => item.id === selectedVersionId.value)
    if (hit) return hit
    if (data.selectedVersion?.id === selectedVersionId.value) return data.selectedVersion
    if (data.currentVersion?.id === selectedVersionId.value) return data.currentVersion
  }
  return data.selectedVersion || data.currentVersion || data.versions[0] || null
})

const selectedItems = computed<QuoteItemVO[]>(() => selectedVersion.value?.items ?? [])

function isCurrentVersion(version?: QuoteVersionVO | null): boolean {
  if (!version) return false
  const info = quoteInfo.value
  if (!info) return false
  if (info.currentVersionId) return info.currentVersionId === version.id
  if (detail.value?.currentVersion?.id) return detail.value.currentVersion.id === version.id
  return (info.currentVersionNo ?? null) === (version.versionNo ?? null)
}

const isCurrentSelected = computed(() => isCurrentVersion(selectedVersion.value))

const canEditSelected = computed(
  () => perms.submit && !!selectedVersion.value && selectedVersion.value.versionStatus === 'DRAFT' && isCurrentSelected.value
)
const canSubmitSelected = computed(
  () => perms.submit && !!selectedVersion.value && selectedVersion.value.versionStatus === 'DRAFT' && isCurrentSelected.value
)
const canConfirmSelected = computed(
  () =>
    perms.confirm &&
    !!selectedVersion.value &&
    selectedVersion.value.versionStatus === 'SUBMITTED' &&
    isCurrentSelected.value
)
const canRejectSelected = computed(
  () =>
    perms.submit &&
    !!selectedVersion.value &&
    selectedVersion.value.versionStatus === 'SUBMITTED' &&
    isCurrentSelected.value
)
const canConvertSelected = computed(
  () =>
    perms.contractAdd &&
    !!selectedVersion.value &&
    selectedVersion.value.versionStatus === 'CONFIRMED'
)

const approvals = computed<QuoteApprovalVO[]>(() => detail.value?.approvals ?? [])

const filteredApprovals = computed<QuoteApprovalVO[]>(() => {
  const list = approvals.value
  if (versionApprovalScope.value === 'all') return list
  const versionId = selectedVersion.value?.id
  if (!versionId) return list
  return list.filter((item: QuoteApprovalVO) => item.quoteVersionId === versionId)
})

function versionNoLabel(versionId?: string | null): string {
  if (!versionId) return '—'
  const hit = versions.value.find((item: QuoteVersionVO) => item.id === versionId)
  return hit && hit.versionNo !== null && hit.versionNo !== undefined ? `V${hit.versionNo}` : '—'
}

async function loadDetailById(quoteId: string, versionId?: string | null): Promise<void> {
  if (!perms.list) {
    ElMessage.warning('当前用户没有报价详情查看权限')
    return
  }
  const seq = ++detailSeq
  detailLoading.value = true
  detailError.value = ''
  try {
    const data = await getQuote(quoteId, versionId ?? null)
    if (seq !== detailSeq) return
    detail.value = data
    const requested = versionId
      ? data.versions.find((item) => item.id === versionId) || data.selectedVersion
      : null
    const target =
      requested || data.selectedVersion || data.currentVersion || data.versions[0] || null
    selectedVersionId.value = target ? target.id : null
    await refreshOwnerNames([
      data.quote?.ownerEmployeeId,
      ...data.approvals.map((item) => item.approverEmployeeId)
    ])
    if (activeTab.value === 'contracts' && selectedVersionId.value) {
      void loadContracts(selectedVersionId.value)
    }
  } catch (error) {
    if (seq !== detailSeq) return
    detailError.value = errorMessage(error)
  } finally {
    if (seq === detailSeq) detailLoading.value = false
  }
}

function retryLoadDetail(): void {
  if (!detailId.value) return
  void loadDetailById(detailId.value, selectedVersionId.value)
}

async function openDetail(row: QuoteVO): Promise<void> {
  if (!perms.list) {
    ElMessage.warning('当前用户没有报价详情查看权限')
    return
  }
  detailId.value = row.id
  detailVisible.value = true
  detail.value = null
  detailError.value = ''
  selectedVersionId.value = null
  activeTab.value = 'versions'
  versionApprovalScope.value = 'selected'
  sourceContracts.value = []
  contractsError.value = ''
  void refreshOwnerNames([row.ownerEmployeeId])
  await loadDetailById(row.id)
}

function handleDetailClosed(): void {
  detailVisible.value = false
  detailId.value = null
  detail.value = null
  detailError.value = ''
  detailLoading.value = false
  selectedVersionId.value = null
  activeTab.value = 'versions'
  versionApprovalScope.value = 'selected'
  sourceContracts.value = []
  contractsError.value = ''
}

async function loadContracts(versionId: string): Promise<void> {
  const seq = ++contractsSeq
  contractsLoading.value = true
  contractsError.value = ''
  try {
    const rows = await listQuoteVersionContracts(versionId)
    if (seq !== contractsSeq) return
    sourceContracts.value = rows
  } catch (error) {
    if (seq !== contractsSeq) return
    sourceContracts.value = []
    contractsError.value = errorMessage(error)
  } finally {
    if (seq === contractsSeq) contractsLoading.value = false
  }
}

function refreshContracts(): void {
  const version = selectedVersion.value
  if (!version) {
    sourceContracts.value = []
    return
  }
  void loadContracts(version.id)
}

watch(activeTab, (tab: string) => {
  if (tab === 'contracts') {
    refreshContracts()
  }
})

watch(selectedVersionId, (id: string | null) => {
  if (activeTab.value === 'contracts' && id) {
    void loadContracts(id)
  }
})

function handleVersionRowClick(row: QuoteVersionVO): void {
  selectedVersionId.value = row.id
}

function viewVersionItems(row: QuoteVersionVO): void {
  selectedVersionId.value = row.id
  activeTab.value = 'items'
}

function versionRowClassName({ row }: { row: QuoteVersionVO }): string {
  return row.id === selectedVersionId.value ? 'version-row-active' : ''
}

async function refreshAfterMutation(): Promise<void> {
  await loadList()
  if (detailVisible.value && detailId.value) {
    await loadDetailById(detailId.value)
  }
}

/* ==================== 版本动作（提交/确认/拒绝） ==================== */

type ActionCode = 'SUBMIT' | 'CONFIRM' | 'REJECT'

interface ActionMeta {
  title: string
  label: string
  placeholder: string
  required: boolean
  confirmText: string
  successText: string
  confirmMessage: string
}

const ACTION_META: Record<ActionCode, ActionMeta> = {
  SUBMIT: {
    title: '提交报价',
    label: '提交说明',
    placeholder: '选填，可填写提交审批说明',
    required: false,
    confirmText: '确认提交',
    successText: '报价版本已提交',
    confirmMessage: '提交后该报价版本将进入待确认/审批状态，草稿内容将锁定，是否继续？'
  },
  CONFIRM: {
    title: '客户确认',
    label: '确认备注',
    placeholder: '选填，可填写客户确认说明',
    required: false,
    confirmText: '确认',
    successText: '报价版本已确认',
    confirmMessage: '客户确认后该报价版本将标记为已确认，可用于转合同，是否继续？'
  },
  REJECT: {
    title: '拒绝报价',
    label: '拒绝原因',
    placeholder: '请输入拒绝原因',
    required: true,
    confirmText: '确认拒绝',
    successText: '报价版本已拒绝',
    confirmMessage: '拒绝后该报价版本将标记为已拒绝，报价主单将关闭，是否继续？'
  }
}

const actionDialogVisible = ref(false)
const actionCode = ref<ActionCode>('SUBMIT')
const actionText = ref('')
const actionSubmitting = ref(false)
const actionMeta = computed<ActionMeta>(() => ACTION_META[actionCode.value as ActionCode])

function openActionDialog(code: ActionCode): void {
  if (code === 'CONFIRM' && !perms.confirm) {
    ElMessage.warning('当前用户没有报价客户确认权限')
    return
  }
  if ((code === 'SUBMIT' || code === 'REJECT') && !perms.submit) {
    ElMessage.warning('当前用户没有报价提交/拒绝权限')
    return
  }
  actionCode.value = code
  actionText.value = ''
  actionDialogVisible.value = true
}

async function submitActionDialog(): Promise<void> {
  const code = actionCode.value as ActionCode
  if (code === 'CONFIRM' && !perms.confirm) {
    ElMessage.warning('当前用户没有报价客户确认权限')
    return
  }
  if ((code === 'SUBMIT' || code === 'REJECT') && !perms.submit) {
    ElMessage.warning('当前用户没有报价提交/拒绝权限')
    return
  }
  const version = selectedVersion.value
  if (!version) {
    ElMessage.warning('未选择报价版本')
    return
  }
  const meta = ACTION_META[code]
  const text = actionText.value.trim()
  if (meta.required && !text) {
    ElMessage.warning(`请输入${meta.label}`)
    return
  }
  if (text.length > 1000) {
    ElMessage.warning(`${meta.label}不能超过1000个字符`)
    return
  }
  try {
    await ElMessageBox.confirm(meta.confirmMessage, meta.title, {
      type: 'warning',
      confirmButtonText: meta.confirmText,
      cancelButtonText: '取消'
    })
  } catch {
    return
  }
  actionSubmitting.value = true
  try {
    if (code === 'SUBMIT') {
      await submitQuoteVersion(version.id, { approvalComment: text || null })
    } else if (code === 'CONFIRM') {
      await confirmQuoteVersion(version.id, { remark: text || null })
    } else {
      await rejectQuoteVersion(version.id, { reason: text })
    }
    ElMessage.success(meta.successText)
    actionDialogVisible.value = false
    await refreshAfterMutation()
  } catch (error) {
    ElMessage.error(`${meta.title}失败：${errorMessage(error)}`)
  } finally {
    actionSubmitting.value = false
  }
}

/* ==================== 新建/编辑版本对话框 ==================== */

type VersionDialogMode = 'createQuote' | 'newVersion' | 'editVersion'

interface QuoteItemFormRow {
  productId: string
  productCode: string
  productName: string
  specification: string
  unitCode: string
  quantity: string
  unitPrice: string
  discountRate: string
  taxRate: string
  remarks: string
}

interface VersionFormState {
  customerId: string | null
  contactId: string | null
  ownerEmployeeId: string | null
  remarks: string
  currencyCode: string
  exchangeRate: string
  taxIncluded: number
  validFrom: string
  validUntil: string
  shippingAddressSnapshot: string
  paymentTerms: string
  deliveryTerms: string
  deliveryDate: string
  warrantyTerms: string
  otherTerms: string
  revisionReason: string
  quoteFileId: string
  sendMethod: string
  sendRemark: string
  items: QuoteItemFormRow[]
}

const versionDialogVisible = ref(false)
const versionDialogMode = ref<VersionDialogMode>('createQuote')
const versionDialogQuoteId = ref<string | null>(null)
const versionDialogVersionId = ref<string | null>(null)
const versionSubmitting = ref(false)
const versionFormRef = ref<FormInstance>()

const versionForm = reactive<VersionFormState>({
  customerId: null,
  contactId: null,
  ownerEmployeeId: null,
  remarks: '',
  currencyCode: 'CNY',
  exchangeRate: '',
  taxIncluded: 0,
  validFrom: '',
  validUntil: '',
  shippingAddressSnapshot: '',
  paymentTerms: '',
  deliveryTerms: '',
  deliveryDate: '',
  warrantyTerms: '',
  otherTerms: '',
  revisionReason: '',
  quoteFileId: '',
  sendMethod: '',
  sendRemark: '',
  items: []
})

const versionFormRules: FormRules = {
  customerId: [{ required: true, message: '请选择报价客户', trigger: 'change' }],
  ownerEmployeeId: [{ required: true, message: '请选择报价负责人', trigger: 'change' }],
  currencyCode: [{ required: true, message: '请选择或输入币种', trigger: 'change' }]
}

const contactOptions = ref<QuoteCustomerContactVO[]>([])
const contactLoading = ref(false)
let contactSeq = 0

const versionDialogTitle = computed(() => {
  if (versionDialogMode.value === 'createQuote') return '新建报价'
  if (versionDialogMode.value === 'newVersion') {
    const quoteNo = quoteInfo.value?.quoteNo
    return quoteNo ? `新建版本 - ${quoteNo}` : '新建报价版本'
  }
  const no = selectedVersion.value?.versionNo
  return no !== null && no !== undefined ? `编辑草稿版本 - V${no}` : '编辑草稿版本'
})

function createEmptyItemRow(): QuoteItemFormRow {
  return {
    productId: '',
    productCode: '',
    productName: '',
    specification: '',
    unitCode: '',
    quantity: '',
    unitPrice: '',
    discountRate: '',
    taxRate: '',
    remarks: ''
  }
}

function addVersionItem(): void {
  versionForm.items.push(createEmptyItemRow())
}

function removeVersionItem(index: number): void {
  if (versionForm.items.length <= 1) return
  versionForm.items.splice(index, 1)
}

function resetVersionForm(): void {
  Object.assign(versionForm, {
    customerId: null,
    contactId: null,
    ownerEmployeeId: null,
    remarks: '',
    currencyCode: 'CNY',
    exchangeRate: '',
    taxIncluded: 0,
    validFrom: '',
    validUntil: '',
    shippingAddressSnapshot: '',
    paymentTerms: '',
    deliveryTerms: '',
    deliveryDate: '',
    warrantyTerms: '',
    otherTerms: '',
    revisionReason: '',
    quoteFileId: '',
    sendMethod: '',
    sendRemark: '',
    items: []
  } satisfies VersionFormState)
}

function fillVersionFormFrom(version: QuoteVersionVO, clearRevisionReason: boolean): void {
  Object.assign(versionForm, {
    customerId: null,
    contactId: null,
    ownerEmployeeId: null,
    remarks: '',
    currencyCode: version.currencyCode || 'CNY',
    exchangeRate: toInputString(version.exchangeRate),
    taxIncluded: version.taxIncluded === 1 ? 1 : 0,
    validFrom: version.validFrom || '',
    validUntil: version.validUntil || '',
    shippingAddressSnapshot: version.shippingAddressSnapshot || '',
    paymentTerms: version.paymentTerms || '',
    deliveryTerms: version.deliveryTerms || '',
    deliveryDate: version.deliveryDate || '',
    warrantyTerms: version.warrantyTerms || '',
    otherTerms: version.otherTerms || '',
    revisionReason: clearRevisionReason ? '' : version.revisionReason || '',
    quoteFileId: version.quoteFileId || '',
    sendMethod: version.sendMethod || '',
    sendRemark: version.sendRemark || '',
    items: (version.items || []).map((item) => ({
      productId: item.productId || '',
      productCode: item.productCode || '',
      productName: item.productName || '',
      specification: item.specification || '',
      unitCode: item.unitCode || '',
      quantity: toInputString(item.quantity),
      unitPrice: toInputString(item.unitPrice),
      discountRate: toInputString(item.discountRate),
      taxRate: toInputString(item.taxRate),
      remarks: item.remarks || ''
    }))
  } satisfies VersionFormState)
  if (versionForm.items.length === 0) {
    addVersionItem()
  }
}

async function loadContactOptions(customerId: string | null): Promise<void> {
  const seq = ++contactSeq
  contactOptions.value = []
  if (!customerId) return
  contactLoading.value = true
  try {
    const rows = await listQuoteCustomerContacts(customerId)
    if (seq === contactSeq) contactOptions.value = rows
  } catch (error) {
    if (seq === contactSeq) ElMessage.error(`客户联系人加载失败：${errorMessage(error)}`)
  } finally {
    if (seq === contactSeq) contactLoading.value = false
  }
}

watch(
  () => versionForm.customerId,
  (customerId: string | null) => {
    if (!versionDialogVisible.value || versionDialogMode.value !== 'createQuote') return
    versionForm.contactId = null
    void loadContactOptions(customerId)
  }
)

function handleVersionCustomerChange(value: unknown): void {
  versionForm.customerId = normalizeIdValue(value)
}

function handleVersionOwnerChange(value: unknown): void {
  versionForm.ownerEmployeeId = normalizeIdValue(value)
}

function openCreateQuoteDialog(): void {
  if (!perms.submit) {
    ElMessage.warning('当前用户没有报价提交权限')
    return
  }
  resetVersionForm()
  addVersionItem()
  contactOptions.value = []
  versionDialogMode.value = 'createQuote'
  versionDialogQuoteId.value = null
  versionDialogVersionId.value = null
  versionDialogVisible.value = true
  void nextTick(() => versionFormRef.value?.clearValidate())
}

const rowVersionLoadingId = ref<string | null>(null)

async function openNewVersionDialog(quoteId: string): Promise<void> {
  if (!perms.submit) {
    ElMessage.warning('当前用户没有报价提交权限')
    return
  }
  try {
    const data = await getQuote(quoteId)
    const source = data.currentVersion || data.selectedVersion || data.versions[0] || null
    if (!source) {
      ElMessage.warning('当前报价暂无版本信息，无法创建新版本')
      return
    }
    fillVersionFormFrom(source, true)
    versionDialogMode.value = 'newVersion'
    versionDialogQuoteId.value = quoteId
    versionDialogVersionId.value = null
    versionDialogVisible.value = true
    void nextTick(() => versionFormRef.value?.clearValidate())
  } catch (error) {
    ElMessage.error(`加载报价当前版本失败：${errorMessage(error)}`)
  }
}

async function handleRowCreateVersion(row: QuoteVO): Promise<void> {
  if (!perms.submit) {
    ElMessage.warning('当前用户没有报价提交权限')
    return
  }
  if (rowVersionLoadingId.value) return
  rowVersionLoadingId.value = row.id
  try {
    await openNewVersionDialog(row.id)
  } finally {
    rowVersionLoadingId.value = null
  }
}

async function handleCreateVersionFromDetail(): Promise<void> {
  if (!perms.submit) {
    ElMessage.warning('当前用户没有报价提交权限')
    return
  }
  const id = quoteInfo.value?.id
  if (!id || rowVersionLoadingId.value) return
  rowVersionLoadingId.value = id
  try {
    await openNewVersionDialog(id)
  } finally {
    rowVersionLoadingId.value = null
  }
}

function openEditVersionDialog(): void {
  const version = selectedVersion.value
  if (!version) return
  if (!perms.submit) {
    ElMessage.warning('当前用户没有报价提交权限')
    return
  }
  if (version.versionStatus !== 'DRAFT') {
    ElMessage.warning('仅草稿版本可以编辑')
    return
  }
  if (!isCurrentVersion(version)) {
    ElMessage.warning('仅当前版本可以编辑，历史版本不可修改')
    return
  }
  fillVersionFormFrom(version, false)
  versionDialogMode.value = 'editVersion'
  versionDialogQuoteId.value = quoteInfo.value?.id ?? null
  versionDialogVersionId.value = version.id
  versionDialogVisible.value = true
  void nextTick(() => versionFormRef.value?.clearValidate())
}

/* -------------------- 本地金额预估（与后端 CrmQuoteCalculator 公式一致，仅供预览） -------------------- */

const DECIMAL_RE = /^\d+(\.\d+)?$/

function toPreviewNumber(value: string): number {
  const num = Number(value.trim())
  return Number.isFinite(num) ? num : 0
}

interface PreviewLine {
  gross: number
  discountAmount: number
  untaxed: number
  tax: number
  total: number
}

function previewLine(row: QuoteItemFormRow): PreviewLine {
  const quantity = toPreviewNumber(row.quantity)
  const unitPrice = toPreviewNumber(row.unitPrice)
  const discountRate = row.discountRate.trim() === '' ? 1 : toPreviewNumber(row.discountRate)
  const taxRate = row.taxRate.trim() === '' ? 0 : toPreviewNumber(row.taxRate)
  const gross = quantity * unitPrice
  const discounted = gross * discountRate
  const discountAmount = gross - discounted
  let untaxed: number
  let tax: number
  let total: number
  if (versionForm.taxIncluded === 1) {
    total = discounted
    if (taxRate === 0) {
      untaxed = total
      tax = 0
    } else {
      untaxed = total / (1 + taxRate)
      tax = total - untaxed
    }
  } else {
    untaxed = discounted
    tax = untaxed * taxRate
    total = untaxed + tax
  }
  return { gross, discountAmount, untaxed, tax, total }
}

function formatPreviewNumber(value: number): string {
  return Number.isFinite(value) ? value.toFixed(2) : '0.00'
}

const previewTotals = computed(() => {
  const totals = { subtotal: 0, discount: 0, untaxed: 0, tax: 0, total: 0 }
  versionForm.items.forEach((row: QuoteItemFormRow) => {
    const line = previewLine(row)
    totals.subtotal += line.gross
    totals.discount += line.discountAmount
    totals.untaxed += line.untaxed
    totals.tax += line.tax
    totals.total += line.total
  })
  return totals
})

/* -------------------- 校验 -------------------- */

function validateVersionTerms(): string | null {
  if (versionDialogMode.value === 'createQuote') {
    if (!versionForm.customerId) return '请选择报价客户'
    if (!versionForm.ownerEmployeeId) return '请选择报价负责人'
  }
  const currency = versionForm.currencyCode.trim()
  if (!currency) return '请选择或输入币种'
  if (currency.length > 12) return '币种不能超过12个字符'
  if (versionForm.exchangeRate.trim() !== '') {
    const text = versionForm.exchangeRate.trim()
    if (!DECIMAL_RE.test(text) || toPreviewNumber(text) < 0) return '汇率必须为不小于0的数字'
  }
  if (versionForm.validFrom && versionForm.validUntil && versionForm.validUntil < versionForm.validFrom) {
    return '有效期截止日期不能早于有效期起始日期'
  }
  if (versionForm.shippingAddressSnapshot.trim().length > 500) return '收货地址不能超过500个字符'
  if (versionForm.paymentTerms.trim().length > 1000) return '付款条件不能超过1000个字符'
  if (versionForm.deliveryTerms.trim().length > 1000) return '交货条件不能超过1000个字符'
  if (versionForm.warrantyTerms.trim().length > 1000) return '质保条款不能超过1000个字符'
  if (versionForm.revisionReason.trim().length > 500) return '修改原因不能超过500个字符'
  if (versionForm.sendRemark.trim().length > 500) return '发送说明不能超过500个字符'
  if (versionForm.remarks.trim().length > 1000) return '报价备注不能超过1000个字符'
  return null
}

function validateVersionItems(): string | null {
  if (versionForm.items.length === 0) return '请至少添加一条报价明细'
  for (let index = 0; index < versionForm.items.length; index += 1) {
    const row = versionForm.items[index]
    const prefix = `第 ${index + 1} 行明细：`
    if (!row.productCode.trim()) return `${prefix}产品编码不能为空`
    if (row.productCode.trim().length > 64) return `${prefix}产品编码不能超过64个字符`
    if (!row.productName.trim()) return `${prefix}产品名称不能为空`
    if (row.productName.trim().length > 200) return `${prefix}产品名称不能超过200个字符`
    if (row.specification.trim().length > 500) return `${prefix}规格型号不能超过500个字符`
    if (!row.unitCode.trim()) return `${prefix}计量单位不能为空`
    if (row.unitCode.trim().length > 32) return `${prefix}计量单位不能超过32个字符`
    const quantity = row.quantity.trim()
    if (!DECIMAL_RE.test(quantity) || toPreviewNumber(quantity) <= 0) {
      return `${prefix}报价数量必须为大于0的数字`
    }
    const unitPrice = row.unitPrice.trim()
    if (!DECIMAL_RE.test(unitPrice)) return `${prefix}报价单价必须为不小于0的数字`
    const discountRate = row.discountRate.trim()
    if (discountRate !== '') {
      if (!DECIMAL_RE.test(discountRate) || toPreviewNumber(discountRate) > 1) {
        return `${prefix}折扣系数必须在0到1之间`
      }
    }
    const taxRate = row.taxRate.trim()
    if (taxRate !== '') {
      if (!DECIMAL_RE.test(taxRate) || toPreviewNumber(taxRate) > 1) {
        return `${prefix}税率必须在0到1之间`
      }
    }
    if (row.remarks.trim().length > 500) return `${prefix}明细备注不能超过500个字符`
  }
  return null
}

/* -------------------- 组装请求体 -------------------- */

function buildQuoteItemInputs(): QuoteItemInput[] {
  return versionForm.items.map((row: QuoteItemFormRow, index: number) => ({
    lineNo: index + 1,
    sortOrder: index + 1,
    productId: row.productId || null,
    productCode: row.productCode.trim(),
    productName: row.productName.trim(),
    specification: trimOrNull(row.specification),
    unitCode: row.unitCode.trim(),
    quantity: row.quantity.trim(),
    unitPrice: row.unitPrice.trim(),
    discountRate: trimOrNull(row.discountRate),
    taxRate: trimOrNull(row.taxRate),
    remarks: trimOrNull(row.remarks)
  }))
}

function buildVersionFieldsPayload() {
  return {
    currencyCode: versionForm.currencyCode.trim(),
    exchangeRate: trimOrNull(versionForm.exchangeRate),
    taxIncluded: versionForm.taxIncluded === 1 ? 1 : 0,
    validFrom: trimOrNull(versionForm.validFrom),
    validUntil: trimOrNull(versionForm.validUntil),
    shippingAddressSnapshot: trimOrNull(versionForm.shippingAddressSnapshot),
    paymentTerms: trimOrNull(versionForm.paymentTerms),
    deliveryTerms: trimOrNull(versionForm.deliveryTerms),
    deliveryDate: trimOrNull(versionForm.deliveryDate),
    warrantyTerms: trimOrNull(versionForm.warrantyTerms),
    otherTerms: trimOrNull(versionForm.otherTerms),
    revisionReason: trimOrNull(versionForm.revisionReason),
    quoteFileId: versionForm.quoteFileId || null,
    sendMethod: versionForm.sendMethod || null,
    sendRemark: trimOrNull(versionForm.sendRemark)
  }
}

async function submitVersionDialog(): Promise<void> {
  if (!perms.submit) {
    ElMessage.warning('当前用户没有报价提交权限')
    return
  }
  if (versionSubmitting.value) return
  const formEl = versionFormRef.value
  if (formEl) {
    const basicValid = await formEl.validate().catch(() => false)
    if (!basicValid) return
  }
  const termError = validateVersionTerms()
  if (termError) {
    ElMessage.warning(termError)
    return
  }
  const itemsError = validateVersionItems()
  if (itemsError) {
    ElMessage.warning(itemsError)
    return
  }
  versionSubmitting.value = true
  try {
    const fields = buildVersionFieldsPayload()
    const items = buildQuoteItemInputs()
    if (versionDialogMode.value === 'createQuote') {
      const payload: QuoteCreatePayload = {
        ...fields,
        customerId: versionForm.customerId ?? '',
        contactId: versionForm.contactId || null,
        ownerEmployeeId: versionForm.ownerEmployeeId ?? '',
        remarks: trimOrNull(versionForm.remarks),
        items
      }
      const saved = await createQuote(payload)
      ElMessage.success('报价创建成功')
      versionDialogVisible.value = false
      await loadList()
      const newId = saved.quote?.id
      if (newId) {
        await openDetail({ id: newId, quoteNo: saved.quote?.quoteNo })
      }
    } else if (versionDialogMode.value === 'newVersion') {
      const quoteId = versionDialogQuoteId.value
      if (!quoteId) {
        ElMessage.warning('缺少报价单ID，无法创建新版本')
        return
      }
      const payload: QuoteVersionCreatePayload = { ...fields, items }
      await createQuoteVersion(quoteId, payload)
      ElMessage.success('新版本创建成功')
      versionDialogVisible.value = false
      await refreshAfterMutation()
    } else {
      const versionId = versionDialogVersionId.value
      const version = selectedVersion.value
      if (!versionId || !version || version.version === null || version.version === undefined) {
        ElMessage.warning('缺少版本乐观锁信息，请刷新后重试')
        return
      }
      const payload: QuoteVersionUpdatePayload = { ...fields, items, version: version.version }
      await updateQuoteVersion(versionId, payload)
      ElMessage.success('草稿版本已保存')
      versionDialogVisible.value = false
      await refreshAfterMutation()
    }
  } catch (error) {
    ElMessage.error(`保存失败：${errorMessage(error)}`)
  } finally {
    versionSubmitting.value = false
  }
}

/* ==================== 转为合同对话框 ==================== */

interface ConvertItemRow {
  selected: boolean
  sourceQuoteItemId: string
  lineNo: number
  productCode: string
  productName: string
  specification: string
  unitCode: string
  quoteQuantity: string
  quoteUnitPrice: string
  quoteTotalAmount: string
  quantity: string
  deliveryDate: string
  remarks: string
}

interface ConvertFormState {
  contractName: string
  contractType: string
  ownerEmployeeId: string | null
  sellerNameSnapshot: string
  signedDate: string
  effectiveDate: string
  expiryDate: string
  deliveryDate: string
  remarks: string
}

const convertDialogVisible = ref(false)
const convertSubmitting = ref(false)
const convertFormRef = ref<FormInstance>()
const convertForm = reactive<ConvertFormState>({
  contractName: '',
  contractType: 'SALES',
  ownerEmployeeId: null,
  sellerNameSnapshot: '',
  signedDate: '',
  effectiveDate: '',
  expiryDate: '',
  deliveryDate: '',
  remarks: ''
})
const convertFormRules: FormRules = {
  contractName: [{ required: true, message: '请输入合同名称', trigger: 'blur' }],
  ownerEmployeeId: [{ required: true, message: '请选择合同负责人', trigger: 'change' }]
}
const convertItems = ref<ConvertItemRow[]>([])
const convertible = ref<QuoteConvertibleVO | null>(null)
const convertibleLoading = ref(false)
const convertibleError = ref('')
const convertContracts = ref<QuoteSourceContractVO[]>([])
const convertContractsError = ref('')

function openConvertDialog(): void {
  if (!perms.contractAdd) {
    ElMessage.warning('当前用户没有合同新增权限，无法转为合同')
    return
  }
  const version = selectedVersion.value
  const info = quoteInfo.value
  if (!version || !info) return
  if (version.versionStatus !== 'CONFIRMED') {
    ElMessage.warning('仅客户已确认的报价版本可以转为合同')
    return
  }
  Object.assign(convertForm, {
    contractName: `${info.customerName || '客户'}合同（${info.quoteNo || ''} V${version.versionNo ?? 1}）`.trim(),
    contractType: 'SALES',
    ownerEmployeeId: info.ownerEmployeeId ?? null,
    sellerNameSnapshot: '',
    signedDate: '',
    effectiveDate: '',
    expiryDate: '',
    deliveryDate: version.deliveryDate || '',
    remarks: ''
  } satisfies ConvertFormState)
  convertItems.value = (version.items || []).map((item: QuoteItemVO, index: number) => ({
    selected: !!item.id,
    sourceQuoteItemId: item.id || '',
    lineNo: item.lineNo ?? index + 1,
    productCode: item.productCode || '',
    productName: item.productName || '',
    specification: item.specification || '',
    unitCode: item.unitCode || '',
    quoteQuantity: toInputString(item.quantity),
    quoteUnitPrice: toInputString(item.unitPrice),
    quoteTotalAmount: toInputString(item.totalAmount),
    quantity: toInputString(item.quantity),
    deliveryDate: version.deliveryDate || '',
    remarks: ''
  }))
  convertible.value = null
  convertibleError.value = ''
  convertContracts.value = []
  convertContractsError.value = ''
  convertDialogVisible.value = true
  void loadConvertible(version.id)
  void loadConvertContracts(version.id)
}

async function loadConvertible(versionId: string): Promise<void> {
  convertibleLoading.value = true
  convertibleError.value = ''
  try {
    convertible.value = await getQuoteVersionConvertible(versionId)
  } catch (error) {
    convertible.value = null
    convertibleError.value = errorMessage(error)
  } finally {
    convertibleLoading.value = false
  }
}

function retryLoadConvertible(): void {
  const version = selectedVersion.value
  if (!version) return
  void loadConvertible(version.id)
}

async function loadConvertContracts(versionId: string): Promise<void> {
  convertContractsError.value = ''
  try {
    convertContracts.value = await listQuoteVersionContracts(versionId)
  } catch (error) {
    convertContracts.value = []
    convertContractsError.value = errorMessage(error)
  }
}

function handleConvertOwnerChange(value: unknown): void {
  convertForm.ownerEmployeeId = normalizeIdValue(value)
}

function selectAllConvertItems(selected: boolean): void {
  convertItems.value.forEach((row: ConvertItemRow) => {
    if (row.sourceQuoteItemId) {
      row.selected = selected
    }
  })
}

function validateConvertItems(): string | null {
  const selectable = convertItems.value.filter((row: ConvertItemRow) => row.sourceQuoteItemId !== '')
  if (selectable.length === 0) return null
  const selected = selectable.filter((row: ConvertItemRow) => row.selected)
  if (selected.length === 0) return '请至少选择一条报价明细带入合同'
  for (const row of selected) {
    const quantity = row.quantity.trim()
    if (!DECIMAL_RE.test(quantity) || toPreviewNumber(quantity) <= 0) {
      return `明细「${row.productName || row.lineNo}」本次合同数量必须为大于0的数字`
    }
  }
  return null
}

async function submitConvert(): Promise<void> {
  if (!perms.contractAdd) {
    ElMessage.warning('当前用户没有合同新增权限，无法转为合同')
    return
  }
  if (convertSubmitting.value) return
  const version = selectedVersion.value
  const info = quoteInfo.value
  const formEl = convertFormRef.value
  if (!version || !info || !formEl) return
  const valid = await formEl.validate().catch(() => false)
  if (!valid) return
  const itemsError = validateConvertItems()
  if (itemsError) {
    ElMessage.warning(itemsError)
    return
  }
  const selectable = convertItems.value.filter((row: ConvertItemRow) => row.sourceQuoteItemId !== '')
  const selected = selectable.filter((row: ConvertItemRow) => row.selected)
  const payload: ContractFromQuoteVersionPayload = {
    sourceQuoteVersionId: version.id,
    contractName: convertForm.contractName.trim(),
    contractType: convertForm.contractType || 'SALES',
    ownerEmployeeId: convertForm.ownerEmployeeId ?? '',
    deptId: info.deptId ?? null,
    sellerNameSnapshot: trimOrNull(convertForm.sellerNameSnapshot),
    signedDate: trimOrNull(convertForm.signedDate),
    effectiveDate: trimOrNull(convertForm.effectiveDate),
    expiryDate: trimOrNull(convertForm.expiryDate),
    deliveryDate: trimOrNull(convertForm.deliveryDate),
    remarks: trimOrNull(convertForm.remarks)
  }
  if (selectable.length > 0) {
    payload.items = selected.map(
      (row: ConvertItemRow): ContractQuoteItemInput => ({
        sourceQuoteItemId: row.sourceQuoteItemId,
        quantity: row.quantity.trim(),
        deliveryDate: trimOrNull(row.deliveryDate),
        remarks: trimOrNull(row.remarks)
      })
    )
  }
  try {
    await ElMessageBox.confirm(
      '确认按当前选择将该报价版本转为合同？合同创建后为草稿状态，可在合同页面继续提交与审批。',
      '转为合同',
      { type: 'warning', confirmButtonText: '确定转换', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  convertSubmitting.value = true
  try {
    const saved = await createContractFromQuoteVersion(payload)
    ElMessage.success(`合同创建成功${saved.contractNo ? `：${saved.contractNo}` : ''}`)
    convertDialogVisible.value = false
    await refreshAfterMutation()
    if (selectedVersion.value) {
      void loadConvertContracts(selectedVersion.value.id)
    }
  } catch (error) {
    ElMessage.error(`转为合同失败：${errorMessage(error)}`)
  } finally {
    convertSubmitting.value = false
  }
}

onMounted(() => {
  void loadList()
})
</script>

<template>
  <div class="app-container crm-quote-page">
    <el-card shadow="never" class="filter-card">
      <el-form :model="query" label-width="76px" class="filter-form" @submit.prevent>
        <el-row :gutter="12">
          <el-col :xs="24" :sm="12" :md="6" :lg="6">
            <el-form-item label="关键字">
              <el-input
                v-model="query.keyword"
                placeholder="报价编号/客户等"
                clearable
                @keyup.enter="handleQuery"
              />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12" :md="6" :lg="6">
            <el-form-item label="报价单号">
              <el-input
                v-model="query.quoteNo"
                placeholder="请输入报价单号"
                clearable
                @keyup.enter="handleQuery"
              />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12" :md="6" :lg="6">
            <el-form-item label="客户">
              <RemoteSelect
                :model-value="query.customerId ?? null"
                :loader="quoteCustomerSelectorLoader"
                placeholder="搜索客户名称/编码"
                @update:model-value="handleQueryCustomerChange"
              />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12" :md="6" :lg="6">
            <el-form-item label="报价状态">
              <el-select
                v-model="query.quoteStatus"
                placeholder="全部"
                clearable
                style="width: 100%"
              >
                <el-option
                  v-for="opt in quoteStatusOptions"
                  :key="opt.value"
                  :label="opt.label"
                  :value="opt.value"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12" :md="6" :lg="6">
            <el-form-item label="版本状态">
              <el-select
                v-model="query.versionStatus"
                placeholder="全部"
                clearable
                style="width: 100%"
              >
                <el-option
                  v-for="opt in versionStatusOptions"
                  :key="opt.value"
                  :label="opt.label"
                  :value="opt.value"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12" :md="8" :lg="8">
            <el-form-item label="创建时间">
              <el-date-picker
                v-model="createTimeRange"
                type="daterange"
                value-format="YYYY-MM-DD"
                range-separator="至"
                start-placeholder="开始日期"
                end-placeholder="结束日期"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12" :md="10" :lg="10">
            <el-form-item class="filter-actions">
              <el-button type="primary" icon="Search" :loading="listLoading" @click="handleQuery">
                搜索
              </el-button>
              <el-button icon="Refresh" @click="resetQuery">重置</el-button>
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
    </el-card>

    <el-card shadow="never">
      <div class="table-toolbar">
        <div class="table-toolbar__title">报价单列表</div>
        <div class="table-toolbar__actions">
          <el-button v-if="perms.submit" type="primary" plain icon="Plus" @click="openCreateQuoteDialog">
            新建报价
          </el-button>
        </div>
      </div>

      <el-alert
        v-if="listError"
        :title="`报价列表加载失败：${listError}`"
        type="error"
        show-icon
        :closable="false"
        class="list-error"
      >
        <template #default>
          <el-button link type="primary" @click="loadList">重试</el-button>
        </template>
      </el-alert>

      <el-table
        v-loading="listLoading"
        :data="tableRows"
        border
        size="small"
        row-key="id"
        :empty-text="listLoading ? '加载中...' : '暂无报价数据'"
      >
        <el-table-column prop="quoteNo" label="报价单号" min-width="150" show-overflow-tooltip />
        <el-table-column label="客户" min-width="160" show-overflow-tooltip>
          <template #default="{ row }">{{ formatText(row.customerName) }}</template>
        </el-table-column>
        <el-table-column label="报价状态" width="96" align="center">
          <template #default="{ row }">
            <el-tag :type="quoteStatusTagType(row.quoteStatus)" size="small">
              {{ quoteStatusLabel(row.quoteStatus) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="当前版本 / 状态" width="150" align="center">
          <template #default="{ row }">
            <span class="version-text">V{{ row.currentVersionNo ?? '-' }}</span>
            <el-tag
              v-if="row.currentVersionStatus"
              :type="quoteVersionStatusTagType(row.currentVersionStatus)"
              size="small"
              class="ml4"
            >
              {{ versionStatusLabel(row.currentVersionStatus) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="当前金额" min-width="140" align="right">
          <template #default="{ row }">
            {{ formatAmount(row.currentTotalAmount, row.currentCurrencyCode) }}
          </template>
        </el-table-column>
        <el-table-column label="客户反馈" width="104" align="center">
          <template #default="{ row }">
            <el-tag
              v-if="row.currentCustomerFeedback"
              :type="quoteCustomerFeedbackTagType(row.currentCustomerFeedback)"
              size="small"
            >
              {{ feedbackLabel(row.currentCustomerFeedback) }}
            </el-tag>
            <span v-else>—</span>
          </template>
        </el-table-column>
        <el-table-column label="负责人" width="110" show-overflow-tooltip>
          <template #default="{ row }">{{ ownerLabel(row.ownerEmployeeId) }}</template>
        </el-table-column>
        <el-table-column label="创建时间" width="156">
          <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="150" fixed="right" align="center">
          <template #default="{ row }">
            <div class="row-actions">
              <el-button v-if="perms.list" link type="primary" size="small" @click="openDetail(row)">详情</el-button>
              <el-button
                v-if="perms.submit"
                link
                type="primary"
                size="small"
                :loading="rowVersionLoadingId === row.id"
                :disabled="rowVersionLoadingId !== null && rowVersionLoadingId !== row.id"
                @click="handleRowCreateVersion(row)"
              >
                新建版本
              </el-button>
            </div>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination-wrap">
        <el-pagination
          v-model:current-page="query.pageNum"
          v-model:page-size="query.pageSize"
          :total="listTotal"
          :page-sizes="[10, 20, 50, 100]"
          layout="total, sizes, prev, pager, next, jumper"
          background
          small
          @current-change="handlePageChange"
          @size-change="handleSizeChange"
        />
      </div>
    </el-card>

    <!-- 报价详情抽屉 -->
    <el-drawer
      v-model="detailVisible"
      :title="detailDrawerTitle"
      size="1080px"
      destroy-on-close
      :close-on-click-modal="false"
      append-to-body
      @closed="handleDetailClosed"
    >
      <div v-loading="detailLoading" class="detail-body">
        <el-alert
          v-if="detailError"
          :title="`报价详情加载失败：${detailError}`"
          type="error"
          show-icon
          :closable="false"
          class="detail-error"
        >
          <template #default>
            <el-button link type="primary" @click="retryLoadDetail">重试</el-button>
          </template>
        </el-alert>

        <template v-if="detail && quoteInfo">
          <div class="detail-header">
            <div class="detail-header__main">
              <span class="detail-no">{{ formatText(quoteInfo.quoteNo) }}</span>
              <el-tag :type="quoteStatusTagType(quoteInfo.quoteStatus)" size="small">
                {{ quoteStatusLabel(quoteInfo.quoteStatus) }}
              </el-tag>
              <el-tag
                v-if="quoteInfo.currentVersionStatus"
                :type="quoteVersionStatusTagType(quoteInfo.currentVersionStatus)"
                size="small"
              >
                当前版本：{{ versionStatusLabel(quoteInfo.currentVersionStatus) }}
              </el-tag>
              <span class="detail-customer">{{ formatText(quoteInfo.customerName) }}</span>
            </div>
            <div class="detail-header__actions">
              <el-button
                v-if="perms.submit"
                size="small"
                plain
                :loading="rowVersionLoadingId === quoteInfo.id"
                @click="handleCreateVersionFromDetail"
              >
                新建版本
              </el-button>
              <el-button v-if="canEditSelected" size="small" type="primary" plain @click="openEditVersionDialog">
                编辑草稿
              </el-button>
              <el-button v-if="canSubmitSelected" size="small" type="primary" @click="openActionDialog('SUBMIT')">
                提交报价
              </el-button>
              <el-button v-if="canConfirmSelected" size="small" type="success" @click="openActionDialog('CONFIRM')">
                客户确认
              </el-button>
              <el-button v-if="canRejectSelected" size="small" type="danger" plain @click="openActionDialog('REJECT')">
                拒绝报价
              </el-button>
              <el-button v-if="canConvertSelected" size="small" type="primary" @click="openConvertDialog">
                转为合同
              </el-button>
            </div>
          </div>

          <el-alert
            v-if="!isCurrentSelected && selectedVersion"
            type="info"
            :closable="false"
            show-icon
            class="detail-tip"
            :title="`当前查看的是历史版本 V${selectedVersion.versionNo ?? '-'}（仅当前版本可编辑/提交/确认/拒绝）；历史版本仅供查阅。`"
          />

          <el-descriptions :column="3" border size="small" class="detail-desc">
            <el-descriptions-item label="客户">{{ formatText(quoteInfo.customerName) }}</el-descriptions-item>
            <el-descriptions-item label="负责人">{{ ownerLabel(quoteInfo.ownerEmployeeId) }}</el-descriptions-item>
            <el-descriptions-item label="当前版本">
              V{{ quoteInfo.currentVersionNo ?? '-' }}
              <span v-if="quoteInfo.currentVersionCode">（{{ quoteInfo.currentVersionCode }}）</span>
            </el-descriptions-item>
            <el-descriptions-item label="当前版本状态">
              <el-tag
                v-if="quoteInfo.currentVersionStatus"
                :type="quoteVersionStatusTagType(quoteInfo.currentVersionStatus)"
                size="small"
              >
                {{ versionStatusLabel(quoteInfo.currentVersionStatus) }}
              </el-tag>
              <span v-else>—</span>
            </el-descriptions-item>
            <el-descriptions-item label="当前金额">
              {{ formatAmount(quoteInfo.currentTotalAmount, quoteInfo.currentCurrencyCode) }}
            </el-descriptions-item>
            <el-descriptions-item label="有效期至">
              {{ formatText(quoteInfo.currentValidUntil) }}
            </el-descriptions-item>
            <el-descriptions-item label="客户反馈">
              <el-tag
                v-if="quoteInfo.currentCustomerFeedback"
                :type="quoteCustomerFeedbackTagType(quoteInfo.currentCustomerFeedback)"
                size="small"
              >
                {{ feedbackLabel(quoteInfo.currentCustomerFeedback) }}
              </el-tag>
              <span v-else>—</span>
            </el-descriptions-item>
            <el-descriptions-item label="转合同时间">
              {{ formatDateTime(quoteInfo.convertContractTime) }}
            </el-descriptions-item>
            <el-descriptions-item label="创建时间">
              {{ formatDateTime(quoteInfo.createTime) }}
            </el-descriptions-item>
            <el-descriptions-item label="报价备注" :span="3">
              {{ formatText(quoteInfo.remarks) }}
            </el-descriptions-item>
          </el-descriptions>

          <el-tabs v-model="activeTab" class="detail-tabs">
            <el-tab-pane label="版本列表" name="versions">
              <el-table
                :data="versions"
                border
                size="small"
                row-key="id"
                :row-class-name="versionRowClassName"
                empty-text="暂无版本"
                @row-click="handleVersionRowClick"
              >
                <el-table-column label="版本" width="120">
                  <template #default="{ row }">
                    <span class="version-text">V{{ row.versionNo ?? '-' }}</span>
                    <el-tag v-if="isCurrentVersion(row)" type="success" size="small" class="ml4">当前</el-tag>
                  </template>
                </el-table-column>
                <el-table-column label="版本编号" min-width="140" show-overflow-tooltip>
                  <template #default="{ row }">{{ formatText(row.versionCode) }}</template>
                </el-table-column>
                <el-table-column label="版本状态" width="96" align="center">
                  <template #default="{ row }">
                    <el-tag :type="quoteVersionStatusTagType(row.versionStatus)" size="small">
                      {{ versionStatusLabel(row.versionStatus) }}
                    </el-tag>
                  </template>
                </el-table-column>
                <el-table-column label="客户反馈" width="100" align="center">
                  <template #default="{ row }">
                    <el-tag
                      v-if="row.customerFeedback"
                      :type="quoteCustomerFeedbackTagType(row.customerFeedback)"
                      size="small"
                    >
                      {{ feedbackLabel(row.customerFeedback) }}
                    </el-tag>
                    <span v-else>—</span>
                  </template>
                </el-table-column>
                <el-table-column label="审批状态" width="96" align="center">
                  <template #default="{ row }">
                    <el-tag
                      v-if="row.approvalStatus"
                      :type="quoteApprovalStatusTagType(row.approvalStatus)"
                      size="small"
                    >
                      {{ approvalStatusLabel(row.approvalStatus) }}
                    </el-tag>
                    <span v-else>—</span>
                  </template>
                </el-table-column>
                <el-table-column label="含税金额" min-width="130" align="right">
                  <template #default="{ row }">{{ formatAmount(row.totalAmount, row.currencyCode) }}</template>
                </el-table-column>
                <el-table-column label="有效期" min-width="190">
                  <template #default="{ row }">
                    {{ formatText(row.validFrom) }} ~ {{ formatText(row.validUntil) }}
                  </template>
                </el-table-column>
                <el-table-column label="提交时间" width="150">
                  <template #default="{ row }">{{ formatDateTime(row.submittedAt) }}</template>
                </el-table-column>
                <el-table-column label="确认时间" width="150">
                  <template #default="{ row }">{{ formatDateTime(row.confirmedAt) }}</template>
                </el-table-column>
                <el-table-column label="操作" width="96" align="center" fixed="right">
                  <template #default="{ row }">
                    <el-button link type="primary" size="small" @click.stop="viewVersionItems(row)">
                      查看明细
                    </el-button>
                  </template>
                </el-table-column>
              </el-table>
            </el-tab-pane>

            <el-tab-pane label="版本明细" name="items">
              <template v-if="selectedVersion">
                <div class="section-header">
                  <div class="section-title">
                    <span>V{{ selectedVersion.versionNo ?? '-' }} 版本信息</span>
                    <el-tag v-if="isCurrentSelected" type="success" size="small">当前版本</el-tag>
                    <el-tag :type="quoteVersionStatusTagType(selectedVersion.versionStatus)" size="small">
                      {{ versionStatusLabel(selectedVersion.versionStatus) }}
                    </el-tag>
                    <el-tag
                      v-if="selectedVersion.approvalStatus"
                      :type="quoteApprovalStatusTagType(selectedVersion.approvalStatus)"
                      size="small"
                    >
                      {{ approvalStatusLabel(selectedVersion.approvalStatus) }}
                    </el-tag>
                  </div>
                  <div class="section-actions">
                    <el-button v-if="canEditSelected" size="small" type="primary" plain @click="openEditVersionDialog">
                      编辑草稿
                    </el-button>
                  </div>
                </div>

                <el-descriptions :column="3" border size="small" class="detail-desc">
                  <el-descriptions-item label="版本编号">{{ formatText(selectedVersion.versionCode) }}</el-descriptions-item>
                  <el-descriptions-item label="币种">{{ formatText(selectedVersion.currencyCode) }}</el-descriptions-item>
                  <el-descriptions-item label="汇率">{{ formatText(selectedVersion.exchangeRate) }}</el-descriptions-item>
                  <el-descriptions-item label="含税方式">
                    {{ selectedVersion.taxIncluded === 1 ? '含税' : '不含税' }}
                  </el-descriptions-item>
                  <el-descriptions-item label="有效期">
                    {{ formatText(selectedVersion.validFrom) }} ~ {{ formatText(selectedVersion.validUntil) }}
                  </el-descriptions-item>
                  <el-descriptions-item label="交付日期">{{ formatText(selectedVersion.deliveryDate) }}</el-descriptions-item>
                  <el-descriptions-item label="原始小计">
                    {{ formatAmount(selectedVersion.subtotalAmount, selectedVersion.currencyCode) }}
                  </el-descriptions-item>
                  <el-descriptions-item label="折扣金额">
                    {{ formatAmount(selectedVersion.discountAmount, selectedVersion.currencyCode) }}
                  </el-descriptions-item>
                  <el-descriptions-item label="未税金额">
                    {{ formatAmount(selectedVersion.untaxedAmount, selectedVersion.currencyCode) }}
                  </el-descriptions-item>
                  <el-descriptions-item label="税额">
                    {{ formatAmount(selectedVersion.taxAmount, selectedVersion.currencyCode) }}
                  </el-descriptions-item>
                  <el-descriptions-item label="价税合计">
                    <b>{{ formatAmount(selectedVersion.totalAmount, selectedVersion.currencyCode) }}</b>
                  </el-descriptions-item>
                  <el-descriptions-item label="发送方式">
                    {{ sendMethodLabel(selectedVersion.sendMethod) }}
                  </el-descriptions-item>
                  <el-descriptions-item label="客户名称快照">{{ formatText(selectedVersion.customerNameSnapshot) }}</el-descriptions-item>
                  <el-descriptions-item label="联系人快照">{{ formatText(selectedVersion.contactNameSnapshot) }}</el-descriptions-item>
                  <el-descriptions-item label="联系电话快照">{{ formatText(selectedVersion.contactPhoneSnapshot) }}</el-descriptions-item>
                  <el-descriptions-item label="联系邮箱快照">{{ formatText(selectedVersion.contactEmailSnapshot) }}</el-descriptions-item>
                  <el-descriptions-item label="收货地址快照" :span="2">{{ formatText(selectedVersion.shippingAddressSnapshot) }}</el-descriptions-item>
                  <el-descriptions-item label="提交时间">{{ formatDateTime(selectedVersion.submittedAt) }}</el-descriptions-item>
                  <el-descriptions-item label="审批通过时间">{{ formatDateTime(selectedVersion.approvedAt) }}</el-descriptions-item>
                  <el-descriptions-item label="确认时间">{{ formatDateTime(selectedVersion.confirmedAt) }}</el-descriptions-item>
                  <el-descriptions-item label="发送时间">{{ formatDateTime(selectedVersion.sentAt) }}</el-descriptions-item>
                  <el-descriptions-item label="报价文件ID">{{ formatText(selectedVersion.quoteFileId) }}</el-descriptions-item>
                  <el-descriptions-item label="创建时间">{{ formatDateTime(selectedVersion.createTime) }}</el-descriptions-item>
                  <el-descriptions-item label="修改原因">{{ formatText(selectedVersion.revisionReason) }}</el-descriptions-item>
                  <el-descriptions-item label="客户反馈说明" :span="2">{{ formatText(selectedVersion.customerFeedbackRemark) }}</el-descriptions-item>
                  <el-descriptions-item label="付款条件" :span="3">{{ formatText(selectedVersion.paymentTerms) }}</el-descriptions-item>
                  <el-descriptions-item label="交货条件" :span="3">{{ formatText(selectedVersion.deliveryTerms) }}</el-descriptions-item>
                  <el-descriptions-item label="质保条款" :span="3">{{ formatText(selectedVersion.warrantyTerms) }}</el-descriptions-item>
                  <el-descriptions-item label="其他条款" :span="3">{{ formatText(selectedVersion.otherTerms) }}</el-descriptions-item>
                  <el-descriptions-item label="发送说明" :span="3">{{ formatText(selectedVersion.sendRemark) }}</el-descriptions-item>
                </el-descriptions>

                <el-table :data="selectedItems" border size="small" class="items-table" empty-text="该版本暂无明细">
                  <el-table-column label="序号" width="56" align="center">
                    <template #default="{ row }">{{ row.lineNo ?? '—' }}</template>
                  </el-table-column>
                  <el-table-column label="产品编码" min-width="120" show-overflow-tooltip>
                    <template #default="{ row }">{{ formatText(row.productCode) }}</template>
                  </el-table-column>
                  <el-table-column label="产品名称" min-width="160" show-overflow-tooltip>
                    <template #default="{ row }">{{ formatText(row.productName) }}</template>
                  </el-table-column>
                  <el-table-column label="规格型号" min-width="110" show-overflow-tooltip>
                    <template #default="{ row }">{{ formatText(row.specification) }}</template>
                  </el-table-column>
                  <el-table-column label="单位" width="68" align="center">
                    <template #default="{ row }">{{ formatText(row.unitCode) }}</template>
                  </el-table-column>
                  <el-table-column label="数量" width="90" align="right">
                    <template #default="{ row }">{{ formatText(row.quantity) }}</template>
                  </el-table-column>
                  <el-table-column label="单价" width="100" align="right">
                    <template #default="{ row }">{{ formatText(row.unitPrice) }}</template>
                  </el-table-column>
                  <el-table-column label="折扣系数" width="84" align="right">
                    <template #default="{ row }">{{ formatText(row.discountRate) }}</template>
                  </el-table-column>
                  <el-table-column label="税率" width="76" align="right">
                    <template #default="{ row }">{{ formatText(row.taxRate) }}</template>
                  </el-table-column>
                  <el-table-column label="折扣金额" width="100" align="right">
                    <template #default="{ row }">{{ formatText(row.discountAmount) }}</template>
                  </el-table-column>
                  <el-table-column label="未税金额" width="100" align="right">
                    <template #default="{ row }">{{ formatText(row.untaxedAmount) }}</template>
                  </el-table-column>
                  <el-table-column label="税额" width="90" align="right">
                    <template #default="{ row }">{{ formatText(row.taxAmount) }}</template>
                  </el-table-column>
                  <el-table-column label="含税金额" width="110" align="right">
                    <template #default="{ row }">{{ formatText(row.totalAmount) }}</template>
                  </el-table-column>
                  <el-table-column label="备注" min-width="120" show-overflow-tooltip>
                    <template #default="{ row }">{{ formatText(row.remarks) }}</template>
                  </el-table-column>
                </el-table>

                <div class="amount-summary">
                  <span>含税金额合计：<b>{{ formatAmount(selectedVersion.totalAmount, selectedVersion.currencyCode) }}</b></span>
                  <span>未税金额：{{ formatAmount(selectedVersion.untaxedAmount, selectedVersion.currencyCode) }}</span>
                  <span>税额：{{ formatAmount(selectedVersion.taxAmount, selectedVersion.currencyCode) }}</span>
                  <span>折扣金额：{{ formatAmount(selectedVersion.discountAmount, selectedVersion.currencyCode) }}</span>
                </div>
              </template>
              <el-empty v-else description="暂无版本明细" />
            </el-tab-pane>

            <el-tab-pane label="审批记录" name="approvals">
              <div class="section-header">
                <div class="section-title">审批记录</div>
                <div class="section-actions">
                  <el-radio-group v-model="versionApprovalScope" size="small">
                    <el-radio-button value="selected">选中版本</el-radio-button>
                    <el-radio-button value="all">全部版本</el-radio-button>
                  </el-radio-group>
                </div>
              </div>
              <el-table
                :data="filteredApprovals"
                border
                size="small"
                :empty-text="versionApprovalScope === 'selected' ? '该版本暂无审批记录，可切换“全部版本”查看' : '暂无审批记录'"
              >
                <el-table-column label="轮次" width="64" align="center">
                  <template #default="{ row }">{{ row.approvalRound ?? '—' }}</template>
                </el-table-column>
                <el-table-column label="版本" width="76" align="center">
                  <template #default="{ row }">{{ versionNoLabel(row.quoteVersionId) }}</template>
                </el-table-column>
                <el-table-column label="动作" width="88" align="center">
                  <template #default="{ row }">
                    <el-tag :type="quoteApprovalActionTagType(row.approvalAction)" size="small">
                      {{ approvalActionLabel(row.approvalAction) }}
                    </el-tag>
                  </template>
                </el-table-column>
                <el-table-column label="审批层级" width="84" align="center">
                  <template #default="{ row }">{{ row.approvalLevel ?? '—' }}</template>
                </el-table-column>
                <el-table-column label="审批人" width="110" show-overflow-tooltip>
                  <template #default="{ row }">{{ ownerLabel(row.approverEmployeeId) }}</template>
                </el-table-column>
                <el-table-column label="审批时间" width="156">
                  <template #default="{ row }">{{ formatDateTime(row.approvalAt) }}</template>
                </el-table-column>
                <el-table-column label="审批意见" min-width="180" show-overflow-tooltip>
                  <template #default="{ row }">{{ formatText(row.approvalComment) }}</template>
                </el-table-column>
              </el-table>
            </el-tab-pane>

            <el-tab-pane label="来源合同" name="contracts" lazy>
              <div class="section-header">
                <div class="section-title">
                  来源合同（{{ selectedVersion ? `V${selectedVersion.versionNo ?? '-'}` : '未选择版本' }}）
                </div>
                <div class="section-actions">
                  <el-button size="small" :loading="contractsLoading" @click="refreshContracts">刷新</el-button>
                </div>
              </div>
              <el-alert
                v-if="contractsError"
                :title="`来源合同加载失败：${contractsError}`"
                type="error"
                show-icon
                :closable="false"
                class="list-error"
              >
                <template #default>
                  <el-button link type="primary" @click="refreshContracts">重试</el-button>
                </template>
              </el-alert>
              <el-table
                v-loading="contractsLoading"
                :data="sourceContracts"
                border
                size="small"
                empty-text="暂无来源合同"
              >
                <el-table-column label="合同编号" min-width="140" show-overflow-tooltip>
                  <template #default="{ row }">{{ formatText(row.contractNo) }}</template>
                </el-table-column>
                <el-table-column label="合同名称" min-width="160" show-overflow-tooltip>
                  <template #default="{ row }">{{ formatText(row.contractName) }}</template>
                </el-table-column>
                <el-table-column label="合同状态" width="100" align="center">
                  <template #default="{ row }">
                    <el-tag :type="contractStatusTagType(row.contractStatus)" size="small">
                      {{ contractStatusLabel(row.contractStatus) }}
                    </el-tag>
                  </template>
                </el-table-column>
                <el-table-column label="原始金额" width="120" align="right">
                  <template #default="{ row }">{{ formatAmount(row.originalAmount, row.currencyCode) }}</template>
                </el-table-column>
                <el-table-column label="当前金额" width="120" align="right">
                  <template #default="{ row }">{{ formatAmount(row.currentAmount, row.currencyCode) }}</template>
                </el-table-column>
                <el-table-column label="签订日期" width="104">
                  <template #default="{ row }">{{ formatText(row.signedDate) }}</template>
                </el-table-column>
                <el-table-column label="生效日期" width="104">
                  <template #default="{ row }">{{ formatText(row.effectiveDate) }}</template>
                </el-table-column>
                <el-table-column label="到期日期" width="104">
                  <template #default="{ row }">{{ formatText(row.expiryDate) }}</template>
                </el-table-column>
                <el-table-column label="创建时间" width="156">
                  <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
                </el-table-column>
              </el-table>
            </el-tab-pane>
          </el-tabs>
        </template>

        <el-empty v-else-if="!detailLoading && !detailError" description="暂无报价详情" />
      </div>
    </el-drawer>

    <!-- 新建/编辑报价版本对话框 -->
    <el-dialog
      v-model="versionDialogVisible"
      :title="versionDialogTitle"
      width="1120px"
      top="5vh"
      destroy-on-close
      :close-on-click-modal="false"
      append-to-body
    >
      <el-form ref="versionFormRef" :model="versionForm" :rules="versionFormRules" label-width="96px">
        <div class="section-title">基本信息</div>
        <el-row :gutter="12">
          <template v-if="versionDialogMode === 'createQuote'">
            <el-col :span="8">
              <el-form-item label="报价客户" prop="customerId">
                <RemoteSelect
                  :model-value="versionForm.customerId"
                  :loader="quoteCustomerSelectorLoader"
                  placeholder="搜索客户名称/编码"
                  @update:model-value="handleVersionCustomerChange"
                />
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="客户联系人" prop="contactId">
                <el-select
                  v-model="versionForm.contactId"
                  :loading="contactLoading"
                  :disabled="!versionForm.customerId"
                  placeholder="请选择联系人（选填）"
                  clearable
                  style="width: 100%"
                >
                  <el-option
                    v-for="contact in contactOptions"
                    :key="contact.id"
                    :label="contact.contactName || contact.id"
                    :value="contact.id"
                  />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="报价负责人" prop="ownerEmployeeId">
                <EmployeeSelect
                  :model-value="versionForm.ownerEmployeeId"
                  placeholder="请选择报价负责人"
                  @update:model-value="handleVersionOwnerChange"
                />
              </el-form-item>
            </el-col>
          </template>
          <el-col :span="8">
            <el-form-item label="币种" prop="currencyCode">
              <el-select
                v-model="versionForm.currencyCode"
                filterable
                allow-create
                default-first-option
                placeholder="请选择或输入币种"
                style="width: 100%"
              >
                <el-option
                  v-for="opt in QUOTE_CURRENCY_OPTIONS"
                  :key="opt.value"
                  :label="opt.label"
                  :value="opt.value"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="汇率">
              <el-input v-model="versionForm.exchangeRate" placeholder="选填，如 7.2" clearable />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="含税方式">
              <el-select v-model="versionForm.taxIncluded" placeholder="请选择" style="width: 100%">
                <el-option label="不含税" :value="0" />
                <el-option label="含税" :value="1" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="有效期起">
              <el-date-picker
                v-model="versionForm.validFrom"
                type="date"
                value-format="YYYY-MM-DD"
                placeholder="选填"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="有效期止">
              <el-date-picker
                v-model="versionForm.validUntil"
                type="date"
                value-format="YYYY-MM-DD"
                placeholder="选填"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="交付日期">
              <el-date-picker
                v-model="versionForm.deliveryDate"
                type="date"
                value-format="YYYY-MM-DD"
                placeholder="选填"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="发送方式">
              <el-select v-model="versionForm.sendMethod" placeholder="选填" clearable style="width: 100%">
                <el-option
                  v-for="opt in sendMethodOptions"
                  :key="opt.value"
                  :label="opt.label"
                  :value="opt.value"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="发送说明">
              <el-input v-model="versionForm.sendRemark" maxlength="500" placeholder="选填" clearable />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="修改原因">
              <el-input v-model="versionForm.revisionReason" maxlength="500" placeholder="选填，如版本修订说明" clearable />
            </el-form-item>
          </el-col>
          <el-col v-if="versionDialogMode === 'createQuote'" :span="24">
            <el-form-item label="报价备注">
              <el-input
                v-model="versionForm.remarks"
                type="textarea"
                :rows="2"
                maxlength="1000"
                show-word-limit
                placeholder="选填"
              />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="收货地址">
              <el-input v-model="versionForm.shippingAddressSnapshot" maxlength="500" placeholder="选填，收货地址快照" clearable />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="付款条件">
              <el-input v-model="versionForm.paymentTerms" type="textarea" :rows="2" maxlength="1000" placeholder="选填" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="交货条件">
              <el-input v-model="versionForm.deliveryTerms" type="textarea" :rows="2" maxlength="1000" placeholder="选填" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="质保条款">
              <el-input v-model="versionForm.warrantyTerms" type="textarea" :rows="2" maxlength="1000" placeholder="选填" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="其他条款">
              <el-input v-model="versionForm.otherTerms" type="textarea" :rows="2" placeholder="选填" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>

      <div class="section-header">
        <div class="section-title">报价明细</div>
        <div class="section-actions">
          <el-button size="small" type="primary" plain icon="Plus" @click="addVersionItem">添加明细</el-button>
        </div>
      </div>
      <el-table :data="versionForm.items" border size="small" class="item-edit-table">
        <el-table-column type="index" label="序号" width="54" align="center" />
        <el-table-column label="产品编码*" min-width="120">
          <template #default="{ row }">
            <el-input v-model="row.productCode" maxlength="64" placeholder="产品编码" />
          </template>
        </el-table-column>
        <el-table-column label="产品名称*" min-width="150">
          <template #default="{ row }">
            <el-input v-model="row.productName" maxlength="200" placeholder="产品名称" />
          </template>
        </el-table-column>
        <el-table-column label="规格型号" min-width="110">
          <template #default="{ row }">
            <el-input v-model="row.specification" maxlength="500" placeholder="选填" />
          </template>
        </el-table-column>
        <el-table-column label="单位*" width="84">
          <template #default="{ row }">
            <el-input v-model="row.unitCode" maxlength="32" placeholder="单位" />
          </template>
        </el-table-column>
        <el-table-column label="数量*" width="96">
          <template #default="{ row }">
            <el-input v-model="row.quantity" placeholder="数量" />
          </template>
        </el-table-column>
        <el-table-column label="单价*" width="104">
          <template #default="{ row }">
            <el-input v-model="row.unitPrice" placeholder="单价" />
          </template>
        </el-table-column>
        <el-table-column label="折扣系数" width="92">
          <template #default="{ row }">
            <el-input v-model="row.discountRate" placeholder="默认1" />
          </template>
        </el-table-column>
        <el-table-column label="税率" width="86">
          <template #default="{ row }">
            <el-input v-model="row.taxRate" placeholder="如0.13" />
          </template>
        </el-table-column>
        <el-table-column label="折扣金额(预估)" width="104" align="right">
          <template #default="{ row }">{{ formatPreviewNumber(previewLine(row).discountAmount) }}</template>
        </el-table-column>
        <el-table-column label="含税金额(预估)" width="110" align="right">
          <template #default="{ row }">{{ formatPreviewNumber(previewLine(row).total) }}</template>
        </el-table-column>
        <el-table-column label="备注" min-width="120">
          <template #default="{ row }">
            <el-input v-model="row.remarks" maxlength="500" placeholder="选填" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="64" align="center" fixed="right">
          <template #default="{ $index }">
            <el-button
              link
              type="danger"
              :disabled="versionForm.items.length <= 1"
              @click="removeVersionItem($index)"
            >
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="preview-summary">
        <span>预估价税合计：<b>{{ formatPreviewNumber(previewTotals.total) }}</b></span>
        <span>预估未税：{{ formatPreviewNumber(previewTotals.untaxed) }}</span>
        <span>预估税额：{{ formatPreviewNumber(previewTotals.tax) }}</span>
        <span>预估折扣：{{ formatPreviewNumber(previewTotals.discount) }}</span>
      </div>
      <el-alert
        type="info"
        :closable="false"
        show-icon
        class="preview-hint"
        title="本地金额为预估值，最终金额以服务端计算为准；保存/提交后请以服务端返回的版本金额为准。"
      />

      <template #footer>
        <div class="dialog-footer">
          <BzButton :disabled="versionSubmitting" @click="versionDialogVisible = false">取消</BzButton>
          <BzButton variant="primary" :loading="versionSubmitting" @click="submitVersionDialog">
            保存
          </BzButton>
        </div>
      </template>
    </el-dialog>

    <!-- 版本动作对话框（提交/确认/拒绝） -->
    <el-dialog
      v-model="actionDialogVisible"
      :title="actionMeta.title"
      width="520px"
      destroy-on-close
      :close-on-click-modal="false"
      append-to-body
    >
      <el-alert
        v-if="selectedVersion"
        type="info"
        :closable="false"
        show-icon
        class="dialog-alert"
        :title="`报价版本：V${selectedVersion.versionNo ?? '-'}（${selectedVersion.versionCode || selectedVersion.id}）`"
      />
      <el-form label-width="90px" @submit.prevent>
        <el-form-item :label="actionMeta.label" :required="actionMeta.required">
          <el-input
            v-model="actionText"
            type="textarea"
            :rows="4"
            maxlength="1000"
            show-word-limit
            :placeholder="actionMeta.placeholder"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <BzButton :disabled="actionSubmitting" @click="actionDialogVisible = false">取消</BzButton>
          <el-button
            :type="actionCode === 'REJECT' ? 'danger' : 'primary'"
            :loading="actionSubmitting"
            @click="submitActionDialog"
          >
            {{ actionMeta.confirmText }}
          </el-button>
        </div>
      </template>
    </el-dialog>

    <!-- 转为合同对话框 -->
    <el-dialog
      v-model="convertDialogVisible"
      title="转为合同"
      width="1020px"
      top="5vh"
      destroy-on-close
      :close-on-click-modal="false"
      append-to-body
    >
      <el-alert
        type="info"
        :closable="false"
        show-icon
        class="dialog-alert"
        title="将基于所选已确认报价版本创建合同草稿；合同创建后请在合同页面继续提交与审批。最终可转金额与合同金额以服务端校验为准。"
      />

      <el-descriptions :column="3" border size="small" class="detail-desc">
        <el-descriptions-item label="报价单号">{{ formatText(quoteInfo?.quoteNo) }}</el-descriptions-item>
        <el-descriptions-item label="报价版本">
          V{{ selectedVersion?.versionNo ?? '-' }}（{{ selectedVersion?.versionCode || selectedVersion?.id || '—' }}）
        </el-descriptions-item>
        <el-descriptions-item label="版本状态">
          <el-tag :type="quoteVersionStatusTagType(selectedVersion?.versionStatus)" size="small">
            {{ versionStatusLabel(selectedVersion?.versionStatus) }}
          </el-tag>
        </el-descriptions-item>
      </el-descriptions>

      <div v-loading="convertibleLoading" class="convertible-box">
        <el-alert
          v-if="convertibleError"
          :title="`剩余可转金额加载失败：${convertibleError}`"
          type="error"
          show-icon
          :closable="false"
          class="dialog-alert"
        >
          <template #default>
            <el-button link type="primary" @click="retryLoadConvertible">重试</el-button>
          </template>
        </el-alert>
        <div v-else-if="convertible" class="convertible-row">
          <span>
            版本确认金额：
            <b>{{ formatAmount(convertible.confirmedAmount, convertible.currencyCode) }}</b>
          </span>
          <span>
            已占用金额：{{ formatAmount(convertible.occupiedAmount, convertible.currencyCode) }}
          </span>
          <span>
            剩余可转金额：
            <b class="remaining-amount">{{ formatAmount(convertible.remainingAmount, convertible.currencyCode) }}</b>
          </span>
        </div>
        <div v-else-if="!convertibleLoading" class="convertible-row">
          <span>剩余可转金额：—</span>
        </div>
      </div>

      <el-form ref="convertFormRef" :model="convertForm" :rules="convertFormRules" label-width="96px">
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="合同名称" prop="contractName">
              <el-input v-model="convertForm.contractName" maxlength="200" placeholder="请输入合同名称" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="合同类型" prop="contractType">
              <el-select v-model="convertForm.contractType" placeholder="请选择合同类型" style="width: 100%">
                <el-option
                  v-for="opt in contractTypeOptions"
                  :key="opt.value"
                  :label="opt.label"
                  :value="opt.value"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="合同负责人" prop="ownerEmployeeId">
              <EmployeeSelect
                :model-value="convertForm.ownerEmployeeId"
                placeholder="请选择合同负责人"
                @update:model-value="handleConvertOwnerChange"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="卖方名称">
              <el-input v-model="convertForm.sellerNameSnapshot" maxlength="200" placeholder="选填，卖方名称快照" clearable />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="签订日期">
              <el-date-picker
                v-model="convertForm.signedDate"
                type="date"
                value-format="YYYY-MM-DD"
                placeholder="选填"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="生效日期">
              <el-date-picker
                v-model="convertForm.effectiveDate"
                type="date"
                value-format="YYYY-MM-DD"
                placeholder="选填"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="到期日期">
              <el-date-picker
                v-model="convertForm.expiryDate"
                type="date"
                value-format="YYYY-MM-DD"
                placeholder="选填"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="交付日期">
              <el-date-picker
                v-model="convertForm.deliveryDate"
                type="date"
                value-format="YYYY-MM-DD"
                placeholder="选填"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="合同备注">
              <el-input
                v-model="convertForm.remarks"
                type="textarea"
                :rows="2"
                maxlength="1000"
                show-word-limit
                placeholder="选填"
              />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>

      <div class="section-header">
        <div class="section-title">转合同明细（勾选需带入合同的明细，可调整本次合同数量）</div>
        <div class="section-actions">
          <el-button size="small" @click="selectAllConvertItems(true)">全选</el-button>
          <el-button size="small" @click="selectAllConvertItems(false)">清空</el-button>
        </div>
      </div>
      <el-alert
        v-if="convertItems.length === 0"
        type="warning"
        :closable="false"
        show-icon
        class="dialog-alert"
        title="该报价版本没有可选择的明细，将按整版明细由服务端复制生成合同。"
      />
      <el-table v-else :data="convertItems" border size="small" max-height="240">
        <el-table-column width="46" align="center">
          <template #default="{ row }">
            <el-checkbox v-model="row.selected" :disabled="!row.sourceQuoteItemId" />
          </template>
        </el-table-column>
        <el-table-column label="序号" width="54" align="center">
          <template #default="{ row }">{{ row.lineNo }}</template>
        </el-table-column>
        <el-table-column label="产品编码" min-width="110" show-overflow-tooltip>
          <template #default="{ row }">{{ formatText(row.productCode) }}</template>
        </el-table-column>
        <el-table-column label="产品名称" min-width="150" show-overflow-tooltip>
          <template #default="{ row }">{{ formatText(row.productName) }}</template>
        </el-table-column>
        <el-table-column label="规格型号" min-width="100" show-overflow-tooltip>
          <template #default="{ row }">{{ formatText(row.specification) }}</template>
        </el-table-column>
        <el-table-column label="单位" width="66" align="center">
          <template #default="{ row }">{{ formatText(row.unitCode) }}</template>
        </el-table-column>
        <el-table-column label="报价数量" width="88" align="right">
          <template #default="{ row }">{{ formatText(row.quoteQuantity) }}</template>
        </el-table-column>
        <el-table-column label="含税金额" width="104" align="right">
          <template #default="{ row }">{{ formatText(row.quoteTotalAmount) }}</template>
        </el-table-column>
        <el-table-column label="本次合同数量*" width="130">
          <template #default="{ row }">
            <el-input
              v-model="row.quantity"
              :disabled="!row.selected || !row.sourceQuoteItemId"
              placeholder="数量"
            />
          </template>
        </el-table-column>
        <el-table-column label="备注" min-width="110">
          <template #default="{ row }">
            <el-input
              v-model="row.remarks"
              maxlength="500"
              :disabled="!row.selected || !row.sourceQuoteItemId"
              placeholder="选填"
            />
          </template>
        </el-table-column>
      </el-table>
      <div v-if="selectedVersion?.deliveryDate" class="convert-hint">
        版本交付日期：{{ selectedVersion.deliveryDate }}（带入明细的交付日期默认取该值）
      </div>

      <el-alert
        v-if="convertContractsError"
        :title="`来源合同加载失败：${convertContractsError}`"
        type="warning"
        show-icon
        :closable="false"
        class="dialog-alert convert-contracts-alert"
      />
      <div v-if="convertContracts.length > 0" class="convert-existing">
        <div class="section-title">该版本已生成的合同</div>
        <el-table :data="convertContracts" border size="small">
          <el-table-column label="合同编号" min-width="130" show-overflow-tooltip>
            <template #default="{ row }">{{ formatText(row.contractNo) }}</template>
          </el-table-column>
          <el-table-column label="合同名称" min-width="160" show-overflow-tooltip>
            <template #default="{ row }">{{ formatText(row.contractName) }}</template>
          </el-table-column>
          <el-table-column label="合同状态" width="100" align="center">
            <template #default="{ row }">
              <el-tag :type="contractStatusTagType(row.contractStatus)" size="small">
                {{ contractStatusLabel(row.contractStatus) }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="当前金额" width="120" align="right">
            <template #default="{ row }">{{ formatAmount(row.currentAmount, row.currencyCode) }}</template>
          </el-table-column>
        </el-table>
      </div>

      <template #footer>
        <div class="dialog-footer">
          <BzButton :disabled="convertSubmitting" @click="convertDialogVisible = false">取消</BzButton>
          <BzButton variant="primary" :loading="convertSubmitting" @click="submitConvert">
            确认转为合同
          </BzButton>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.crm-quote-page {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.filter-card :deep(.el-card__body) {
  padding: 14px 16px 0;
}

.filter-form :deep(.el-form-item) {
  margin-bottom: 12px;
}

.filter-actions :deep(.el-form-item__content) {
  justify-content: flex-start;
}

.table-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
}

.table-toolbar__title {
  font-size: 14px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.table-toolbar__actions {
  display: flex;
  gap: 8px;
}

.list-error {
  margin-bottom: 10px;
}

.row-actions {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.pagination-wrap {
  display: flex;
  justify-content: flex-end;
  margin-top: 12px;
}

.version-text {
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.ml4 {
  margin-left: 4px;
}

.detail-body {
  min-height: 240px;
}

.detail-error {
  margin-bottom: 10px;
}

.detail-header {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 8px;
}

.detail-header__main {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.detail-no {
  font-size: 15px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.detail-customer {
  font-size: 13px;
  color: var(--el-text-color-regular);
}

.detail-header__actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.detail-tip {
  margin-bottom: 10px;
}

.detail-desc {
  margin-bottom: 12px;
}

.detail-tabs :deep(.el-tabs__header) {
  margin-bottom: 10px;
}

.section-header {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 8px;
}

.section-title {
  display: inline-flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-regular);
  margin-bottom: 4px;
}

.section-actions {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.items-table {
  margin-top: 4px;
}

.amount-summary {
  display: flex;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: 16px;
  margin-top: 10px;
  font-size: 13px;
  color: var(--el-text-color-regular);
}

.version-row-active {
  background-color: var(--el-color-primary-light-9);
}

.version-row-active :deep(td) {
  cursor: pointer;
}

.item-edit-table :deep(.el-input__wrapper) {
  padding: 0 6px;
}

.preview-summary {
  display: flex;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: 16px;
  margin-top: 10px;
  font-size: 13px;
  color: var(--el-text-color-regular);
}

.preview-hint {
  margin-top: 8px;
}

.dialog-alert {
  margin-bottom: 12px;
}

.dialog-footer {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}

.convertible-box {
  min-height: 40px;
  margin-bottom: 10px;
  padding: 10px 12px;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 4px;
  background-color: var(--el-fill-color-light);
}

.convertible-row {
  display: flex;
  flex-wrap: wrap;
  gap: 24px;
  font-size: 13px;
  color: var(--el-text-color-regular);
}

.remaining-amount {
  color: var(--el-color-primary);
  font-size: 15px;
}

.convert-hint {
  margin-top: 6px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.convert-contracts-alert {
  margin-top: 10px;
}

.convert-existing {
  margin-top: 12px;
}
</style>
