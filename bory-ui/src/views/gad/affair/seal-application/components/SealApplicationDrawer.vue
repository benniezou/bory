<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'

import GadRefInput from '@/components/gad/common/GadRefInput.vue'
import GadRefLabel from '@/components/gad/common/GadRefLabel.vue'
import SealAttachmentList from '@/components/gad/affair/seal/SealAttachmentList.vue'
import SealFilePreviewDialog from '@/components/gad/affair/seal/SealFilePreviewDialog.vue'
import SealHistoryTable from '@/components/gad/affair/seal/SealHistoryTable.vue'
import SealSingleFileField from '@/components/gad/affair/seal/SealSingleFileField.vue'
import { listCurrencyOptions } from '@/api/exchangeRate'
import {
  addSealApplicationFile,
  cancelSealApplication,
  completeSealApplicationUse,
  createSealApplication,
  getSealApplication,
  getSealApplicationHistory,
  registerSealApplication,
  removeSealApplicationFile,
  startSealApplicationUse,
  updateSealApplication
} from '@/api/gad/affair/seal-application'
import { uploadSealFile } from '@/api/gad/affair/seal-file'
import { listSeals } from '@/api/gad/affair/seal'
import type { MdCurrency } from '@/types/api/exchangeRate'
import {
  SEAL_APPLICATION_CANCELLABLE_STATUSES,
  SEAL_TERM_UNIT_OPTIONS,
  computeAutoExpiryDate,
  sealApplicationStatusLabel,
  sealApplicationStatusTagType,
  sealUsageResultLabel,
  sealUsageResultTagType,
  sealUsageStatusLabel,
  sealUsageStatusTagType,
  type SealApplicationDetailInputPayload,
  type SealApplicationDetailRowVO,
  type SealApplicationDetailVO,
  type SealApplicationUpsertPayload
} from '@/types/gad/affair/seal-application'
import type {
  SealFileVO,
  SealHistoryVO,
  SealUploadResult,
  SealVO
} from '@/types/gad/affair/seal'
import { normalizeError } from '@/utils/gad/common/error-normalizer'
import { normalizeRows, unwrapResponse } from '@/utils/gad/common/response'
import { formatDateTime } from '@/utils/gad/common/display'
import { checkPermi } from '@/utils/permission'

/**
 * 用印申请四区抽屉（A 基本信息 / B 文件明细 / C 附件管理 / D 状态动作）。
 * 仅草稿可编辑；无审批接口，仅业务状态动作。
 */
const props = withDefaults(
  defineProps<{
    modelValue: boolean
    applicationId?: string | null
    mode?: 'create' | 'edit' | 'view'
  }>(),
  {
    applicationId: null,
    mode: 'view'
  }
)

const emit = defineEmits<{
  'update:modelValue': [value: boolean]
  updated: []
}>()

const PERM = {
  query: 'gad:affair:sealapp:query',
  add: 'gad:affair:sealapp:add',
  edit: 'gad:affair:sealapp:edit',
  register: 'gad:affair:sealapp:register',
  start: 'gad:affair:sealapp:start',
  complete: 'gad:affair:sealapp:complete',
  cancel: 'gad:affair:sealapp:cancel',
  sealList: 'gad:affair:seal:list'
} as const

function hasPermission(code: string): boolean {
  return checkPermi([code])
}

function errorMessage(error: unknown): string {
  const normalized = normalizeError(error)
  return normalized.traceId === undefined
    ? normalized.message
    : `${normalized.message}（追踪号 ${normalized.traceId}）`
}

function extensionOf(name?: string | null): string {
  if (!name) return ''
  const idx = name.lastIndexOf('.')
  return idx >= 0 ? name.slice(idx + 1).toLowerCase() : ''
}

function normalizeDate(value?: string | null): string {
  if (!value) return ''
  return String(value).replace('T', ' ').slice(0, 10)
}

function normalizeDateTime(value?: string | null): string {
  if (!value) return ''
  return String(value).replace('T', ' ').replace(/(\+|Z).*$/, '').slice(0, 19)
}

const visible = computed({
  get: () => props.modelValue,
  set: (value: boolean) => emit('update:modelValue', value)
})

const isCreating = ref(false)
const loadingDetail = ref(false)
const loadingMeta = ref(false)
const saveLoading = ref(false)
const actionLoading = ref('')
const localAppId = ref('')
const detail = ref<SealApplicationDetailVO | null>(null)

const drawerTitle = computed(() => {
  if (isCreating.value) return '新建用印申请'
  const no = detail.value?.applicationNo
  const suffix = no ? ` - ${no}` : ''
  return props.mode === 'edit' ? `编辑用印申请${suffix}` : `用印申请详情${suffix}`
})

// ---------------------------------------------------------------- 选项

const sealOptions = ref<SealVO[]>([])
const currencyOptions = ref<Array<{ code: string; label: string }>>([
  { code: 'CNY', label: 'CNY 人民币' }
])

async function loadSealOptions(): Promise<void> {
  if (!hasPermission(PERM.sealList)) return
  loadingMeta.value = true
  try {
    const result = await listSeals({ pageNum: 1, pageSize: 200, sealStatus: 'ACTIVE' })
    sealOptions.value = result.rows
  } catch {
    // 下拉加载失败不阻塞现有详情展示
  } finally {
    loadingMeta.value = false
  }
}

async function loadCurrencyOptions(): Promise<void> {
  try {
    const response = await listCurrencyOptions()
    const rows = normalizeRows<MdCurrency>(unwrapResponse<unknown>(response))
    const map = new Map<string, string>()
    map.set('CNY', 'CNY 人民币')
    rows.forEach((item) => {
      const code = (item.currencyCode || '').trim().toUpperCase()
      if (!code) return
      const name = item.currencyNameCn || item.currencyName || ''
      map.set(code, `${code}${name ? ` ${name}` : ''}`)
    })
    currencyOptions.value = Array.from(map, ([code, label]) => ({ code, label }))
  } catch {
    currencyOptions.value = [{ code: 'CNY', label: 'CNY 人民币' }]
  }
}

