<script setup lang="ts">
import { ref } from 'vue'
import { ElMessage } from 'element-plus'

import SealFilePreviewDialog from './SealFilePreviewDialog.vue'
import { uploadSealFile, downloadSealFile } from '@/api/gad/affair/seal-file'
import type { SealFileVO, SealUploadResult } from '@/types/gad/affair/seal'
import { normalizeError } from '@/utils/gad/common/error-normalizer'

/** 印章域附件列表：展示、预览、下载、删除，以及可选的上传入口。 */
const props = withDefaults(
  defineProps<{
    files?: SealFileVO[]
    uploadable?: boolean
    editable?: boolean
    disabled?: boolean
    uploadBizType?: string
    accept?: string
    maxFileSize?: number
    emptyText?: string
  }>(),
  {
    files: () => [],
    uploadable: false,
    editable: false,
    disabled: false,
    uploadBizType: 'ADM_SEAL_APPLICATION',
    accept: '.pdf,.doc,.docx,.xls,.xlsx,.png,.jpg,.jpeg,.gif,.webp,.txt',
    maxFileSize: 20 * 1024 * 1024,
    emptyText: '暂无附件'
  }
)

const emit = defineEmits<{
  uploaded: [result: SealUploadResult]
  remove: [file: SealFileVO]
}>()

const fileInput = ref<HTMLInputElement | null>(null)
const uploading = ref(false)
const downloadingId = ref('')

const previewVisible = ref(false)
const previewTarget = ref<SealFileVO | null>(null)

function formatSize(size: number): string {
  if (size >= 1024 * 1024) return `${(size / 1024 / 1024).toFixed(1)} MB`
  if (size >= 1024) return `${Math.round(size / 1024)} KB`
  return `${size} B`
}

function triggerSelect(): void {
  if (props.disabled || uploading.value) return
  fileInput.value?.click()
}

async function handleFileChange(event: Event): Promise<void> {
  const input = event.target as HTMLInputElement
  const file = input.files && input.files[0] ? input.files[0] : null
  input.value = ''
  if (!file) return
  if (file.size > props.maxFileSize) {
    ElMessage.warning(`文件大小超过 ${formatSize(props.maxFileSize)} 限制`)
    return
  }
  uploading.value = true
  try {
    const result = await uploadSealFile(file, props.uploadBizType)
    emit('uploaded', result)
  } catch (error) {
    ElMessage.error(normalizeError(error).message || '附件上传失败')
  } finally {
    uploading.value = false
  }
}

function openPreview(file: SealFileVO): void {
  previewTarget.value = file
  previewVisible.value = true
}

async function handleDownload(file: SealFileVO): Promise<void> {
  if (!file.fileId) {
    ElMessage.warning('缺少文件标识，无法下载')
    return
  }
  const key = String(file.fileId)
  if (downloadingId.value === key) return
  downloadingId.value = key
  try {
    await downloadSealFile(file.fileId, file.originalName)
  } catch (error) {
    ElMessage.error(normalizeError(error).message || '附件下载失败')
  } finally {
    downloadingId.value = ''
  }
}
</script>

<template>
  <div class="seal-attachments">
    <div v-if="uploadable" class="seal-attachments__toolbar">
      <input
        ref="fileInput"
        type="file"
        class="seal-attachments__input"
        :accept="accept"
        @change="handleFileChange"
      />
      <el-button type="primary" plain size="small" :loading="uploading" :disabled="disabled" @click="triggerSelect">
        上传附件
      </el-button>
      <span class="seal-attachments__tip">单个文件不超过 {{ formatSize(maxFileSize) }}</span>
    </div>
    <el-empty v-if="!files || files.length === 0" :image-size="56" :description="emptyText" />
    <ul v-else class="seal-attachments__list">
      <li v-for="file in files" :key="file.fileId || file.relationId || file.originalName" class="seal-attachments__item">
        <span class="seal-attachments__name">{{ file.originalName || '未命名附件' }}</span>
        <span class="seal-attachments__actions">
          <el-button link type="primary" size="small" @click="openPreview(file)">预览</el-button>
          <el-button
            link
            type="primary"
            size="small"
            :loading="downloadingId === String(file.fileId || '')"
            @click="handleDownload(file)"
          >
            下载
          </el-button>
          <el-button
            v-if="editable"
            link
            type="danger"
            size="small"
            :disabled="disabled"
            @click="emit('remove', file)"
          >
            删除
          </el-button>
        </span>
      </li>
    </ul>

    <SealFilePreviewDialog
      v-model="previewVisible"
      :file-id="previewTarget?.fileId"
      :file-name="previewTarget?.originalName"
      :mime-type="previewTarget?.mimeType"
      :file-extension="previewTarget?.fileExtension"
    />
  </div>
</template>

<style scoped>
.seal-attachments__toolbar {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 8px;
}

.seal-attachments__input {
  display: none;
}

.seal-attachments__tip {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.seal-attachments__list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.seal-attachments__item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 6px 10px;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 4px;
  background: var(--el-fill-color-lighter);
}

.seal-attachments__name {
  font-size: 13px;
  word-break: break-all;
}

.seal-attachments__actions {
  display: inline-flex;
  align-items: center;
  flex-shrink: 0;
}
</style>
