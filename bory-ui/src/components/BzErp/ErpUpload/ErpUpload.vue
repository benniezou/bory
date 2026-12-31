<script setup lang="ts">
import { computed, onMounted, ref, useAttrs, watch } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import BzButton from '../../Bz/BzButton/BzButton.vue'
import { nextBzUid } from '../../Bz/_internal/id.ts'
import { useBzFormItemContext } from '../../Bz/_internal/formContext.ts'
import {
  clampErpProgress,
  createErpUploadFile,
  exceedsErpUploadSize,
  extractErpUploadUrl,
  matchesErpAccept,
} from './upload.ts'
import type { ErpUploadFile, ErpUploadProps, ErpUploadEmits } from './ErpUpload.types.ts'

defineOptions({ name: 'ErpUpload', inheritAttrs: false })

const props = withDefaults(defineProps<ErpUploadProps>(), {
  modelValue: undefined,
  accept: undefined,
  multiple: false,
  maxCount: undefined,
  maxSizeMb: undefined,
  disabled: false,
  drag: true,
  autoUpload: true,
  request: undefined,
  beforeUpload: undefined,
  beforeRemove: undefined,
  showFileList: true,
  errorText: undefined,
})

const emit = defineEmits<ErpUploadEmits>()

/** 禁用继承：props.disabled 与祖先 <BzForm disabled> / <BzFormItem> 上下文取并集（与 BzInput 同一权威） */
const formItem = useBzFormItemContext()
const effectiveDisabled = computed(() => props.disabled || (formItem?.disabled.value ?? false))

const attrs = useAttrs()

/**
 * 文案关联：<BzFormItem> 的错误/提示（errorId + hintId）必须被 aria-describedby 引用。
 * 上传件同时保留调用方手写的 aria-describedby（根节点 v-bind="attrs" 上的值），两路并集。
 */
const describedBy = computed(() => {
  const fromContext = formItem?.describedBy.value
  const fromAttrs = attrs['aria-describedby'] as string | undefined
  const merged = [fromContext, fromAttrs].filter(Boolean).join(' ')
  return merged || undefined
})
/**
 * 名称关联：`<label for>` 指向的是 `tabindex=-1 / aria-hidden` 的原生 file input，
 * 真正的交互面是 role=button 的投放区 —— 该区必须显式指到 labelId，否则读屏只有按钮文本、
 * 听不到「这是哪个字段」。未挂表单行时保留投放区自身的可见文案作为名称。
 */
const dropzoneLabelledBy = computed(() =>
  formItem?.hasLabel.value ? formItem.labelId : undefined,
)
const rootRef = ref<HTMLElement | null>(null)
const inputRef = ref<HTMLInputElement | null>(null)
const dropzoneRef = ref<HTMLElement | null>(null)
const files = ref<ErpUploadFile[]>([])
const dragging = ref(false)
const validationError = ref<string | null>(null)
const controllers = new Map<string, AbortController>()

watch(
  () => props.modelValue,
  (value) => {
    if (value === undefined) return
    files.value = value.map((file) => ({ ...file }))
  },
  { immediate: true },
)

const dropzoneText = computed(() =>
  props.drag ? '点击选择文件，或将文件拖拽到此处' : '点击选择文件',
)
const dropzoneHint = computed(() => {
  const parts: string[] = []
  if (props.accept) parts.push(`支持格式：${props.accept}`)
  if (props.maxCount !== undefined) parts.push(`最多 ${props.maxCount} 个文件`)
  if (props.maxSizeMb !== undefined) parts.push(`单个文件不超过 ${props.maxSizeMb} MB`)
  return parts.join('；')
})

function clearValidationError(): void {
  validationError.value = null
}

function setValidationError(message: string): void {
  validationError.value = message
}

function syncFiles(next: ErpUploadFile[]): void {
  files.value = next
  emit(
    'update:modelValue',
    next.map((file) => ({ ...file })),
  )
}

function updateFile(
  uid: string,
  patch: Partial<ErpUploadFile>,
): ErpUploadFile | undefined {
  let updated: ErpUploadFile | undefined
  const next = files.value.map((file) => {
    if (file.uid !== uid) return file
    updated = { ...file, ...patch }
    return updated
  })
  if (!updated) return undefined
  syncFiles(next)
  return updated
}