const sealSelectOptions = computed(() => {
  const list = sealOptions.value.map((item: SealVO) => ({
    id: item.id,
    label: `${item.sealName || item.sealCode || item.id}（${item.sealCode || '—'}）`,
    inactive: false
  }))
  const current = detail.value
  if (current?.sealId && !list.some((item: { id: string }) => item.id === current.sealId)) {
    list.push({
      id: current.sealId,
      label: `${current.sealName || current.sealId}（${current.sealCode || '—'}，非启用）`,
      inactive: true
    })
  }
  return list
})

// ---------------------------------------------------------------- 表单 A 区

interface AppFormState {
  sealId: string
  applicantEmployeeId: string
  useTime: string
  reason: string
  remark: string
}

const formRef = ref<FormInstance>()
const form = reactive<AppFormState>({
  sealId: '',
  applicantEmployeeId: '',
  useTime: '',
  reason: '',
  remark: ''
})

const formRules: FormRules = {
  sealId: [{ required: true, message: '请选择印章', trigger: 'change' }],
  applicantEmployeeId: [{ required: true, message: '请选择申请人', trigger: 'change' }],
  useTime: [{ required: true, message: '请选择用印时间', trigger: 'change' }],
  reason: [{ required: true, message: '请填写用印事由', trigger: 'blur' }]
}

const currentStatus = computed(() => detail.value?.applicationStatus || 'DRAFT')

const canEditForm = computed(() => {
  if (isCreating.value) return hasPermission(PERM.add)
  if (props.mode === 'view') return false
  return currentStatus.value === 'DRAFT' && hasPermission(PERM.edit)
})

const departmentChanged = computed(() => {
  if (isCreating.value || !detail.value) return false
  return (detail.value.applicantEmployeeId || '') !== (form.applicantEmployeeId || '')
})

// ---------------------------------------------------------------- 文件明细 B 区

interface DetailRowState {
  key: string
  id: string
  counterpartyName: string
  documentType: string
  documentAmount: string
  currencyCode: string
  startDate: string
  contractTerm: number | undefined
  contractTermUnit: string
  expiryDate: string
  lastAutoExpiry: string
  expiryOverrideReason: string
  documentFileId: string
  documentFileRelationId: string
  fileName: string
  mimeType: string
  fileExtension: string
  localUrl: string
  remark: string
}

const rows = ref<DetailRowState[]>([])
let rowSeq = 0

function createEmptyRow(): DetailRowState {
  return {
    key: `seal-detail-row-${++rowSeq}`,
    id: '',
    counterpartyName: '',
    documentType: '',
    documentAmount: '',
    currencyCode: 'CNY',
    startDate: '',
    contractTerm: 1,
    contractTermUnit: 'YEAR',
    expiryDate: '',
    lastAutoExpiry: '',
    expiryOverrideReason: '',
    documentFileId: '',
    documentFileRelationId: '',
    fileName: '',
    mimeType: '',
    fileExtension: '',
    localUrl: '',
    remark: ''
  }
}

function addDetailRow(): void {
  if (!canEditForm.value) return
  rows.value.push(createEmptyRow())
}

function revokeRowLocalUrl(row: DetailRowState): void {
  if (row.localUrl) {
    URL.revokeObjectURL(row.localUrl)
    row.localUrl = ''
  }
}

function removeDetailRow(index: number): void {
  if (!canEditForm.value) return
  const row = rows.value[index]
  if (row) revokeRowLocalUrl(row)
  rows.value.splice(index, 1)
}

function rowAutoExpiry(row: DetailRowState): string {
  return computeAutoExpiryDate(row.startDate, row.contractTerm ?? null, row.contractTermUnit)
}

function isManualRow(row: DetailRowState): boolean {
  const auto = rowAutoExpiry(row)
  return Boolean(auto && row.expiryDate && row.expiryDate !== auto)
}

function syncAutoExpiry(row: DetailRowState): void {
  const auto = rowAutoExpiry(row)
  const previousAuto = row.lastAutoExpiry
  if (!row.expiryDate || row.expiryDate === previousAuto) {
    row.expiryDate = auto
  }
  row.lastAutoExpiry = auto
  if (!row.expiryDate) {
    row.expiryDate = auto
  }
  if (row.expiryDate === auto) {
    row.expiryOverrideReason = ''
  }
}

function handleExpiryDateChange(row: DetailRowState): void {
  const auto = rowAutoExpiry(row)
  if (!row.expiryDate) {
    row.expiryDate = auto
    row.lastAutoExpiry = auto
    row.expiryOverrideReason = ''
    return
  }
  if (row.expiryDate === auto) {
    row.expiryOverrideReason = ''
  }
}

function restoreAutoExpiry(row: DetailRowState): void {
  if (!canEditForm.value) return
  const auto = rowAutoExpiry(row)
  row.expiryDate = auto
  row.lastAutoExpiry = auto
  row.expiryOverrideReason = ''
}

function handleRowFileUploaded(
  row: DetailRowState,
  payload: {
    result: SealUploadResult
    localUrl: string
    fileName: string
    mimeType: string
    fileExtension: string
  }
): void {
  revokeRowLocalUrl(row)
  row.documentFileId = payload.result.fileId
  row.documentFileRelationId = ''
  row.fileName = payload.fileName
  row.mimeType = payload.mimeType
  row.fileExtension = payload.fileExtension
  row.localUrl = payload.localUrl
}

