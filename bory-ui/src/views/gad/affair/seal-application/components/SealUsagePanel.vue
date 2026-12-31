<script setup lang="ts">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'

import GadRefInput from '@/components/gad/common/GadRefInput.vue'
import GadRefLabel from '@/components/gad/common/GadRefLabel.vue'
import SealAttachmentList from '@/components/gad/affair/seal/SealAttachmentList.vue'
import SealHistoryTable from '@/components/gad/affair/seal/SealHistoryTable.vue'
import SealSingleFileField from '@/components/gad/affair/seal/SealSingleFileField.vue'
import {
  listSealApplications
} from '@/api/gad/affair/seal-application'
import {
  cancelSealUsage,
  completeSealUsage,
  createSealUsage,
  getSealUsageHistory,
  listSealUsages,
  startSealUsage,
  updateSealUsage
} from '@/api/gad/affair/seal-usage'
import { listSeals } from '@/api/gad/affair/seal'
import {
  SEAL_USAGE_CANCELLABLE_STATUSES,
  SEAL_USAGE_EDITABLE_STATUSES,
  SEAL_USAGE_RESULT_OPTIONS,
  SEAL_USAGE_STATUS_OPTIONS,
  sealApplicationStatusLabel,
  sealUsageResultLabel,
  sealUsageResultTagType,
  sealUsageStatusLabel,
  sealUsageStatusTagType,
  type SealApplicationVO,
  type SealUsageRecordVO,
  type SealUsageRequestPayload
} from '@/types/gad/affair/seal-application'
import type { SealHistoryVO, SealUploadResult, SealVO } from '@/types/gad/affair/seal'
import { formatDateTime } from '@/utils/gad/common/display'
import { normalizeError } from '@/utils/gad/common/error-normalizer'
import { checkPermi } from '@/utils/permission'

