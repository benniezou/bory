<template>
  <div class="bory-image-upload" :class="{ 'is-readonly': readonly }">
    <div class="bory-image-upload__grid">
      <!-- 已绑定图片 -->
      <div
        v-for="(item, index) in relationTiles"
        :key="item.relationId"
        class="bory-image-upload__tile"
      >
        <img
          v-if="thumbMap[item.fileId]"
          class="bory-image-upload__img"
          :src="thumbMap[item.fileId]"
          :alt="item.originalName"
          @click="previewRelation(item)"
        />
        <div v-else class="bory-image-upload__placeholder" @click="previewRelation(item)">
          <el-icon :size="24" :class="{ 'is-loading': thumbLoading[item.fileId] }">
            <component :is="thumbLoading[item.fileId] ? 'Loading' : 'Picture'" />
          </el-icon>
        </div>
        <span v-if="item.isPrimary" class="bory-image-upload__primary-badge">主图</span>
        <div v-if="!readonly && !disabled" class="bory-image-upload__mask">
          <el-button circle size="small" icon="ZoomIn" title="预览" @click.stop="previewRelation(item)" />
          <el-button
            v-if="relationTiles.length > 1"
            circle
            size="small"
            icon="ArrowLeft"
            title="前移"
            :disabled="index === 0"
            @click.stop="moveRelation(index, -1)"
          />
          <el-button
            v-if="relationTiles.length > 1"
            circle
            size="small"
            icon="ArrowRight"
            title="后移"
            :disabled="index === relationTiles.length - 1"
            @click.stop="moveRelation(index, 1)"
          />
          <el-button
            circle
            size="small"
            icon="Star"
            :type="item.isPrimary ? 'warning' : 'default'"
            :title="item.isPrimary ? '当前主图' : '设为主图'"
            @click.stop="setPrimary(item.relationId)"
          />
          <el-button circle size="small" type="danger" icon="Delete" title="移除" @click.stop="handleRemoveRelation(item)" />
        </div>
      </div>

      <!-- 上传中/待绑定/失败条目 -->
      <div
        v-for="item in uploadTiles"
        :key="item.uid"
        class="bory-image-upload__tile is-uploading"
      >
        <img
          v-if="item.localUrl"
          class="bory-image-upload__img"
          :src="item.localUrl"
          :alt="item.originalName"
          @click="previewUploadItem(item)"
        />
        <div v-else class="bory-image-upload__placeholder" @click="previewUploadItem(item)">
          <el-icon :size="24"><Picture /></el-icon>
        </div>
        <div class="bory-image-upload__status" :class="{ 'is-error': item.status === 'FAILED' }">
          <template v-if="item.status === 'FAILED'">
            <span class="bory-image-upload__status-text" :title="item.errorMessage">
              {{ item.errorMessage || '上传失败' }}
            </span>
          </template>
          <template v-else>
            <el-icon
              v-if="item.status === 'UPLOADING' || item.status === 'BINDING'"
              class="is-loading"
            ><Loading /></el-icon>
            <span class="bory-image-upload__status-text">{{ uploadStatusText(item) }}</span>
          </template>
          <el-progress
            v-if="item.status === 'UPLOADING'"
            class="bory-image-upload__progress"
            :percentage="item.progress"
            :stroke-width="3"
            :show-text="false"
          />
        </div>
        <div class="bory-image-upload__mask">
          <el-button
            v-if="item.status === 'UPLOADING' || item.status === 'WAITING'"
            circle
            size="small"
            icon="Close"
            title="取消上传"
            @click.stop="uploadCancel(item.uid)"
          />
          <el-button
            v-if="item.status === 'FAILED'"
            circle
            size="small"
            icon="RefreshRight"
            title="重试"
            @click.stop="uploadRetry(item.uid)"
          />
          <el-button
            v-if="item.status !== 'BOUND'"
            circle
            size="small"
            type="danger"
            icon="Delete"
            title="移除"
            @click.stop="uploadRemove(item.uid)"
          />
        </div>
      </div>

      <!-- 添加按钮 -->
      <div
        v-if="canAdd"
        class="bory-image-upload__tile bory-image-upload__add"
        :class="{ 'is-dragover': dragging }"
        @click="openFileDialog"
        @dragover.prevent="handleDragOver"
        @dragleave.prevent="dragging = false"
        @drop.prevent="handleDrop"
      >
        <el-icon :size="26"><Plus /></el-icon>
        <span>添加图片</span>
      </div>
    </div>

    <div v-if="!readonly" class="bory-image-upload__tip">
      支持 JPG / JPEG / PNG / WebP，最多 {{ maxCount }} 张，单张不超过 {{ formatFileSize(effectiveMaxSize) }}
    </div>

    <input
      ref="inputRef"
      class="bory-image-upload__input"
      type="file"
      :accept="acceptAttr"
      :multiple="maxCount > 1"
      :disabled="disabled || readonly"
      @change="handleInputChange"
    />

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
import { computed, onBeforeUnmount, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Loading, Picture } from '@element-plus/icons-vue'

