<template>
  <div class="bory-file-upload" :class="{ 'is-compact': compact }">
    <!-- 拖拽/点击上传区域 -->
    <div
      v-if="!compact && !readonly"
      class="bory-file-upload__dropzone"
      :class="{ 'is-dragover': dragging, 'is-disabled': disabled }"
      @click="openFileDialog"
      @dragover.prevent="handleDragOver"
      @dragleave.prevent="dragging = false"
      @drop.prevent="handleDrop"
    >
      <el-icon :size="32" class="bory-file-upload__dropzone-icon"><UploadFilled /></el-icon>
      <div class="bory-file-upload__dropzone-text">
        {{ disabled ? '当前不可上传文件' : '点击上传或将文件拖拽到此处' }}
      </div>
      <div v-if="tipText" class="bory-file-upload__dropzone-tip">{{ tipText }}</div>
    </div>

    <!-- 紧凑模式：按钮触发 -->
    <el-button
      v-else-if="compact && !readonly"
      type="primary"
      plain
      size="small"
      icon="Upload"
      :disabled="disabled"
      @click="openFileDialog"
    >{{ buttonText }}</el-button>

    <input
      ref="inputRef"
      class="bory-file-upload__input"
      type="file"
      :accept="acceptAttr"
      :multiple="multiple"
      :disabled="disabled || readonly"
      @change="handleInputChange"
    />

    <!-- 上传条目 -->
    <ul v-if="uploadList.length > 0" class="bory-file-upload__list">
      <li v-for="item in uploadList" :key="item.uid" class="bory-file-upload__item">
        <el-icon
          class="bory-file-upload__item-icon"
          :size="22"
          :style="{ color: fileIconColor(item.info?.fileCategory, item.originalName) }"
        >
          <component :is="fileIconName(item.info?.fileCategory, item.originalName)" />
        </el-icon>
        <div class="bory-file-upload__item-main">
          <div class="bory-file-upload__item-name" :title="item.originalName">{{ item.originalName }}</div>
          <div class="bory-file-upload__item-meta">
            <span>{{ formatFileSize(item.fileSize) }}</span>
            <el-tag size="small" :type="statusTagType(item)" effect="plain">{{ statusText(item) }}</el-tag>
          </div>
          <el-progress
            v-if="item.status === 'UPLOADING' || item.status === 'BINDING'"
            class="bory-file-upload__item-progress"
            :percentage="item.status === 'BINDING' ? 100 : item.progress"
            :stroke-width="4"
            :show-text="false"
          />
        </div>
        <div class="bory-file-upload__item-actions">
          <el-button
            v-if="canPreview(item)"
            link
            type="primary"
            icon="View"
            title="预览"
            @click="handlePreview(item)"
          />
          <el-button
            v-if="item.status === 'UPLOADING' || item.status === 'WAITING'"
            link
            type="warning"
            icon="Close"
            title="取消上传"
            @click="cancelItem(item.uid)"
          />
          <el-button
            v-if="item.status === 'FAILED'"
            link
            type="primary"
            icon="RefreshRight"
            title="重试"
            @click="retryItem(item.uid)"
          />
          <el-button
            v-if="!readonly"
            link
            type="danger"
            icon="Delete"
            title="移除"
            @click="handleRemoveItem(item.uid)"
          />
        </div>
      </li>
    </ul>

    <BoryFilePreviewDialog
      v-model="previewVisible"
      :file-id="previewTarget?.fileId"
      :file-name="previewTarget?.fileName"
      :mime-type="previewTarget?.mimeType"
      :file-extension="previewTarget?.fileExtension"
      :file-size="previewTarget?.fileSize"
      :local-url="previewTarget?.localUrl"
    />
  </div>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { UploadFilled } from '@element-plus/icons-vue'

import type { BoryFileInfo, FileRelationResult } from '@/api/common/file'
import { useFilePreview } from '@/composables/useFile/useFilePreview'
import type { FilePreviewTarget } from '@/composables/useFile/useFilePreview'
import { useFileUpload } from '@/composables/useFile/useFileUpload'
import type { FileUploadItemInternal } from '@/composables/useFile/useFileUpload'
import { fileIconColor, fileIconName } from '@/utils/file/fileIcon'
import { formatFileSize } from '@/utils/file/fileFormat'
import { acceptInputString } from '@/utils/file/fileValidation'
import BoryFilePreviewDialog from '../FilePreviewDialog/index.vue'

