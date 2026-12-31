<script setup lang="ts">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
import { computed, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getInspRecord, getInspTask, saveInspTaskDraft, submitInspTask } from '@/api/eam/insp'
import { uploadFile } from '@/api/common/file'
import {
  FORM_STYLE_OPTIONS,
  INSP_TASK_STATUS_OPTIONS,
  OBJECT_TYPE_OPTIONS,
  RECORD_RESULT_OPTIONS,
  STANDARD_ITEM_TYPE_OPTIONS,
  optionLabel,
  optionTagType,
  type InspRow,
  type InspTaskDetail
} from '@/types/eam/insp'
import BoryFilePreviewDialog from '@/components/BoryFile/FilePreviewDialog/index.vue'
import { detailArray, detailRecord, errorMessage, notifyError } from '../shared'

const props = withDefaults(
  defineProps<{
    taskId: string | number | null
    source?: 'task' | 'record'
    readonly?: boolean
  }>(),
  {
    source: 'task',
    readonly: false
  }
)

const emit = defineEmits<{
  (e: 'changed'): void
  (e: 'loaded', detail: InspTaskDetail): void
}>()

interface ItemFile {
  fileId: string
  name: string
}

interface ItemForm {
  key: string
  taskItemId: string
  itemName: string
  itemCode: string
  kind: string
  required: boolean
  requirePhoto: boolean
  itemStatus: string
  cfg: Record<string, any>
  ruleSnapshot: string
  value: string
  isAbnormal: number
  abnormalReason: string
  remark: string
  files: ItemFile[]
  resultStatus: string
}

const loading = ref(false)
const saving = ref(false)
const detail = ref<InspTaskDetail | null>(null)
const forms = ref<ItemForm[]>([])
const taskRemark = ref('')
const uploadBusy = ref<Record<string, boolean>>({})
const uploadingAny = computed(() => Object.values(uploadBusy.value).some((v) => v))
let loadSeq = 0

const task = computed<InspRow>(() => detailRecord(detail.value?.task))
const snapshot = computed<InspRow>(() => detailRecord(detail.value?.snapshot))
const record = computed<InspRow>(() => detailRecord(detail.value?.record))
const editable = computed(() => !props.readonly && detail.value?.editable === true)
const taskStatus = computed(() => String(task.value.taskStatus || ''))
const isImageMode = computed(() => String(snapshot.value.formStyle || 'STANDARD') === 'CHECKLIST')

function parseJsonObject(text: unknown): Record<string, any> {
  if (typeof text !== 'string' || !text.trim()) return {}
  try {
    const parsed = JSON.parse(text)
    if (parsed && typeof parsed === 'object' && !Array.isArray(parsed)) return parsed as Record<string, any>
  } catch {
    return {}
  }
  return {}
}

function parseJsonArray(text: unknown): any[] {
  if (typeof text !== 'string' || !text.trim()) return []
  try {
    const parsed = JSON.parse(text)
    if (Array.isArray(parsed)) return parsed
  } catch {
    return []
  }
  return []
}

function resolveKind(item: InspRow, cfg: Record<string, any>): string {
  const dataType = String(item.dataTypeSnapshot || '').toUpperCase()
  if (dataType === 'TEXT') return cfg.multiline === true ? 'REMARK' : 'TEXT'
  if (dataType === 'NUMBER') return 'NUMBER'
  if (dataType === 'BOOLEAN') return 'BOOLEAN'
  if (dataType === 'SINGLE_SELECT' || dataType === 'MULTI_SELECT') return 'SELECT'
  if (dataType === 'DATETIME' || dataType === 'DATE') return 'DATETIME'
  if (dataType === 'FILE') return 'IMAGE'
  return 'TEXT'
}

function trueLabelOf(cfg: Record<string, any>): string {
  return String(cfg.trueLabel || '正常')
}

function falseLabelOf(cfg: Record<string, any>): string {
  return String(cfg.falseLabel || '异常')
}

