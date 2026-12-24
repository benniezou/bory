<template>
  <div class="bory-file-attachment" :class="{ 'is-readonly': readonly }">
    <div class="bory-file-attachment__header">
      <div class="bory-file-attachment__title-wrap">
        <span class="bory-file-attachment__title">{{ headerTitle }}</span>
        <span v-if="totalCount > 0" class="bory-file-attachment__count">共 {{ totalCount }} 个</span>
      </div>
      <div v-if="scopedType && scopedGroup && showUploadArea" class="bory-file-attachment__header-actions">
        <BoryFileUpload
          compact
          clear-on-bound
          :business-type="businessType"
          :business-id="businessId"
          :attachment-type="scopedGroup.attachmentType"
          :accept="effectiveAccept"
          :max-file-size="effectiveMaxFileSize"
          :max-count="scopedGroup.maxCount"
          :existing-count="scopedGroup.files.length"
          :multiple="multiple"
          :disabled="disabled"
          :auto-bind="autoBind"
          button-text="上传附件"
          @upload-success="handleUploadSuccess"
          @upload-error="handleUploadError"
          @bind-success="handleBindSuccess"
        />
      </div>
    </div>

    <div v-loading="relationLoading" class="bory-file-attachment__body">
      <div v-if="allGroups.length === 0" class="bory-file-attachment__empty">
        {{ emptyText || '暂无附件' }}
      </div>

      <div
        v-for="group in allGroups"
        :key="group.attachmentType || '__default'"
        class="bory-file-attachment__group"
      >
        <div v-if="!scopedType" class="bory-file-attachment__group-header">
          <span class="bory-file-attachment__group-title">{{ group.attachmentName }}</span>
          <span class="bory-file-attachment__count">
            {{ group.files.length }}{{ group.maxCount ? ` / ${group.maxCount}` : '' }}
          </span>
          <div v-if="group.showUpload" class="bory-file-attachment__header-actions">
            <BoryFileUpload
              compact
              clear-on-bound
              :business-type="businessType"
              :business-id="businessId"
              :attachment-type="group.attachmentType"
              :accept="effectiveAccept"
              :max-file-size="effectiveMaxFileSize"
              :max-count="group.maxCount"
              :existing-count="group.files.length"
              :multiple="multiple"
              :disabled="disabled"
              :auto-bind="autoBind"
              button-text="上传附件"
              @upload-success="handleUploadSuccess"
              @upload-error="handleUploadError"
              @bind-success="handleBindSuccess"
            />
          </div>
        </div>

        <ul v-if="group.files.length > 0" class="bory-file-attachment__list">
          <li
            v-for="(file, index) in group.files"
            :key="file.relationId"
            class="bory-file-attachment__item"
          >
            <el-icon
              class="bory-file-attachment__item-icon"
              :size="20"
              :style="{ color: fileIconColor(file.fileCategory, file.originalName) }"
            >
              <component :is="fileIconName(file.fileCategory, file.originalName)" />
            </el-icon>
            <div class="bory-file-attachment__item-main">
              <div class="bory-file-attachment__item-name">
                <span
                  class="bory-file-attachment__name-link"
                  :title="file.originalName"
                  @click="previewFile(file)"
                >{{ file.originalName }}</span>
                <el-tag v-if="file.isPrimary" size="small" type="warning" effect="plain">主附件</el-tag>
              </div>
              <div class="bory-file-attachment__item-meta">
                <span>{{ formatFileSize(file.fileSize) }}</span>
                <span v-if="file.fileExt">· {{ fileExtLabel(file.fileExt) }}</span>
                <span v-if="file.uploadUserName">· 上传人：{{ file.uploadUserName }}</span>
                <span v-if="file.uploadTime">· {{ formatFileTime(file.uploadTime) }}</span>
              </div>
            </div>
            <div class="bory-file-attachment__item-actions">
              <el-button link type="primary" icon="View" @click="previewFile(file)">预览</el-button>
              <el-button
                link
                type="primary"
                icon="Download"
                :loading="isDownloading(file.fileId)"
                @click="downloadFileRow(file)"
              >下载</el-button>
              <template v-if="!readonly && !disabled">
                <el-button
                  v-if="group.files.length > 1"
                  link
                  icon="ArrowUp"
                  title="上移"
                  :disabled="index === 0"
                  @click="moveFile(group, index, -1)"
                />
                <el-button
                  v-if="group.files.length > 1"
                  link
                  icon="ArrowDown"
                  title="下移"
                  :disabled="index === group.files.length - 1"
                  @click="moveFile(group, index, 1)"
                />
                <el-button
                  link
                  :type="file.isPrimary ? 'warning' : 'primary'"
                  icon="Star"
                  :title="file.isPrimary ? '当前主附件' : '设为主附件'"
                  @click="setPrimary(file)"
                />
                <el-button link type="danger" icon="Delete" @click="handleUnbind(file)">解绑</el-button>
              </template>
            </div>
          </li>
        </ul>
        <div v-else class="bory-file-attachment__empty">{{ emptyText || '暂无附件' }}</div>
      </div>

      <div v-if="pendingRemovals.length > 0" class="bory-file-attachment__pending">
        <div class="bory-file-attachment__pending-title">待解绑（保存后生效）</div>
        <ul class="bory-file-attachment__list">
          <li
            v-for="item in pendingRemovals"
            :key="item.relationId"
            class="bory-file-attachment__item is-pending"
          >
            <el-icon
              class="bory-file-attachment__item-icon"
              :size="20"
              :style="{ color: fileIconColor(item.fileCategory, item.originalName) }"
            >
              <component :is="fileIconName(item.fileCategory, item.originalName)" />
            </el-icon>
            <div class="bory-file-attachment__item-main">
              <div class="bory-file-attachment__item-name">
                <span class="bory-file-attachment__name-link is-strike">{{ item.originalName }}</span>
              </div>
              <div class="bory-file-attachment__item-meta">
                <span>{{ formatFileSize(item.fileSize) }}</span>
              </div>
            </div>
            <div class="bory-file-attachment__item-actions">
              <el-button
                v-if="!readonly && !disabled"
                link
                type="primary"
                @click="handleRestore(item.relationId)"
              >撤销</el-button>
            </div>
          </li>
        </ul>
      </div>
    </div>

    <BoryFilePreviewDialog
      v-model="previewVisible"
      :file-id="previewTarget?.fileId"
      :file-name="previewTarget?.fileName"
      :mime-type="previewTarget?.mimeType"
      :file-extension="previewTarget?.fileExtension"
      :file-size="previewTarget?.fileSize"
      :preview-available="previewTarget?.previewAvailable"
      :local-url="previewTarget?.localUrl"
    />
  </div>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'