/**
 * FE-01 统一文件上传组件。
 * - 点击/拖拽、多文件、进度、失败重试、取消、类型/大小/数量校验；
 * - 区分「已上传待绑定（UPLOADED）」与「已绑定（BOUND）」；
 * - 取消/移除不删除服务端临时文件（由生命周期清理）；上传失败可重试（已上传仅重试绑定）。
 */

const props = withDefaults(defineProps<{
  businessType: string
  businessId?: string
  attachmentType: string
  disabled?: boolean
  readonly?: boolean
  maxCount?: number
  maxFileSize?: number
  accept?: string[]
  multiple?: boolean
  /** 默认：存在 businessId 时上传成功后自动绑定。 */
  autoBind?: boolean
  uploadPurpose?: string
  tip?: string
  compact?: boolean
  buttonText?: string
  existingCount?: number
  /** 绑定成功后静默移除上传条目（由父级列表展示绑定结果）。 */
  clearOnBound?: boolean
  /** 目标目录ID；为空时进入公司默认目录。 */
  directoryId?: string
}>(), {
  multiple: true,
  autoBind: true,
  compact: false,
  clearOnBound: false,
  buttonText: '上传文件',
  existingCount: 0
})

const emit = defineEmits<{
  (e: 'uploadSuccess', file: BoryFileInfo): void
  (e: 'uploadError', error: Error): void
  (e: 'bindSuccess', fileIds: string[]): void
  (e: 'remove', fileId: string): void
  (e: 'preview', file: BoryFileInfo): void
  (e: 'change', files: BoryFileInfo[]): void
}>()

const inputRef = ref<HTMLInputElement | null>(null)
const dragging = ref(false)

const {
  visibleItems: uploadList,
  upload,
  cancel,
  remove,
  discard,
  retry,
  bindPending,
  reset,
  getBoundFileIds,
  getPendingFileIds
} = useFileUpload({
  businessType: () => props.businessType,
  businessId: () => props.businessId,
  attachmentType: () => props.attachmentType,
  autoBind: () => props.autoBind ?? Boolean(props.businessId),
  uploadPurpose: () => props.uploadPurpose,
  directoryId: () => props.directoryId,
  maxCount: () => props.maxCount,
  maxFileSize: () => props.maxFileSize,
  accept: () => props.accept,
  existingCount: () => props.existingCount ?? 0,
  onUploadSuccess: (file) => emit('uploadSuccess', file),
  onUploadError: (error) => emit('uploadError', error),
  onBindSuccess: (fileIds, _results: FileRelationResult[], item) => {
    if (props.clearOnBound) discard(item.uid)
    emit('bindSuccess', fileIds)
  },
  onValidationError: (errors) => {
    const first = errors[0]
    const extra = errors.length > 1 ? `（另有 ${errors.length - 1} 个文件未通过校验）` : ''
    ElMessage.warning(`${first.message}${extra}`)
  },
  onRemove: (item) => {
    if (item.fileId) emit('remove', item.fileId)
  },
  onChange: (items) => {
    emit('change', items.filter((item) => item.info).map((item) => item.info as BoryFileInfo))
  }
})

const { visible: previewVisible, target: previewTarget, openPreview } = useFilePreview()

const acceptAttr = computed(() => acceptInputString(props.accept))

const tipText = computed(() => {
  if (props.tip) return props.tip
  if (props.compact) return ''
  const parts: string[] = []
  if (props.accept && props.accept.length > 0) {
    parts.push(`支持 ${props.accept.join('、')}`)
  }
  if (props.maxFileSize && props.maxFileSize > 0) {
    parts.push(`单个文件不超过 ${formatFileSize(props.maxFileSize)}`)
  }
  if (props.maxCount && props.maxCount > 0) {
    parts.push(`最多 ${props.maxCount} 个`)
  }
  return parts.join(' · ')
})