function optionsOf(cfg: Record<string, any>): InspRow[] {
  if (!Array.isArray(cfg.options)) return []
  return (cfg.options as any[])
    .filter((opt) => opt && typeof opt === 'object')
    .map((opt) => ({
      optionValue: String(opt.optionValue ?? opt.optionLabel ?? ''),
      optionLabel: String(opt.optionLabel ?? opt.optionValue ?? ''),
      isAbnormal: Number(opt.isAbnormal ?? 0) === 1 ? 1 : 0,
      isDefault: Number(opt.isDefault ?? 0) === 1 ? 1 : 0
    }))
}

function buildItemForm(view: InspRow, index: number): ItemForm {
  const item = detailRecord(view.item)
  const result = detailRecord(view.result)
  const cfg = parseJsonObject(item.fieldConfigSnapshot)
  const kind = resolveKind(item, cfg)
  const rawFiles = detailArray(view.files)
  const files: ItemFile[] = rawFiles
    .map((file) => ({
      fileId: String(file.fileId ?? file.id ?? ''),
      name: String(file.fileNameSnapshot ?? '') || `照片 ${String(file.fileId ?? '')}`
    }))
    .filter((file) => file.fileId !== '')

  let value = ''
  const valueText = result.valueText === null || result.valueText === undefined ? '' : String(result.valueText)
  const valueJson = result.valueJson === null || result.valueJson === undefined ? '' : String(result.valueJson)
  if (kind === 'BOOLEAN') {
    const cleanJson = valueJson.replace(/^"|"$/g, '')
    if (cleanJson === 'true' || valueText === trueLabelOf(cfg)) value = 'true'
    else if (cleanJson === 'false' || valueText === falseLabelOf(cfg)) value = 'false'
    else if (valueText && valueText !== '') value = ''
  } else if (kind === 'NUMBER') {
    value = valueText || (result.numericValue === null || result.numericValue === undefined ? '' : String(result.numericValue))
  } else if (kind !== 'IMAGE') {
    value = valueText
  }
  if (!value && kind === 'SELECT' && valueJson) {
    const cleanJson = valueJson.replace(/^"|"$/g, '')
    if (optionsOf(cfg).some((opt) => opt.optionValue === cleanJson)) value = cleanJson
  }

  return {
    key: String(item.id ?? index),
    taskItemId: String(item.id ?? ''),
    itemName: String(item.itemNameSnapshot ?? ''),
    itemCode: String(item.itemCodeSnapshot ?? ''),
    kind,
    required: Number(item.isRequired ?? 0) === 1,
    requirePhoto: Number(item.requirePhoto ?? 0) === 1,
    itemStatus: String(item.itemStatus || 'PENDING'),
    cfg,
    ruleSnapshot: String(item.ruleSnapshot || ''),
    value,
    isAbnormal: Number(result.isAbnormal ?? 0) === 1 ? 1 : 0,
    abnormalReason: String(result.abnormalReason ?? ''),
    remark: String(result.remark ?? ''),
    files,
    resultStatus: String(result.resultStatus || '')
  }
}

async function load(): Promise<void> {
  if (props.taskId === null || props.taskId === undefined || props.taskId === '') {
    detail.value = null
    forms.value = []
    return
  }
  const seq = ++loadSeq
  loading.value = true
  try {
    const data =
      props.source === 'record'
        ? ((await getInspRecord(props.taskId)) as unknown as InspTaskDetail)
        : ((await getInspTask(props.taskId)) as unknown as InspTaskDetail)
    if (seq !== loadSeq) return
    detail.value = data
    forms.value = detailArray(data.items).map((view, index) => buildItemForm(view as InspRow, index))
    taskRemark.value = String(detailRecord(data.task).remark ?? '')
    emit('loaded', data)
  } catch (error) {
    if (seq !== loadSeq) return
    detail.value = null
    forms.value = []
    notifyError(error)
  } finally {
    if (seq === loadSeq) loading.value = false
  }
}

// ---------------------------------------------------------------- 动态规则判定（仅用于展示提示，最终以后端规则评估为准）