function removeRowFile(row: DetailRowState): void {
  if (!canEditForm.value) return
  revokeRowLocalUrl(row)
  row.documentFileId = ''
  row.documentFileRelationId = ''
  row.fileName = ''
  row.mimeType = ''
  row.fileExtension = ''
}

function applyDetailRow(item: SealApplicationDetailRowVO): DetailRowState {
  const startDate = normalizeDate(item.startDate)
  const term = item.contractTerm ?? undefined
  const unit = item.contractTermUnit || 'YEAR'
  const computedAuto = computeAutoExpiryDate(startDate, term ?? null, unit)
  const auto = normalizeDate(item.autoExpiryDate) || computedAuto
  const expiryDate = normalizeDate(item.expiryDate) || auto
  const manual = item.expiryManualFlag === 1 || (Boolean(expiryDate) && Boolean(auto) && expiryDate !== auto)
  return {
    key: `seal-detail-row-${++rowSeq}`,
    id: item.id || '',
    counterpartyName: item.counterpartyName || '',
    documentType: item.documentType || '',
    documentAmount: item.documentAmount || '',
    currencyCode: (item.currencyCode || 'CNY').toUpperCase(),
    startDate,
    contractTerm: term,
    contractTermUnit: unit,
    expiryDate,
    lastAutoExpiry: auto,
    expiryOverrideReason: manual ? '沿用手工调整到期日' : '',
    documentFileId: item.documentFile?.fileId || '',
    documentFileRelationId: item.documentFileRelationId || '',
    fileName: item.documentFile?.originalName || '',
    mimeType: item.documentFile?.mimeType || '',
    fileExtension: item.documentFile?.fileExtension || extensionOf(item.documentFile?.originalName),
    localUrl: '',
    remark: item.remark || ''
  }
}

// ---------------------------------------------------------------- 附件 C 区

interface PendingAppFile {
  key: string
  fileId: string
  fileName: string
  mimeType: string
  fileExtension: string
  localUrl: string
}

const pendingFiles = ref<PendingAppFile[]>([])
const pendingFileInput = ref<HTMLInputElement | null>(null)
const pendingUploading = ref(false)
let pendingSeq = 0
const MAX_FILE_SIZE = 20 * 1024 * 1024
const APP_FILE_ACCEPT = '.pdf,.doc,.docx,.xls,.xlsx,.png,.jpg,.jpeg,.gif,.webp,.txt,.zip,.rar,.7z'

function formatSize(size: number): string {
  if (size >= 1024 * 1024) return `${(size / 1024 / 1024).toFixed(1)} MB`
  if (size >= 1024) return `${Math.round(size / 1024)} KB`
  return `${size} B`
}

function triggerPendingSelect(): void {
  if (!canEditForm.value || pendingUploading.value) return
  pendingFileInput.value?.click()
}

async function handlePendingFileChange(event: Event): Promise<void> {
  const input = event.target as HTMLInputElement
  const file = input.files && input.files[0] ? input.files[0] : null
  input.value = ''
  if (!file) return
  if (file.size > MAX_FILE_SIZE) {
    ElMessage.warning(`文件大小超过 ${formatSize(MAX_FILE_SIZE)} 限制`)
    return
  }
  pendingUploading.value = true
  try {
    const result = await uploadSealFile(file, 'ADM_SEAL_APPLICATION')
    pendingFiles.value.push({
      key: `seal-pending-${++pendingSeq}`,
      fileId: result.fileId,
      fileName: result.originalFilename || file.name,
      mimeType: file.type || '',
      fileExtension: extensionOf(file.name),
      localUrl: URL.createObjectURL(file)
    })
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    pendingUploading.value = false
  }
}

function removePendingFile(item: PendingAppFile): void {
  if (item.localUrl) URL.revokeObjectURL(item.localUrl)
  pendingFiles.value = pendingFiles.value.filter((entry: PendingAppFile) => entry.key !== item.key)
}

const previewLocalVisible = ref(false)
const previewLocalTarget = reactive({
  localUrl: '' as string | null,
  fileName: '' as string | null,
  mimeType: '' as string | null,
  fileExtension: '' as string | null
})

function previewPendingFile(item: PendingAppFile): void {
  previewLocalTarget.localUrl = item.localUrl
  previewLocalTarget.fileName = item.fileName
  previewLocalTarget.mimeType = item.mimeType
  previewLocalTarget.fileExtension = item.fileExtension
  previewLocalVisible.value = true
}

function downloadPendingFile(item: PendingAppFile): void {
  const link = document.createElement('a')
  link.href = item.localUrl
  link.download = item.fileName || 'attachment'
  link.style.display = 'none'
  document.body.appendChild(link)
  link.click()
  document.body.removeChild(link)
}

async function refreshDetailMeta(): Promise<void> {
  const id = localAppId.value
  if (!id) return
  try {
    const vo = await getSealApplication(id)
    detail.value = vo
  } catch {
    // 元数据刷新失败不覆盖当前表单
  }
}

async function handleAppFileUploaded(result: SealUploadResult): Promise<void> {
  const id = localAppId.value
  if (!id) return
  try {
    await addSealApplicationFile(id, { fileId: result.fileId, fileCategory: 'DOCUMENT' })
    ElMessage.success('申请附件已上传')
    await refreshDetailMeta()
    emit('updated')
  } catch (error) {
    ElMessage.error(errorMessage(error))
  }
}