/** GAD-09 实际用印记录独立维护面板（V2.1，不写审批记录、不改变申请状态）。 */
const PERM = {
  usage: 'gad:affair:sealapp:usage',
  query: 'gad:affair:sealapp:query',
  list: 'gad:affair:sealapp:list',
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

function normalizeDateTime(value?: string | null): string {
  if (!value) return ''
  return String(value).replace('T', ' ').replace(/(\+|Z).*$/, '').slice(0, 19)
}

function nowText(): string {
  const date = new Date()
  const pad = (value: number) => String(value).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`
}

const canReadUsage = computed(() =>
  checkPermi([PERM.usage, PERM.query, PERM.list])
)
const canWriteUsage = computed(() => checkPermi([PERM.usage]))

// ---------------------------------------------------------------- 筛选项

const sealOptions = ref<SealVO[]>([])

async function loadSealOptions(): Promise<void> {
  if (!hasPermission(PERM.sealList)) return
  try {
    const result = await listSeals({ pageNum: 1, pageSize: 200 })
    sealOptions.value = result.rows
  } catch {
    sealOptions.value = []
  }
}

function sealOptionLabel(item: SealVO): string {
  return `${item.sealName || item.sealCode || item.id}（${item.sealCode || '—'}）`
}

// ---------------------------------------------------------------- 列表

const loading = ref(false)
const rows = ref<SealUsageRecordVO[]>([])
const total = ref(0)
const usageTimeRange = ref<string[] | null>([])
const query = reactive({
  pageNum: 1,
  pageSize: 10,
  sealId: '',
  usageStatus: '',
  usageResult: '',
  operatorEmployeeId: '',
  keyword: ''
})

let listSeq = 0

async function getList(): Promise<void> {
  if (!canReadUsage.value) {
    rows.value = []
    total.value = 0
    return
  }
  const seq = ++listSeq
  loading.value = true
  try {
    const range = usageTimeRange.value ?? []
    const result = await listSealUsages({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      sealId: query.sealId || undefined,
      usageStatus: query.usageStatus || undefined,
      usageResult: query.usageResult || undefined,
      operatorEmployeeId: query.operatorEmployeeId || undefined,
      keyword: query.keyword.trim() || undefined,
      usageTimeFrom: range[0] || undefined,
      usageTimeTo: range[1] || undefined
    })
    if (seq !== listSeq) return
    rows.value = result.rows
    total.value = result.total
  } catch (error) {
    if (seq !== listSeq) return
    rows.value = []
    total.value = 0
    ElMessage.error(errorMessage(error))
  } finally {
    if (seq === listSeq) loading.value = false
  }
}

function handleQuery(): void {
  query.pageNum = 1
  void getList()
}

function resetQuery(): void {
  query.sealId = ''
  query.usageStatus = ''
  query.usageResult = ''
  query.operatorEmployeeId = ''
  query.keyword = ''
  usageTimeRange.value = []
  query.pageNum = 1
  void getList()
}

function handlePageChange(page: number): void {
  query.pageNum = page
  void getList()
}

function handleSizeChange(size: number): void {
  query.pageSize = size
  query.pageNum = 1
  void getList()
}

function rowUsageFiles(row: SealUsageRecordVO) {
  return row.usageFile ? [row.usageFile] : []
}

// ---------------------------------------------------------------- 状态动作

type UsageAction = 'start' | 'complete' | 'cancel'

const actionLoadingKey = ref('')

const usageActionLabels: Record<UsageAction, string> = {
  start: '开始用印',
  complete: '完成用印',
  cancel: '取消记录'
}

async function runRowAction(action: UsageAction, row: SealUsageRecordVO): Promise<void> {
  if (!canWriteUsage.value) {
    ElMessage.warning('当前用户没有维护实际用印记录的权限')
    return
  }
  if (actionLoadingKey.value) return
  let reason = ''
  try {
    const result = await ElMessageBox.prompt(
      `请输入${usageActionLabels[action]}说明`,
      usageActionLabels[action],
      {
        confirmButtonText: '确认' + usageActionLabels[action],
        cancelButtonText: '取消',
        inputType: 'textarea',
        inputPlaceholder: action === 'cancel' ? '请填写取消原因' : '可选，最多 500 字',
        inputValidator: (value: string) => {
          if (action === 'cancel' && (!value || !value.trim())) return '请填写取消原因'
          if (value && value.length > 500) return '说明不能超过 500 字'
          return true
        }
      }
    )
    reason = (result.value || '').trim()
  } catch {
    return
  }
  actionLoadingKey.value = `${action}-${row.id}`
  try {
    const payload: SealUsageRequestPayload = { reason: reason || null }
    if (action === 'start') {
      await startSealUsage(row.id, payload)
    } else if (action === 'complete') {
      await completeSealUsage(row.id, payload)
    } else {
      await cancelSealUsage(row.id, payload)
    }
    ElMessage.success(`${usageActionLabels[action]}成功`)
    await getList()
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    actionLoadingKey.value = ''
  }
}

// ---------------------------------------------------------------- 历史

const historyVisible = ref(false)
const historyLoading = ref(false)
const historyRows = ref<SealHistoryVO[]>([])

async function openHistory(row: SealUsageRecordVO): Promise<void> {
  historyRows.value = []
  historyVisible.value = true
  historyLoading.value = true
  try {
    historyRows.value = await getSealUsageHistory(row.id)
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    historyLoading.value = false
  }
}

// ---------------------------------------------------------------- 新增 / 编辑 / 查看

type UsageDialogMode = 'create' | 'edit' | 'view'

const dialogVisible = ref(false)
const dialogMode = ref<UsageDialogMode>('create')
const dialogSubmitting = ref(false)
const applicationOptions = ref<SealApplicationVO[]>([])
const applicationsLoading = ref(false)

const dialog = reactive({
  id: '',
  usageNo: '',
  applicationId: '',
  applicationNo: '',
  usageTime: '',
  operatorEmployeeId: '',
  witnessEmployeeId: '',
  actualDocumentCount: undefined as number | undefined,
  usageResult: '',
  usageStatus: '',
  remark: '',
  reason: ''
})

const fileState = reactive({
  usageFileId: '',
  existingRelationId: '',
  fileName: '',
  mimeType: '',
  fileExtension: '',
  localUrl: '',
  removeUsageFile: false
})

const dialogTitle = computed(() => {
  if (dialogMode.value === 'create') return '新增实际用印记录'
  const suffix = dialog.usageNo ? ` - ${dialog.usageNo}` : ''
  return dialogMode.value === 'edit'
    ? `编辑实际用印记录${suffix}`
    : `实际用印记录详情${suffix}`
})

const selectableApplications = computed(() =>
  applicationOptions.value.filter(
    (item: SealApplicationVO) => item.applicationStatus !== 'CANCELLED'
  )
)

const selectedApplication = computed(
  () =>
    applicationOptions.value.find((item: SealApplicationVO) => item.id === dialog.applicationId) ||
    null
)

function resetFileState(): void {
  if (fileState.localUrl) {
    URL.revokeObjectURL(fileState.localUrl)
  }
  fileState.usageFileId = ''
  fileState.existingRelationId = ''
  fileState.fileName = ''
  fileState.mimeType = ''
  fileState.fileExtension = ''
  fileState.localUrl = ''
  fileState.removeUsageFile = false
}

function resetDialog(): void {
  resetFileState()
  dialog.id = ''
  dialog.usageNo = ''
  dialog.applicationId = ''
  dialog.applicationNo = ''
  dialog.usageTime = ''
  dialog.operatorEmployeeId = ''
  dialog.witnessEmployeeId = ''
  dialog.actualDocumentCount = undefined
  dialog.usageResult = ''
  dialog.usageStatus = ''
  dialog.remark = ''
  dialog.reason = ''
}

async function loadApplicationOptions(): Promise<void> {
  if (!hasPermission(PERM.list)) {
    applicationOptions.value = []
    return
  }
  applicationsLoading.value = true
  try {
    const result = await listSealApplications({ pageNum: 1, pageSize: 200 })
    applicationOptions.value = result.rows
  } catch {
    applicationOptions.value = []
  } finally {
    applicationsLoading.value = false
  }
}

function applyRowToDialog(row: SealUsageRecordVO): void {
  const relationId = row.usageFileRelationId || row.usageFile?.relationId || ''
  fileState.usageFileId = row.usageFile?.fileId || ''
  fileState.existingRelationId = relationId
  fileState.fileName = row.usageFile?.originalName || ''
  fileState.mimeType = row.usageFile?.mimeType || ''
  fileState.fileExtension = row.usageFile?.fileExtension || ''
  fileState.localUrl = ''
  fileState.removeUsageFile = false
  dialog.id = row.id || ''
  dialog.usageNo = row.usageNo || ''
  dialog.applicationId = row.applicationId || ''
  dialog.applicationNo = row.applicationNo || ''
  dialog.usageTime = normalizeDateTime(row.usageTime)
  dialog.operatorEmployeeId = row.operatorEmployeeId || ''
  dialog.witnessEmployeeId = row.witnessEmployeeId || ''
  dialog.actualDocumentCount = row.actualDocumentCount ?? undefined
  dialog.usageResult = row.usageResult || ''
  dialog.usageStatus = row.usageStatus || ''
  dialog.remark = row.remark || ''
  dialog.reason = ''
}

function openCreate(): void {
  if (!canWriteUsage.value) {
    ElMessage.warning('当前用户没有维护实际用印记录的权限')
    return
  }
  resetDialog()
  dialogMode.value = 'create'
  dialog.usageTime = nowText()
  dialog.actualDocumentCount = 1
  dialog.usageResult = 'SUCCESS'
  dialogVisible.value = true
  void loadApplicationOptions()
}

function openRowDialog(row: SealUsageRecordVO, mode: 'edit' | 'view'): void {
  if (mode === 'edit') {
    if (!canWriteUsage.value) {
      ElMessage.warning('当前用户没有维护实际用印记录的权限')
      return
    }
    if (!SEAL_USAGE_EDITABLE_STATUSES.includes(row.usageStatus || '')) {
      ElMessage.info('仅待用印或用印中的实际用印记录可编辑')
      return
    }
  }
  resetDialog()
  dialogMode.value = mode
  applyRowToDialog(row)
  dialogVisible.value = true
}

watch(dialogVisible, (visible: boolean) => {
  if (!visible) resetFileState()
})

function handleUsageFileUploaded(payload: {
  result: SealUploadResult
  localUrl: string
  fileName: string
  mimeType: string
  fileExtension: string
}): void {
  if (fileState.localUrl) URL.revokeObjectURL(fileState.localUrl)
  fileState.usageFileId = payload.result.fileId
  fileState.fileName = payload.fileName
  fileState.mimeType = payload.mimeType
  fileState.fileExtension = payload.fileExtension
  fileState.localUrl = payload.localUrl
  fileState.removeUsageFile = false
}

function removeUsageFile(): void {
  if (dialogMode.value === 'view') return
  if (fileState.localUrl) {
    URL.revokeObjectURL(fileState.localUrl)
    fileState.localUrl = ''
  }
  fileState.usageFileId = ''
  fileState.fileName = ''
  fileState.mimeType = ''
  fileState.fileExtension = ''
  fileState.removeUsageFile = Boolean(fileState.existingRelationId)
}

function buildUsagePayload(): SealUsageRequestPayload {
  return {
    applicationId: dialogMode.value === 'create' ? dialog.applicationId : null,
    usageTime: dialog.usageTime || null,
    operatorEmployeeId: dialog.operatorEmployeeId || null,
    witnessEmployeeId: dialog.witnessEmployeeId || null,
    actualDocumentCount: dialog.actualDocumentCount ?? null,
    usageResult: dialog.usageResult || null,
    remark: dialog.remark.trim() || null,
    usageFileId: fileState.usageFileId || null,
    removeUsageFile: fileState.removeUsageFile,
    reason: dialogMode.value === 'edit' ? dialog.reason.trim() || null : null
  }
}

function validateDialog(): boolean {
  if (dialogMode.value === 'create' && !dialog.applicationId) {
    ElMessage.warning('请选择来源用印申请')
    return false
  }
  if (dialog.actualDocumentCount !== undefined && dialog.actualDocumentCount !== null) {
    if (!Number.isInteger(dialog.actualDocumentCount) || dialog.actualDocumentCount < 1) {
      ElMessage.warning('实际用印份数必须为大于 0 的整数')
      return false
    }
  }
  return true
}

async function submitDialog(): Promise<void> {
  if (dialogSubmitting.value) return
  if (dialogMode.value === 'view') {
    dialogVisible.value = false
    return
  }
  if (!canWriteUsage.value) {
    ElMessage.warning('当前用户没有维护实际用印记录的权限')
    return
  }
  if (!validateDialog()) return
  dialogSubmitting.value = true
  try {
    const payload = buildUsagePayload()
    if (dialogMode.value === 'create') {
      await createSealUsage(payload)
      ElMessage.success('实际用印记录已新增')
    } else {
      await updateSealUsage(dialog.id, payload)
      ElMessage.success('实际用印记录已修改')
    }
    dialogVisible.value = false
    await getList()
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    dialogSubmitting.value = false
  }
}

onMounted(() => {
  void loadSealOptions()
  void getList()
})

onBeforeUnmount(() => {
  resetFileState()
})
</script>

<template>
  <div class="seal-usage-panel">
    <el-alert
      class="seal-usage-panel__alert"
      type="info"
      :closable="false"
      show-icon
      title="实际用印记录独立维护（待用印 → 用印中 → 已完成，可取消），可追溯来源申请，不改变用印申请状态，也不产生审批记录。"
    />

    <el-form :inline="true" :model="query" class="seal-usage-panel__filter" @submit.prevent>
      <el-form-item label="印章">
        <el-select v-model="query.sealId" placeholder="全部印章" clearable style="width: 190px">
          <el-option
            v-for="item in sealOptions"
            :key="item.id"
            :label="sealOptionLabel(item)"
            :value="item.id"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="query.usageStatus" placeholder="全部状态" clearable style="width: 120px">
          <el-option
            v-for="item in SEAL_USAGE_STATUS_OPTIONS"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="用印结果">
        <el-select v-model="query.usageResult" placeholder="全部结果" clearable style="width: 120px">
          <el-option
            v-for="item in SEAL_USAGE_RESULT_OPTIONS"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="经办人">
        <div style="width: 180px">
          <GadRefInput v-model="query.operatorEmployeeId" kind="employee" clearable placeholder="请选择经办人" />
        </div>
      </el-form-item>
      <el-form-item label="用印时间">
        <el-date-picker
          v-model="usageTimeRange"
          type="datetimerange"
          value-format="YYYY-MM-DD HH:mm:ss"
          format="YYYY-MM-DD HH:mm:ss"
          start-placeholder="开始时间"
          end-placeholder="结束时间"
          style="width: 340px"
        />
      </el-form-item>
      <el-form-item label="关键字">
        <el-input
          v-model="query.keyword"
          placeholder="用印单号"
          clearable
          style="width: 150px"
          @keyup.enter="handleQuery"
        />
      </el-form-item>
      <el-form-item>
        <BzButton variant="primary" :loading="loading" @click="handleQuery">查询</BzButton>
        <BzButton @click="resetQuery">重置</BzButton>
        <el-button v-if="canWriteUsage" type="success" @click="openCreate">新增用印记录</el-button>
      </el-form-item>
    </el-form>

    <el-table v-loading="loading" :data="rows" border stripe size="small">
      <el-table-column label="用印单号" prop="usageNo" width="150" />
      <el-table-column label="来源申请" width="150" show-overflow-tooltip>
        <template #default="{ row }">{{ row.applicationNo || row.applicationId || '—' }}</template>
      </el-table-column>
      <el-table-column label="印章" min-width="170" show-overflow-tooltip>
        <template #default="{ row }">
          <div>{{ row.sealName || '—' }}</div>
          <div class="seal-usage-panel__sub">{{ row.sealCode || '' }}</div>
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
      <el-table-column label="份数" width="70" align="center">
        <template #default="{ row }">{{ row.actualDocumentCount ?? '—' }}</template>
      </el-table-column>
      <el-table-column label="用印结果" width="100" align="center">
        <template #default="{ row }">
          <el-tag :type="sealUsageResultTagType(row.usageResult)" size="small">
            {{ sealUsageResultLabel(row.usageResult) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="100" align="center">
        <template #default="{ row }">
          <el-tag :type="sealUsageStatusTagType(row.usageStatus)" size="small">
            {{ sealUsageStatusLabel(row.usageStatus) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="用印附件" min-width="180">
        <template #default="{ row }">
          <SealAttachmentList v-if="rowUsageFiles(row).length > 0" :files="rowUsageFiles(row)" empty-text="—" />
          <span v-else>—</span>
        </template>
      </el-table-column>
      <el-table-column label="备注" min-width="140" show-overflow-tooltip>
        <template #default="{ row }">{{ row.remark || '—' }}</template>
      </el-table-column>
      <el-table-column label="操作" width="300" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" size="small" @click="openRowDialog(row, 'view')">
            查看
          </el-button>
          <el-button
            v-if="canWriteUsage && SEAL_USAGE_EDITABLE_STATUSES.includes(row.usageStatus || '')"
            link
            type="primary"
            size="small"
            @click="openRowDialog(row, 'edit')"
          >
            编辑
          </el-button>
          <el-button
            v-if="canWriteUsage && row.usageStatus === 'PENDING'"
            link
            type="warning"
            size="small"
            :loading="actionLoadingKey === 'start-' + row.id"
            @click="runRowAction('start', row)"
          >
            开始用印
          </el-button>
          <el-button
            v-if="canWriteUsage && row.usageStatus === 'IN_PROGRESS'"
            link
            type="success"
            size="small"
            :loading="actionLoadingKey === 'complete-' + row.id"
            @click="runRowAction('complete', row)"
          >
            完成用印
          </el-button>
          <el-button
            v-if="canWriteUsage && SEAL_USAGE_CANCELLABLE_STATUSES.includes(row.usageStatus || '')"
            link
            type="danger"
            size="small"
            :loading="actionLoadingKey === 'cancel-' + row.id"
            @click="runRowAction('cancel', row)"
          >
            取消
          </el-button>
          <el-button link type="primary" size="small" @click="openHistory(row)">历史</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="seal-usage-panel__pagination">
      <el-pagination
        v-model:current-page="query.pageNum"
        v-model:page-size="query.pageSize"
        :total="total"
        :page-sizes="[10, 20, 50, 100]"
        layout="total, sizes, prev, pager, next, jumper"
        @current-change="handlePageChange"
        @size-change="handleSizeChange"
      />
    </div>

    <el-dialog
      v-model="dialogVisible"
      :title="dialogTitle"
      width="720px"
      append-to-body
      :close-on-click-modal="false"
    >
      <el-form label-width="100px" :disabled="dialogMode === 'view'" @submit.prevent>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="来源申请" required>
              <el-select
                v-if="dialogMode === 'create'"
                v-model="dialog.applicationId"
                filterable
                placeholder="请选择未取消的用印申请"
                style="width: 100%"
                :loading="applicationsLoading"
                :disabled="dialogMode !== 'create'"
              >
                <el-option
                  v-for="item in selectableApplications"
                  :key="item.id"
                  :label="`${item.applicationNo || item.id} - ${item.sealName || '未命名印章'}（${sealApplicationStatusLabel(item.applicationStatus)}）`"
                  :value="item.id"
                />
              </el-select>
              <el-input
                v-else
                :model-value="dialog.applicationNo || dialog.applicationId"
                disabled
              />
              <div v-if="dialogMode === 'create' && selectedApplication" class="seal-usage-panel__tip">
                关联印章：{{ selectedApplication.sealName || '—' }}（{{ selectedApplication.sealCode || '—' }}）
              </div>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="当前状态">
              <el-tag :type="sealUsageStatusTagType(dialog.usageStatus || 'PENDING')" size="small">
                {{ dialogMode === 'create' ? '保存后为待用印（PENDING）' : sealUsageStatusLabel(dialog.usageStatus) }}
              </el-tag>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="用印时间">
              <el-date-picker
                v-model="dialog.usageTime"
                type="datetime"
                format="YYYY-MM-DD HH:mm:ss"
                value-format="YYYY-MM-DD HH:mm:ss"
                placeholder="请选择用印时间"
                style="width: 100%"
                :disabled="dialogMode === 'view'"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="实际份数">
              <el-input-number
                v-model="dialog.actualDocumentCount"
                :min="1"
                :max="999999"
                :precision="0"
                :step="1"
                controls-position="right"
                style="width: 100%"
                :disabled="dialogMode === 'view'"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="经办人">
              <GadRefInput
                v-model="dialog.operatorEmployeeId"
                kind="employee"
                clearable
                placeholder="请选择经办人员工"
                :disabled="dialogMode === 'view'"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="见证人">
              <GadRefInput
                v-model="dialog.witnessEmployeeId"
                kind="employee"
                clearable
                placeholder="请选择见证人（可选）"
                :disabled="dialogMode === 'view'"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="用印结果">
              <el-select
                v-model="dialog.usageResult"
                placeholder="请选择用印结果"
                style="width: 100%"
                :disabled="dialogMode === 'view'"
              >
                <el-option
                  v-for="item in SEAL_USAGE_RESULT_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="用印附件">
              <SealSingleFileField
                :file-id="fileState.usageFileId || null"
                :local-url="fileState.localUrl || null"
                :file-name="fileState.fileName || null"
                :mime-type="fileState.mimeType || null"
                :file-extension="fileState.fileExtension || null"
                :disabled="dialogMode === 'view'"
                :clearable="true"
                biz-type="ADM_SEAL_USAGE"
                upload-text="上传用印附件"
                @uploaded="handleUsageFileUploaded"
                @remove="removeUsageFile"
              />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="备注">
              <el-input
                v-model="dialog.remark"
                type="textarea"
                :rows="2"
                maxlength="1000"
                show-word-limit
                placeholder="请输入备注"
                :disabled="dialogMode === 'view'"
              />
            </el-form-item>
          </el-col>
          <el-col v-if="dialogMode === 'edit'" :span="24">
            <el-form-item label="修改原因">
              <el-input
                v-model="dialog.reason"
                type="textarea"
                :rows="2"
                maxlength="500"
                show-word-limit
                placeholder="修改原因（可选，记录到状态历史）"
              />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <BzButton @click="dialogVisible = false">
          {{ dialogMode === 'view' ? '关闭' : '取 消' }}
        </BzButton>
        <BzButton
          v-if="dialogMode !== 'view'"
          variant="primary"
          :loading="dialogSubmitting"
          @click="submitDialog"
        >
          保 存
        </BzButton>
      </template>
    </el-dialog>

    <el-dialog v-model="historyVisible" title="实际用印记录状态历史" width="880px" append-to-body>
      <SealHistoryTable :rows="historyRows" :loading="historyLoading" />
    </el-dialog>
  </div>
</template>

<style scoped>
.seal-usage-panel__alert {
  margin-bottom: 12px;
}

.seal-usage-panel__filter {
  margin-bottom: 12px;
}

.seal-usage-panel__filter :deep(.el-form-item) {
  margin-bottom: 8px;
}

.seal-usage-panel__sub {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.seal-usage-panel__pagination {
  display: flex;
  justify-content: flex-end;
  margin-top: 12px;
}

.seal-usage-panel__tip {
  margin-top: 4px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
  line-height: 1.4;
}
</style>