function derivedAbnormal(row: ItemForm): boolean {
  const value = String(row.value ?? '').trim()
  if (!value) return false
  if (row.kind === 'BOOLEAN') return value === 'false'
  if (row.kind === 'SELECT') {
    const matched = optionsOf(row.cfg).find((opt) => opt.optionValue === value)
    return matched ? matched.isAbnormal === 1 : false
  }
  if (row.kind === 'NUMBER') {
    const num = Number(value)
    if (!Number.isFinite(num)) return false
    const rules = parseJsonArray(row.ruleSnapshot)
    for (const rule of rules) {
      if (!rule || typeof rule !== 'object') continue
      if (String(rule.ruleType || '').toUpperCase() !== 'NUMBER') continue
      let expr = rule.ruleExpression
      if (typeof expr === 'string') {
        try {
          expr = JSON.parse(expr)
        } catch {
          continue
        }
      }
      if (!expr || typeof expr !== 'object') continue
      const min = expr.min === null || expr.min === undefined || expr.min === '' ? null : Number(expr.min)
      const max = expr.max === null || expr.max === undefined || expr.max === '' ? null : Number(expr.max)
      const minInclusive = expr.minInclusive !== false
      const maxInclusive = expr.maxInclusive !== false
      if (min !== null && Number.isFinite(min)) {
        if (minInclusive ? num < min : num <= min) return true
      }
      if (max !== null && Number.isFinite(max)) {
        if (maxInclusive ? num > max : num >= max) return true
      }
    }
  }
  return false
}

function isAbnormalRow(row: ItemForm): boolean {
  return row.isAbnormal === 1 || derivedAbnormal(row)
}

function hasValue(row: ItemForm): boolean {
  if (row.kind === 'IMAGE') return row.files.length > 0
  return String(row.value ?? '').trim() !== ''
}

function itemStatusLabel(row: ItemForm): string {
  if (isAbnormalRow(row) && row.resultStatus) return '异常'
  if (row.resultStatus === 'PASS') return '正常'
  if (row.resultStatus === 'FAIL') return '异常'
  if (row.itemStatus === 'COMPLETED') return '已完成'
  if (row.itemStatus === 'FAILED') return '异常'
  return '未填写'
}

function itemStatusTone(row: ItemForm): 'primary' | 'success' | 'info' | 'warning' | 'danger' {
  if (row.resultStatus === 'FAIL' || row.itemStatus === 'FAILED' || (isAbnormalRow(row) && hasValue(row))) return 'danger'
  if (row.resultStatus === 'PASS' || row.itemStatus === 'COMPLETED') return 'success'
  return 'info'
}

function itemKindLabel(kind: string): string {
  return optionLabel(STANDARD_ITEM_TYPE_OPTIONS, kind)
}

const completedCount = computed(() => forms.value.filter((row: ItemForm) => hasValue(row)).length)

// ---------------------------------------------------------------- 图片上传与预览

const fileInputRef = ref<HTMLInputElement | null>(null)
const pickingKey = ref('')
const previewVisible = ref(false)
const previewFileId = ref('')
const previewFileName = ref('')

function maxCountOf(row: ItemForm): number {
  const max = Number(row.cfg.maxCount ?? 4)
  return Number.isFinite(max) && max > 0 ? max : 4
}

function triggerPick(row: ItemForm): void {
  if (!editable.value) return
  if (row.files.length >= maxCountOf(row)) {
    ElMessage.warning(`照片数量不能超过 ${maxCountOf(row)} 张`)
    return
  }
  pickingKey.value = row.key
  if (fileInputRef.value) {
    fileInputRef.value.value = ''
    fileInputRef.value.click()
  }
}

async function onFilePicked(event: Event): Promise<void> {
  const input = event.target as HTMLInputElement
  const picked = input.files ? Array.from(input.files) : []
  const row = forms.value.find((item: ItemForm) => item.key === pickingKey.value)
  if (!row || picked.length === 0) return
  const remaining = maxCountOf(row) - row.files.length
  if (picked.length > remaining) {
    ElMessage.warning(`最多还能上传 ${remaining} 张照片`)
    return
  }
  uploadBusy.value = { ...uploadBusy.value, [row.key]: true }
  try {
    for (const file of picked) {
      if (!file.type.startsWith('image/')) {
        ElMessage.warning(`仅支持上传图片：${file.name}`)
        continue
      }
      try {
        const result = await uploadFile(file, { uploadPurpose: 'INSP_RESULT' })
        row.files.push({
          fileId: String(result.fileId),
          name: result.originalName || file.name
        })
      } catch (error) {
        ElMessage.error(`${file.name} 上传失败：${errorMessage(error)}`)
      }
    }
  } finally {
    const next = { ...uploadBusy.value }
    delete next[row.key]
    uploadBusy.value = next
  }
}