function progressOf(file: ErpUploadFile): number {
  return clampErpProgress(file.progress ?? 0)
}

function openPicker(): void {
  if (effectiveDisabled.value) return
  inputRef.value?.click()
}

function handleDropzoneKeydown(event: KeyboardEvent): void {
  if (effectiveDisabled.value) return
  if (event.key === 'Enter' || event.key === ' ') {
    event.preventDefault()
    openPicker()
  }
}

function canDrag(): boolean {
  return props.drag && !effectiveDisabled.value
}

function handleDragOver(event: DragEvent): void {
  if (!canDrag()) return
  event.preventDefault()
  dragging.value = true
  if (event.dataTransfer) event.dataTransfer.dropEffect = 'copy'
}

function handleDragLeave(): void {
  if (!canDrag()) return
  dragging.value = false
}

function handleDrop(event: DragEvent): void {
  if (!canDrag()) {
    event.preventDefault()
    dragging.value = false
    return
  }
  event.preventDefault()
  dragging.value = false
  const dropped = event.dataTransfer?.files
  if (!dropped || dropped.length === 0) return
  void processSelectedFiles(Array.from(dropped))
}

function handleInputChange(event: Event): void {
  const input = event.target as HTMLInputElement
  const selected = input.files ? Array.from(input.files) : []
  input.value = ''
  void processSelectedFiles(selected)
}

function validationMessage(
  rejected: File[],
  hasInvalidType: boolean,
  hasOversize: boolean,
): string {
  const reasons: string[] = []
  if (hasInvalidType) {
    reasons.push(
      props.accept ? `不支持的文件类型（支持：${props.accept}）` : '文件类型不受支持',
    )
  }
  if (hasOversize) {
    reasons.push(`文件大小超过 ${props.maxSizeMb} MB`)
  }
  const names = rejected.map((file) => file.name).join('、')
  return `以下文件无法上传：${names}；${reasons.join('，')}`
}

async function processSelectedFiles(selected: File[]): Promise<void> {
  if (effectiveDisabled.value || selected.length === 0) return
  clearValidationError()
  const currentFiles = files.value.map((file) => ({ ...file }))
  let candidates = [...selected]

  if (!props.multiple && candidates.length > 1) {
    emit('exceed', candidates.slice(1), currentFiles)
    setValidationError('一次只能选择一个文件')
    candidates = candidates.slice(0, 1)
  }

  const accepted: File[] = []
  const rejected: File[] = []
  let hasInvalidType = false
  let hasOversize = false
  for (const file of candidates) {
    const typeOk = matchesErpAccept(file.name, file.type, props.accept)
    const sizeOk = !exceedsErpUploadSize(file.size, props.maxSizeMb)
    if (!typeOk) hasInvalidType = true
    if (!sizeOk) hasOversize = true
    if (typeOk && sizeOk) accepted.push(file)
    else rejected.push(file)
  }
  if (rejected.length > 0) {
    emit('exceed', rejected, currentFiles)
    setValidationError(validationMessage(rejected, hasInvalidType, hasOversize))
  }
  if (accepted.length === 0) return

  if (props.maxCount !== undefined && props.maxCount >= 0) {
    if (currentFiles.length + accepted.length > props.maxCount) {
      emit('exceed', accepted, currentFiles)
      setValidationError(
        `最多上传 ${props.maxCount} 个文件，当前已有 ${currentFiles.length} 个`,
      )
      return
    }
  }

  const allowed: File[] = []
  for (const file of accepted) {
    if (props.beforeUpload) {
      try {
        const result = await props.beforeUpload(file, accepted)
        if (!result) continue
      } catch (error) {
        setValidationError(
          error instanceof Error && error.message ? error.message : '上传前校验失败',
        )
        continue
      }
    }
    allowed.push(file)
  }
  if (allowed.length === 0) return

  const created = allowed.map((file) =>
    createErpUploadFile(file, `bz-upload-${nextBzUid()}`, 'ready'),
  )
  syncFiles([...files.value, ...created])

  if (props.autoUpload) {
    await Promise.all(created.map((entry) => startUpload(entry.uid)))
  }
}