import {
  fileErrorMessage,
  getAttachmentTypes,
  getBusinessTypes,
  type BoryFileInfo,
  type FileAttachmentTypeVO,
  type FileAttachmentVO,
  type FileBusinessTypeVO,
  type FileRelationCommand
} from '@/api/common/file'
import { useFileDownload } from '@/composables/useFile/useFileDownload'
import { useFilePreview } from '@/composables/useFile/useFilePreview'
import type { FilePreviewTarget } from '@/composables/useFile/useFilePreview'
import { useFileRelation } from '@/composables/useFile/useFileRelation'
import { fileIconColor, fileIconName } from '@/utils/file/fileIcon'
import { fileExtLabel, formatFileSize, formatFileTime } from '@/utils/file/fileFormat'
import { DEFAULT_MAX_FILE_SIZE } from '@/utils/file/fileValidation'
import BoryFilePreviewDialog from '../FilePreviewDialog/index.vue'
import BoryFileUpload from '../FileUpload/index.vue'

/**
 * FE-03 统一业务附件组件。
 * - 按 attachmentType 配置分组展示、图标/名称/大小、预览、下载、解绑、排序、主附件；
 * - 上传成功后自动绑定并刷新，待上传/已上传待绑定状态由内嵌 BoryFileUpload 呈现；
 * - deferredUnbind=true 时解绑先暂存（可撤销，保存时通过 buildSaveChanges/commitChanges 提交），
 *   取消编辑不得误解绑；否则确认后立即解绑。
 */

interface AttachmentGroup {
  attachmentType: string
  attachmentName: string
  maxCount?: number
  files: FileAttachmentVO[]
  showUpload: boolean
}