function removeFile(row: ItemForm, index: number): void {
  if (!editable.value) return
  row.files.splice(index, 1)
}

function previewFile(file: ItemFile): void {
  if (!file.fileId) return
  previewFileId.value = file.fileId
  previewFileName.value = file.name
  previewVisible.value = true
}

// ---------------------------------------------------------------- 暂存与提交

function buildResultsPayload(): InspRow[] {
  return forms.value.map((row: ItemForm) => {
    const payload: InspRow = {
      taskItemId: row.taskItemId,
      isAbnormal: row.isAbnormal ? 1 : 0,
      abnormalReason: row.abnormalReason.trim() || null,
      remark: row.remark.trim() || null
    }
    if (row.kind === 'BOOLEAN') {
      const value = row.value
      payload.valueText = value === 'true' ? trueLabelOf(row.cfg) : value === 'false' ? falseLabelOf(row.cfg) : null
    } else if (row.kind === 'IMAGE') {
      payload.fileIds = row.files.map((file: ItemFile) => file.fileId)
    } else {
      payload.valueText = String(row.value ?? '').trim() || null
    }
    if (row.kind === 'NUMBER') {
      payload.valueText = String(row.value ?? '').trim() || null
    }
    return payload
  })
}

function validateBeforeSubmit(): string | null {
  for (const row of forms.value) {
    if (!row.required) continue
    if (!hasValue(row)) {
      if (row.kind === 'IMAGE') return `必填项目未上传照片：${row.itemName}`
      if (row.kind === 'NUMBER') return `数值型项目必须填写有效数值：${row.itemName}`
      return `必填项目未填写结果：${row.itemName}`
    }
  }
  for (const row of forms.value) {
    if (!isAbnormalRow(row)) continue
    if (row.requirePhoto && row.files.length === 0) {
      return `异常项目必须上传照片：${row.itemName}`
    }
  }
  return null
}

async function persist(submit: boolean): Promise<void> {
  if (!editable.value || !detail.value) return
  if (uploadingAny.value) {
    ElMessage.warning('照片正在上传中，请稍候再保存')
    return
  }
  if (submit) {
    const message = validateBeforeSubmit()
    if (message) {
      ElMessage.warning(message)
      return
    }
    try {
      await ElMessageBox.confirm('提交后任务即完成，结果不可再修改。确认提交？', '提交确认', {
        type: 'warning',
        confirmButtonText: '确认提交',
        cancelButtonText: '取消'
      })
    } catch {
      return
    }
  }
  const taskId = detail.value.task?.id ?? props.taskId
  const payload = {
    submitVersion: Number(task.value.submitVersion ?? 0),
    remark: taskRemark.value.trim() || null,
    results: buildResultsPayload()
  }
  saving.value = true
  try {
    if (submit) {
      await submitInspTask(taskId as string | number, payload)
      ElMessage.success('巡检任务已提交完成')
    } else {
      await saveInspTaskDraft(taskId as string | number, payload)
      ElMessage.success('已暂存')
    }
    emit('changed')
    await load()
  } catch (error) {
    notifyError(error)
  } finally {
    saving.value = false
  }
}

watch(
  () => [props.taskId, props.source],
  () => {
    void load()
  },
  { immediate: true }
)

defineExpose({ reload: load })
</script>