async function startUpload(uid: string): Promise<void> {
  if (effectiveDisabled.value) return
  const current = files.value.find((file) => file.uid === uid)
  if (!current) return
  if (current.status === 'uploading' || current.status === 'success') return
  if (!props.request) {
    const error = new Error(props.errorText ?? '未配置上传请求，无法上传')
    const failed = updateFile(uid, { status: 'error', error: error.message })
    if (failed) emit('error', failed, error)
    return
  }
  if (!current.raw) {
    const error = new Error('缺少原始文件，无法上传')
    const failed = updateFile(uid, { status: 'error', error: error.message })
    if (failed) emit('error', failed, error)
    return
  }

  const controller = new AbortController()
  controllers.set(uid, controller)
  updateFile(uid, { status: 'uploading', progress: current.progress ?? 0, error: undefined })

  const onProgress = (percent: number): void => {
    if (controller.signal.aborted) return
    updateFile(uid, { progress: clampErpProgress(percent) })
  }

  try {
    const response = await props.request({
      file: current.raw,
      onProgress,
      signal: controller.signal,
    })
    if (controller.signal.aborted) return
    if (controllers.get(uid) === controller) controllers.delete(uid)
    const url = extractErpUploadUrl(response)
    const succeeded = updateFile(uid, {
      status: 'success',
      progress: 100,
      response,
      ...(url !== undefined ? { url } : {}),
      error: undefined,
    })
    if (succeeded) emit('success', succeeded, response)
  } catch (error) {
    if (controller.signal.aborted) {
      if (controllers.get(uid) === controller) controllers.delete(uid)
      return
    }
    if (controllers.get(uid) === controller) controllers.delete(uid)
    const message =
      error instanceof Error && error.message
        ? error.message
        : typeof error === 'string' && error
          ? error
          : props.errorText ?? '上传失败'
    const failed = updateFile(uid, { status: 'error', error: message })
    if (failed) emit('error', failed, error)
  }
}

function abort(uid?: string): void {
  const targets = uid === undefined ? [...controllers.keys()] : [uid]
  for (const target of targets) {
    const controller = controllers.get(target)
    if (!controller) continue
    controllers.delete(target)
    controller.abort()
    const failed = updateFile(target, { status: 'error', error: '已取消上传' })
    if (failed) emit('error', failed, new Error('已取消上传'))
  }
}

async function uploadAll(): Promise<void> {
  if (effectiveDisabled.value) return
  clearValidationError()
  const ready = files.value
    .filter((file) => file.status === 'ready')
    .map((file) => file.uid)
  await Promise.all(ready.map((uid) => startUpload(uid)))
}

async function handleRemove(file: ErpUploadFile): Promise<void> {
  if (effectiveDisabled.value) return
  if (props.beforeRemove) {
    try {
      const allowed = await props.beforeRemove({ ...file })
      if (!allowed) return
    } catch (error) {
      setValidationError(
        error instanceof Error && error.message ? error.message : '移除前校验失败',
      )
      return
    }
  }
  const controller = controllers.get(file.uid)
  if (controller) {
    controllers.delete(file.uid)
    controller.abort()
  }
  const removed = files.value.find((item) => item.uid === file.uid) ?? file
  syncFiles(files.value.filter((item) => item.uid !== file.uid))
  emit('remove', removed)
}

onMounted(() => {
  reportBzDiagnostics({ host: rootRef.value })
})

defineExpose({ uploadAll, abort })
</script>