import {
  fetchPreviewBlob,
  fileErrorMessage,
  type BoryFileInfo,
  type FileAttachmentVO
} from '@/api/common/file'
import { useFilePreview } from '@/composables/useFile/useFilePreview'
import type { FilePreviewTarget } from '@/composables/useFile/useFilePreview'
import { useFileRelation } from '@/composables/useFile/useFileRelation'
import { useFileUpload } from '@/composables/useFile/useFileUpload'
import type { FileUploadItemInternal } from '@/composables/useFile/useFileUpload'
import { DEFAULT_MAX_FILE_SIZE, validateFile } from '@/utils/file/fileValidation'
import BoryFilePreviewDialog from '../FilePreviewDialog/index.vue'

/**
 * FE-02 统一图片上传组件。
 * - 缩略图、多图、排序（前移/后移）、主图、删除、预览、数量限制；
 * - 仅允许 JPG/JPEG/PNG/WebP（SVG/HTML 永不渲染为图片）；
 * - 可选压缩仅作用于上传副本（不回写本地原文件）。
 */

const IMAGE_ACCEPT = ['.jpg', '.jpeg', '.png', '.webp']

const props = withDefaults(defineProps<{
  businessType: string
  businessId?: string
  attachmentType: string
  disabled?: boolean
  readonly?: boolean
  maxCount?: number
  maxFileSize?: number
  /** 上传前压缩副本（仅对超过阈值的 JPG/PNG/WebP 生效，失败回退原文件）。 */
  compress?: boolean
  compressMaxSide?: number
  compressQuality?: number
  existingCount?: number
  /** 目标目录ID；为空时进入公司默认目录。 */
  directoryId?: string
}>(), {
  maxCount: 9,
  compress: false,
  compressMaxSide: 2000,
  compressQuality: 0.85,
  existingCount: 0
})

const emit = defineEmits<{
  (e: 'uploadSuccess', file: BoryFileInfo): void
  (e: 'uploadError', error: Error): void
  (e: 'bindSuccess', fileIds: string[]): void
  (e: 'remove', fileId: string): void
  (e: 'preview', file: BoryFileInfo): void
  (e: 'change', files: BoryFileInfo[]): void
  (e: 'sortChange', files: FileAttachmentVO[]): void
  (e: 'primaryChange', file: FileAttachmentVO, files: FileAttachmentVO[]): void
}>()

const inputRef = ref<HTMLInputElement | null>(null)
const dragging = ref(false)

const relation = useFileRelation({
  businessType: () => props.businessType,
  businessId: () => props.businessId,
  attachmentType: () => props.attachmentType
})

