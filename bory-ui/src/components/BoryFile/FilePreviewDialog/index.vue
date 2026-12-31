<template>
  <el-dialog
    :model-value="modelValue"
    :title="displayName"
    width="900px"
    top="5vh"
    append-to-body
    destroy-on-close
    class="bory-file-preview-dialog"
    @update:model-value="handleVisibleChange"
    @closed="handleClosed"
  >
    <div class="bory-file-preview-dialog__body">
      <el-alert
        v-if="permissionExpired"
        class="bory-file-preview-dialog__alert"
        type="error"
        :closable="false"
        show-icon
        title="访问权限失效"
        description="当前登录状态已失效或无权访问该文件，请重新登录后再试。"
      />
      <div class="bory-file-preview-dialog__viewer">
        <FileViewer
          ref="viewerRef"
          :file-id="fileId"
          :file-name="fileName"
          :mime-type="mimeType"
          :file-extension="fileExtension"
          :file-size="fileSize"
          :local-url="localUrl"
          :preview-available="previewAvailable"
          :downloadable="canDownload"
          @error="handleViewerError"
          @download="handleDownload"
        />
      </div>
    </div>
    <template #footer>
      <div class="bory-file-preview-dialog__footer">
        <span class="bory-file-preview-dialog__tips">Esc 关闭 · +/- 缩放 · 0 重置</span>
        <div class="bory-file-preview-dialog__actions">
          <el-button
            v-if="canDownload"
            type="primary"
            icon="Download"
            :loading="fileId ? isDownloading(fileId) : false"
            @click="handleDownload"
          >下载</el-button>
          <BzButton @click="close">关闭</BzButton>
        </div>
      </div>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'

import { useFileDownload } from '@/composables/useFile/useFileDownload'
import FileViewer from '../FileViewer/index.vue'

/**
 * 统一文件预览弹窗：统一尺寸、Esc 关闭、+/-/0 缩放（图片）、下载入口、
 * 权限失效提示；不支持预览的类型由查看器提供下载选项。
 */
const props = withDefaults(defineProps<{
  modelValue: boolean
  fileId?: string
  fileName?: string
  mimeType?: string
  fileExtension?: string
  fileSize?: number | null
  localUrl?: string
  previewAvailable?: boolean | null
  downloadable?: boolean
}>(), {
  downloadable: true
})

const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
  (e: 'download', fileId: string): void
  (e: 'previewError', message: string): void
}>()

const viewerRef = ref<InstanceType<typeof FileViewer> | null>(null)
const permissionExpired = ref(false)

const { download, downloadLocal, isDownloading } = useFileDownload()

const displayName = computed(() => props.fileName || '文件预览')
const canDownload = computed(() => props.downloadable !== false && Boolean(props.fileId || props.localUrl))

function close(): void {
  emit('update:modelValue', false)
}

function handleVisibleChange(value: boolean): void {
  emit('update:modelValue', value)
}

function handleClosed(): void {
  permissionExpired.value = false
}

function handleViewerError(message: string): void {
  if (/(403|401|权限|无权|登录|过期|失效|未授权)/.test(message)) {
    permissionExpired.value = true
  }
  emit('previewError', message)
}

async function handleDownload(): Promise<void> {
  if (props.fileId) {
    const ok = await download(props.fileId, props.fileName)
    if (ok) emit('download', props.fileId)
    return
  }
  if (props.localUrl) {
    downloadLocal(props.localUrl, props.fileName)
    emit('download', '')
  }
}

function handleKeydown(event: KeyboardEvent): void {
  if (!props.modelValue) return
  const key = event.key
  const target = event.target as HTMLElement | null
  if (target && ['INPUT', 'TEXTAREA'].includes(target.tagName)) return
  if (key === '+' || key === '=') {
    event.preventDefault()
    viewerRef.value?.zoomIn()
  } else if (key === '-' || key === '_') {
    event.preventDefault()
    viewerRef.value?.zoomOut()
  } else if (key === '0') {
    event.preventDefault()
    viewerRef.value?.resetZoom()
  }
}

onMounted(() => window.addEventListener('keydown', handleKeydown))
onBeforeUnmount(() => window.removeEventListener('keydown', handleKeydown))
</script>

<style scoped>
.bory-file-preview-dialog__body {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.bory-file-preview-dialog__viewer {
  width: 100%;
  height: 70vh;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 4px;
  overflow: hidden;
}

.bory-file-preview-dialog__footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.bory-file-preview-dialog__tips {
  color: var(--el-text-color-secondary);
  font-size: 12px;
}

.bory-file-preview-dialog__actions {
  display: flex;
  gap: 8px;
}
</style>