<template>
  <div ref="rootRef" class="bz-erp-upload" v-bind="attrs">
    <input
      ref="inputRef"
      class="bz-erp-upload__input"
      type="file"
      tabindex="-1"
      aria-hidden="true"
      :accept="accept"
      :multiple="multiple"
      :disabled="effectiveDisabled"
      @change="handleInputChange"
    />

    <div
      ref="dropzoneRef"
      class="bz-erp-upload__dropzone"
      :class="{
        'bz-erp-upload__dropzone--dragging': dragging,
        'bz-erp-upload__dropzone--disabled': effectiveDisabled,
      }"
      role="button"
      :tabindex="effectiveDisabled ? -1 : 0"
      :aria-disabled="effectiveDisabled ? 'true' : 'false'"
      :aria-labelledby="dropzoneLabelledBy"
      :aria-describedby="describedBy"
      @click="openPicker"
      @keydown="handleDropzoneKeydown"
      @dragover="handleDragOver"
      @dragleave="handleDragLeave"
      @drop="handleDrop"
    >
      <span class="bz-erp-upload__dropzone-text">
        <slot>{{ dropzoneText }}</slot>
      </span>
      <span v-if="dropzoneHint" class="bz-erp-upload__dropzone-hint">
        {{ dropzoneHint }}
      </span>
    </div>

    <div v-if="validationError" class="bz-erp-upload__alert" role="alert" aria-live="assertive">
      {{ validationError }}
    </div>

    <ul v-if="showFileList && files.length > 0" class="bz-erp-upload__list" aria-live="polite">
      <li
        v-for="file in files"
        :key="file.uid"
        class="bz-erp-upload__item"
        :class="`bz-erp-upload__item--${file.status}`"
      >
        <div class="bz-erp-upload__file-main">
          <a
            v-if="file.status === 'success' && file.url"
            class="bz-erp-upload__file-link"
            :href="file.url"
            target="_blank"
            rel="noopener noreferrer"
          >
            {{ file.name }}
          </a>
          <span v-else class="bz-erp-upload__file-name">{{ file.name }}</span>

          <span v-if="file.status === 'ready'" class="bz-erp-upload__file-status">
            待上传
          </span>
          <span v-else-if="file.status === 'success'" class="bz-erp-upload__file-status">
            已上传
          </span>

          <div
            v-if="file.status === 'uploading'"
            class="bz-erp-upload__progress"
            role="progressbar"
            :aria-valuemin="0"
            :aria-valuemax="100"
            :aria-valuenow="progressOf(file)"
            :aria-label="`${file.name} 上传进度`"
          >
            <div
              class="bz-erp-upload__progress-bar"
              :style="{ width: `${progressOf(file)}%` }"
            />
          </div>
          <span v-if="file.status === 'uploading'" class="bz-erp-upload__progress-text">
            {{ progressOf(file) }}%
          </span>

          <span v-if="file.status === 'error'" class="bz-erp-upload__file-error" role="alert" aria-live="assertive">
            {{ file.error || errorText || '上传失败' }}
          </span>
        </div>

        <div class="bz-erp-upload__actions">
          <BzButton
            v-if="file.status === 'uploading' && !effectiveDisabled"
            variant="text"
            
            :aria-label="`取消上传 ${file.name}`"
            @click="abort(file.uid)"
          >
            取消
          </BzButton>
          <BzButton
            variant="text"
            
            :disabled="effectiveDisabled"
            :aria-label="`移除 ${file.name}`"
            @click="handleRemove(file)"
          >
            移除
          </BzButton>
        </div>
      </li>
    </ul>
  </div>
</template>

<style scoped>
.bz-erp-upload {
  display: flex;
  flex-direction: column;
  gap: var(--bz-space-stack-sm);
  width: 100%;
  font-family: var(--bz-font-family-sans);
  color: var(--bz-color-text-primary);
}

.bz-erp-upload__input {
  position: absolute;
  width: 0;
  height: 0;
  opacity: 0;
  overflow: hidden;
  pointer-events: none;
}

.bz-erp-upload__dropzone {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: var(--bz-space-inline-xs);
  min-height: calc(var(--bz-comp-control-height) * 3);
  padding: var(--bz-comp-upload-dropzone-padding);
  border: var(--bz-border-width) dashed var(--bz-color-border-strong);
  border-radius: var(--bz-comp-panel-radius);
  background: var(--bz-color-surface-subtle);
  color: var(--bz-color-text-secondary);
  text-align: center;
  cursor: pointer;
  transition:
    border-color var(--bz-duration-fast) ease,
    background-color var(--bz-duration-fast) ease;
}