<template>
  <div v-loading="loading" class="exec-panel">
    <el-empty v-if="!task.id && !loading" description="暂无任务信息" :image-size="70" />
    <template v-else>
      <div class="task-head">
        <div class="task-head-main">
          <div class="task-title-row">
            <span class="task-code">{{ task.taskCode || '-' }}</span>
            <el-tag size="small" :type="optionTagType(INSP_TASK_STATUS_OPTIONS, taskStatus)">
              {{ optionLabel(INSP_TASK_STATUS_OPTIONS, taskStatus) }}
            </el-tag>
            <el-tag v-if="Number(task.isOverdue) === 1" size="small" type="danger">
              逾期{{ task.overdueMinutes ? ` ${task.overdueMinutes} 分钟` : '' }}
            </el-tag>
            <el-tag v-if="record.resultStatus" size="small" :type="optionTagType(RECORD_RESULT_OPTIONS, record.resultStatus)">
              巡检结果：{{ optionLabel(RECORD_RESULT_OPTIONS, record.resultStatus) }}
            </el-tag>
            <el-tag v-if="isImageMode" size="small" type="info">检查清单</el-tag>
          </div>
          <div class="task-meta">
            <span>标准：{{ snapshot.templateName || '-' }}<template v-if="snapshot.templateCode">（{{ snapshot.templateCode }}）</template></span>
            <span>计划：{{ snapshot.planName || '-' }}</span>
            <span>表单样式：{{ optionLabel(FORM_STYLE_OPTIONS, snapshot.formStyle || 'STANDARD') }}</span>
            <span>对象：{{ snapshot.objectCode || task.objectCodeSnapshot || '-' }} - {{ snapshot.objectName || task.objectNameSnapshot || '-' }}</span>
            <span>对象类型：{{ optionLabel(OBJECT_TYPE_OPTIONS, task.objectType) }}</span>
            <span>执行人：{{ task.assigneeNameSnapshot || snapshot.assigneeName || '-' }}</span>
            <span>部门：{{ task.departmentNameSnapshot || '-' }}</span>
            <span>计划日期：{{ task.scheduledDate || '-' }}</span>
            <span>计划时间：{{ task.scheduledAt || '-' }}</span>
            <span>最晚完成：{{ task.dueAt || '-' }}</span>
            <span v-if="task.startedAt">开始时间：{{ task.startedAt }}</span>
            <span v-if="task.submittedAt">提交时间：{{ task.submittedAt }}</span>
            <span v-if="record.filledCount !== undefined">已填项：{{ record.filledCount }} / {{ forms.length }}</span>
            <span v-if="record.abnormalCount !== undefined && record.abnormalCount > 0" class="abnormal-text">异常项：{{ record.abnormalCount }}</span>
            <span v-if="task.cancelReason">取消原因：{{ task.cancelReason }}</span>
          </div>
        </div>
      </div>

      <el-alert
        v-if="!editable && source === 'task' && ['PENDING', 'IN_PROGRESS'].includes(taskStatus)"
        type="info"
        :closable="false"
        show-icon
        class="exec-notice"
        title="仅指定执行人可填写任务结果，当前为只读查看。"
      />
      <el-alert
        v-if="taskStatus === 'CANCELLED'"
        type="warning"
        :closable="false"
        show-icon
        class="exec-notice"
        title="任务已取消，不能继续填写。"
      />
      <el-alert
        v-else-if="taskStatus === 'COMPLETED'"
        type="success"
        :closable="false"
        show-icon
        class="exec-notice"
        title="任务已提交完成，结果只读不可修改。"
      />

      <div class="items-head">
        <div class="items-title">巡检项次（已填 {{ completedCount }} / {{ forms.length }}）</div>
        <div class="items-hint">暂存仅校验格式，提交时将校验必填与异常项照片要求</div>
      </div>

      <el-empty v-if="forms.length === 0" description="暂无巡检项" :image-size="60" />

      <div v-for="(row, index) in forms" :key="row.key" class="item-card" :class="{ 'is-abnormal': isAbnormalRow(row) }">
        <div class="item-head">
          <div class="item-title">
            <span class="item-index">{{ Number(index) + 1 }}</span>
            <span class="item-name">{{ row.itemName }}</span>
            <span v-if="row.required" class="required-mark">*</span>
            <el-tag size="small" type="info">{{ itemKindLabel(row.kind) }}</el-tag>
            <el-tag v-if="row.requirePhoto" size="small" type="warning">异常需照片</el-tag>
          </div>
          <div class="item-status">
            <el-tag size="small" :type="itemStatusTone(row)">{{ itemStatusLabel(row) }}</el-tag>
          </div>
        </div>

        <div class="item-control">
          <template v-if="row.kind === 'TEXT'">
            <el-input
              v-model="row.value"
              :disabled="!editable"
              :maxlength="Number(row.cfg.maxLength ?? 200)"
              show-word-limit
              placeholder="请输入文本"
            />
          </template>
          <template v-else-if="row.kind === 'REMARK'">
            <el-input
              v-model="row.value"
              type="textarea"
              :rows="3"
              :disabled="!editable"
              :maxlength="Number(row.cfg.maxLength ?? 500)"
              show-word-limit
              placeholder="请输入备注内容"
            />
          </template>
          <template v-else-if="row.kind === 'NUMBER'">
            <div class="number-control">
              <el-input v-model="row.value" :disabled="!editable" inputmode="decimal" placeholder="请输入数值" />
              <span v-if="row.cfg.unit" class="unit-text">{{ row.cfg.unit }}</span>
              <span v-if="row.cfg.precision !== null && row.cfg.precision !== undefined" class="unit-text">
                精度 {{ row.cfg.precision }} 位
              </span>
            </div>
          </template>
          <template v-else-if="row.kind === 'BOOLEAN'">
            <el-radio-group v-model="row.value" :disabled="!editable">
              <el-radio-button value="true">{{ trueLabelOf(row.cfg) }}</el-radio-button>
              <el-radio-button value="false">{{ falseLabelOf(row.cfg) }}</el-radio-button>
            </el-radio-group>
          </template>
          <template v-else-if="row.kind === 'SELECT'">
            <el-select v-model="row.value" :disabled="!editable" clearable placeholder="请选择选项" style="width: 100%">
              <el-option
                v-for="opt in optionsOf(row.cfg)"
                :key="opt.optionValue"
                :label="opt.optionLabel"
                :value="opt.optionValue"
              />
            </el-select>
          </template>
          <template v-else-if="row.kind === 'DATETIME'">
            <el-date-picker
              v-model="row.value"
              type="datetime"
              value-format="YYYY-MM-DD HH:mm:ss"
              format="YYYY-MM-DD HH:mm:ss"
              :disabled="!editable"
              placeholder="请选择日期时间"
              style="width: 100%"
            />
          </template>
          <template v-else-if="row.kind === 'IMAGE'">
            <div class="image-field">
              <div v-if="row.files.length > 0" class="file-list">
                <div v-for="(file, fileIndex) in row.files" :key="file.fileId" class="file-chip">
                  <el-button link type="primary" @click="previewFile(file)">{{ file.name }}</el-button>
                  <el-button v-if="editable" link type="danger" @click="removeFile(row, fileIndex)">删除</el-button>
                </div>
              </div>
              <div v-else class="file-empty">未上传照片</div>
              <el-button
                v-if="editable"
                size="small"
                type="primary"
                plain
                :loading="Boolean(uploadBusy[row.key])"
                :disabled="row.files.length >= maxCountOf(row)"
                @click="triggerPick(row)"
              >
                上传照片（{{ row.files.length }} / {{ maxCountOf(row) }}）
              </el-button>
            </div>
          </template>
        </div>

        <div v-if="row.kind === 'SELECT'" class="item-extra-tags">
          <el-tag
            v-for="opt in optionsOf(row.cfg).filter((o: InspRow) => o.isAbnormal === 1)"
            :key="opt.optionValue"
            size="small"
            type="danger"
          >
            异常选项：{{ opt.optionLabel }}
          </el-tag>
        </div>

        <div v-if="editable" class="item-abnormal-switch">
          <span class="switch-label">标记异常</span>
          <el-switch v-model="row.isAbnormal" :active-value="1" :inactive-value="0" />
          <span v-if="derivedAbnormal(row) && row.isAbnormal !== 1" class="auto-abnormal-hint">按规则判定为异常</span>
        </div>

        <div v-if="isAbnormalRow(row) || row.abnormalReason" class="item-extra">
          <el-input
            v-model="row.abnormalReason"
            :disabled="!editable"
            maxlength="1000"
            placeholder="异常描述（可选）"
            clearable
          />
        </div>
        <div class="item-extra">
          <el-input
            v-model="row.remark"
            :disabled="!editable"
            maxlength="1000"
            placeholder="备注（可选）"
            clearable
          />
        </div>
      </div>

      <div v-if="editable" class="task-remark">
        <div class="task-remark-label">任务备注（可选）</div>
        <el-input v-model="taskRemark" type="textarea" :rows="2" maxlength="500" show-word-limit placeholder="请输入任务备注" />
      </div>

      <div v-if="editable" class="exec-footer">
        <BzButton :loading="saving" :disabled="uploadingAny" @click="persist(false)">暂存草稿</BzButton>
        <BzButton variant="primary" :loading="saving" :disabled="uploadingAny" @click="persist(true)">提交完成</BzButton>
      </div>
    </template>

    <input ref="fileInputRef" type="file" accept="image/*" multiple class="hidden-file-input" @change="onFilePicked" />
    <BoryFilePreviewDialog
      v-model="previewVisible"
      :file-id="previewFileId"
      :file-name="previewFileName || '照片预览'"
    />
  </div>
