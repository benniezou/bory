<script setup lang="ts">
import { computed, ref } from 'vue'
import { ElMessage } from 'element-plus'

import SealFilePreviewDialog from './SealFilePreviewDialog.vue'
import { downloadSealFile, uploadSealFile } from '@/api/gad/affair/seal-file'
import type { SealUploadResult } from '@/types/gad/affair/seal'
import { normalizeError } from '@/utils/gad/common/error-normalizer'

/**
 * 单附件槽位：支持受控文件（fileId）、本地临时文件（localUrl）的上传、预览、下载与移除。
 * 业务侧只在 uploaded / remove 事件里维护表单状态，本地 URL 由业务侧统一回收。
 */
const props = withDefaults(
  defineProps<{
    fileId?: string | null
    localUrl?: string | null
    fileName?: string | null
    mimeType?: string | null
    fileExtension?: string | null
    disabled?: boolean
    disabledUpload?: boolean
    clearable?: boolean
    bizType?: string
    uploadText?: string
    accept?: string
    maxFileSize?: number
  }>(),
  {
    fileId: null,
    localUrl: null,
    fileName: null,
    mimeType: null,
    fileExtension: null,
    disabled: false,
    disabledUpload: false,
    clearable: true,
    bizType: 'ADM_SEAL_APPLICATION_DETAIL',
    uploadText: '上传附件',
    accept: '.pdf,.doc,.docx,.xls,.xlsx,.png,.jpg,.jpeg,.txt',
    maxFileSize: 20 * 1024 * 1024
  }
)

const emit = defineEmits<{
  uploaded: [
    payload: {
      result: SealUploadResult
      localUrl: string
      fileName: string
      mimeType: string
      fileExtension: string
    }
  ]
  remove: []
}>()

const fileInput = ref<HTMLInputElement | null>(null)
const uploading = ref(false)
const downloading = ref(false)
const previewVisible = ref(false)

const hasFile = computed(() => Boolean(props.localUrl || props.fileId || props.fileName))

function formatSize(size: number): string {
  if (size >= 1024 * 1024) return `${(size / 1024 / 1024).toFixed(1)} MB`
  if (size >= 1024) return `${Math.round(size / 1024)} KB`
  return `${size} B`
}

function extensionOf(name: string): string {
  const idx = name.lastIndexOf('.')
  return idx >= 0 ? name.slice(idx + 1).toLowerCase() : ''
}

function triggerSelect(): void {
  if (props.disabled || props.disabledUpload || uploading.value) return
  fileInput.value?.click()
}

async function handleChange(event: Event): Promise<void> {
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
    const result = await uploadSealFile(file, props.bizType)
    emit('uploaded', {
      result,
      localUrl: URL.createObjectURL(file),
      fileName: result.originalFilename || file.name,
      mimeType: file.type || '',
      fileExtension: extensionOf(file.name)
    })
  } catch (error) {
    ElMessage.error(normalizeError(error).message || '附件上传失败')
  } finally {
    uploading.value = false
  }
}

function openPreview(): void {
  if (!hasFile.value) return
  previewVisible.value = true
}

async function handleDownload(): Promise<void> {
  if (downloading.value) return
  const targetName = props.fileName || 'attachment'
  downloading.value = true
  try {
    if (props.localUrl) {
      const link = document.createElement('a')
      link.href = props.localUrl
      link.download = targetName
      link.style.display = 'none'
      document.body.appendChild(link)
      link.click()
      document.body.removeChild(link)
      return
    }
    if (!props.fileId) {
      ElMessage.warning('缺少文件标识，无法下载')
      return
    }
    await downloadSealFile(props.fileId, targetName)
  } catch (error) {
    ElMessage.error(normalizeError(error).message || '附件下载失败')
  } finally {
    downloading.value = false
  }
}
</script>

<template>
  <div class="seal-single-file">
    <input
      ref="fileInput"
      type="file"
      class="seal-single-file__input"
      :accept="accept"
      @change="handleChange"
    />
    <template v-if="hasFile">
      <div class="seal-single-file__item">
        <span class="seal-single-file__name">{{ fileName || '已上传附件' }}</span>
        <span class="seal-single-file__actions">
          <el-button link type="primary" size="small" @click="openPreview">预览</el-button>
          <el-button link type="primary" size="small" :loading="downloading" @click="handleDownload">
            下载
          </el-button>
          <el-button
            v-if="clearable && !disabled"
            link
            type="danger"
            size="small"
            @click="emit('remove')"
          >
            移除
          </el-button>
        </span>
      </div>
      <el-button
        v-if="!disabled && !disabledUpload"
        link
        type="primary"
        size="small"
        :loading="uploading"
        @click="triggerSelect"
      >
        重新上传
      </el-button>
    </template>
    <el-button
      v-else
      type="primary"
      plain
      size="small"
      :loading="uploading"
      :disabled="disabled || disabledUpload"
      @click="triggerSelect"
    >
      {{ uploadText }}
    </el-button>

    <SealFilePreviewDialog
      v-model="previewVisible"
      :file-id="fileId"
      :local-url="localUrl"
      :file-name="fileName"
      :mime-type="mimeType"
      :file-extension="fileExtension"
    />
  </div>
</template>

<style scoped>
.seal-single-file__input {
  display: none;
}

.seal-single-file__item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 4px 8px;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 4px;
  background: var(--el-fill-color-lighter);
}

.seal-single-file__name {
  font-size: 12px;
  word-break: break-all;
}

.seal-single-file__actions {
  display: inline-flex;
  flex-shrink: 0;
}
</style>
