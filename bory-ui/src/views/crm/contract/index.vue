<script setup lang="ts" name="CrmContract">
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
import FileAttachment from '@/components/BoryFile/FileAttachment/index.vue'

import {
  activateContract,
  applyContractChange,
  approveContract,
  approveContractChange,
  createContract,
  createContractChange,
  createContractFromQuoteVersion,
  getContract,
  getQuoteVersionAvailability,
  listContractChanges,
  listContracts,
  listQuoteCustomerContacts,
  quoteCustomerSelectorLoader,
  rejectContract,
  rejectContractChange,
  resolveEmployeeNames,
  submitContract,
  submitContractChange,
  updateContract
} from '@/api/crm/contract'
import {
  CONTRACT_CHANGE_ACTION_OPTIONS,
  CONTRACT_CHANGE_TYPE_OPTIONS,
  CONTRACT_CURRENCY_OPTIONS,
  CONTRACT_STATUS_OPTIONS,
  CONTRACT_TYPE_OPTIONS,
  contractActionsForStatus,
  contractApprovalActionTagType,
  contractChangeActionTagType,
  contractChangeCanApply,
  contractChangeCanApprove,
  contractChangeCanSubmit,
  contractChangeStatusTagType,
  contractDictLabel,
  contractStatusTagType,
  type ContractActionCode,
  type ContractChangeCreatePayload,
  type ContractChangeItemInput,
  type ContractChangeVO,
  type ContractCreatePayload,
  type ContractDetailVO,
  type ContractFromQuoteVersionPayload,
  type ContractItemInput,
  type ContractItemVO,
  type ContractOption,
  type ContractQuery,
  type ContractQuoteVersionVO,
  type ContractUpdatePayload,
  type ContractVO
} from '@/types/crm/contract'
import {
  quoteVersionStatusTagType,
  type QuoteCustomerContactVO
} from '@/types/crm/quote'
import { formatDateTime } from '@/utils/gad/common/display'
import { normalizeError } from '@/utils/gad/common/error-normalizer'
import { checkPermi } from '@/utils/permission'

/**
 * CRM-04 销售合同列表页（含合同详情抽屉、审批/生效/变更操作）。
 *
 * 对应后端 CrmContractController（基路径 `/crm/contract`）：
 * - 列表/详情/变更历史：crm:contract:list（列表/详情/变更历史 GET 均由 list 权限保护）
 * - 创建（直接/来源报价版本）：crm:contract:add
 * - 修改、提交审批：crm:contract:edit
 * - 审批通过/驳回/生效：crm:contract:approve
 * - 发起/提交变更、应用变更：crm:contract:change；变更审批通过/驳回：crm:contract:approve
 * - 附件查看：crm:contract:list；附件上传/维护：crm:contract:add 或 crm:contract:edit
 *   （与后端 CONTRACT_MANAGE_PERMISSIONS 保持一致）
 *
 * 说明：合同变更单需先提交审批（DRAFT→PENDING_APPROVAL），审批通过后才可应用（APPROVED→APPLIED）；
 * 最终状态与金额以服务端校验为准。
 * 附件使用共享 FileAttachment 组件（businessType=CRM_CONTRACT，attachmentType=ATTACHMENT）。
 */

const PERM = {
  list: 'crm:contract:list',
  add: 'crm:contract:add',
  edit: 'crm:contract:edit',
  approve: 'crm:contract:approve',
  change: 'crm:contract:change'
} as const

const {
  crm_contract_status: contractStatusDict,
  crm_contract_type: contractTypeDict,
  crm_contract_change_type: changeTypeDict,
  crm_contract_change_status: changeStatusDict,
  crm_contract_change_action: changeActionDict,
  crm_approval_action: approvalActionDict,
  crm_quote_version_status: quoteVersionStatusDict
} = useDict(
  'crm_contract_status',
  'crm_contract_type',
  'crm_contract_change_type',
  'crm_contract_change_status',
  'crm_contract_change_action',
  'crm_approval_action',
  'crm_quote_version_status'
)

function hasPerm(code: string): boolean {
  return checkPermi([code])
}

const perms = reactive({
  list: hasPerm(PERM.list),
  add: hasPerm(PERM.add),
  edit: hasPerm(PERM.edit),
  approve: hasPerm(PERM.approve),
  change: hasPerm(PERM.change)
})

function errorMessage(error: unknown): string {
  const normalized = normalizeError(error)
  return normalized.traceId ? `${normalized.message}（traceId: ${normalized.traceId}）` : normalized.message
}

function dictDerivedOptions(
  dictRef: { value?: Array<{ label?: string; value?: string }> } | undefined,
  fallback: ContractOption[]
): ContractOption[] {
  const dictItems = dictRef?.value || []
  const mapped: ContractOption[] = []
  dictItems.forEach((item) => {
    if (!item || item.value === undefined || item.value === null) return
    const value = String(item.value)
    if (value === '') return
    mapped.push({ value, label: item.label ? String(item.label) : value })
  })
  return mapped.length > 0 ? mapped : fallback
}

const contractStatusOptions = computed(() => dictDerivedOptions(contractStatusDict, CONTRACT_STATUS_OPTIONS))
const contractTypeOptions = computed(() => dictDerivedOptions(contractTypeDict, CONTRACT_TYPE_OPTIONS))
const changeTypeOptions = computed(() => dictDerivedOptions(changeTypeDict, CONTRACT_CHANGE_TYPE_OPTIONS))
const changeActionOptions = computed(() => dictDerivedOptions(changeActionDict, CONTRACT_CHANGE_ACTION_OPTIONS))
const existingChangeActionOptions = computed(() =>
  changeActionOptions.value.filter((item: ContractOption) => item.value !== 'ADD')
)

function contractStatusLabel(value?: string | null): string {
  return contractDictLabel(contractStatusDict.value, 'crm_contract_status', value)
}

function contractTypeLabel(value?: string | null): string {
  return contractDictLabel(contractTypeDict.value, 'crm_contract_type', value)
}

function changeTypeLabel(value?: string | null): string {
  return contractDictLabel(changeTypeDict.value, 'crm_contract_change_type', value)
}

function changeStatusLabel(value?: string | null): string {
  return contractDictLabel(changeStatusDict.value, 'crm_contract_change_status', value)
}

function changeActionLabel(value?: string | null): string {
  return contractDictLabel(changeActionDict.value, 'crm_contract_change_action', value)
}

function approvalActionLabel(value?: string | null): string {
  return contractDictLabel(approvalActionDict.value, 'crm_approval_action', value)
}