const CATEGORY_ACCEPT: Record<string, string[]> = {
  IMAGE: ['.jpg', '.jpeg', '.png', '.webp', '.gif', '.bmp'],
  PDF: ['.pdf'],
  SPREADSHEET: ['.xls', '.xlsx', '.xlsm', '.csv'],
  DOCUMENT: ['.doc', '.docx', '.ppt', '.pptx', '.txt', '.md'],
  VIDEO: ['.mp4', '.avi', '.mov', '.wmv', '.mkv', '.webm'],
  AUDIO: ['.mp3', '.wav', '.flac', '.aac', '.ogg', '.m4a'],
  ARCHIVE: ['.zip', '.rar', '.7z', '.tar', '.gz']
}

const props = withDefaults(defineProps<{
  businessType: string
  businessId?: string
  attachmentType?: string
  disabled?: boolean
  readonly?: boolean
  maxCount?: number
  maxFileSize?: number
  accept?: string[]
  multiple?: boolean
  autoBind?: boolean
  deferredUnbind?: boolean
  title?: string
  emptyText?: string
  showUpload?: boolean
}>(), {
  multiple: true,
  autoBind: true,
  deferredUnbind: false,
  showUpload: true
})

const emit = defineEmits<{
  (e: 'uploadSuccess', file: BoryFileInfo): void
  (e: 'uploadError', error: Error): void
  (e: 'bindSuccess', fileIds: string[]): void
  (e: 'remove', file: FileAttachmentVO): void
  (e: 'preview', file: FileAttachmentVO): void
  (e: 'download', file: FileAttachmentVO): void
  (e: 'sortChange', files: FileAttachmentVO[]): void
  (e: 'primaryChange', file: FileAttachmentVO, files: FileAttachmentVO[]): void
  (e: 'change', files: FileAttachmentVO[]): void
}>()

const {
  relations,
  pendingRemovals,
  loading: relationLoading,
  load: loadRelations,
  unbindNow,
  stageRemoval,
  restoreRemoval,
  isPendingRemoval,
  buildSaveChanges,
  commitChanges: commitRelationChanges
} = useFileRelation({
  businessType: () => props.businessType,
  businessId: () => props.businessId,
  attachmentType: () => props.attachmentType
})

const businessConfigs = ref<FileBusinessTypeVO[]>([])
const attachmentConfigs = ref<FileAttachmentTypeVO[]>([])

async function loadConfigs(): Promise<void> {
  if (!props.businessType) {
    businessConfigs.value = []
    attachmentConfigs.value = []
    return
  }
  try {
    const [businessTypes, attachmentTypes] = await Promise.all([
      getBusinessTypes(),
      getAttachmentTypes(props.businessType)
    ])
    businessConfigs.value = businessTypes
    attachmentConfigs.value = attachmentTypes
  } catch {
    businessConfigs.value = []
    attachmentConfigs.value = []
  }
}

watch(() => props.businessType, () => {
  void loadConfigs()
}, { immediate: true })

watch(
  () => [props.businessType, props.businessId ?? '', props.attachmentType ?? ''].join('|'),
  () => {
    if (props.businessId) {
      void loadRelations()
    } else {
      relations.value = []
    }
  },
  { immediate: true }
)

const businessConfig = computed<FileBusinessTypeVO | undefined>(() =>
  businessConfigs.value.find((item: FileBusinessTypeVO) => item.businessType === props.businessType)
)

const effectiveAccept = computed<string[] | undefined>(() => {
  if (props.accept && props.accept.length > 0) return props.accept
  const categories = businessConfig.value?.allowFileCategories
  if (!categories || categories.length === 0) return undefined
  const tokens: string[] = []
  for (const category of categories) {
    const exts = CATEGORY_ACCEPT[category]
    if (exts) tokens.push(...exts)
  }
  return tokens.length > 0 ? Array.from(new Set(tokens)) : undefined
})

const effectiveMaxFileSize = computed<number>(() => {
  if (props.maxFileSize && props.maxFileSize > 0) return props.maxFileSize
  const configured = businessConfig.value?.maxFileSize
  if (configured && configured >= 1024) return configured
  return DEFAULT_MAX_FILE_SIZE
})

const scopedType = computed(() => (props.attachmentType || '').trim())

const showUploadArea = computed(() => props.showUpload !== false && !props.disabled && !props.readonly)