const {
  visibleItems,
  upload,
  cancel: uploadCancel,
  remove: uploadRemove,
  discard: uploadDiscard,
  retry: uploadRetry
} = useFileUpload({
  businessType: () => props.businessType,
  businessId: () => props.businessId,
  attachmentType: () => props.attachmentType,
  autoBind: () => Boolean(props.businessId),
  directoryId: () => props.directoryId,
  maxCount: () => props.maxCount,
  maxFileSize: () => effectiveMaxSize.value,
  accept: () => IMAGE_ACCEPT,
  existingCount: () => relation.relations.value.length + props.existingCount,
  localPreview: () => true,
  onUploadSuccess: (file) => emit('uploadSuccess', file),
  onUploadError: (error) => {
    ElMessage.error(error.message)
    emit('uploadError', error)
  },
  onBindSuccess: (fileIds, _results, item) => {
    uploadDiscard(item.uid)
    void relation.load()
    emit('bindSuccess', fileIds)
  },
  onBindError: (error) => {
    ElMessage.error(error.message)
  },
  onValidationError: (errors) => {
    const first = errors[0]
    const extra = errors.length > 1 ? `（另有 ${errors.length - 1} 个文件未通过校验）` : ''
    ElMessage.warning(`${first.message}${extra}`)
  },
  onRemove: (item) => {
    emitChange()
    if (item.fileId) emit('remove', item.fileId)
  },
  onChange: () => emitChange()
})

const { visible: previewVisible, target: previewTarget, openPreview } = useFilePreview()

const effectiveMaxSize = computed(() => props.maxFileSize && props.maxFileSize > 0 ? props.maxFileSize : DEFAULT_MAX_FILE_SIZE)
const acceptAttr = IMAGE_ACCEPT.join(',')

const relationTiles = computed(() => relation.relations.value)
const uploadTiles = computed(() => visibleItems.value.filter((item: FileUploadItemInternal) => item.status !== 'BOUND' && item.status !== 'REMOVED'))

const canAdd = computed(() => {
  if (props.disabled || props.readonly) return false
  return relationTiles.value.length + uploadTiles.value.length + props.existingCount < props.maxCount
})

// ---------------------------------------------------------------- 缩略图

const thumbMap = reactive<Record<string, string>>({})
const thumbLoading = reactive<Record<string, boolean>>({})
const thumbPending = new Set<string>()

async function ensureThumb(fileId: string): Promise<void> {
  if (!fileId || thumbMap[fileId] || thumbPending.has(fileId)) return
  thumbPending.add(fileId)
  thumbLoading[fileId] = true
  try {
    const blob = await fetchPreviewBlob(fileId)
    if (!thumbMap[fileId]) {
      thumbMap[fileId] = URL.createObjectURL(blob)
    }
  } catch {
    // 缩略图加载失败保持占位，不阻塞其余图片
  } finally {
    thumbPending.delete(fileId)
    thumbLoading[fileId] = false
  }
}

function revokeThumb(fileId: string): void {
  const url = thumbMap[fileId]
  if (url) {
    URL.revokeObjectURL(url)
    delete thumbMap[fileId]
  }
}

watch(
  relationTiles,
  (list: FileAttachmentVO[]) => {
    const ids = new Set(list.map((item: FileAttachmentVO) => item.fileId))
    for (const fileId of Object.keys(thumbMap)) {
      if (!ids.has(fileId)) revokeThumb(fileId)
    }
    for (const item of list) {
      if (item.previewAvailable === false) continue
      void ensureThumb(item.fileId)
    }
  },
  { immediate: true }
)

watch(
  () => [props.businessType, props.businessId ?? '', props.attachmentType].join('|'),
  () => {
    if (props.businessId) {
      void relation.load()
    } else {
      relation.reset()
    }
  },
  { immediate: true }
)

onBeforeUnmount(() => {
  for (const fileId of Object.keys(thumbMap)) {
    revokeThumb(fileId)
  }
})

// ---------------------------------------------------------------- 选择与上传

function openFileDialog(): void {
  if (!canAdd.value) return
  inputRef.value?.click()
}

function emitChange(): void {
  emit('change', visibleItems.value.filter((item: FileUploadItemInternal) => item.info).map((item: FileUploadItemInternal) => item.info as BoryFileInfo))
}