</template>

<style scoped lang="scss">
@use '@/assets/styles/tokens.scss' as t;

.exec-panel {
  min-height: 120px;
}

.task-head {
  border: 1px solid t.$border-light;
  background: t.$surface-2;
  border-radius: t.$radius-card;
  padding: 12px 14px;
  margin-bottom: 8px;
}

.task-title-row {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  margin-bottom: 8px;
}

.task-code {
  font-size: t.$font-base;
  font-weight: 600;
  color: t.$code;
  font-family: t.$font-mono;
}

.task-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 4px 16px;
  font-size: t.$font-sm;
  color: t.$text-2;
  line-height: 1.7;
}

.abnormal-text {
  color: t.$danger;
}

.exec-notice {
  margin-bottom: 8px;
}

.items-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  margin: 10px 0 8px;
}

.items-title {
  font-size: t.$font-base;
  font-weight: 600;
  color: t.$heading;
}

.items-hint {
  font-size: t.$font-xs;
  color: t.$text-3;
}

.item-card {
  border: 1px solid t.$border-light;
  border-radius: t.$radius-card;
  background: t.$surface;
  padding: 10px 12px;
  margin-bottom: 10px;
}

.item-card.is-abnormal {
  border-color: t.$danger-border;
  background: t.$danger-bg;
}