.bz-erp-upload__dropzone:hover {
  border-color: var(--bz-color-action-primary);
  background: var(--bz-color-action-soft);
}

.bz-erp-upload__dropzone:focus-visible {
  border-color: var(--bz-comp-focus-border-color);
  outline: var(--bz-comp-focus-ring-width) solid var(--bz-comp-focus-ring-color);
  outline-offset: var(--bz-comp-focus-ring-offset);
}

.bz-erp-upload__dropzone--dragging {
  border-color: var(--bz-color-action-primary);
  background: var(--bz-color-action-soft);
}

.bz-erp-upload__dropzone--disabled {
  opacity: var(--bz-comp-disabled-opacity);
  cursor: var(--bz-comp-disable-cursor);
}

.bz-erp-upload__dropzone-text {
  font-size: var(--bz-comp-control-font-size);
  line-height: var(--bz-line-height-base);
}

.bz-erp-upload__dropzone-hint {
  color: var(--bz-color-text-tertiary);
  font-size: var(--bz-font-size-xs);
  line-height: var(--bz-line-height-tight);
}

.bz-erp-upload__alert {
  padding: var(--bz-space-inline-xs) var(--bz-comp-input-padding-x);
  border: var(--bz-border-width) solid var(--bz-color-tone-bad-border);
  border-radius: var(--bz-radius-control);
  background: var(--bz-color-tone-bad-bg);
  color: var(--bz-color-status-danger);
  font-size: var(--bz-font-size-sm);
}

.bz-erp-upload__list {
  display: flex;
  flex-direction: column;
  gap: var(--bz-space-stack-sm);
  margin: 0;
  padding: 0;
  list-style: none;
}

.bz-erp-upload__item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--bz-space-inline-sm);
  padding: var(--bz-space-inline-xs) var(--bz-comp-input-padding-x);
  border: var(--bz-border-width) solid var(--bz-color-border-default);
  border-radius: var(--bz-radius-control);
  background: var(--bz-color-surface-card);
}

.bz-erp-upload__item--ready {
  border-color: var(--bz-color-border-default);
}

.bz-erp-upload__item--uploading {
  border-color: var(--bz-color-border-strong);
}

.bz-erp-upload__item--success {
  border-color: var(--bz-color-tone-ok-border);
}

.bz-erp-upload__item--error {
  border-color: var(--bz-color-tone-bad-border);
  background: var(--bz-color-tone-bad-bg);
}

.bz-erp-upload__file-main {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--bz-space-inline-sm);
  min-width: 0;
  font-size: var(--bz-font-size-sm);
  line-height: var(--bz-line-height-tight);
}

.bz-erp-upload__file-name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.bz-erp-upload__file-link {
  color: var(--bz-color-action-primary);
  text-decoration: underline;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.bz-erp-upload__file-link:focus-visible {
  outline: var(--bz-comp-focus-ring-width) solid var(--bz-comp-focus-border-color);
  outline-offset: var(--bz-comp-focus-ring-offset);
}

.bz-erp-upload__file-status {
  color: var(--bz-color-text-tertiary);
  font-size: var(--bz-font-size-xs);
}

.bz-erp-upload__file-error {
  color: var(--bz-color-status-danger);
  font-size: var(--bz-font-size-xs);
}

.bz-erp-upload__progress {
  position: relative;
  flex: 1 1 auto;
  min-width: calc(var(--bz-comp-control-height) * 2);
  height: var(--bz-comp-upload-progress-height);
  overflow: hidden;
  border-radius: var(--bz-radius-pill);
  background: var(--bz-color-border-subtle);
}

.bz-erp-upload__progress-bar {
  height: 100%;
  border-radius: var(--bz-radius-pill);
  background: var(--bz-color-action-primary);
  transition: width var(--bz-duration-fast) ease;
}

.bz-erp-upload__progress-text {
  color: var(--bz-color-text-secondary);
  font-size: var(--bz-font-size-xs);
  font-variant-numeric: tabular-nums;
}

.bz-erp-upload__actions {
  display: inline-flex;
  align-items: center;
  gap: var(--bz-comp-control-gap);
  flex: 0 0 auto;
}
</style>