function quoteVersionStatusLabel(value?: string | null): string {
  if (!value) return '—'
  const hit = (quoteVersionStatusDict.value || []).find(
    (item: { value?: string; label?: string } | undefined) => item?.value === value
  )
  if (hit?.label) return String(hit.label)
  const fallback: Record<string, string> = {
    DRAFT: '草稿',
    SUBMITTED: '已提交',
    CONFIRMED: '已确认',
    REJECTED: '已驳回',
    EXPIRED: '已过期'
  }
  return fallback[value] || value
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

const DECIMAL_RE = /^\d+(\.\d+)?$/

function toPreviewNumber(value: string): number {
  const num = Number(value.trim())
  return Number.isFinite(num) ? num : 0
}

/* ==================== 列表 ==================== */

const query = reactive<ContractQuery>({
  pageNum: 1,
  pageSize: 10,
  keyword: '',
  contractNo: '',
  contractName: '',
  customerId: undefined,
  contractStatus: undefined,
  contractType: undefined,
  sourceQuoteVersionId: ''
})

const tableRows = ref<ContractVO[]>([])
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

function buildQueryParams(): ContractQuery {
  return {
    ...query,
    keyword: trimOrNull(query.keyword) ?? undefined,
    contractNo: trimOrNull(query.contractNo) ?? undefined,
    contractName: trimOrNull(query.contractName) ?? undefined,
    customerId: query.customerId || undefined,
    contractStatus: query.contractStatus || undefined,
    contractType: query.contractType || undefined,
    sourceQuoteVersionId: trimOrNull(query.sourceQuoteVersionId) ?? undefined
  }
}

async function loadList(): Promise<void> {
  if (!perms.list) {
    ElMessage.warning('当前用户没有合同查询权限')
    return
  }
  listLoading.value = true
  listError.value = ''
  try {
    const page = await listContracts(buildQueryParams())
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
    ElMessage.error(`合同列表加载失败：${listError.value}`)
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
  query.contractNo = ''
  query.contractName = ''
  query.customerId = undefined
  query.contractStatus = undefined
  query.contractType = undefined
  query.sourceQuoteVersionId = ''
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
const detail = ref<ContractDetailVO | null>(null)
const detailLoading = ref(false)
const detailError = ref('')
const activeTab = ref<string>('basic')
const changes = ref<ContractChangeVO[]>([])
const changesLoading = ref(false)
const changesError = ref('')

let detailSeq = 0
let changesSeq = 0

const detailDrawerTitle = computed(() => {
  const current = detail.value
  if (!current) return '合同详情'
  const no = current.contractNo ? `合同详情 - ${current.contractNo}` : '合同详情'
  return current.contractName ? `${no}（${current.contractName}）` : no
})

const detailStatusActions = computed<ContractActionCode[]>(() =>
  contractActionsForStatus(detail.value?.contractStatus)
)

function canAction(code: ContractActionCode): boolean {
  if (!detailStatusActions.value.includes(code)) return false
  if (code === 'EDIT' || code === 'SUBMIT') return perms.edit
  if (code === 'APPROVE' || code === 'REJECT' || code === 'ACTIVATE') return perms.approve
  if (code === 'CHANGE') return perms.change
  return false
}

const canManageAttachment = computed(() => {
  const current = detail.value
  if (!current) return false
  return (perms.add || perms.edit) && Boolean(current.id)
})

const attachmentBusinessId = computed(() => detail.value?.id || '')
const attachmentVisible = computed(() => activeTab.value === 'files' && attachmentBusinessId.value !== '')

function canApplyChange(row: ContractChangeVO): boolean {
  const current = detail.value
  if (!current) return false
  return perms.change && current.contractStatus === 'ACTIVE' && contractChangeCanApply(row.changeStatus)
}

function canSubmitChange(row: ContractChangeVO): boolean {
  const current = detail.value
  if (!current) return false
  return perms.change && current.contractStatus === 'ACTIVE' && contractChangeCanSubmit(row.changeStatus)
}

function canApproveChange(row: ContractChangeVO): boolean {
  return perms.approve && contractChangeCanApprove(row.changeStatus)
}

function canOperateChange(row: ContractChangeVO): boolean {
  return canSubmitChange(row) || canApproveChange(row) || canApplyChange(row)
}

async function loadChanges(): Promise<void> {
  if (!perms.list) {
    ElMessage.warning('当前用户没有合同查询权限')
    return
  }
  const id = detailId.value
  if (!id) return
  const seq = ++changesSeq
  changesLoading.value = true
  changesError.value = ''
  try {
    const rows = await listContractChanges(id)
    if (seq !== changesSeq) return
    changes.value = rows
  } catch (error) {
    if (seq !== changesSeq) return
    changesError.value = errorMessage(error)
  } finally {
    if (seq === changesSeq) changesLoading.value = false
  }
}

async function loadDetailById(id: string): Promise<void> {
  if (!perms.list) {
    ElMessage.warning('当前用户没有合同详情查看权限')
    return
  }
  const seq = ++detailSeq
  detailLoading.value = true
  detailError.value = ''
  try {
    const data = await getContract(id)
    if (seq !== detailSeq) return
    detail.value = data
    changes.value = data.changes || []
    await refreshOwnerNames([
      data.ownerEmployeeId,
      ...data.approvals.map((item) => item.approverEmployeeId)
    ])
    if (activeTab.value === 'changes') {
      void loadChanges()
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
  void loadDetailById(detailId.value)
}

async function openDetailById(id: string): Promise<void> {
  if (!perms.list) {
    ElMessage.warning('当前用户没有合同详情查看权限')
    return
  }
  detailId.value = id
  detailVisible.value = true
  detail.value = null
  detailError.value = ''
  activeTab.value = 'basic'
  changes.value = []
  changesError.value = ''
  await loadDetailById(id)
}

async function openDetail(row: ContractVO): Promise<void> {
  await openDetailById(row.id)
}

function handleDetailClosed(): void {
  detailVisible.value = false
  detailId.value = null
  detail.value = null
  detailError.value = ''
  detailLoading.value = false
  activeTab.value = 'basic'
  changes.value = []
  changesError.value = ''
}

async function refreshAfterMutation(): Promise<void> {
  await loadList()
  if (detailVisible.value && detailId.value) {
    await loadDetailById(detailId.value)
  }
}

watch(activeTab, (tab: string) => {
  if (tab === 'changes' && detailVisible.value && detailId.value) {
    void loadChanges()
  }
})

/* ==================== 审批动作（提交/通过/驳回） ==================== */

type ActionDialogCode = 'SUBMIT' | 'APPROVE' | 'REJECT'

interface ActionDialogMeta {
  title: string
  commentLabel: string
  commentRequired: boolean
  showApprover: boolean
  confirmText: string
  successText: string
  confirmMessage: string
}

const CONTRACT_ACTION_META: Record<ActionDialogCode, ActionDialogMeta> = {
  SUBMIT: {
    title: '提交审批',
    commentLabel: '提交说明',
    commentRequired: false,
    showApprover: false,
    confirmText: '确认提交',
    successText: '合同已提交审批',
    confirmMessage: '提交后合同将进入待审批状态，草稿内容将锁定，是否继续？'
  },
  APPROVE: {
    title: '审批通过',
    commentLabel: '审批意见',
    commentRequired: false,
    showApprover: true,
    confirmText: '确认通过',
    successText: '合同已审批通过',
    confirmMessage: '确认审批通过该合同？通过后可进行签署并生效。'
  },
  REJECT: {
    title: '驳回合同',
    commentLabel: '驳回原因',
    commentRequired: true,
    showApprover: true,
    confirmText: '确认驳回',
    successText: '合同已驳回',
    confirmMessage: '驳回后合同将退回草稿状态，是否继续？'
  }
}

const actionDialogVisible = ref(false)
const actionDialogCode = ref<ActionDialogCode>('SUBMIT')
const actionSubmitting = ref(false)
const actionForm = reactive({
  comment: '',
  approverEmployeeId: null as string | null
})
const actionMeta = computed<ActionDialogMeta>(
  () => CONTRACT_ACTION_META[actionDialogCode.value as ActionDialogCode]
)

function openActionDialog(code: ActionDialogCode): void {
  if (code === 'SUBMIT' && !perms.edit) {
    ElMessage.warning('当前用户没有合同编辑/提交权限')
    return
  }
  if ((code === 'APPROVE' || code === 'REJECT') && !perms.approve) {
    ElMessage.warning('当前用户没有合同审批权限')
    return
  }
  actionDialogCode.value = code
  actionForm.comment = ''
  actionForm.approverEmployeeId = null
  actionDialogVisible.value = true
}

function handleActionApproverChange(value: unknown): void {
  actionForm.approverEmployeeId = normalizeIdValue(value)
}

async function submitActionDialog(): Promise<void> {
  const code = actionDialogCode.value as ActionDialogCode
  if (code === 'SUBMIT' && !perms.edit) {
    ElMessage.warning('当前用户没有合同编辑/提交权限')
    return
  }
  if ((code === 'APPROVE' || code === 'REJECT') && !perms.approve) {
    ElMessage.warning('当前用户没有合同审批权限')
    return
  }
  const current = detail.value
  if (!current) return
  const meta = CONTRACT_ACTION_META[code]
  const comment = actionForm.comment.trim()
  if (meta.commentRequired && !comment) {
    ElMessage.warning(`请输入${meta.commentLabel}`)
    return
  }
  if (comment.length > 1000) {
    ElMessage.warning(`${meta.commentLabel}不能超过1000个字符`)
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
    const version = current.version ?? null
    if (code === 'SUBMIT') {
      await submitContract(current.id, { comment: comment || null, version })
    } else if (code === 'APPROVE') {
      await approveContract(current.id, {
        approverEmployeeId: actionForm.approverEmployeeId,
        comment: comment || null,
        version
      })
    } else {
      await rejectContract(current.id, {
        rejectReason: comment,
        approverEmployeeId: actionForm.approverEmployeeId,
        version
      })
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

/* ==================== 合同生效 ==================== */

const activateDialogVisible = ref(false)
const activateSubmitting = ref(false)
const activateFormRef = ref<FormInstance>()
const activateForm = reactive({
  signedContractFileId: '',
  signedDate: '',
  effectiveDate: ''
})
const activateFormRules: FormRules = {
  signedContractFileId: [{ required: true, message: '请输入正式合同文件ID', trigger: 'blur' }],
  signedDate: [{ required: true, message: '请选择签订日期', trigger: 'change' }]
}

function openActivateDialog(): void {
  const current = detail.value
  if (!current) return
  if (!perms.approve) {
    ElMessage.warning('当前用户没有合同生效审批权限')
    return
  }
  Object.assign(activateForm, {
    signedContractFileId: current.signedContractFileId || '',
    signedDate: current.signedDate || '',
    effectiveDate: current.effectiveDate || ''
  })
  activateDialogVisible.value = true
  void nextTick(() => activateFormRef.value?.clearValidate())
}

async function submitActivate(): Promise<void> {
  if (!perms.approve) {
    ElMessage.warning('当前用户没有合同生效审批权限')
    return
  }
  if (activateSubmitting.value) return
  const current = detail.value
  const formEl = activateFormRef.value
  if (!current || !formEl) return
  const valid = await formEl.validate().catch(() => false)
  if (!valid) return
  try {
    await ElMessageBox.confirm(
      '合同生效后将进入生效中状态，是否继续？生效校验（审批结果、签署文件、日期）以服务端为准。',
      '合同生效',
      { type: 'warning', confirmButtonText: '确认生效', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  activateSubmitting.value = true
  try {
    await activateContract(current.id, {
      signedContractFileId: activateForm.signedContractFileId.trim(),
      signedDate: activateForm.signedDate || null,
      effectiveDate: activateForm.effectiveDate || null,
      version: current.version ?? null
    })
    ElMessage.success('合同已生效')
    activateDialogVisible.value = false
    await refreshAfterMutation()
  } catch (error) {
    ElMessage.error(`合同生效失败：${errorMessage(error)}`)
  } finally {
    activateSubmitting.value = false
  }
}

/* ==================== 变更提交/审批/驳回 ==================== */

const CHANGE_ACTION_META: Record<ActionDialogCode, ActionDialogMeta> = {
  SUBMIT: {
    title: '提交变更审批',
    commentLabel: '提交说明',
    commentRequired: false,
    showApprover: false,
    confirmText: '确认提交',
    successText: '变更单已提交审批',
    confirmMessage: '提交后变更单进入待审批状态，是否继续？'
  },
  APPROVE: {
    title: '审批通过变更',
    commentLabel: '审批意见',
    commentRequired: false,
    showApprover: true,
    confirmText: '确认通过',
    successText: '变更单已审批通过',
    confirmMessage: '确认审批通过该合同变更单？通过后可应用变更。'
  },
  REJECT: {
    title: '驳回变更',
    commentLabel: '驳回原因',
    commentRequired: true,
    showApprover: true,
    confirmText: '确认驳回',
    successText: '变更单已驳回',
    confirmMessage: '驳回后该变更单不可再应用，是否继续？'
  }
}

const changeActionDialogVisible = ref(false)
const changeActionCode = ref<ActionDialogCode>('SUBMIT')
const changeActionSubmitting = ref(false)
const changeActionRow = ref<ContractChangeVO | null>(null)
const changeActionForm = reactive({
  comment: '',
  approverEmployeeId: null as string | null
})
const changeActionMeta = computed<ActionDialogMeta>(
  () => CHANGE_ACTION_META[changeActionCode.value as ActionDialogCode]
)

function openChangeActionDialog(row: ContractChangeVO, code: ActionDialogCode): void {
  if (code === 'SUBMIT' && !perms.change) {
    ElMessage.warning('当前用户没有合同变更权限')
    return
  }
  if ((code === 'APPROVE' || code === 'REJECT') && !perms.approve) {
    ElMessage.warning('当前用户没有合同审批权限')
    return
  }
  changeActionRow.value = row
  changeActionCode.value = code
  changeActionForm.comment = ''
  changeActionForm.approverEmployeeId = null
  changeActionDialogVisible.value = true
}

function handleChangeActionApproverChange(value: unknown): void {
  changeActionForm.approverEmployeeId = normalizeIdValue(value)
}

async function submitChangeActionDialog(): Promise<void> {
  const code = changeActionCode.value as ActionDialogCode
  if (code === 'SUBMIT' && !perms.change) {
    ElMessage.warning('当前用户没有合同变更权限')
    return
  }
  if ((code === 'APPROVE' || code === 'REJECT') && !perms.approve) {
    ElMessage.warning('当前用户没有合同审批权限')
    return
  }
  const row = changeActionRow.value
  if (!row) return
  const meta = CHANGE_ACTION_META[code]
  const comment = changeActionForm.comment.trim()
  if (meta.commentRequired && !comment) {
    ElMessage.warning(`请输入${meta.commentLabel}`)
    return
  }
  if (comment.length > 1000) {
    ElMessage.warning(`${meta.commentLabel}不能超过1000个字符`)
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
  changeActionSubmitting.value = true
  try {
    const version = row.version ?? null
    if (code === 'SUBMIT') {
      await submitContractChange(row.id, { comment: comment || null, version })
    } else if (code === 'APPROVE') {
      await approveContractChange(row.id, {
        approverEmployeeId: changeActionForm.approverEmployeeId,
        comment: comment || null,
        version
      })
    } else {
      await rejectContractChange(row.id, {
        rejectReason: comment,
        approverEmployeeId: changeActionForm.approverEmployeeId,
        version
      })
    }
    ElMessage.success(meta.successText)
    changeActionDialogVisible.value = false
    await refreshAfterMutation()
  } catch (error) {
    ElMessage.error(`${meta.title}失败：${errorMessage(error)}`)
  } finally {
    changeActionSubmitting.value = false
  }
}

/* ==================== 应用合同变更 ==================== */

const applyingChangeId = ref<string | null>(null)

async function handleApplyChange(row: ContractChangeVO): Promise<void> {
  if (!perms.change) {
    ElMessage.warning('当前用户没有合同变更权限')
    return
  }
  const current = detail.value
  if (!current) return
  if (!contractChangeCanApply(row.changeStatus)) {
    ElMessage.warning('仅变更状态为“已批准”的变更单可应用')
    return
  }
  try {
    await ElMessageBox.confirm(
      `确认应用变更单「${row.changeNo || row.id}」？应用后将更新合同明细并生成新的合同业务版本，不可撤销。`,
      '应用变更',
      { type: 'warning', confirmButtonText: '确认应用', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  applyingChangeId.value = row.id
  try {
    await applyContractChange(row.id, {
      version: current.version ?? null,
      contractVersion: current.contractVersion ?? null,
      changeVersion: row.version ?? null
    })
    ElMessage.success('合同变更已应用')
    await refreshAfterMutation()
  } catch (error) {
    ElMessage.error(`应用变更失败：${errorMessage(error)}`)
  } finally {
    applyingChangeId.value = null
  }
}

/* ==================== 新建/编辑合同对话框 ==================== */

type ContractDialogMode = 'create' | 'edit'

interface ContractItemFormRow {
  productId: string
  productCode: string
  productName: string
  specification: string
  unitCode: string
  quantity: string
  unitPrice: string
  discountRate: string
  taxRate: string
  deliveryDate: string
  remarks: string
}

interface ContractFormState {
  customerId: string | null
  contactId: string | null
  contractName: string
  contractType: string
  ownerEmployeeId: string | null
  sellerNameSnapshot: string
  currencyCode: string
  exchangeRate: string
  taxIncluded: number
  signedDate: string
  effectiveDate: string
  expiryDate: string
  deliveryDate: string
  paymentTerms: string
  deliveryTerms: string
  warrantyTerms: string
  otherTerms: string
  remarks: string
  items: ContractItemFormRow[]
}

interface EditSource {
  id: string
  version: number | null
  customerId: string | null
  deptId: string | null
  sourceQuoteId: string | null
  sourceQuoteVersionId: string | null
}

const contractDialogVisible = ref(false)
const contractDialogMode = ref<ContractDialogMode>('create')
const contractSubmitting = ref(false)
const contractFormRef = ref<FormInstance>()
const editSource = ref<EditSource | null>(null)

const contractForm = reactive<ContractFormState>({
  customerId: null,
  contactId: null,
  contractName: '',
  contractType: 'SALES',
  ownerEmployeeId: null,
  sellerNameSnapshot: '',
  currencyCode: 'CNY',
  exchangeRate: '',
  taxIncluded: 0,
  signedDate: '',
  effectiveDate: '',
  expiryDate: '',
  deliveryDate: '',
  paymentTerms: '',
  deliveryTerms: '',
  warrantyTerms: '',
  otherTerms: '',
  remarks: '',
  items: []
})

const contractFormRules: FormRules = {
  customerId: [{ required: true, message: '请选择合同客户', trigger: 'change' }],
  contractName: [{ required: true, message: '请输入合同名称', trigger: 'blur' }],
  ownerEmployeeId: [{ required: true, message: '请选择合同负责人', trigger: 'change' }],
  currencyCode: [{ required: true, message: '请选择或输入币种', trigger: 'change' }]
}

const contractDialogTitle = computed(() => {
  if (contractDialogMode.value === 'edit') return '编辑合同草稿'
  return '新建合同'
})

const contactOptions = ref<QuoteCustomerContactVO[]>([])
const contactLoading = ref(false)
let contactSeq = 0

function createEmptyContractItem(): ContractItemFormRow {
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
    deliveryDate: '',
    remarks: ''
  }
}

function addContractItem(): void {
  contractForm.items.push(createEmptyContractItem())
}

function removeContractItem(index: number): void {
  if (contractForm.items.length <= 1) return
  contractForm.items.splice(index, 1)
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
  () => contractForm.customerId,
  (customerId: string | null) => {
    if (!contractDialogVisible.value || contractDialogMode.value !== 'create') return
    contractForm.contactId = null
    void loadContactOptions(customerId)
  }
)

function handleContractCustomerChange(value: unknown): void {
  contractForm.customerId = normalizeIdValue(value)
}

function handleContractOwnerChange(value: unknown): void {
  contractForm.ownerEmployeeId = normalizeIdValue(value)
}

function openCreateContractDialog(): void {
  if (!perms.add) {
    ElMessage.warning('当前用户没有合同新增权限')
    return
  }
  editSource.value = null
  Object.assign(contractForm, {
    customerId: null,
    contactId: null,
    contractName: '',
    contractType: 'SALES',
    ownerEmployeeId: null,
    sellerNameSnapshot: '',
    currencyCode: 'CNY',
    exchangeRate: '',
    taxIncluded: 0,
    signedDate: '',
    effectiveDate: '',
    expiryDate: '',
    deliveryDate: '',
    paymentTerms: '',
    deliveryTerms: '',
    warrantyTerms: '',
    otherTerms: '',
    remarks: '',
    items: []
  } satisfies ContractFormState)
  addContractItem()
  contactOptions.value = []
  contractDialogMode.value = 'create'
  contractDialogVisible.value = true
  void nextTick(() => contractFormRef.value?.clearValidate())
}

function openEditContractDialog(): void {
  const current = detail.value
  if (!current) return
  if (!perms.edit) {
    ElMessage.warning('当前用户没有合同编辑权限')
    return
  }
  if (current.contractStatus !== 'DRAFT') {
    ElMessage.warning('仅草稿状态的合同可以编辑')
    return
  }
  if (current.version === null || current.version === undefined) {
    ElMessage.warning('合同乐观锁信息缺失，请刷新后重试')
    return
  }
  editSource.value = {
    id: current.id,
    version: current.version,
    customerId: current.customerId ?? null,
    deptId: current.deptId ?? null,
    sourceQuoteId: current.sourceQuoteId ?? null,
    sourceQuoteVersionId: current.sourceQuoteVersionId ?? null
  }
  Object.assign(contractForm, {
    customerId: current.customerId ?? null,
    contactId: current.contactId ?? null,
    contractName: current.contractName || '',
    contractType: current.contractType || 'SALES',
    ownerEmployeeId: current.ownerEmployeeId ?? null,
    sellerNameSnapshot: current.sellerNameSnapshot || '',
    currencyCode: current.currencyCode || 'CNY',
    exchangeRate: toInputString(current.exchangeRate),
    taxIncluded: current.taxIncluded === 1 ? 1 : 0,
    signedDate: current.signedDate || '',
    effectiveDate: current.effectiveDate || '',
    expiryDate: current.expiryDate || '',
    deliveryDate: current.deliveryDate || '',
    paymentTerms: current.paymentTerms || '',
    deliveryTerms: current.deliveryTerms || '',
    warrantyTerms: current.warrantyTerms || '',
    otherTerms: current.otherTerms || '',
    remarks: current.remarks || '',
    items: (current.items || []).map((item: ContractItemVO) => ({
      productId: item.productId || '',
      productCode: item.productCode || '',
      productName: item.productName || '',
      specification: item.specification || '',
      unitCode: item.unitCode || '',
      quantity: toInputString(item.quantity),
      unitPrice: toInputString(item.unitPrice),
      discountRate: toInputString(item.discountRate),
      taxRate: toInputString(item.taxRate),
      deliveryDate: item.deliveryDate || '',
      remarks: item.remarks || ''
    }))
  } satisfies ContractFormState)
  if (contractForm.items.length === 0) {
    addContractItem()
  }
  contractDialogMode.value = 'edit'
  contractDialogVisible.value = true
  void nextTick(() => contractFormRef.value?.clearValidate())
  if (current.customerId) {
    void loadContactOptions(current.customerId)
  }
}

/* -------------------- 本地金额预估（与后端计算器一致，仅供预览） -------------------- */

interface ContractPreviewLine {
  discountAmount: number
  untaxed: number
  tax: number
  total: number
}

function contractPreviewLine(row: ContractItemFormRow): ContractPreviewLine {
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
  if (contractForm.taxIncluded === 1) {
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
  return { discountAmount, untaxed, tax, total }
}

function formatPreviewNumber(value: number): string {
  return Number.isFinite(value) ? value.toFixed(2) : '0.00'
}

const contractPreviewTotals = computed(() => {
  const totals = { discount: 0, untaxed: 0, tax: 0, total: 0 }
  contractForm.items.forEach((row: ContractItemFormRow) => {
    const line = contractPreviewLine(row)
    totals.discount += line.discountAmount
    totals.untaxed += line.untaxed
    totals.tax += line.tax
    totals.total += line.total
  })
  return totals
})

/* -------------------- 校验与请求体 -------------------- */

function validateContractForm(): string | null {
  if (contractDialogMode.value === 'create' && !contractForm.customerId) {
    return '请选择合同客户'
  }
  const contractName = contractForm.contractName.trim()
  if (!contractName) return '请输入合同名称'
  if (contractName.length > 200) return '合同名称不能超过200个字符'
  if (!contractForm.ownerEmployeeId) return '请选择合同负责人'
  const currency = contractForm.currencyCode.trim()
  if (!currency) return '请选择或输入币种'
  if (currency.length > 12) return '币种不能超过12个字符'
  if (contractForm.exchangeRate.trim() !== '') {
    const text = contractForm.exchangeRate.trim()
    if (!DECIMAL_RE.test(text) || toPreviewNumber(text) <= 0) return '汇率必须为大于0的数字'
  }
  if (contractForm.sellerNameSnapshot.trim().length > 200) return '卖方名称不能超过200个字符'
  if (contractForm.paymentTerms.trim().length > 2000) return '付款条件不能超过2000个字符'
  if (contractForm.deliveryTerms.trim().length > 2000) return '交货条件不能超过2000个字符'
  if (contractForm.warrantyTerms.trim().length > 2000) return '质保条款不能超过2000个字符'
  if (contractForm.remarks.trim().length > 1000) return '合同备注不能超过1000个字符'
  if (contractForm.items.length === 0) return '请至少添加一条合同明细'
  for (let index = 0; index < contractForm.items.length; index += 1) {
    const row = contractForm.items[index]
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
      return `${prefix}数量必须为大于0的数字`
    }
    const unitPrice = row.unitPrice.trim()
    if (!DECIMAL_RE.test(unitPrice)) return `${prefix}单价必须为不小于0的数字`
    const discountRate = row.discountRate.trim()
    if (discountRate !== '' && (!DECIMAL_RE.test(discountRate) || toPreviewNumber(discountRate) > 1)) {
      return `${prefix}折扣系数必须在0到1之间`
    }
    const taxRate = row.taxRate.trim()
    if (taxRate !== '' && (!DECIMAL_RE.test(taxRate) || toPreviewNumber(taxRate) > 1)) {
      return `${prefix}税率必须在0到1之间`
    }
    if (row.remarks.trim().length > 500) return `${prefix}明细备注不能超过500个字符`
  }
  return null
}

function buildContractItemInputs(): ContractItemInput[] {
  return contractForm.items.map((row: ContractItemFormRow, index: number) => ({
    lineNo: index + 1,
    productId: row.productId || null,
    productCode: row.productCode.trim(),
    productName: row.productName.trim(),
    specification: trimOrNull(row.specification),
    unitCode: row.unitCode.trim(),
    quantity: row.quantity.trim(),
    unitPrice: row.unitPrice.trim(),
    discountRate: trimOrNull(row.discountRate),
    taxRate: trimOrNull(row.taxRate),
    deliveryDate: trimOrNull(row.deliveryDate),
    remarks: trimOrNull(row.remarks)
  }))
}

function buildContractBasePayload(): ContractCreatePayload {
  const source = editSource.value
  return {
    customerId: contractForm.customerId ?? '',
    contactId: contractForm.contactId || null,
    contractName: contractForm.contractName.trim(),
    contractType: contractForm.contractType || 'SALES',
    deptId: source?.deptId ?? null,
    ownerEmployeeId: contractForm.ownerEmployeeId ?? '',
    sellerNameSnapshot: trimOrNull(contractForm.sellerNameSnapshot),
    currencyCode: contractForm.currencyCode.trim(),
    exchangeRate: trimOrNull(contractForm.exchangeRate),
    taxIncluded: contractForm.taxIncluded === 1 ? 1 : 0,
    signedDate: trimOrNull(contractForm.signedDate),
    effectiveDate: trimOrNull(contractForm.effectiveDate),
    expiryDate: trimOrNull(contractForm.expiryDate),
    deliveryDate: trimOrNull(contractForm.deliveryDate),
    paymentTerms: trimOrNull(contractForm.paymentTerms),
    deliveryTerms: trimOrNull(contractForm.deliveryTerms),
    warrantyTerms: trimOrNull(contractForm.warrantyTerms),
    otherTerms: trimOrNull(contractForm.otherTerms),
    remarks: trimOrNull(contractForm.remarks),
    items: buildContractItemInputs()
  }
}

async function submitContractDialog(): Promise<void> {
  if (contractDialogMode.value === 'create' && !perms.add) {
    ElMessage.warning('当前用户没有合同新增权限')
    return
  }
  if (contractDialogMode.value === 'edit' && !perms.edit) {
    ElMessage.warning('当前用户没有合同编辑权限')
    return
  }
  if (contractSubmitting.value) return
  const formEl = contractFormRef.value
  if (formEl) {
    const basicValid = await formEl.validate().catch(() => false)
    if (!basicValid) return
  }
  const error = validateContractForm()
  if (error) {
    ElMessage.warning(error)
    return
  }
  contractSubmitting.value = true
  try {
    if (contractDialogMode.value === 'create') {
      const payload = buildContractBasePayload()
      const saved = await createContract(payload)
      ElMessage.success('合同创建成功')
      contractDialogVisible.value = false
      await loadList()
      if (saved.id) {
        await openDetailById(saved.id)
      }
    } else {
      const source = editSource.value
      if (!source || source.version === null) {
        ElMessage.warning('合同乐观锁信息缺失，请刷新后重试')
        return
      }
      const payload: ContractUpdatePayload = {
        ...buildContractBasePayload(),
        customerId: source.customerId ?? contractForm.customerId ?? '',
        deptId: source.deptId,
        sourceQuoteId: source.sourceQuoteId,
        sourceQuoteVersionId: source.sourceQuoteVersionId,
        version: source.version
      }
      await updateContract(source.id, payload)
      ElMessage.success('合同草稿已保存')
      contractDialogVisible.value = false
      await refreshAfterMutation()
    }
  } catch (err) {
    ElMessage.error(`保存失败：${errorMessage(err)}`)
  } finally {
    contractSubmitting.value = false
  }
}

/* ==================== 从报价版本创建合同对话框 ==================== */

interface FromQuoteFormState {
  sourceQuoteVersionId: string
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

const fromQuoteDialogVisible = ref(false)
const fromQuoteSubmitting = ref(false)
const fromQuoteFormRef = ref<FormInstance>()
const fromQuoteForm = reactive<FromQuoteFormState>({
  sourceQuoteVersionId: '',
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
const fromQuoteRules: FormRules = {
  sourceQuoteVersionId: [{ required: true, message: '请输入来源报价版本ID', trigger: 'blur' }],
  contractName: [{ required: true, message: '请输入合同名称', trigger: 'blur' }],
  ownerEmployeeId: [{ required: true, message: '请选择合同负责人', trigger: 'change' }]
}
const availability = ref<ContractQuoteVersionVO | null>(null)
const availabilityLoading = ref(false)
const availabilityError = ref('')

function openFromQuoteDialog(): void {
  if (!perms.add) {
    ElMessage.warning('当前用户没有合同新增权限')
    return
  }
  Object.assign(fromQuoteForm, {
    sourceQuoteVersionId: '',
    contractName: '',
    contractType: 'SALES',
    ownerEmployeeId: null,
    sellerNameSnapshot: '',
    signedDate: '',
    effectiveDate: '',
    expiryDate: '',
    deliveryDate: '',
    remarks: ''
  } satisfies FromQuoteFormState)
  availability.value = null
  availabilityError.value = ''
  fromQuoteDialogVisible.value = true
  void nextTick(() => fromQuoteFormRef.value?.clearValidate())
}

function handleFromQuoteOwnerChange(value: unknown): void {
  fromQuoteForm.ownerEmployeeId = normalizeIdValue(value)
}

watch(
  () => fromQuoteForm.sourceQuoteVersionId,
  (value: string, oldValue: string) => {
    if ((value || '').trim() !== (oldValue || '').trim()) {
      availability.value = null
      availabilityError.value = ''
    }
  }
)

async function queryAvailability(): Promise<void> {
  if (!perms.list) {
    ElMessage.warning('当前用户没有合同查询权限')
    return
  }
  const versionId = fromQuoteForm.sourceQuoteVersionId.trim()
  if (!versionId) {
    ElMessage.warning('请输入来源报价版本ID')
    return
  }
  availabilityLoading.value = true
  availabilityError.value = ''
  availability.value = null
  try {
    availability.value = await getQuoteVersionAvailability(versionId)
  } catch (error) {
    availability.value = null
    availabilityError.value = errorMessage(error)
  } finally {
    availabilityLoading.value = false
  }
}

async function submitFromQuote(): Promise<void> {
  if (!perms.add) {
    ElMessage.warning('当前用户没有合同新增权限')
    return
  }
  if (fromQuoteSubmitting.value) return
  const formEl = fromQuoteFormRef.value
  if (!formEl) return
  const valid = await formEl.validate().catch(() => false)
  if (!valid) return
  const versionId = fromQuoteForm.sourceQuoteVersionId.trim()
  if (availability.value && availability.value.versionStatus && availability.value.versionStatus !== 'CONFIRMED') {
    ElMessage.warning('该报价版本状态不是已确认（CONFIRMED），暂不能创建合同')
    return
  }
  const payload: ContractFromQuoteVersionPayload = {
    sourceQuoteVersionId: versionId,
    contractName: fromQuoteForm.contractName.trim(),
    contractType: fromQuoteForm.contractType || 'SALES',
    ownerEmployeeId: fromQuoteForm.ownerEmployeeId ?? '',
    deptId: null,
    sellerNameSnapshot: trimOrNull(fromQuoteForm.sellerNameSnapshot),
    signedDate: trimOrNull(fromQuoteForm.signedDate),
    effectiveDate: trimOrNull(fromQuoteForm.effectiveDate),
    expiryDate: trimOrNull(fromQuoteForm.expiryDate),
    deliveryDate: trimOrNull(fromQuoteForm.deliveryDate),
    remarks: trimOrNull(fromQuoteForm.remarks)
  }
  fromQuoteSubmitting.value = true
  try {
    const saved = await createContractFromQuoteVersion(payload)
    ElMessage.success(`合同创建成功${saved.contractNo ? `：${saved.contractNo}` : ''}`)
    fromQuoteDialogVisible.value = false
    await loadList()
    if (saved.id) {
      await openDetailById(saved.id)
    }
  } catch (error) {
    ElMessage.error(`从报价版本创建合同失败：${errorMessage(error)}`)
  } finally {
    fromQuoteSubmitting.value = false
  }
}

/* ==================== 发起合同变更对话框 ==================== */

interface ChangeExistingRow {
  included: boolean
  changeAction: string
  contractItemId: string
  lineNo: number | null
  productCode: string
  productName: string
  specification: string
  unitCode: string
  oldQuantity: string
  oldUnitPrice: string
  oldDiscountRate: string
  oldTaxRate: string
  oldTotalAmount: string
  newQuantity: string
  newUnitPrice: string
  newDiscountRate: string
  newTaxRate: string
  newDeliveryDate: string
  remarks: string
}

interface ChangeAddRow {
  productCode: string
  productName: string
  specification: string
  unitCode: string
  quantity: string
  unitPrice: string
  discountRate: string
  taxRate: string
  deliveryDate: string
  remarks: string
}

const changeDialogVisible = ref(false)
const changeSubmitting = ref(false)
const changeFormRef = ref<FormInstance>()
const changeForm = reactive({
  changeType: 'AMOUNT',
  changeTitle: '',
  changeReason: '',
  newCurrencyCode: '',
  effectiveDate: '',
  remarks: ''
})
const changeFormRules: FormRules = {
  changeType: [{ required: true, message: '请选择变更类型', trigger: 'change' }],
  changeTitle: [{ required: true, message: '请输入变更标题', trigger: 'blur' }],
  changeReason: [{ required: true, message: '请输入变更原因', trigger: 'blur' }]
}
const changeExistingRows = ref<ChangeExistingRow[]>([])
const changeAddRows = ref<ChangeAddRow[]>([])

function openChangeDialog(): void {
  const current = detail.value
  if (!current) return
  if (!perms.change) {
    ElMessage.warning('当前用户没有合同变更权限')
    return
  }
  if (current.contractStatus !== 'ACTIVE') {
    ElMessage.warning('仅生效中的合同可以发起变更')
    return
  }
  Object.assign(changeForm, {
    changeType: 'AMOUNT',
    changeTitle: '',
    changeReason: '',
    newCurrencyCode: current.currencyCode || '',
    effectiveDate: '',
    remarks: ''
  })
  changeExistingRows.value = (current.items || []).map((item: ContractItemVO) => ({
    included: false,
    changeAction: 'UPDATE',
    contractItemId: item.id || '',
    lineNo: item.lineNo ?? null,
    productCode: item.productCode || '',
    productName: item.productName || '',
    specification: item.specification || '',
    unitCode: item.unitCode || '',
    oldQuantity: toInputString(item.quantity),
    oldUnitPrice: toInputString(item.unitPrice),
    oldDiscountRate: toInputString(item.discountRate),
    oldTaxRate: toInputString(item.taxRate),
    oldTotalAmount: toInputString(item.totalAmount),
    newQuantity: toInputString(item.quantity),
    newUnitPrice: toInputString(item.unitPrice),
    newDiscountRate: toInputString(item.discountRate),
    newTaxRate: toInputString(item.taxRate),
    newDeliveryDate: item.deliveryDate || '',
    remarks: item.remarks || ''
  }))
  changeAddRows.value = []
  changeDialogVisible.value = true
  void nextTick(() => changeFormRef.value?.clearValidate())
}

function addChangeAddRow(): void {
  changeAddRows.value.push({
    productCode: '',
    productName: '',
    specification: '',
    unitCode: '',
    quantity: '',
    unitPrice: '',
    discountRate: '',
    taxRate: '',
    deliveryDate: '',
    remarks: ''
  })
}

function removeChangeAddRow(index: number): void {
  changeAddRows.value.splice(index, 1)
}

function validateChangeForm(): string | null {
  if (!changeForm.changeType) return '请选择变更类型'
  const title = changeForm.changeTitle.trim()
  if (!title) return '请输入变更标题'
  if (title.length > 200) return '变更标题不能超过200个字符'
  const reason = changeForm.changeReason.trim()
  if (!reason) return '请输入变更原因'
  if (reason.length > 1000) return '变更原因不能超过1000个字符'
  if (changeForm.remarks.trim().length > 1000) return '变更备注不能超过1000个字符'

  const included = changeExistingRows.value.filter((row: ChangeExistingRow) => row.included)
  for (const row of included) {
    const prefix = `明细「${row.productName || row.lineNo || row.contractItemId}」：`
    if (!row.contractItemId) return `${prefix}缺少明细ID，无法纳入变更`
    if (row.changeAction === 'UPDATE') {
      const quantity = row.newQuantity.trim()
      if (!DECIMAL_RE.test(quantity) || toPreviewNumber(quantity) <= 0) {
        return `${prefix}变更后数量必须为大于0的数字`
      }
      const unitPrice = row.newUnitPrice.trim()
      if (!DECIMAL_RE.test(unitPrice)) return `${prefix}变更后单价必须为不小于0的数字`
      const discount = row.newDiscountRate.trim()
      if (discount !== '' && (!DECIMAL_RE.test(discount) || toPreviewNumber(discount) > 1)) {
        return `${prefix}变更后折扣系数必须在0到1之间`
      }
      const tax = row.newTaxRate.trim()
      if (tax !== '' && (!DECIMAL_RE.test(tax) || toPreviewNumber(tax) > 1)) {
        return `${prefix}变更后税率必须在0到1之间`
      }
      if (row.remarks.trim().length > 500) return `${prefix}备注不能超过500个字符`
    }
  }

  for (let index = 0; index < changeAddRows.value.length; index += 1) {
    const row = changeAddRows.value[index]
    const prefix = `新增明细第 ${index + 1} 行：`
    if (!row.productCode.trim()) return `${prefix}产品编码不能为空`
    if (row.productCode.trim().length > 64) return `${prefix}产品编码不能超过64个字符`
    if (!row.productName.trim()) return `${prefix}产品名称不能为空`
    if (row.productName.trim().length > 200) return `${prefix}产品名称不能超过200个字符`
    if (row.specification.trim().length > 500) return `${prefix}规格型号不能超过500个字符`
    if (!row.unitCode.trim()) return `${prefix}计量单位不能为空`
    if (row.unitCode.trim().length > 32) return `${prefix}计量单位不能超过32个字符`
    const quantity = row.quantity.trim()
    if (!DECIMAL_RE.test(quantity) || toPreviewNumber(quantity) <= 0) {
      return `${prefix}数量必须为大于0的数字`
    }
    const unitPrice = row.unitPrice.trim()
    if (!DECIMAL_RE.test(unitPrice)) return `${prefix}单价必须为不小于0的数字`
    const discount = row.discountRate.trim()
    if (discount !== '' && (!DECIMAL_RE.test(discount) || toPreviewNumber(discount) > 1)) {
      return `${prefix}折扣系数必须在0到1之间`
    }
    const tax = row.taxRate.trim()
    if (tax !== '' && (!DECIMAL_RE.test(tax) || toPreviewNumber(tax) > 1)) {
      return `${prefix}税率必须在0到1之间`
    }
    if (row.remarks.trim().length > 500) return `${prefix}备注不能超过500个字符`
  }

  if (included.length === 0 && changeAddRows.value.length === 0) {
    return '请至少选择或新增一条变更明细'
  }
  return null
}

async function submitChangeDialog(): Promise<void> {
  if (!perms.change) {
    ElMessage.warning('当前用户没有合同变更权限')
    return
  }
  if (changeSubmitting.value) return
  const current = detail.value
  const formEl = changeFormRef.value
  if (!current || !formEl) return
  const valid = await formEl.validate().catch(() => false)
  if (!valid) return
  const error = validateChangeForm()
  if (error) {
    ElMessage.warning(error)
    return
  }
  const items: ContractChangeItemInput[] = []
  changeExistingRows.value
    .filter((row: ChangeExistingRow) => row.included)
    .forEach((row: ChangeExistingRow) => {
      if (row.changeAction === 'REMOVE') {
        items.push({ changeAction: 'REMOVE', contractItemId: row.contractItemId })
        return
      }
      items.push({
        changeAction: 'UPDATE',
        contractItemId: row.contractItemId,
        newProductCode: row.productCode || null,
        newProductName: row.productName || null,
        newSpecification: trimOrNull(row.specification),
        newUnitCode: row.unitCode || null,
        newQuantity: row.newQuantity.trim(),
        newUnitPrice: row.newUnitPrice.trim(),
        newDiscountRate: trimOrNull(row.newDiscountRate),
        newTaxRate: trimOrNull(row.newTaxRate),
        newDeliveryDate: trimOrNull(row.newDeliveryDate),
        remarks: trimOrNull(row.remarks)
      })
    })
  changeAddRows.value.forEach((row: ChangeAddRow) => {
    items.push({
      changeAction: 'ADD',
      newProductCode: row.productCode.trim(),
      newProductName: row.productName.trim(),
      newSpecification: trimOrNull(row.specification),
      newUnitCode: row.unitCode.trim(),
      newQuantity: row.quantity.trim(),
      newUnitPrice: row.unitPrice.trim(),
      newDiscountRate: trimOrNull(row.discountRate),
      newTaxRate: trimOrNull(row.taxRate),
      newDeliveryDate: trimOrNull(row.deliveryDate),
      remarks: trimOrNull(row.remarks)
    })
  })
  const payload: ContractChangeCreatePayload = {
    version: current.version ?? null,
    changeType: changeForm.changeType,
    changeTitle: changeForm.changeTitle.trim(),
    changeReason: changeForm.changeReason.trim(),
    newCurrencyCode: trimOrNull(changeForm.newCurrencyCode),
    effectiveDate: trimOrNull(changeForm.effectiveDate),
    remarks: trimOrNull(changeForm.remarks),
    items
  }
  changeSubmitting.value = true
  try {
    await createContractChange(current.id, payload)
    ElMessage.success('合同变更单已创建，变更状态以服务端返回为准')
    changeDialogVisible.value = false
    activeTab.value = 'changes'
    await refreshAfterMutation()
  } catch (err) {
    ElMessage.error(`发起变更失败：${errorMessage(err)}`)
  } finally {
    changeSubmitting.value = false
  }
}

onMounted(() => {
  void loadList()
})
</script>

<template>
  <div class="app-container crm-contract-page">
    <el-card shadow="never" class="filter-card">
      <el-form :model="query" label-width="96px" class="filter-form" @submit.prevent>
        <el-row :gutter="12">
          <el-col :xs="24" :sm="12" :md="6" :lg="6">
            <el-form-item label="关键字">
              <el-input
                v-model="query.keyword"
                placeholder="合同编号/名称/客户等"
                clearable
                @keyup.enter="handleQuery"
              />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12" :md="6" :lg="6">
            <el-form-item label="合同编号">
              <el-input
                v-model="query.contractNo"
                placeholder="请输入合同编号"
                clearable
                @keyup.enter="handleQuery"
              />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12" :md="6" :lg="6">
            <el-form-item label="合同名称">
              <el-input
                v-model="query.contractName"
                placeholder="请输入合同名称"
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
            <el-form-item label="合同状态">
              <el-select v-model="query.contractStatus" placeholder="全部" clearable style="width: 100%">
                <el-option
                  v-for="opt in contractStatusOptions"
                  :key="opt.value"
                  :label="opt.label"
                  :value="opt.value"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12" :md="6" :lg="6">
            <el-form-item label="合同类型">
              <el-select v-model="query.contractType" placeholder="全部" clearable style="width: 100%">
                <el-option
                  v-for="opt in contractTypeOptions"
                  :key="opt.value"
                  :label="opt.label"
                  :value="opt.value"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12" :md="8" :lg="8">
            <el-form-item label="来源报价版本">
              <el-input
                v-model="query.sourceQuoteVersionId"
                placeholder="来源报价版本ID"
                clearable
                @keyup.enter="handleQuery"
              />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12" :md="16" :lg="16">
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
        <div class="table-toolbar__title">合同列表</div>
        <div class="table-toolbar__actions">
          <el-button v-if="perms.add" type="primary" plain icon="Plus" @click="openCreateContractDialog">
            新建合同
          </el-button>
          <el-button v-if="perms.add" plain icon="DocumentAdd" @click="openFromQuoteDialog">
            从报价版本创建
          </el-button>
        </div>
      </div>

      <el-alert
        v-if="listError"
        :title="`合同列表加载失败：${listError}`"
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
        :empty-text="listLoading ? '加载中...' : '暂无合同数据'"
      >
        <el-table-column label="合同编号" min-width="140" show-overflow-tooltip>
          <template #default="{ row }">{{ formatText(row.contractNo) }}</template>
        </el-table-column>
        <el-table-column label="合同名称" min-width="170" show-overflow-tooltip>
          <template #default="{ row }">{{ formatText(row.contractName) }}</template>
        </el-table-column>
        <el-table-column label="客户" min-width="150" show-overflow-tooltip>
          <template #default="{ row }">{{ formatText(row.customerNameSnapshot) }}</template>
        </el-table-column>
        <el-table-column label="合同状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="contractStatusTagType(row.contractStatus)" size="small">
              {{ contractStatusLabel(row.contractStatus) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="业务版本" width="84" align="center">
          <template #default="{ row }">V{{ row.contractVersion ?? '-' }}</template>
        </el-table-column>
        <el-table-column label="合同金额" min-width="140" align="right">
          <template #default="{ row }">
            <span :title="`原始金额：${formatAmount(row.originalAmount, row.currencyCode)}`">
              {{ formatAmount(row.currentAmount, row.currencyCode) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="生效日期" width="104">
          <template #default="{ row }">{{ formatText(row.effectiveDate) }}</template>
        </el-table-column>
        <el-table-column label="到期日期" width="104">
          <template #default="{ row }">{{ formatText(row.expiryDate) }}</template>
        </el-table-column>
        <el-table-column label="来源报价版本" min-width="150" show-overflow-tooltip>
          <template #default="{ row }">{{ formatText(row.sourceQuoteVersionId) }}</template>
        </el-table-column>
        <el-table-column label="负责人" width="110" show-overflow-tooltip>
          <template #default="{ row }">{{ ownerLabel(row.ownerEmployeeId) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="80" fixed="right" align="center">
          <template #default="{ row }">
            <div class="row-actions">
              <el-button v-if="perms.list" link type="primary" size="small" @click="openDetail(row)">详情</el-button>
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

    <!-- 合同详情抽屉 -->
    <el-drawer
      v-model="detailVisible"
      :title="detailDrawerTitle"
      size="1120px"
      destroy-on-close
      :close-on-click-modal="false"
      append-to-body
      @closed="handleDetailClosed"
    >
      <div v-loading="detailLoading" class="detail-body">
        <el-alert
          v-if="detailError"
          :title="`合同详情加载失败：${detailError}`"
          type="error"
          show-icon
          :closable="false"
          class="detail-error"
        >
          <template #default>
            <el-button link type="primary" @click="retryLoadDetail">重试</el-button>
          </template>
        </el-alert>

        <template v-if="detail && detail.id">
          <div class="detail-header">
            <div class="detail-header__main">
              <span class="detail-no">{{ formatText(detail.contractNo) }}</span>
              <el-tag :type="contractStatusTagType(detail.contractStatus)" size="small">
                {{ contractStatusLabel(detail.contractStatus) }}
              </el-tag>
              <el-tag type="info" size="small">业务版本 V{{ detail.contractVersion ?? '-' }}</el-tag>
              <span class="detail-name">{{ formatText(detail.contractName) }}</span>
            </div>
            <div class="detail-header__actions">
              <el-button v-if="canAction('EDIT')" size="small" type="primary" plain @click="openEditContractDialog">
                编辑
              </el-button>
              <el-button v-if="canAction('SUBMIT')" size="small" type="primary" @click="openActionDialog('SUBMIT')">
                提交审批
              </el-button>
              <el-button v-if="canAction('APPROVE')" size="small" type="success" @click="openActionDialog('APPROVE')">
                审批通过
              </el-button>
              <el-button v-if="canAction('REJECT')" size="small" type="danger" plain @click="openActionDialog('REJECT')">
                驳回
              </el-button>
              <el-button v-if="canAction('ACTIVATE')" size="small" type="primary" @click="openActivateDialog">
                合同生效
              </el-button>
              <el-button v-if="canAction('CHANGE')" size="small" type="warning" plain @click="openChangeDialog">
                发起变更
              </el-button>
            </div>
          </div>

          <el-tabs v-model="activeTab" class="detail-tabs">
            <el-tab-pane label="基本信息" name="basic">
              <el-descriptions :column="3" border size="small" class="detail-desc">
                <el-descriptions-item label="合同编号">{{ formatText(detail.contractNo) }}</el-descriptions-item>
                <el-descriptions-item label="合同名称">{{ formatText(detail.contractName) }}</el-descriptions-item>
                <el-descriptions-item label="合同类型">{{ contractTypeLabel(detail.contractType) }}</el-descriptions-item>
                <el-descriptions-item label="合同状态">
                  <el-tag :type="contractStatusTagType(detail.contractStatus)" size="small">
                    {{ contractStatusLabel(detail.contractStatus) }}
                  </el-tag>
                </el-descriptions-item>
                <el-descriptions-item label="业务版本">V{{ detail.contractVersion ?? '-' }}</el-descriptions-item>
                <el-descriptions-item label="负责人">{{ ownerLabel(detail.ownerEmployeeId) }}</el-descriptions-item>
                <el-descriptions-item label="客户名称">{{ formatText(detail.customerNameSnapshot) }}</el-descriptions-item>
                <el-descriptions-item label="客户ID">{{ formatText(detail.customerId) }}</el-descriptions-item>
                <el-descriptions-item label="客户联系人">{{ formatText(detail.customerContactNameSnapshot) }}</el-descriptions-item>
                <el-descriptions-item label="客户税号">{{ formatText(detail.customerTaxpayerNoSnapshot) }}</el-descriptions-item>
                <el-descriptions-item label="卖方名称">{{ formatText(detail.sellerNameSnapshot) }}</el-descriptions-item>
                <el-descriptions-item label="联系人ID">{{ formatText(detail.contactId) }}</el-descriptions-item>
                <el-descriptions-item label="币种">{{ formatText(detail.currencyCode) }}</el-descriptions-item>
                <el-descriptions-item label="汇率">{{ formatText(detail.exchangeRate) }}</el-descriptions-item>
                <el-descriptions-item label="含税方式">
                  {{ detail.taxIncluded === 1 ? '含税' : detail.taxIncluded === 0 ? '不含税' : '—' }}
                </el-descriptions-item>
                <el-descriptions-item label="原始金额">
                  {{ formatAmount(detail.originalAmount, detail.currencyCode) }}
                </el-descriptions-item>
                <el-descriptions-item label="当前金额">
                  <b>{{ formatAmount(detail.currentAmount, detail.currencyCode) }}</b>
                </el-descriptions-item>
                <el-descriptions-item label="正式合同文件ID">
                  {{ formatText(detail.signedContractFileId) }}
                </el-descriptions-item>
                <el-descriptions-item label="签订日期">{{ formatText(detail.signedDate) }}</el-descriptions-item>
                <el-descriptions-item label="签订时间">{{ formatDateTime(detail.signedAt) }}</el-descriptions-item>
                <el-descriptions-item label="生效日期">{{ formatText(detail.effectiveDate) }}</el-descriptions-item>
                <el-descriptions-item label="到期日期">{{ formatText(detail.expiryDate) }}</el-descriptions-item>
                <el-descriptions-item label="交付日期">{{ formatText(detail.deliveryDate) }}</el-descriptions-item>
                <el-descriptions-item label="来源报价ID">{{ formatText(detail.sourceQuoteId) }}</el-descriptions-item>
                <el-descriptions-item label="来源报价版本ID">{{ formatText(detail.sourceQuoteVersionId) }}</el-descriptions-item>
                <el-descriptions-item label="最近变更序号">{{ formatText(detail.lastChangeNo) }}</el-descriptions-item>
                <el-descriptions-item label="创建时间">{{ formatDateTime(detail.createTime) }}</el-descriptions-item>
                <el-descriptions-item label="更新时间">{{ formatDateTime(detail.updateTime) }}</el-descriptions-item>
                <el-descriptions-item label="完成时间">{{ formatDateTime(detail.completedAt) }}</el-descriptions-item>
                <el-descriptions-item label="终止时间">{{ formatDateTime(detail.terminatedAt) }}</el-descriptions-item>
                <el-descriptions-item label="终止原因">{{ formatText(detail.terminationReason) }}</el-descriptions-item>
                <el-descriptions-item label="付款条件" :span="3">{{ formatText(detail.paymentTerms) }}</el-descriptions-item>
                <el-descriptions-item label="交货条件" :span="3">{{ formatText(detail.deliveryTerms) }}</el-descriptions-item>
                <el-descriptions-item label="质保条款" :span="3">{{ formatText(detail.warrantyTerms) }}</el-descriptions-item>
                <el-descriptions-item label="其他条款" :span="3">{{ formatText(detail.otherTerms) }}</el-descriptions-item>
                <el-descriptions-item label="合同备注" :span="3">{{ formatText(detail.remarks) }}</el-descriptions-item>
              </el-descriptions>

              <template v-if="detail.sourceQuoteVersion">
                <div class="section-title">来源报价版本信息</div>
                <el-descriptions :column="3" border size="small" class="detail-desc">
                  <el-descriptions-item label="报价单号">{{ formatText(detail.sourceQuoteVersion.quoteNo) }}</el-descriptions-item>
                  <el-descriptions-item label="报价版本">
                    V{{ detail.sourceQuoteVersion.versionNo ?? '-' }}（{{ formatText(detail.sourceQuoteVersion.versionCode) }}）
                  </el-descriptions-item>
                  <el-descriptions-item label="版本状态">
                    <el-tag :type="quoteVersionStatusTagType(detail.sourceQuoteVersion.versionStatus)" size="small">
                      {{ quoteVersionStatusLabel(detail.sourceQuoteVersion.versionStatus) }}
                    </el-tag>
                  </el-descriptions-item>
                  <el-descriptions-item label="版本总额">
                    {{ formatAmount(detail.sourceQuoteVersion.totalAmount, detail.sourceQuoteVersion.currencyCode) }}
                  </el-descriptions-item>
                  <el-descriptions-item label="已占用金额">
                    {{ formatAmount(detail.sourceQuoteVersion.occupiedAmount, detail.sourceQuoteVersion.currencyCode) }}
                  </el-descriptions-item>
                  <el-descriptions-item label="剩余可转金额">
                    {{ formatAmount(detail.sourceQuoteVersion.remainingAmount, detail.sourceQuoteVersion.currencyCode) }}
                  </el-descriptions-item>
                  <el-descriptions-item label="有效期">
                    {{ formatText(detail.sourceQuoteVersion.validFrom) }} ~ {{ formatText(detail.sourceQuoteVersion.validUntil) }}
                  </el-descriptions-item>
                </el-descriptions>
              </template>
            </el-tab-pane>

            <el-tab-pane label="合同明细" name="items">
              <el-table :data="detail.items" border size="small" empty-text="暂无合同明细">
                <el-table-column label="序号" width="54" align="center">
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
                <el-table-column label="单位" width="66" align="center">
                  <template #default="{ row }">{{ formatText(row.unitCode) }}</template>
                </el-table-column>
                <el-table-column label="数量" width="88" align="right">
                  <template #default="{ row }">{{ formatText(row.quantity) }}</template>
                </el-table-column>
                <el-table-column label="单价" width="98" align="right">
                  <template #default="{ row }">{{ formatText(row.unitPrice) }}</template>
                </el-table-column>
                <el-table-column label="折扣系数" width="82" align="right">
                  <template #default="{ row }">{{ formatText(row.discountRate) }}</template>
                </el-table-column>
                <el-table-column label="税率" width="74" align="right">
                  <template #default="{ row }">{{ formatText(row.taxRate) }}</template>
                </el-table-column>
                <el-table-column label="折扣金额" width="98" align="right">
                  <template #default="{ row }">{{ formatText(row.discountAmount) }}</template>
                </el-table-column>
                <el-table-column label="未税金额" width="98" align="right">
                  <template #default="{ row }">{{ formatText(row.untaxedAmount) }}</template>
                </el-table-column>
                <el-table-column label="税额" width="90" align="right">
                  <template #default="{ row }">{{ formatText(row.taxAmount) }}</template>
                </el-table-column>
                <el-table-column label="含税金额" width="110" align="right">
                  <template #default="{ row }">{{ formatText(row.totalAmount) }}</template>
                </el-table-column>
                <el-table-column label="交付日期" width="104">
                  <template #default="{ row }">{{ formatText(row.deliveryDate) }}</template>
                </el-table-column>
                <el-table-column label="备注" min-width="120" show-overflow-tooltip>
                  <template #default="{ row }">{{ formatText(row.remarks) }}</template>
                </el-table-column>
              </el-table>
              <div class="amount-summary">
                <span>原始金额：{{ formatAmount(detail.originalAmount, detail.currencyCode) }}</span>
                <span>当前金额：<b>{{ formatAmount(detail.currentAmount, detail.currencyCode) }}</b></span>
              </div>
            </el-tab-pane>

            <el-tab-pane label="审批记录" name="approvals">
              <el-table :data="detail.approvals" border size="small" empty-text="暂无审批记录">
                <el-table-column label="轮次" width="60" align="center">
                  <template #default="{ row }">{{ row.approvalRound ?? '—' }}</template>
                </el-table-column>
                <el-table-column label="对象" width="82" align="center">
                  <template #default="{ row }">{{ row.changeId ? '合同变更' : '合同' }}</template>
                </el-table-column>
                <el-table-column label="动作" width="84" align="center">
                  <template #default="{ row }">
                    <el-tag :type="contractApprovalActionTagType(row.approvalAction)" size="small">
                      {{ approvalActionLabel(row.approvalAction) }}
                    </el-tag>
                  </template>
                </el-table-column>
                <el-table-column label="审批层级" width="80" align="center">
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

            <el-tab-pane label="变更记录" name="changes">
              <div class="section-header">
                <div class="section-title">合同变更记录</div>
                <div class="section-actions">
                  <el-button size="small" :loading="changesLoading" @click="loadChanges">刷新</el-button>
                </div>
              </div>
              <el-alert
                type="info"
                :closable="false"
                show-icon
                class="detail-tip"
                title="变更单需先提交审批，审批通过后方可应用；应用后将更新合同明细并生成新的合同业务版本，最终金额以服务端计算为准。"
              />
              <el-alert
                v-if="changesError"
                :title="`变更记录加载失败：${changesError}`"
                type="error"
                show-icon
                :closable="false"
                class="list-error"
              >
                <template #default>
                  <el-button link type="primary" @click="loadChanges">重试</el-button>
                </template>
              </el-alert>
              <el-table
                v-loading="changesLoading"
                :data="changes"
                border
                size="small"
                row-key="id"
                :empty-text="changesLoading ? '加载中...' : '暂无变更记录'"
              >
                <el-table-column type="expand">
                  <template #default="{ row }">
                    <div class="change-items-wrap">
                      <el-table :data="row.items || []" border size="small" empty-text="暂无变更明细">
                        <el-table-column label="变更方式" width="92" align="center">
                          <template #default="{ row: item }">
                            <el-tag :type="contractChangeActionTagType(item.changeAction)" size="small">
                              {{ changeActionLabel(item.changeAction) }}
                            </el-tag>
                          </template>
                        </el-table-column>
                        <el-table-column label="产品编码" min-width="110" show-overflow-tooltip>
                          <template #default="{ row: item }">
                            {{ formatText(item.newProductCode || item.oldProductCode) }}
                          </template>
                        </el-table-column>
                        <el-table-column label="产品名称" min-width="150" show-overflow-tooltip>
                          <template #default="{ row: item }">
                            {{ formatText(item.newProductName || item.oldProductName) }}
                          </template>
                        </el-table-column>
                        <el-table-column label="规格型号" min-width="100" show-overflow-tooltip>
                          <template #default="{ row: item }">
                            {{ formatText(item.newSpecification || item.oldSpecification) }}
                          </template>
                        </el-table-column>
                        <el-table-column label="单位" width="64" align="center">
                          <template #default="{ row: item }">
                            {{ formatText(item.newUnitCode || item.oldUnitCode) }}
                          </template>
                        </el-table-column>
                        <el-table-column label="数量" width="90" align="right">
                          <template #default="{ row: item }">
                            {{ formatText(item.newQuantity ?? item.oldQuantity) }}
                          </template>
                        </el-table-column>
                        <el-table-column label="单价" width="96" align="right">
                          <template #default="{ row: item }">
                            {{ formatText(item.newUnitPrice ?? item.oldUnitPrice) }}
                          </template>
                        </el-table-column>
                        <el-table-column label="折扣系数" width="84" align="right">
                          <template #default="{ row: item }">
                            {{ formatText(item.newDiscountRate ?? item.oldDiscountRate) }}
                          </template>
                        </el-table-column>
                        <el-table-column label="税率" width="74" align="right">
                          <template #default="{ row: item }">
                            {{ formatText(item.newTaxRate ?? item.oldTaxRate) }}
                          </template>
                        </el-table-column>
                        <el-table-column label="含税金额" width="110" align="right">
                          <template #default="{ row: item }">
                            {{ formatText(item.newTotalAmount ?? item.oldTotalAmount) }}
                          </template>
                        </el-table-column>
                        <el-table-column label="交付日期" width="104">
                          <template #default="{ row: item }">
                            {{ formatText(item.newDeliveryDate || item.oldDeliveryDate) }}
                          </template>
                        </el-table-column>
                        <el-table-column label="备注" min-width="120" show-overflow-tooltip>
                          <template #default="{ row: item }">{{ formatText(item.remarks) }}</template>
                        </el-table-column>
                      </el-table>
                    </div>
                  </template>
                </el-table-column>
                <el-table-column label="变更单号" min-width="140" show-overflow-tooltip>
                  <template #default="{ row }">{{ formatText(row.changeNo) }}</template>
                </el-table-column>
                <el-table-column label="序号" width="60" align="center">
                  <template #default="{ row }">{{ row.changeSeq ?? '—' }}</template>
                </el-table-column>
                <el-table-column label="变更类型" width="94" align="center">
                  <template #default="{ row }">{{ changeTypeLabel(row.changeType) }}</template>
                </el-table-column>
                <el-table-column label="变更标题" min-width="140" show-overflow-tooltip>
                  <template #default="{ row }">{{ formatText(row.changeTitle) }}</template>
                </el-table-column>
                <el-table-column label="变更原因" min-width="160" show-overflow-tooltip>
                  <template #default="{ row }">{{ formatText(row.changeReason) }}</template>
                </el-table-column>
                <el-table-column label="合同版本" width="110" align="center">
                  <template #default="{ row }">
                    V{{ row.contractVersionBefore ?? '-' }} → V{{ row.contractVersionAfter ?? '-' }}
                  </template>
                </el-table-column>
                <el-table-column label="变更金额" min-width="150" align="right">
                  <template #default="{ row }">
                    {{ formatAmount(row.oldAmount, row.oldCurrencyCode) }}
                    →
                    {{ formatAmount(row.newAmount, row.newCurrencyCode) }}
                  </template>
                </el-table-column>
                <el-table-column label="变更状态" width="96" align="center">
                  <template #default="{ row }">
                    <el-tag :type="contractChangeStatusTagType(row.changeStatus)" size="small">
                      {{ changeStatusLabel(row.changeStatus) }}
                    </el-tag>
                  </template>
                </el-table-column>
                <el-table-column label="提交时间" width="150">
                  <template #default="{ row }">{{ formatDateTime(row.submittedAt) }}</template>
                </el-table-column>
                <el-table-column label="批准时间" width="150">
                  <template #default="{ row }">{{ formatDateTime(row.approvedAt) }}</template>
                </el-table-column>
                <el-table-column label="应用时间" width="150">
                  <template #default="{ row }">{{ formatDateTime(row.appliedAt) }}</template>
                </el-table-column>
                <el-table-column label="操作" width="210" align="center" fixed="right">
                  <template #default="{ row }">
                    <el-button
                      v-if="canSubmitChange(row)"
                      link
                      type="primary"
                      size="small"
                      @click="openChangeActionDialog(row, 'SUBMIT')"
                    >
                      提交审批
                    </el-button>
                    <el-button
                      v-if="canApproveChange(row)"
                      link
                      type="success"
                      size="small"
                      @click="openChangeActionDialog(row, 'APPROVE')"
                    >
                      通过
                    </el-button>
                    <el-button
                      v-if="canApproveChange(row)"
                      link
                      type="danger"
                      size="small"
                      @click="openChangeActionDialog(row, 'REJECT')"
                    >
                      驳回
                    </el-button>
                    <el-button
                      v-if="canApplyChange(row)"
                      link
                      type="primary"
                      size="small"
                      :loading="applyingChangeId === row.id"
                      :disabled="applyingChangeId !== null && applyingChangeId !== row.id"
                      @click="handleApplyChange(row)"
                    >
                      应用变更
                    </el-button>
                    <span v-if="!canOperateChange(row)">—</span>
                  </template>
                </el-table-column>
              </el-table>
            </el-tab-pane>

            <el-tab-pane label="附件/签署文件" name="files" lazy>
              <div class="section-header">
                <div class="section-title">签署文件信息</div>
              </div>
              <el-alert
                type="info"
                :closable="false"
                show-icon
                class="detail-tip"
                title="合同生效（activate）时需提交/校验正式合同文件ID与签订日期；草稿状态可在此维护合同附件。"
              />
              <el-descriptions :column="2" border size="small" class="detail-desc">
                <el-descriptions-item label="正式合同文件ID">
                  {{ formatText(detail.signedContractFileId) }}
                </el-descriptions-item>
                <el-descriptions-item label="签订日期">
                  {{ formatText(detail.signedDate) }}
                </el-descriptions-item>
              </el-descriptions>
              <FileAttachment
                v-if="attachmentVisible"
                business-type="CRM_CONTRACT"
                :business-id="attachmentBusinessId"
                attachment-type="ATTACHMENT"
                :readonly="!canManageAttachment"
                :show-upload="canManageAttachment"
                title="合同附件"
                empty-text="暂无合同附件"
              />
            </el-tab-pane>
          </el-tabs>
        </template>

        <el-empty v-else-if="!detailLoading && !detailError" description="暂无合同详情" />
      </div>
    </el-drawer>

    <!-- 新建/编辑合同对话框 -->
    <el-dialog
      v-model="contractDialogVisible"
      :title="contractDialogTitle"
      width="1160px"
      top="4vh"
      destroy-on-close
      :close-on-click-modal="false"
      append-to-body
    >
      <el-alert
        v-if="contractDialogMode === 'edit'"
        type="info"
        :closable="false"
        show-icon
        class="dialog-alert"
        title="仅草稿状态合同可编辑；编辑时不允许修改合同所属客户与来源报价，修改后金额由服务端按明细重新计算。"
      />
      <el-form ref="contractFormRef" :model="contractForm" :rules="contractFormRules" label-width="96px">
        <div class="section-title">基本信息</div>
        <el-row :gutter="12">
          <el-col :span="8">
            <el-form-item label="合同客户" prop="customerId">
              <RemoteSelect
                :model-value="contractForm.customerId"
                :loader="quoteCustomerSelectorLoader"
                :disabled="contractDialogMode === 'edit'"
                placeholder="搜索客户名称/编码"
                @update:model-value="handleContractCustomerChange"
              />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="客户联系人">
              <el-select
                v-model="contractForm.contactId"
                :loading="contactLoading"
                :disabled="!contractForm.customerId"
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
            <el-form-item label="合同名称" prop="contractName">
              <el-input v-model="contractForm.contractName" maxlength="200" placeholder="请输入合同名称" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="合同类型">
              <el-select v-model="contractForm.contractType" placeholder="请选择" style="width: 100%">
                <el-option
                  v-for="opt in contractTypeOptions"
                  :key="opt.value"
                  :label="opt.label"
                  :value="opt.value"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="合同负责人" prop="ownerEmployeeId">
              <EmployeeSelect
                :model-value="contractForm.ownerEmployeeId"
                placeholder="请选择合同负责人"
                @update:model-value="handleContractOwnerChange"
              />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="卖方名称">
              <el-input v-model="contractForm.sellerNameSnapshot" maxlength="200" placeholder="选填，卖方名称快照" clearable />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="币种" prop="currencyCode">
              <el-select
                v-model="contractForm.currencyCode"
                filterable
                allow-create
                default-first-option
                placeholder="请选择或输入币种"
                style="width: 100%"
              >
                <el-option
                  v-for="opt in CONTRACT_CURRENCY_OPTIONS"
                  :key="opt.value"
                  :label="opt.label"
                  :value="opt.value"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="汇率">
              <el-input v-model="contractForm.exchangeRate" placeholder="选填，需大于0，如 7.2" clearable />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="含税方式">
              <el-select v-model="contractForm.taxIncluded" style="width: 100%">
                <el-option label="不含税" :value="0" />
                <el-option label="含税" :value="1" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="签订日期">
              <el-date-picker
                v-model="contractForm.signedDate"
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
                v-model="contractForm.effectiveDate"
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
                v-model="contractForm.expiryDate"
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
                v-model="contractForm.deliveryDate"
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
                v-model="contractForm.remarks"
                type="textarea"
                :rows="2"
                maxlength="1000"
                show-word-limit
                placeholder="选填"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="付款条件">
              <el-input v-model="contractForm.paymentTerms" type="textarea" :rows="2" maxlength="2000" placeholder="选填" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="交货条件">
              <el-input v-model="contractForm.deliveryTerms" type="textarea" :rows="2" maxlength="2000" placeholder="选填" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="质保条款">
              <el-input v-model="contractForm.warrantyTerms" type="textarea" :rows="2" maxlength="2000" placeholder="选填" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="其他条款">
              <el-input v-model="contractForm.otherTerms" type="textarea" :rows="2" placeholder="选填" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>

      <div class="section-header">
        <div class="section-title">合同明细</div>
        <div class="section-actions">
          <el-button size="small" type="primary" plain icon="Plus" @click="addContractItem">添加明细</el-button>
        </div>
      </div>
      <el-table :data="contractForm.items" border size="small" class="item-edit-table">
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
        <el-table-column label="单位*" width="80">
          <template #default="{ row }">
            <el-input v-model="row.unitCode" maxlength="32" placeholder="单位" />
          </template>
        </el-table-column>
        <el-table-column label="数量*" width="92">
          <template #default="{ row }">
            <el-input v-model="row.quantity" placeholder="数量" />
          </template>
        </el-table-column>
        <el-table-column label="单价*" width="100">
          <template #default="{ row }">
            <el-input v-model="row.unitPrice" placeholder="单价" />
          </template>
        </el-table-column>
        <el-table-column label="折扣系数" width="88">
          <template #default="{ row }">
            <el-input v-model="row.discountRate" placeholder="默认1" />
          </template>
        </el-table-column>
        <el-table-column label="税率" width="82">
          <template #default="{ row }">
            <el-input v-model="row.taxRate" placeholder="如0.13" />
          </template>
        </el-table-column>
        <el-table-column label="交付日期" width="130">
          <template #default="{ row }">
            <el-date-picker
              v-model="row.deliveryDate"
              type="date"
              value-format="YYYY-MM-DD"
              placeholder="选填"
              style="width: 100%"
            />
          </template>
        </el-table-column>
        <el-table-column label="折扣金额(预估)" width="104" align="right">
          <template #default="{ row }">{{ formatPreviewNumber(contractPreviewLine(row).discountAmount) }}</template>
        </el-table-column>
        <el-table-column label="含税金额(预估)" width="108" align="right">
          <template #default="{ row }">{{ formatPreviewNumber(contractPreviewLine(row).total) }}</template>
        </el-table-column>
        <el-table-column label="备注" min-width="120">
          <template #default="{ row }">
            <el-input v-model="row.remarks" maxlength="500" placeholder="选填" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="62" align="center" fixed="right">
          <template #default="{ $index }">
            <el-button
              link
              type="danger"
              :disabled="contractForm.items.length <= 1"
              @click="removeContractItem($index)"
            >
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="preview-summary">
        <span>预估价税合计：<b>{{ formatPreviewNumber(contractPreviewTotals.total) }}</b></span>
        <span>预估未税：{{ formatPreviewNumber(contractPreviewTotals.untaxed) }}</span>
        <span>预估税额：{{ formatPreviewNumber(contractPreviewTotals.tax) }}</span>
        <span>预估折扣：{{ formatPreviewNumber(contractPreviewTotals.discount) }}</span>
      </div>
      <el-alert
        type="info"
        :closable="false"
        show-icon
        class="preview-hint"
        title="本地金额为预估值，最终金额以服务端计算为准；保存后请以服务端返回的明细与合同金额为准。"
      />

      <template #footer>
        <div class="dialog-footer">
          <BzButton :disabled="contractSubmitting" @click="contractDialogVisible = false">取消</BzButton>
          <BzButton variant="primary" :loading="contractSubmitting" @click="submitContractDialog">保存</BzButton>
        </div>
      </template>
    </el-dialog>

    <!-- 从报价版本创建合同对话框 -->
    <el-dialog
      v-model="fromQuoteDialogVisible"
      title="从报价版本创建合同"
      width="900px"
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
        title="仅客户已确认（CONFIRMED）的报价版本可转合同；未指定明细时后端默认整版复制已确认版本明细，剩余可转金额与合同金额以服务端校验为准。"
      />
      <el-form ref="fromQuoteFormRef" :model="fromQuoteForm" :rules="fromQuoteRules" label-width="110px">
        <div class="availability-box">
          <div class="availability-head">
            <span class="section-title">来源报价版本</span>
            <el-button size="small" :loading="availabilityLoading" @click="queryAvailability">
              查询可转额度
            </el-button>
          </div>
          <el-form-item label="报价版本ID" prop="sourceQuoteVersionId" class="availability-input">
            <el-input
              v-model="fromQuoteForm.sourceQuoteVersionId"
              placeholder="请输入报价版本ID（可从报价页复制）"
              clearable
            />
          </el-form-item>
          <el-alert
            v-if="availabilityError"
            :title="`额度查询失败：${availabilityError}`"
            type="error"
            show-icon
            :closable="false"
          />
          <el-descriptions v-else-if="availability" :column="3" border size="small">
            <el-descriptions-item label="报价单号">{{ formatText(availability.quoteNo) }}</el-descriptions-item>
            <el-descriptions-item label="报价版本">
              V{{ availability.versionNo ?? '-' }}（{{ formatText(availability.versionCode) }}）
            </el-descriptions-item>
            <el-descriptions-item label="版本状态">
              <el-tag :type="quoteVersionStatusTagType(availability.versionStatus)" size="small">
                {{ quoteVersionStatusLabel(availability.versionStatus) }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="客户">{{ formatText(availability.customerNameSnapshot) }}</el-descriptions-item>
            <el-descriptions-item label="币种">{{ formatText(availability.currencyCode) }}</el-descriptions-item>
            <el-descriptions-item label="含税方式">
              {{ availability.taxIncluded === 1 ? '含税' : availability.taxIncluded === 0 ? '不含税' : '—' }}
            </el-descriptions-item>
            <el-descriptions-item label="版本确认金额">
              {{ formatAmount(availability.totalAmount, availability.currencyCode) }}
            </el-descriptions-item>
            <el-descriptions-item label="已占用金额">
              {{ formatAmount(availability.occupiedAmount, availability.currencyCode) }}
            </el-descriptions-item>
            <el-descriptions-item label="剩余可转金额">
              <b class="remaining-amount">{{ formatAmount(availability.remainingAmount, availability.currencyCode) }}</b>
            </el-descriptions-item>
            <el-descriptions-item label="有效期" :span="3">
              {{ formatText(availability.validFrom) }} ~ {{ formatText(availability.validUntil) }}
            </el-descriptions-item>
          </el-descriptions>
          <div v-else class="availability-empty">
            尚未查询可转额度：可不查询直接提交（最终由服务端校验版本状态与剩余可转金额）。
          </div>
        </div>

        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="合同名称" prop="contractName">
              <el-input v-model="fromQuoteForm.contractName" maxlength="200" placeholder="请输入合同名称" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="合同类型">
              <el-select v-model="fromQuoteForm.contractType" style="width: 100%">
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
                :model-value="fromQuoteForm.ownerEmployeeId"
                placeholder="请选择合同负责人"
                @update:model-value="handleFromQuoteOwnerChange"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="卖方名称">
              <el-input v-model="fromQuoteForm.sellerNameSnapshot" maxlength="200" placeholder="选填，卖方名称快照" clearable />
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="签订日期" label-width="90px">
              <el-date-picker
                v-model="fromQuoteForm.signedDate"
                type="date"
                value-format="YYYY-MM-DD"
                placeholder="选填"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="生效日期" label-width="90px">
              <el-date-picker
                v-model="fromQuoteForm.effectiveDate"
                type="date"
                value-format="YYYY-MM-DD"
                placeholder="选填"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="到期日期" label-width="90px">
              <el-date-picker
                v-model="fromQuoteForm.expiryDate"
                type="date"
                value-format="YYYY-MM-DD"
                placeholder="选填"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="交付日期" label-width="90px">
              <el-date-picker
                v-model="fromQuoteForm.deliveryDate"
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
                v-model="fromQuoteForm.remarks"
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
      <template #footer>
        <div class="dialog-footer">
          <BzButton :disabled="fromQuoteSubmitting" @click="fromQuoteDialogVisible = false">取消</BzButton>
          <BzButton variant="primary" :loading="fromQuoteSubmitting" @click="submitFromQuote">
            确认创建合同
          </BzButton>
        </div>
      </template>
    </el-dialog>

    <!-- 审批动作对话框（提交/通过/驳回） -->
    <el-dialog
      v-model="actionDialogVisible"
      :title="actionMeta.title"
      width="540px"
      destroy-on-close
      :close-on-click-modal="false"
      append-to-body
    >
      <el-alert
        v-if="detail"
        type="info"
        :closable="false"
        show-icon
        class="dialog-alert"
        :title="`合同：${detail.contractNo || detail.id}（${detail.contractName || '—'}）`"
      />
      <el-form label-width="96px" @submit.prevent>
        <el-form-item v-if="actionMeta.showApprover" label="审批人">
          <EmployeeSelect
            :model-value="actionForm.approverEmployeeId"
            placeholder="选填，默认为当前操作人"
            @update:model-value="handleActionApproverChange"
          />
        </el-form-item>
        <el-form-item :label="actionMeta.commentLabel" :required="actionMeta.commentRequired">
          <el-input
            v-model="actionForm.comment"
            type="textarea"
            :rows="4"
            maxlength="1000"
            show-word-limit
            :placeholder="actionMeta.commentRequired ? `请输入${actionMeta.commentLabel}` : '选填'"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <BzButton :disabled="actionSubmitting" @click="actionDialogVisible = false">取消</BzButton>
          <el-button
            :type="actionDialogCode === 'REJECT' ? 'danger' : 'primary'"
            :loading="actionSubmitting"
            @click="submitActionDialog"
          >
            {{ actionMeta.confirmText }}
          </el-button>
        </div>
      </template>
    </el-dialog>

    <!-- 变更提交/审批/驳回对话框 -->
    <el-dialog
      v-model="changeActionDialogVisible"
      :title="changeActionMeta.title"
      width="540px"
      destroy-on-close
      :close-on-click-modal="false"
      append-to-body
    >
      <el-alert
        v-if="changeActionRow"
        type="info"
        :closable="false"
        show-icon
        class="dialog-alert"
        :title="`变更单：${changeActionRow.changeNo || changeActionRow.id}（${changeActionRow.changeTitle || '—'}）`"
      />
      <el-form label-width="96px" @submit.prevent>
        <el-form-item v-if="changeActionMeta.showApprover" label="审批人">
          <EmployeeSelect
            :model-value="changeActionForm.approverEmployeeId"
            placeholder="选填，默认为当前操作人"
            @update:model-value="handleChangeActionApproverChange"
          />
        </el-form-item>
        <el-form-item :label="changeActionMeta.commentLabel" :required="changeActionMeta.commentRequired">
          <el-input
            v-model="changeActionForm.comment"
            type="textarea"
            :rows="4"
            maxlength="1000"
            show-word-limit
            :placeholder="changeActionMeta.commentRequired ? `请输入${changeActionMeta.commentLabel}` : '选填'"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <BzButton :disabled="changeActionSubmitting" @click="changeActionDialogVisible = false">取消</BzButton>
          <el-button
            :type="changeActionCode === 'REJECT' ? 'danger' : 'primary'"
            :loading="changeActionSubmitting"
            @click="submitChangeActionDialog"
          >
            {{ changeActionMeta.confirmText }}
          </el-button>
        </div>
      </template>
    </el-dialog>

    <!-- 合同生效对话框 -->
    <el-dialog
      v-model="activateDialogVisible"
      title="合同生效"
      width="600px"
      destroy-on-close
      :close-on-click-modal="false"
      append-to-body
    >
      <el-alert
        type="warning"
        :closable="false"
        show-icon
        class="dialog-alert"
        title="生效由服务端校验：合同审批须已通过、正式合同文件ID须存在且可用、签订日期必填、生效日期不得晚于到期日期；正式合同文件可在「附件」页签上传后复制文件ID填入，校验失败时将显示服务端返回的具体原因。"
      />
      <el-form ref="activateFormRef" :model="activateForm" :rules="activateFormRules" label-width="110px">
        <el-form-item label="正式合同文件ID" prop="signedContractFileId">
          <el-input
            v-model="activateForm.signedContractFileId"
            placeholder="请输入正式合同文件ID（sys_file.id）"
            clearable
          />
        </el-form-item>
        <el-form-item label="签订日期" prop="signedDate">
          <el-date-picker
            v-model="activateForm.signedDate"
            type="date"
            value-format="YYYY-MM-DD"
            placeholder="请选择签订日期"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="生效日期">
          <el-date-picker
            v-model="activateForm.effectiveDate"
            type="date"
            value-format="YYYY-MM-DD"
            placeholder="选填，默认取签订日期"
            style="width: 100%"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <BzButton :disabled="activateSubmitting" @click="activateDialogVisible = false">取消</BzButton>
          <BzButton variant="primary" :loading="activateSubmitting" @click="submitActivate">确认生效</BzButton>
        </div>
      </template>
    </el-dialog>

    <!-- 发起合同变更对话框 -->
    <el-dialog
      v-model="changeDialogVisible"
      title="发起合同变更"
      width="1200px"
      top="4vh"
      destroy-on-close
      :close-on-click-modal="false"
      append-to-body
    >
      <el-alert
        type="info"
        :closable="false"
        show-icon
        class="dialog-alert"
        title="仅生效中（ACTIVE）的合同可发起变更，且不能存在未完成的变更单；变更明细只需提交“变更/新增/删除”的行，未变动的合同明细由服务端自动保留，变更后金额以服务端计算为准。"
      />
      <el-form ref="changeFormRef" :model="changeForm" :rules="changeFormRules" label-width="96px">
        <el-row :gutter="12">
          <el-col :span="8">
            <el-form-item label="变更类型" prop="changeType">
              <el-select v-model="changeForm.changeType" placeholder="请选择" style="width: 100%">
                <el-option
                  v-for="opt in changeTypeOptions"
                  :key="opt.value"
                  :label="opt.label"
                  :value="opt.value"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="16">
            <el-form-item label="变更标题" prop="changeTitle">
              <el-input v-model="changeForm.changeTitle" maxlength="200" placeholder="请输入变更标题" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="变更后币种">
              <el-select v-model="changeForm.newCurrencyCode" placeholder="默认沿用原币种" clearable style="width: 100%">
                <el-option
                  v-for="opt in CONTRACT_CURRENCY_OPTIONS"
                  :key="opt.value"
                  :label="opt.label"
                  :value="opt.value"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="生效日期">
              <el-date-picker
                v-model="changeForm.effectiveDate"
                type="date"
                value-format="YYYY-MM-DD"
                placeholder="选填"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="变更原因" prop="changeReason">
              <el-input
                v-model="changeForm.changeReason"
                type="textarea"
                :rows="2"
                maxlength="1000"
                show-word-limit
                placeholder="请输入变更原因"
              />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="变更备注">
              <el-input
                v-model="changeForm.remarks"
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
        <div class="section-title">变更现有明细（勾选需变更的明细行，选择修改或删除）</div>
      </div>
      <el-table :data="changeExistingRows" border size="small" max-height="240" class="change-edit-table">
        <el-table-column width="46" align="center">
          <template #default="{ row }">
            <el-checkbox v-model="row.included" :disabled="!row.contractItemId" />
          </template>
        </el-table-column>
        <el-table-column label="序号" width="54" align="center">
          <template #default="{ row }">{{ row.lineNo ?? '—' }}</template>
        </el-table-column>
        <el-table-column label="原产品" min-width="150" show-overflow-tooltip>
          <template #default="{ row }">
            <div>{{ formatText(row.productName) }}</div>
            <div class="cell-sub">{{ formatText(row.productCode) }} / {{ formatText(row.unitCode) }}</div>
          </template>
        </el-table-column>
        <el-table-column label="原数量/单价" width="120" align="right">
          <template #default="{ row }">
            <div>{{ formatText(row.oldQuantity) }} × {{ formatText(row.oldUnitPrice) }}</div>
            <div class="cell-sub">折扣 {{ formatText(row.oldDiscountRate) }} / 税率 {{ formatText(row.oldTaxRate) }}</div>
          </template>
        </el-table-column>
        <el-table-column label="原含税金额" width="106" align="right">
          <template #default="{ row }">{{ formatText(row.oldTotalAmount) }}</template>
        </el-table-column>
        <el-table-column label="变更方式" width="106">
          <template #default="{ row }">
            <el-select
              v-model="row.changeAction"
              size="small"
              :disabled="!row.included"
              style="width: 100%"
            >
              <el-option
                v-for="opt in existingChangeActionOptions"
                :key="opt.value"
                :label="opt.label"
                :value="opt.value"
              />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="变更后数量*" width="100">
          <template #default="{ row }">
            <el-input
              v-model="row.newQuantity"
              size="small"
              placeholder="数量"
              :disabled="!row.included || row.changeAction !== 'UPDATE'"
            />
          </template>
        </el-table-column>
        <el-table-column label="变更后单价*" width="100">
          <template #default="{ row }">
            <el-input
              v-model="row.newUnitPrice"
              size="small"
              placeholder="单价"
              :disabled="!row.included || row.changeAction !== 'UPDATE'"
            />
          </template>
        </el-table-column>
        <el-table-column label="折扣系数" width="86">
          <template #default="{ row }">
            <el-input
              v-model="row.newDiscountRate"
              size="small"
              placeholder="默认1"
              :disabled="!row.included || row.changeAction !== 'UPDATE'"
            />
          </template>
        </el-table-column>
        <el-table-column label="税率" width="82">
          <template #default="{ row }">
            <el-input
              v-model="row.newTaxRate"
              size="small"
              placeholder="如0.13"
              :disabled="!row.included || row.changeAction !== 'UPDATE'"
            />
          </template>
        </el-table-column>
        <el-table-column label="新交付日期" width="132">
          <template #default="{ row }">
            <el-date-picker
              v-model="row.newDeliveryDate"
              type="date"
              size="small"
              value-format="YYYY-MM-DD"
              placeholder="选填"
              style="width: 100%"
              :disabled="!row.included || row.changeAction !== 'UPDATE'"
            />
          </template>
        </el-table-column>
        <el-table-column label="备注" min-width="110">
          <template #default="{ row }">
            <el-input
              v-model="row.remarks"
              size="small"
              maxlength="500"
              placeholder="选填"
              :disabled="!row.included || row.changeAction !== 'UPDATE'"
            />
          </template>
        </el-table-column>
      </el-table>

      <div class="section-header change-add-header">
        <div class="section-title">新增变更明细（ADD）</div>
        <div class="section-actions">
          <el-button size="small" type="primary" plain icon="Plus" @click="addChangeAddRow">添加新增明细</el-button>
        </div>
      </div>
      <el-empty v-if="changeAddRows.length === 0" description="暂无新增明细" :image-size="60" />
      <el-table v-else :data="changeAddRows" border size="small" max-height="220" class="change-edit-table">
        <el-table-column type="index" label="序号" width="54" align="center" />
        <el-table-column label="产品编码*" min-width="110">
          <template #default="{ row }">
            <el-input v-model="row.productCode" size="small" maxlength="64" placeholder="产品编码" />
          </template>
        </el-table-column>
        <el-table-column label="产品名称*" min-width="140">
          <template #default="{ row }">
            <el-input v-model="row.productName" size="small" maxlength="200" placeholder="产品名称" />
          </template>
        </el-table-column>
        <el-table-column label="规格型号" min-width="100">
          <template #default="{ row }">
            <el-input v-model="row.specification" size="small" maxlength="500" placeholder="选填" />
          </template>
        </el-table-column>
        <el-table-column label="单位*" width="76">
          <template #default="{ row }">
            <el-input v-model="row.unitCode" size="small" maxlength="32" placeholder="单位" />
          </template>
        </el-table-column>
        <el-table-column label="数量*" width="88">
          <template #default="{ row }">
            <el-input v-model="row.quantity" size="small" placeholder="数量" />
          </template>
        </el-table-column>
        <el-table-column label="单价*" width="96">
          <template #default="{ row }">
            <el-input v-model="row.unitPrice" size="small" placeholder="单价" />
          </template>
        </el-table-column>
        <el-table-column label="折扣系数" width="86">
          <template #default="{ row }">
            <el-input v-model="row.discountRate" size="small" placeholder="默认1" />
          </template>
        </el-table-column>
        <el-table-column label="税率" width="82">
          <template #default="{ row }">
            <el-input v-model="row.taxRate" size="small" placeholder="如0.13" />
          </template>
        </el-table-column>
        <el-table-column label="交付日期" width="132">
          <template #default="{ row }">
            <el-date-picker
              v-model="row.deliveryDate"
              type="date"
              size="small"
              value-format="YYYY-MM-DD"
              placeholder="选填"
              style="width: 100%"
            />
          </template>
        </el-table-column>
        <el-table-column label="备注" min-width="110">
          <template #default="{ row }">
            <el-input v-model="row.remarks" size="small" maxlength="500" placeholder="选填" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="62" align="center" fixed="right">
          <template #default="{ $index }">
            <el-button link type="danger" size="small" @click="removeChangeAddRow($index)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-alert
        type="info"
        :closable="false"
        show-icon
        class="preview-hint"
        title="变更后合同金额由服务端按“未变动明细 + 变更后明细 + 新增明细”重新计算，页面不做最终金额判定。"
      />

      <template #footer>
        <div class="dialog-footer">
          <BzButton :disabled="changeSubmitting" @click="changeDialogVisible = false">取消</BzButton>
          <BzButton variant="primary" :loading="changeSubmitting" @click="submitChangeDialog">提交变更</BzButton>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.crm-contract-page {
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

.detail-name {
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

.amount-summary {
  display: flex;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: 16px;
  margin-top: 10px;
  font-size: 13px;
  color: var(--el-text-color-regular);
}

.item-edit-table :deep(.el-input__wrapper),
.change-edit-table :deep(.el-input__wrapper) {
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

.change-items-wrap {
  padding: 8px 12px;
  background-color: var(--el-fill-color-light);
}

.change-add-header {
  margin-top: 12px;
}

.cell-sub {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.availability-box {
  margin-bottom: 12px;
  padding: 10px 12px;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 4px;
  background-color: var(--el-fill-color-light);
}

.availability-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 6px;
}

.availability-input {
  margin-bottom: 8px;
}

.availability-empty {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.remaining-amount {
  color: var(--el-color-primary);
  font-size: 14px;
}
</style>