function resolveGroupMaxCount(type: string): number | undefined {
  if (props.maxCount && props.maxCount > 0) return props.maxCount
  const cfg = attachmentConfigs.value.find((item: FileAttachmentTypeVO) => item.attachmentType === type)
  if (cfg?.maxCount && cfg.maxCount > 0) return cfg.maxCount
  return undefined
}

const scopedGroup = computed<AttachmentGroup | null>(() => {
  const type = scopedType.value
  if (!type) return null
  const cfg = attachmentConfigs.value.find((item: FileAttachmentTypeVO) => item.attachmentType === type)
  return {
    attachmentType: type,
    attachmentName: cfg?.attachmentName || props.title || '附件资料',
    maxCount: resolveGroupMaxCount(type),
    files: relations.value.filter((file: FileAttachmentVO) => file.attachmentType === type),
    showUpload: false
  }
})

const allGroups = computed<AttachmentGroup[]>(() => {
  if (scopedType.value) {
    return scopedGroup.value ? [scopedGroup.value] : []
  }
  const uploadable = showUploadArea.value
  const map = new Map<string, AttachmentGroup>()
  for (const cfg of attachmentConfigs.value) {
    if (cfg.status && cfg.status !== 'ENABLED') continue
    map.set(cfg.attachmentType, {
      attachmentType: cfg.attachmentType,
      attachmentName: cfg.attachmentName || cfg.attachmentType,
      maxCount: resolveGroupMaxCount(cfg.attachmentType),
      files: [],
      showUpload: uploadable
    })
  }
  for (const file of relations.value) {
    const type = file.attachmentType || ''
    let group = map.get(type)
    if (!group) {
      group = {
        attachmentType: type,
        attachmentName: type || '其他附件',
        maxCount: resolveGroupMaxCount(type),
        files: [],
        showUpload: uploadable && Boolean(type)
      }
      map.set(type, group)
    }
    group.files.push(file)
  }
  return Array.from(map.values()).filter((group) => group.files.length > 0 || uploadable)
})

const headerTitle = computed(() => {
  if (scopedType.value) {
    return attachmentConfigs.value.find((item: FileAttachmentTypeVO) => item.attachmentType === scopedType.value)?.attachmentName ||
      props.title || '附件资料'
  }
  return props.title || '附件资料'
})

const totalCount = computed(() => relations.value.length)

// ---------------------------------------------------------------- 预览 / 下载

const { visible: previewVisible, target: previewTarget, openPreview } = useFilePreview()
const { download, isDownloading } = useFileDownload()

function emitChange(): void {
  emit('change', [...relations.value])
}

function previewFile(file: FileAttachmentVO): void {
  const target: FilePreviewTarget = {
    fileId: file.fileId,
    fileName: file.originalName,
    mimeType: file.contentType ?? undefined,
    fileExtension: file.fileExt ?? undefined,
    fileSize: file.fileSize ?? undefined,
    previewAvailable: file.previewAvailable
  }
  openPreview(target)
  emit('preview', file)
}

async function downloadFileRow(file: FileAttachmentVO): Promise<void> {
  const ok = await download(file.fileId, file.originalName)
  if (ok) emit('download', file)
}

// ---------------------------------------------------------------- 解绑（即时 / 暂存）