async function handleAppFileRemove(file: SealFileVO): Promise<void> {
  const id = localAppId.value
  if (!id || !file.relationId) return
  try {
    await ElMessageBox.confirm(
      `确认删除附件「${file.originalName || '未命名附件'}」吗？`,
      '删除申请附件',
      { type: 'warning', confirmButtonText: '确认删除', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  try {
    await removeSealApplicationFile(id, file.relationId)
    ElMessage.success('申请附件已删除')
    await refreshDetailMeta()
    emit('updated')
  } catch (error) {
    ElMessage.error(errorMessage(error))
  }
}

// ---------------------------------------------------------------- 状态动作 D 区

type AppAction = 'register' | 'start' | 'complete' | 'cancel'

const actionLabels: Record<AppAction, string> = {
  register: '登记申请',
  start: '开始用印',
  complete: '完成用印',
  cancel: '取消申请'
}

const actionPerms: Record<AppAction, string> = {
  register: PERM.register,
  start: PERM.start,
  complete: PERM.complete,
  cancel: PERM.cancel
}

const canRegister = computed(
  () => Boolean(detail.value) && currentStatus.value === 'DRAFT' && hasPermission(PERM.register)
)
const canStartUse = computed(
  () => Boolean(detail.value) && currentStatus.value === 'PENDING_USE' && hasPermission(PERM.start)
)
const canCompleteUse = computed(
  () => Boolean(detail.value) && currentStatus.value === 'IN_USE' && hasPermission(PERM.complete)
)
const canCancel = computed(
  () =>
    Boolean(detail.value)
    && SEAL_APPLICATION_CANCELLABLE_STATUSES.includes(currentStatus.value)
    && hasPermission(PERM.cancel)
)

async function runAction(action: AppAction): Promise<void> {
  const id = localAppId.value
  if (!id || actionLoading.value) return
  if (!hasPermission(actionPerms[action])) {
    ElMessage.warning(`当前用户没有${actionLabels[action]}的权限`)
    return
  }
  let reason = ''
  try {
    const result = await ElMessageBox.prompt(
      `请输入${actionLabels[action]}说明或原因（可选）`,
      actionLabels[action],
      {
        confirmButtonText: '确认' + actionLabels[action],
        cancelButtonText: '取消',
        inputType: 'textarea',
        inputPlaceholder: '可选，最多 500 字',
        inputValidator: (value: string) => {
          if (value && value.length > 500) return '说明不能超过 500 字'
          return true
        }
      }
    )
    reason = (result.value || '').trim()
  } catch {
    return
  }
  actionLoading.value = action
  try {
    const payload = { reason: reason || null }
    if (action === 'register') {
      await registerSealApplication(id, payload)
    } else if (action === 'start') {
      await startSealApplicationUse(id, payload)
    } else if (action === 'complete') {
      await completeSealApplicationUse(id, payload)
    } else {
      await cancelSealApplication(id, payload)
    }
    ElMessage.success(`${actionLabels[action]}成功`)
    await refreshDetailMeta()
    emit('updated')
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    actionLoading.value = ''
  }
}

// ---------------------------------------------------------------- 状态历史

const historyVisible = ref(false)
const historyLoading = ref(false)
const historyRows = ref<SealHistoryVO[]>([])

async function openHistoryDialog(): Promise<void> {
  const id = localAppId.value
  if (!id) return
  historyRows.value = []
  historyVisible.value = true
  historyLoading.value = true
  try {
    historyRows.value = await getSealApplicationHistory(id)
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    historyLoading.value = false
  }
}

// ---------------------------------------------------------------- 初始化 / 清理

let drawerSeq = 0

function revokeAllLocalUrls(): void {
  rows.value.forEach((row: DetailRowState) => revokeRowLocalUrl(row))
  pendingFiles.value.forEach((item: PendingAppFile) => {
    if (item.localUrl) URL.revokeObjectURL(item.localUrl)
  })
}

function resetFormFields(): void {
  form.sealId = ''
  form.applicantEmployeeId = ''
  form.useTime = ''
  form.reason = ''
  form.remark = ''
}

function cleanupSession(): void {
  revokeAllLocalUrls()
  rows.value = []
  pendingFiles.value = []
  resetFormFields()
  detail.value = null
  localAppId.value = ''
  historyVisible.value = false
  historyRows.value = []
  previewLocalVisible.value = false
  void nextTick(() => formRef.value?.clearValidate())
}

function applyDetailToState(vo: SealApplicationDetailVO): void {
  revokeAllLocalUrls()
  detail.value = vo
  localAppId.value = vo.id || ''
  form.sealId = vo.sealId || ''
  form.applicantEmployeeId = vo.applicantEmployeeId || ''
  form.useTime = normalizeDateTime(vo.useTime)
  form.reason = vo.reason || ''
  form.remark = vo.remark || ''
  rows.value = (vo.details || []).map(applyDetailRow)
  pendingFiles.value = []
  void nextTick(() => formRef.value?.clearValidate())
}

async function initialize(): Promise<void> {
  const seq = ++drawerSeq
  cleanupSession()
  loadingDetail.value = false
  saveLoading.value = false
  actionLoading.value = ''
  void loadSealOptions()
  void loadCurrencyOptions()
  if (props.mode === 'create' || !props.applicationId) {
    if (!hasPermission(PERM.add)) {
      ElMessage.warning('当前用户没有新增用印申请的权限')
      emit('update:modelValue', false)
      return
    }
    isCreating.value = true
    rows.value.push(createEmptyRow())
    await nextTick()
    formRef.value?.clearValidate()
    return
  }
  isCreating.value = false
  if (!hasPermission(PERM.query)) {
    ElMessage.warning('当前用户没有查看用印申请详情的权限')
    emit('update:modelValue', false)
    return
  }
  loadingDetail.value = true
  try {
    const vo = await getSealApplication(props.applicationId)
    if (seq !== drawerSeq) return
    applyDetailToState(vo)
  } catch (error) {
    if (seq !== drawerSeq) return
    ElMessage.error(errorMessage(error))
    emit('update:modelValue', false)
  } finally {
    if (seq === drawerSeq) loadingDetail.value = false
  }
}

watch(
  () => [props.modelValue, props.applicationId, props.mode] as const,
  () => {
    if (props.modelValue) {
      void initialize()
    } else {
      drawerSeq++
      cleanupSession()
    }
  },
  { immediate: true }
)

onBeforeUnmount(() => {
  drawerSeq++
  revokeAllLocalUrls()
})

// ---------------------------------------------------------------- 保存草稿

function validateDetails(): SealApplicationDetailInputPayload[] | null {
  if (rows.value.length === 0) {
    ElMessage.warning('请至少添加一条文件明细')
    return null
  }
  const payload: SealApplicationDetailInputPayload[] = []
  for (let i = 0; i < rows.value.length; i++) {
    const row = rows.value[i]
    const label = `第 ${i + 1} 条文件明细`
    const counterpartyName = row.counterpartyName.trim()
    if (!counterpartyName) {
      ElMessage.warning(`${label}：请填写对方公司`)
      return null
    }
    const documentType = row.documentType.trim()
    if (!documentType) {
      ElMessage.warning(`${label}：请填写文件类型`)
      return null
    }
    const amountText = row.documentAmount.trim()
    if (!amountText) {
      ElMessage.warning(`${label}：请填写合同金额`)
      return null
    }
    if (!/^\d+(\.\d{1,2})?$/.test(amountText)) {
      ElMessage.warning(`${label}：合同金额必须为非负数，最多保留 2 位小数`)
      return null
    }
    if (!Number.isFinite(Number(amountText))) {
      ElMessage.warning(`${label}：合同金额不合法`)
      return null
    }
    const currencyCode = row.currencyCode.trim().toUpperCase()
    if (!currencyCode) {
      ElMessage.warning(`${label}：请选择币种`)
      return null
    }
    if (!row.startDate) {
      ElMessage.warning(`${label}：请选择起始日期`)
      return null
    }
    const term = row.contractTerm
    if (term === undefined || term === null || !Number.isInteger(term) || term <= 0 || term > 10000) {
      ElMessage.warning(`${label}：合同期限必须为 1~10000 的整数`)
      return null
    }
    if (!row.contractTermUnit) {
      ElMessage.warning(`${label}：请选择期限单位`)
      return null
    }
    const autoExpiry = rowAutoExpiry(row)
    if (!autoExpiry) {
      ElMessage.warning(`${label}：按起始日期与合同期限计算的到期日无效`)
      return null
    }
    const expiryDate = row.expiryDate || autoExpiry
    const manual = expiryDate !== autoExpiry
    const overrideReason = row.expiryOverrideReason.trim()
    if (manual && !overrideReason) {
      ElMessage.warning(`${label}：手工调整到期日必须填写调整原因`)
      return null
    }
    const fileId = row.documentFileId || null
    const relationId = fileId
      ? null
      : row.id
        ? row.documentFileRelationId || null
        : null
    payload.push({
      id: row.id || null,
      counterpartyName,
      documentType,
      documentAmount: amountText,
      currencyCode,
      startDate: row.startDate,
      contractTerm: term,
      contractTermUnit: row.contractTermUnit,
      expiryDate,
      expiryOverrideReason: manual ? overrideReason : null,
      documentFileId: fileId,
      documentFileRelationId: relationId,
      remark: row.remark.trim() || null,
      sortOrder: i
    })
  }
  return payload
}

function buildPayload(): SealApplicationUpsertPayload | null {
  const details = validateDetails()
  if (!details) return null
  return {
    sealId: form.sealId.trim(),
    applicantEmployeeId: form.applicantEmployeeId.trim(),
    useTime: form.useTime || null,
    reason: form.reason.trim(),
    remark: form.remark.trim() || null,
    details
  }
}

async function handleSave(): Promise<void> {
  if (saveLoading.value || actionLoading.value) return
  if (!canEditForm.value) {
    ElMessage.warning('当前申请不可编辑')
    return
  }
  if (formRef.value) {
    const valid = await formRef.value.validate().catch(() => false)
    if (!valid) return
  }
  const payload = buildPayload()
  if (!payload) return
  saveLoading.value = true
  try {
    if (isCreating.value) {
      const newId = await createSealApplication(payload)
      let failedCount = 0
      for (const item of pendingFiles.value) {
        try {
          await addSealApplicationFile(newId, { fileId: item.fileId, fileCategory: 'DOCUMENT' })
        } catch {
          failedCount++
        }
      }
      if (failedCount > 0) {
        ElMessage.warning(`用印申请草稿已保存，但有 ${failedCount} 个附件绑定失败，请进入编辑后重新上传`)
      } else {
        ElMessage.success('用印申请草稿已保存')
      }
      emit('updated')
      emit('update:modelValue', false)
      return
    }
    await updateSealApplication(localAppId.value, payload)
    ElMessage.success('用印申请草稿已保存')
    try {
      const vo = await getSealApplication(localAppId.value)
      applyDetailToState(vo)
    } catch {
      // 保存已成功，刷新详情失败时保留当前表单
    }
    emit('updated')
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    saveLoading.value = false
  }
}

// ---------------------------------------------------------------- 只读明细附件展示

function usageFiles(row: { usageFile?: SealFileVO | null }): SealFileVO[] {
  return row.usageFile ? [row.usageFile] : []
}
</script>

<template>
  <el-drawer
    v-model="visible"
    :title="drawerTitle"
    size="1000px"
    append-to-body
    :close-on-click-modal="false"
    destroy-on-close
  >
    <div v-loading="loadingDetail" class="seal-app-drawer">
      <div class="seal-app-drawer__header">
        <template v-if="detail">
          <span class="seal-app-drawer__no">申请编号：{{ detail.applicationNo || '—' }}</span>
          <el-tag :type="sealApplicationStatusTagType(detail.applicationStatus)" size="small">
            {{ sealApplicationStatusLabel(detail.applicationStatus) }}
          </el-tag>
        </template>
        <el-alert
          v-else-if="isCreating"
          type="info"
          :closable="false"
          show-icon
          title="保存草稿后系统自动生成用印申请编号（ADM-SA-000001）；印章编码由系统自动生成且不可修改。"
        />
      </div>

      <!-- A 申请基本信息 -->
      <section class="seal-app-section">
        <div class="seal-app-section__title">A. 申请基本信息</div>
        <el-form
          ref="formRef"
          :model="form"
          :rules="formRules"
          label-width="96px"
          :disabled="!canEditForm"
          @submit.prevent
        >
          <el-row :gutter="16">
            <el-col :span="12">
              <el-form-item label="印章" prop="sealId">
                <el-select
                  v-model="form.sealId"
                  filterable
                  placeholder="请选择启用状态的印章"
                  style="width: 100%"
                  :disabled="!canEditForm"
                  :loading="loadingMeta"
                >
                  <el-option
                    v-for="item in sealSelectOptions"
                    :key="item.id"
                    :label="item.label"
                    :value="item.id"
                    :disabled="item.inactive"
                  />
                </el-select>
                <div v-if="canEditForm" class="seal-app-field__tip">
                  仅启用（ACTIVE）状态的印章可用于用印申请。
                </div>
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="申请人" prop="applicantEmployeeId">
                <GadRefInput
                  v-model="form.applicantEmployeeId"
                  kind="employee"
                  clearable
                  placeholder="请选择申请人员工"
                  :disabled="!canEditForm"
                />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="申请部门">
                <GadRefLabel v-if="detail?.departmentId" kind="department" :value="detail.departmentId" />
                <span v-else class="seal-app-field__placeholder">保存后根据申请人任职部门自动派生</span>
                <div v-if="departmentChanged" class="seal-app-field__tip">
                  申请人已变更，保存后将按最新任职部门自动更新。
                </div>
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="用印时间" prop="useTime">
                <el-date-picker
                  v-model="form.useTime"
                  type="datetime"
                  format="YYYY-MM-DD HH:mm:ss"
                  value-format="YYYY-MM-DD HH:mm:ss"
                  placeholder="请选择用印时间"
                  style="width: 100%"
                  :disabled="!canEditForm"
                />
              </el-form-item>
            </el-col>
            <el-col :span="24">
              <el-form-item label="用印事由" prop="reason">
                <el-input
                  v-model="form.reason"
                  type="textarea"
                  :rows="3"
                  maxlength="2000"
                  show-word-limit
                  placeholder="请输入用印事由"
                  :disabled="!canEditForm"
                />
              </el-form-item>
            </el-col>
            <el-col :span="24">
              <el-form-item label="备注">
                <el-input
                  v-model="form.remark"
                  type="textarea"
                  :rows="2"
                  maxlength="1000"
                  show-word-limit
                  placeholder="请输入备注（可选）"
                  :disabled="!canEditForm"
                />
              </el-form-item>
            </el-col>
          </el-row>
        </el-form>
      </section>

      <!-- B 文件明细 -->
      <section class="seal-app-section">
        <div class="seal-app-section__head">
          <div class="seal-app-section__title">B. 文件明细（一申请多文件）</div>
          <el-button
            v-if="canEditForm"
            type="primary"
            plain
            size="small"
            @click="addDetailRow"
          >
            新增明细
          </el-button>
        </div>
        <el-empty v-if="rows.length === 0" :image-size="56" description="暂无文件明细，请点击“新增明细”" />
        <div v-for="(row, index) in rows" :key="row.key" class="seal-detail-row">
          <div class="seal-detail-row__head">
            <div class="seal-detail-row__title">
              明细 #{{ Number(index) + 1 }}
              <el-tag v-if="isManualRow(row)" type="warning" size="small">手工调整到期日</el-tag>
              <el-tag v-else type="info" size="small">到期日自动计算</el-tag>
            </div>
            <el-button
              v-if="canEditForm"
              link
              type="danger"
              size="small"
              @click="removeDetailRow(Number(index))"
            >
              删除明细
            </el-button>
          </div>
          <div class="seal-detail-grid">
            <div class="seal-detail-field">
              <label class="seal-detail-field__label"><span class="seal-detail-field__req">*</span>对方公司</label>
              <el-input
                v-model="row.counterpartyName"
                maxlength="255"
                placeholder="请输入对方公司名称"
                :disabled="!canEditForm"
              />
            </div>
            <div class="seal-detail-field">
              <label class="seal-detail-field__label"><span class="seal-detail-field__req">*</span>文件类型</label>
              <el-input
                v-model="row.documentType"
                maxlength="64"
                placeholder="如：销售合同 / 协议"
                :disabled="!canEditForm"
              />
            </div>
            <div class="seal-detail-field">
              <label class="seal-detail-field__label"><span class="seal-detail-field__req">*</span>合同金额</label>
              <el-input
                v-model="row.documentAmount"
                maxlength="24"
                placeholder="0.00（最多2位小数）"
                :disabled="!canEditForm"
              />
            </div>
            <div class="seal-detail-field">
              <label class="seal-detail-field__label"><span class="seal-detail-field__req">*</span>币种</label>
              <el-select
                v-model="row.currencyCode"
                filterable
                placeholder="请选择币种"
                style="width: 100%"
                :disabled="!canEditForm"
              >
                <el-option
                  v-for="item in currencyOptions"
                  :key="item.code"
                  :label="item.label"
                  :value="item.code"
                />
              </el-select>
            </div>
            <div class="seal-detail-field">
              <label class="seal-detail-field__label"><span class="seal-detail-field__req">*</span>起始日期</label>
              <el-date-picker
                v-model="row.startDate"
                type="date"
                format="YYYY-MM-DD"
                value-format="YYYY-MM-DD"
                placeholder="请选择起始日期"
                style="width: 100%"
                :disabled="!canEditForm"
                @change="syncAutoExpiry(row)"
              />
            </div>
            <div class="seal-detail-field">
              <label class="seal-detail-field__label"><span class="seal-detail-field__req">*</span>合同期限</label>
              <el-input-number
                v-model="row.contractTerm"
                :min="1"
                :max="10000"
                :precision="0"
                :step="1"
                controls-position="right"
                style="width: 100%"
                :disabled="!canEditForm"
                @change="syncAutoExpiry(row)"
              />
            </div>
            <div class="seal-detail-field">
              <label class="seal-detail-field__label"><span class="seal-detail-field__req">*</span>期限单位</label>
              <el-select
                v-model="row.contractTermUnit"
                placeholder="请选择期限单位"
                style="width: 100%"
                :disabled="!canEditForm"
                @change="syncAutoExpiry(row)"
              >
                <el-option
                  v-for="item in SEAL_TERM_UNIT_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </el-select>
            </div>
            <div class="seal-detail-field">
              <label class="seal-detail-field__label">自动到期日</label>
              <div class="seal-detail-field__readonly">{{ rowAutoExpiry(row) || '—' }}</div>
            </div>
            <div class="seal-detail-field">
              <label class="seal-detail-field__label">
                <span class="seal-detail-field__req">*</span>到期日
                <el-button
                  v-if="canEditForm && isManualRow(row)"
                  link
                  type="primary"
                  size="small"
                  @click="restoreAutoExpiry(row)"
                >
                  恢复自动
                </el-button>
              </label>
              <el-date-picker
                v-model="row.expiryDate"
                type="date"
                format="YYYY-MM-DD"
                value-format="YYYY-MM-DD"
                placeholder="到期日"
                style="width: 100%"
                :disabled="!canEditForm"
                @change="handleExpiryDateChange(row)"
              />
            </div>
            <div class="seal-detail-field seal-detail-field--span2">
              <label class="seal-detail-field__label">
                <span v-if="isManualRow(row)" class="seal-detail-field__req">*</span>到期日调整原因
              </label>
              <el-input
                v-model="row.expiryOverrideReason"
                maxlength="300"
                :placeholder="isManualRow(row) ? '手工调整到期日必填，将写入操作历史' : '未手工调整到期日时无需填写'"
                :disabled="!canEditForm || !isManualRow(row)"
              />
            </div>
            <div class="seal-detail-field">
              <label class="seal-detail-field__label">明细附件</label>
              <SealSingleFileField
                :file-id="row.documentFileId || null"
                :local-url="row.localUrl || null"
                :file-name="row.fileName || null"
                :mime-type="row.mimeType || null"
                :file-extension="row.fileExtension || null"
                :disabled="!canEditForm"
                :clearable="true"
                biz-type="ADM_SEAL_APPLICATION_DETAIL"
                upload-text="上传明细附件"
                @uploaded="handleRowFileUploaded(row, $event)"
                @remove="removeRowFile(row)"
              />
            </div>
            <div class="seal-detail-field seal-detail-field--span2">
              <label class="seal-detail-field__label">行备注</label>
              <el-input
                v-model="row.remark"
                maxlength="1000"
                placeholder="明细备注（可选）"
                :disabled="!canEditForm"
              />
            </div>
          </div>
        </div>
      </section>

      <!-- C 附件管理 -->
      <section class="seal-app-section">
        <div class="seal-app-section__title">C. 附件管理</div>
        <template v-if="isCreating">
          <div class="seal-pending-toolbar">
            <input
              ref="pendingFileInput"
              type="file"
              class="seal-pending-input"
              :accept="APP_FILE_ACCEPT"
              @change="handlePendingFileChange"
            />
            <el-button
              type="primary"
              plain
              size="small"
              :loading="pendingUploading"
              :disabled="!canEditForm"
              @click="triggerPendingSelect"
            >
              上传附件
            </el-button>
            <span class="seal-app-field__tip">
              单个文件不超过 {{ formatSize(MAX_FILE_SIZE) }}，保存草稿后自动绑定到申请。
            </span>
          </div>
          <el-empty
            v-if="pendingFiles.length === 0"
            :image-size="48"
            description="暂无待绑定附件"
          />
          <ul v-else class="seal-pending-list">
            <li v-for="item in pendingFiles" :key="item.key" class="seal-pending-item">
              <span class="seal-pending-item__name">{{ item.fileName }}</span>
              <span class="seal-pending-item__actions">
                <el-button link type="primary" size="small" @click="previewPendingFile(item)">预览</el-button>
                <el-button link type="primary" size="small" @click="downloadPendingFile(item)">下载</el-button>
                <el-button link type="danger" size="small" @click="removePendingFile(item)">删除</el-button>
              </span>
            </li>
          </ul>
        </template>
        <template v-else>
          <SealAttachmentList
            :files="detail?.applicationFiles || []"
            :uploadable="canEditForm"
            :editable="canEditForm"
            :disabled="!canEditForm"
            upload-biz-type="ADM_SEAL_APPLICATION"
            empty-text="暂无申请附件"
            @uploaded="handleAppFileUploaded"
            @remove="handleAppFileRemove"
          />
          <div v-if="!canEditForm" class="seal-app-field__tip">
            仅草稿状态（且具备编辑权限）可上传或删除申请级附件。
          </div>
        </template>
      </section>

      <!-- 实际用印记录（只读，独立维护入口在实际用印记录页签） -->
      <section v-if="detail" class="seal-app-section">
        <div class="seal-app-section__title">实际用印记录（只读）</div>
        <el-table :data="detail.usages || []" size="small" border>
          <el-table-column label="用印单号" prop="usageNo" width="150" />
          <el-table-column label="状态" width="100" align="center">
            <template #default="{ row }">
              <el-tag :type="sealUsageStatusTagType(row.usageStatus)" size="small">
                {{ sealUsageStatusLabel(row.usageStatus) }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="结果" width="100" align="center">
            <template #default="{ row }">
              <el-tag :type="sealUsageResultTagType(row.usageResult)" size="small">
                {{ sealUsageResultLabel(row.usageResult) }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="用印时间" width="160">
            <template #default="{ row }">{{ formatDateTime(row.usageTime) }}</template>
          </el-table-column>
          <el-table-column label="经办人" width="120">
            <template #default="{ row }">
              <GadRefLabel kind="employee" :value="row.operatorEmployeeId" />
            </template>
          </el-table-column>
          <el-table-column label="见证人" width="120">
            <template #default="{ row }">
              <GadRefLabel kind="employee" :value="row.witnessEmployeeId" />
            </template>
          </el-table-column>
          <el-table-column label="份数" width="70" align="center" prop="actualDocumentCount" />
          <el-table-column label="用印附件" min-width="160">
            <template #default="{ row }">
              <SealAttachmentList v-if="usageFiles(row).length > 0" :files="usageFiles(row)" empty-text="—" />
              <span v-else>—</span>
            </template>
          </el-table-column>
          <el-table-column label="备注" min-width="140" show-overflow-tooltip>
            <template #default="{ row }">{{ row.remark || '—' }}</template>
          </el-table-column>
        </el-table>
      </section>
    </div>

    <template #footer>
      <div class="seal-app-drawer__footer">
        <div class="seal-app-drawer__footer-left">
          <el-button
            v-if="localAppId && hasPermission(PERM.query)"
            @click="openHistoryDialog"
          >
            状态历史
          </el-button>
        </div>
        <div class="seal-app-drawer__footer-right">
          <el-button @click="visible = false">关闭</el-button>
          <el-button
            v-if="canEditForm"
            type="primary"
            :loading="saveLoading"
            :disabled="!!actionLoading"
            @click="handleSave"
          >
            保存草稿
          </el-button>
          <el-button
            v-if="canRegister"
            type="success"
            :loading="actionLoading === 'register'"
            :disabled="!!actionLoading"
            @click="runAction('register')"
          >
            登记申请
          </el-button>
          <el-button
            v-if="canStartUse"
            type="warning"
            :loading="actionLoading === 'start'"
            :disabled="!!actionLoading"
            @click="runAction('start')"
          >
            开始用印
          </el-button>
          <el-button
            v-if="canCompleteUse"
            type="success"
            :loading="actionLoading === 'complete'"
            :disabled="!!actionLoading"
            @click="runAction('complete')"
          >
            完成用印
          </el-button>
          <el-button
            v-if="canCancel"
            type="danger"
            plain
            :loading="actionLoading === 'cancel'"
            :disabled="!!actionLoading"
            @click="runAction('cancel')"
          >
            取消申请
          </el-button>
        </div>
      </div>
    </template>
  </el-drawer>

  <el-dialog v-model="historyVisible" title="用印申请状态历史" width="880px" append-to-body>
    <SealHistoryTable :rows="historyRows" :loading="historyLoading" />
  </el-dialog>

  <SealFilePreviewDialog
    v-model="previewLocalVisible"
    :local-url="previewLocalTarget.localUrl"
    :file-name="previewLocalTarget.fileName"
    :mime-type="previewLocalTarget.mimeType"
    :file-extension="previewLocalTarget.fileExtension"
  />
</template>

<style scoped>
.seal-app-drawer {
  min-height: 300px;
}

.seal-app-drawer__header {
  margin-bottom: 12px;
}

.seal-app-drawer__no {
  display: inline-block;
  margin-right: 10px;
  font-size: 14px;
  font-weight: 600;
}

.seal-app-section {
  margin-bottom: 18px;
  padding: 12px 14px;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 6px;
}

.seal-app-section__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 10px;
}

.seal-app-section__title {
  margin-bottom: 10px;
  font-size: 14px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.seal-app-section__head .seal-app-section__title {
  margin-bottom: 0;
}

.seal-app-field__tip {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  line-height: 1.4;
}

.seal-app-field__placeholder {
  color: var(--el-text-color-placeholder);
}

.seal-detail-row {
  margin-bottom: 12px;
  padding: 10px 12px;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 6px;
  background: var(--el-fill-color-lighter);
}

.seal-detail-row__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
}

.seal-detail-row__title {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
  font-weight: 600;
}

.seal-detail-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px 14px;
}

.seal-detail-field {
  min-width: 0;
}

.seal-detail-field--span2 {
  grid-column: span 2;
}

.seal-detail-field__label {
  display: flex;
  align-items: center;
  gap: 4px;
  margin-bottom: 4px;
  font-size: 12px;
  color: var(--el-text-color-regular);
}

.seal-detail-field__req {
  color: var(--el-color-danger);
}

.seal-detail-field__readonly {
  min-height: 32px;
  padding: 0 10px;
  line-height: 32px;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 4px;
  background: var(--el-fill-color-light);
  font-size: 13px;
}

.seal-pending-toolbar {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 8px;
}

.seal-pending-input {
  display: none;
}

.seal-pending-list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.seal-pending-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 6px 10px;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 4px;
  background: var(--el-fill-color-lighter);
}

.seal-pending-item__name {
  font-size: 13px;
  word-break: break-all;
}

.seal-pending-item__actions {
  display: inline-flex;
  align-items: center;
  flex-shrink: 0;
}

.seal-app-drawer__footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.seal-app-drawer__footer-left,
.seal-app-drawer__footer-right {
  display: inline-flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}
</style>