.item-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 8px;
}

.item-title {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
  font-size: t.$font-base;
  color: t.$text-1;
}

.item-index {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 20px;
  height: 20px;
  border-radius: t.$radius-sm;
  background: t.$surface-3;
  color: t.$text-2;
  font-size: t.$font-xs;
  flex: none;
}

.item-name {
  font-weight: 600;
}

.required-mark {
  color: t.$danger;
  font-weight: 600;
}

.item-control {
  margin-bottom: 8px;
}

.number-control {
  display: flex;
  align-items: center;
  gap: 8px;
}

.unit-text {
  font-size: t.$font-sm;
  color: t.$text-3;
  white-space: nowrap;
}

.image-field {
  display: flex;
  flex-direction: column;
  gap: 8px;
  align-items: flex-start;
}

.file-list {
  display: flex;
  flex-wrap: wrap;
  gap: 6px 12px;
}

.file-chip {
  display: inline-flex;
  align-items: center;
  gap: 2px;
}

.file-empty {
  font-size: t.$font-sm;
  color: t.$text-3;
}

.item-extra-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-bottom: 6px;
}

.item-abnormal-switch {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 6px;
}

.switch-label {
  font-size: t.$font-sm;
  color: t.$text-2;
}

.auto-abnormal-hint {
  font-size: t.$font-xs;
  color: t.$danger;
}

.item-extra {
  margin-top: 6px;
}

.task-remark {
  margin-top: 8px;
}

.task-remark-label {
  font-size: t.$font-sm;
  color: t.$text-2;
  margin-bottom: 4px;
}

.exec-footer {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  margin-top: 12px;
  padding-top: 10px;
  border-top: 1px solid t.$border-light;
}

.hidden-file-input {
  display: none;
}
</style>