async function handleUnbind(file: FileAttachmentVO): Promise<void> {
  if (props.disabled || props.readonly) return
  if (props.deferredUnbind) {
    stageRemoval(file.relationId)
    emit('remove', file)
    emitChange()
    return
  }
  try {
    await ElMessageBox.confirm(`确定解绑附件「${file.originalName}」吗？`, '提示', {
      type: 'warning',
      confirmButtonText: '解绑',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }
  try {
    await unbindNow(file.relationId, '业务附件解绑')
    emit('remove', file)
    emitChange()
  } catch (error) {
    ElMessage.error(fileErrorMessage(error, '附件解绑失败'))
  }
}

function handleRestore(relationId: string): void {
  restoreRemoval(relationId)
  emitChange()
}

// ---------------------------------------------------------------- 排序 / 主附件（本地状态）

function moveFile(group: AttachmentGroup, index: number, direction: -1 | 1): void {
  const targetIndex = index + direction
  if (targetIndex < 0 || targetIndex >= group.files.length) return
  const list = relations.value
  const sourcePos = list.findIndex((item: FileAttachmentVO) => item.relationId === group.files[index].relationId)
  const targetPos = list.findIndex((item: FileAttachmentVO) => item.relationId === group.files[targetIndex].relationId)
  if (sourcePos < 0 || targetPos < 0) return
  const [moved] = list.splice(sourcePos, 1)
  list.splice(targetPos, 0, moved)
  const ordered = [...group.files]
  const [movedSnapshot] = ordered.splice(index, 1)
  ordered.splice(targetIndex, 0, movedSnapshot)
  emit('sortChange', ordered)
}

function setPrimary(file: FileAttachmentVO): void {
  const type = file.attachmentType
  for (const item of relations.value) {
    if (item.attachmentType === type) {
      item.isPrimary = item.relationId === file.relationId
    }
  }
  const sameGroup = relations.value
    .filter((item: FileAttachmentVO) => item.attachmentType === type)
    .map((item: FileAttachmentVO) => ({ ...item }))
  const primary = sameGroup.find((item: FileAttachmentVO) => item.relationId === file.relationId) ?? file
  emit('primaryChange', primary, sameGroup)
}

// ---------------------------------------------------------------- 上传回调

function handleUploadSuccess(file: BoryFileInfo): void {
  emit('uploadSuccess', file)
}

function handleUploadError(error: Error): void {
  ElMessage.error(error.message)
  emit('uploadError', error)
}

function handleBindSuccess(fileIds: string[]): void {
  emit('bindSuccess', fileIds)
  void loadRelations()
}

async function commitChanges(extraBind: FileRelationCommand[] = []) {
  const results = await commitRelationChanges(extraBind)
  emitChange()
  return results
}

defineExpose({
  load: loadRelations,
  refresh: loadRelations,
  relations,
  pendingRemovals,
  buildSaveChanges,
  commitChanges,
  stageRemoval,
  restoreRemoval,
  isPendingRemoval
})
</script>

<style scoped>
.bory-file-attachment {
  width: 100%;
  padding: 10px 12px;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 6px;
  background: var(--el-fill-color-blank);
  box-sizing: border-box;
}

.bory-file-attachment__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.bory-file-attachment__title-wrap {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.bory-file-attachment__title {
  font-size: 14px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.bory-file-attachment__count {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.bory-file-attachment__body {
  margin-top: 8px;
}

.bory-file-attachment__group + .bory-file-attachment__group {
  margin-top: 10px;
  padding-top: 10px;
  border-top: 1px dashed var(--el-border-color-lighter);
}

.bory-file-attachment__group-header {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 6px;
}

.bory-file-attachment__group-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-regular);
}

.bory-file-attachment__header-actions {
  margin-left: auto;
}

.bory-file-attachment__list {
  display: flex;
  flex-direction: column;
  gap: 4px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.bory-file-attachment__item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 6px 8px;
  border-radius: 4px;
  background: var(--el-fill-color-lighter);
}

.bory-file-attachment__item.is-pending {
  opacity: 0.85;
}

.bory-file-attachment__item-icon {
  flex-shrink: 0;
}

.bory-file-attachment__item-main {
  flex: 1;
  min-width: 0;
}

.bory-file-attachment__item-name {
  display: flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
  font-size: 13px;
}

.bory-file-attachment__name-link {
  overflow: hidden;
  color: var(--el-color-primary);
  text-overflow: ellipsis;
  white-space: nowrap;
  cursor: pointer;
}

.bory-file-attachment__name-link.is-strike {
  color: var(--el-text-color-secondary);
  text-decoration: line-through;
  cursor: default;
}

.bory-file-attachment__item-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
  margin-top: 2px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.bory-file-attachment__item-actions {
  display: flex;
  flex-shrink: 0;
  align-items: center;
  gap: 2px;
}

.bory-file-attachment__empty {
  padding: 12px 0;
  color: var(--el-text-color-placeholder);
  font-size: 12px;
  text-align: center;
}

.bory-file-attachment__pending {
  margin-top: 10px;
  padding-top: 10px;
  border-top: 1px dashed var(--el-border-color);
}

.bory-file-attachment__pending-title {
  margin-bottom: 6px;
  color: var(--el-color-warning);
  font-size: 12px;
}
</style>