function handleInputChange(event: Event): void {
  const input = event.target as HTMLInputElement | null
  const files = Array.from(input?.files ?? [])
  if (input) input.value = ''
  if (files.length > 0) void handleFiles(files)
}

function handleDragOver(): void {
  if (!canAdd.value) return
  dragging.value = true
}

function handleDrop(event: DragEvent): void {
  dragging.value = false
  if (!canAdd.value) return
  const files = Array.from(event.dataTransfer?.files ?? [])
  if (files.length > 0) void handleFiles(files)
}

async function handleFiles(files: File[]): Promise<void> {
  if (props.disabled || props.readonly) return
  let list = files
  if (props.compress) {
    list = await Promise.all(files.map(async (file) => {
      const invalid = validateFile(file, { accept: IMAGE_ACCEPT, maxFileSize: effectiveMaxSize.value })
      if (invalid) return file
      return compressImageFile(file, props.compressMaxSide, props.compressQuality)
    }))
  }
  upload(list)
}

function loadImageElement(file: File): Promise<HTMLImageElement> {
  return new Promise((resolve, reject) => {
    const url = URL.createObjectURL(file)
    const image = new Image()
    image.onload = () => {
      URL.revokeObjectURL(url)
      resolve(image)
    }
    image.onerror = () => {
      URL.revokeObjectURL(url)
      reject(new Error('图片加载失败'))
    }
    image.src = url
  })
}

/** 生成压缩后的上传副本；失败或压缩后未变小则回退原文件。 */
async function compressImageFile(file: File, maxSide: number, quality: number): Promise<File> {
  try {
    if (!['image/jpeg', 'image/png', 'image/webp'].includes(file.type)) return file
    if (file.size <= 512 * 1024) return file
    const image = await loadImageElement(file)
    const width = image.naturalWidth || image.width
    const height = image.naturalHeight || image.height
    if (!width || !height) return file
    const scale = Math.min(1, maxSide / Math.max(width, height))
    const targetWidth = Math.max(1, Math.round(width * scale))
    const targetHeight = Math.max(1, Math.round(height * scale))
    const canvas = document.createElement('canvas')
    canvas.width = targetWidth
    canvas.height = targetHeight
    const context = canvas.getContext('2d')
    if (!context) return file
    context.drawImage(image, 0, 0, targetWidth, targetHeight)
    const outputType = file.type === 'image/png' ? 'image/png' : 'image/jpeg'
    const blob = await new Promise<Blob | null>((resolve) => {
      canvas.toBlob(resolve, outputType, quality)
    })
    if (!blob || blob.size >= file.size) return file
    const name = outputType === 'image/jpeg' ? file.name.replace(/\.(webp|png)$/i, '.jpg') : file.name
    return new File([blob], name, { type: outputType, lastModified: Date.now() })
  } catch {
    return file
  }
}

// ---------------------------------------------------------------- 已绑定图片操作

function previewRelation(item: FileAttachmentVO): void {
  const target: FilePreviewTarget = {
    fileId: item.fileId,
    fileName: item.originalName,
    mimeType: item.contentType ?? undefined,
    fileExtension: item.fileExt ?? undefined,
    fileSize: item.fileSize ?? undefined
  }
  openPreview(target)
  emit('preview', {
    fileId: item.fileId,
    originalName: item.originalName,
    fileExt: item.fileExt ?? '',
    contentType: item.contentType ?? '',
    fileSize: item.fileSize ?? 0,
    fileCategory: item.fileCategory,
    fileStatus: item.fileStatus ?? 'ACTIVE',
    uploadTime: item.uploadTime ?? ''
  })
}