function statusText(item: FileUploadItemInternal): string {
  switch (item.status) {
    case 'WAITING':
      return '等待上传'
    case 'UPLOADING':
      return `上传中 ${item.progress}%`
    case 'UPLOADED':
      return '已上传，待绑定'
    case 'BINDING':
      return '绑定中…'
    case 'BOUND':
      return '已绑定'
    case 'FAILED':
      return item.errorMessage || '上传失败'
    default:
      return ''
  }
}

function statusTagType(item: FileUploadItemInternal): 'primary' | 'success' | 'info' | 'warning' | 'danger' {
  switch (item.status) {
    case 'BOUND':
      return 'success'
    case 'FAILED':
      return 'danger'
    case 'UPLOADED':
      return 'warning'
    case 'UPLOADING':
    case 'BINDING':
      return 'primary'
    default:
      return 'info'
  }
}

function canPreview(item: FileUploadItemInternal): boolean {
  return Boolean(item.fileId || item.info)
}

function openFileDialog(): void {
  if (props.disabled || props.readonly) return
  inputRef.value?.click()
}

function uploadFiles(files: File[]): number {
  if (props.disabled || props.readonly) return 0
  return upload(files)
}

function handleInputChange(event: Event): void {
  const input = event.target as HTMLInputElement | null
  const files = Array.from(input?.files ?? [])
  if (input) input.value = ''
  if (files.length > 0) uploadFiles(files)
}

function handleDragOver(): void {
  if (props.disabled || props.readonly) return
  dragging.value = true
}

function handleDrop(event: DragEvent): void {
  dragging.value = false
  if (props.disabled || props.readonly) return
  const files = Array.from(event.dataTransfer?.files ?? [])
  if (files.length > 0) uploadFiles(files)
}

function handlePreview(item: FileUploadItemInternal): void {
  const target: FilePreviewTarget = {
    fileId: item.fileId,
    fileName: item.originalName,
    mimeType: item.info?.contentType,
    fileExtension: item.info?.fileExt,
    fileSize: item.fileSize,
    localUrl: item.localUrl
  }
  openPreview(target)
  if (item.info) emit('preview', item.info)
}

function handleRemoveItem(uid: string): void {
  remove(uid)
}

const cancelItem = cancel
const retryItem = retry

defineExpose({
  upload: uploadFiles,
  uploadList,
  getBoundFileIds,
  getPendingFileIds,
  bindPending,
  reset,
  cancel,
  remove,
  discard,
  retry
})
</script>

<style scoped>
.bory-file-upload {
  width: 100%;
}

.bory-file-upload__dropzone {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 6px;
  padding: 20px 12px;
  border: 1px dashed var(--el-border-color);
  border-radius: 6px;
  background: var(--el-fill-color-blank);
  cursor: pointer;
  transition: border-color 0.2s, background-color 0.2s;
}

.bory-file-upload__dropzone:hover,
.bory-file-upload__dropzone.is-dragover {
  border-color: var(--el-color-primary);
  background: var(--el-color-primary-light-9);
}

.bory-file-upload__dropzone.is-disabled {
  cursor: not-allowed;
  opacity: 0.6;
}

.bory-file-upload__dropzone-icon {
  color: var(--el-text-color-placeholder);
}

.bory-file-upload__dropzone-text {
  font-size: 13px;
  color: var(--el-text-color-regular);
}

.bory-file-upload__dropzone-tip {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.bory-file-upload__input {
  display: none;
}

.bory-file-upload__list {
  display: flex;
  flex-direction: column;
  gap: 6px;
  margin: 8px 0 0;
  padding: 0;
  list-style: none;
}

.bory-file-upload__item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 6px 8px;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 4px;
  background: var(--el-fill-color-lighter);
}

.bory-file-upload__item-main {
  flex: 1;
  min-width: 0;
}

.bory-file-upload__item-name {
  overflow: hidden;
  font-size: 13px;
  color: var(--el-text-color-primary);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.bory-file-upload__item-meta {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 2px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.bory-file-upload__item-progress {
  margin-top: 4px;
}

.bory-file-upload__item-actions {
  display: flex;
  flex-shrink: 0;
  align-items: center;
}
</style>