async function handleRemoveRelation(file: FileAttachmentVO): Promise<void> {
  if (props.disabled || props.readonly) return
  try {
    await ElMessageBox.confirm(`确定移除图片「${file.originalName}」吗？`, '提示', {
      type: 'warning',
      confirmButtonText: '移除',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }
  try {
    await relation.unbindNow(file.relationId, '图片移除')
    emit('remove', file.fileId)
    emitChange()
  } catch (error) {
    ElMessage.error(fileErrorMessage(error, '图片移除失败'))
  }
}

function moveRelation(index: number, direction: -1 | 1): void {
  const list = relation.relations.value
  const targetIndex = index + direction
  if (targetIndex < 0 || targetIndex >= list.length) return
  const [moved] = list.splice(index, 1)
  list.splice(targetIndex, 0, moved)
  emit('sortChange', [...list])
}

function setPrimary(relationId: string): void {
  const list = relation.relations.value
  const target = list.find((item: FileAttachmentVO) => item.relationId === relationId)
  if (!target) return
  for (const item of list) {
    item.isPrimary = item.relationId === relationId
  }
  emit('primaryChange', target, [...list])
}

// ---------------------------------------------------------------- 上传条目操作

function uploadStatusText(item: FileUploadItemInternal): string {
  switch (item.status) {
    case 'WAITING':
      return '等待上传'
    case 'UPLOADING':
      return `上传中 ${item.progress}%`
    case 'UPLOADED':
      return '待绑定'
    case 'BINDING':
      return '绑定中…'
    case 'BOUND':
      return '已绑定'
    default:
      return ''
  }
}

function previewUploadItem(item: FileUploadItemInternal): void {
  openPreview({
    fileId: item.fileId,
    fileName: item.originalName,
    mimeType: item.info?.contentType,
    fileExtension: item.info?.fileExt,
    fileSize: item.fileSize,
    localUrl: item.localUrl
  })
}

defineExpose({
  refresh: relation.refresh,
  upload: handleFiles,
  getBoundFileIds: () => relation.relations.value.map((item: FileAttachmentVO) => item.fileId)
})
</script>

<style scoped>
.bory-image-upload {
  width: 100%;
}

.bory-image-upload__grid {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.bory-image-upload__tile {
  position: relative;
  width: 104px;
  height: 104px;
  overflow: hidden;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 6px;
  background: var(--el-fill-color-lighter);
}

.bory-image-upload__img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  cursor: pointer;
}

.bory-image-upload__placeholder {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 100%;
  height: 100%;
  color: var(--el-text-color-placeholder);
  cursor: pointer;
}

.bory-image-upload__primary-badge {
  position: absolute;
  top: 0;
  left: 0;
  padding: 1px 6px;
  border-radius: 0 0 6px 0;
  background: var(--el-color-warning);
  color: #fff;
  font-size: 11px;
  line-height: 16px;
}

.bory-image-upload__mask {
  position: absolute;
  inset: 0;
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: center;
  gap: 4px;
  padding: 4px;
  background: rgba(0, 0, 0, 0.5);
  opacity: 0;
  transition: opacity 0.2s;
}

.bory-image-upload__tile:hover .bory-image-upload__mask {
  opacity: 1;
}

.bory-image-upload__status {
  position: absolute;
  left: 0;
  right: 0;
  bottom: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding: 3px 6px;
  background: rgba(0, 0, 0, 0.6);
  color: #fff;
  font-size: 11px;
  line-height: 15px;
}

.bory-image-upload__status.is-error {
  background: rgba(245, 108, 108, 0.88);
}

.bory-image-upload__status-text {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.bory-image-upload__progress {
  width: 100%;
}

.bory-image-upload__add {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 4px;
  border-style: dashed;
  border-color: var(--el-border-color);
  background: var(--el-fill-color-blank);
  color: var(--el-text-color-secondary);
  font-size: 12px;
  cursor: pointer;
  transition: border-color 0.2s, color 0.2s;
}

.bory-image-upload__add:hover,
.bory-image-upload__add.is-dragover {
  border-color: var(--el-color-primary);
  color: var(--el-color-primary);
}

.bory-image-upload__tip {
  margin-top: 6px;
  color: var(--el-text-color-secondary);
  font-size: 12px;
}

.bory-image-upload__input {
  display: none;
}
</style>
