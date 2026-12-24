<template>
  <div class="bory-file-viewer">
    <div v-if="loading" class="bory-file-viewer__state">
      <el-icon class="is-loading" :size="28"><Loading /></el-icon>
      <span>文件加载中…</span>
    </div>
    <template v-else-if="loadError">
      <UnsupportedPreview
        :forbidden="permissionDenied"
        :message="loadError"
        :file-name="displayName"
        :downloadable="downloadable"
        @download="emit('download')"
      />
    </template>
    <UnsupportedPreview
      v-else-if="kind === 'forbidden'"
      forbidden
      :file-name="displayName"
      :downloadable="downloadable"
      @download="emit('download')"
    />
    <UnsupportedPreview
      v-else-if="kind === 'unsupported'"
      :file-name="displayName"
      :downloadable="downloadable"
      @download="emit('download')"
    />
    <ImageViewer
      v-else-if="kind === 'image' && previewSrc"
      ref="imageViewerRef"
      :src="previewSrc"
      :file-name="displayName"
    />
    <PdfViewer
      v-else-if="(kind === 'pdf' || kind === 'office') && previewSrc"
      :src="previewSrc"
      :file-name="displayName"
    />
    <TextViewer
      v-else-if="kind === 'text' && previewSrc"
      :src="previewSrc"
      :file-name="displayName"
    />
    <UnsupportedPreview
      v-else
      :file-name="displayName"
      :downloadable="downloadable"
      @download="emit('download')"
    />
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { Loading } from '@element-plus/icons-vue'

import { fetchPreviewBlob, fileErrorMessage } from '@/api/common/file'
import { resolvePreviewKind } from '@/utils/file/fileFormat'
import type { FilePreviewKind } from '@/utils/file/fileFormat'
import ImageViewer from './components/ImageViewer.vue'
import PdfViewer from './components/PdfViewer.vue'
import TextViewer from './components/TextViewer.vue'
import UnsupportedPreview from './components/UnsupportedPreview.vue'

/**
 * 统一文件查看器：
 * - 图片（缩放/拖拽/重置）、PDF（浏览器内置查看器）、TXT（转义文本安全渲染）；
 * - Office 走服务端转换预览（转换服务未启用时展示服务端提示并保留下载入口）；
 * - 压缩包等不支持预览、可执行文件禁止预览；
 * - 按 fileId 获取 Blob 预览流，本地 URL 优先，销毁时回收 object URL。
 */
const props = defineProps<{
  fileId?: string
  fileName?: string
  mimeType?: string
  fileExtension?: string
  fileSize?: number | null
  localUrl?: string
  previewAvailable?: boolean | null
  downloadable?: boolean
}>()

const emit = defineEmits<{
  (e: 'error', message: string): void
  (e: 'download'): void
}>()

const imageViewerRef = ref<InstanceType<typeof ImageViewer> | null>(null)
const objectUrl = ref('')
const loading = ref(false)
const loadError = ref('')

let loadSeq = 0

const displayName = computed(() => props.fileName || '未命名文件')

const kind = computed<FilePreviewKind>(() => {
  const base = resolvePreviewKind(props.fileName || props.fileExtension || '', props.mimeType)
  // 服务端标记不可预览时尊重该结论；Office 仍尝试服务端转换，以便展示明确的转换服务提示
  if (props.previewAvailable === false && base !== 'office') return 'unsupported'
  return base
})

const previewSrc = computed(() => props.localUrl || objectUrl.value)

const permissionDenied = computed(() => {
  if (!loadError.value) return false
  return /(403|401|权限|无权|登录|过期|失效|未授权)/.test(loadError.value)
})

function revokeObjectUrl(): void {
  if (objectUrl.value) {
    URL.revokeObjectURL(objectUrl.value)
    objectUrl.value = ''
  }
}

watch(
  [() => props.localUrl, () => props.fileId, kind],
  async ([localUrl, fileId, currentKind]: [string | undefined, string | undefined, FilePreviewKind]) => {
    loadError.value = ''
    if (localUrl) {
      loadSeq += 1
      loading.value = false
      revokeObjectUrl()
      return
    }
    if (!fileId || currentKind === 'forbidden' || currentKind === 'unsupported') {
      loadSeq += 1
      loading.value = false
      revokeObjectUrl()
      return
    }
    const seq = ++loadSeq
    loading.value = true
    try {
      const blob = await fetchPreviewBlob(fileId)
      if (seq !== loadSeq) return
      revokeObjectUrl()
      objectUrl.value = URL.createObjectURL(blob)
    } catch (error) {
      if (seq !== loadSeq) return
      const message = fileErrorMessage(error, '文件预览失败')
      loadError.value = message
      revokeObjectUrl()
      emit('error', message)
    } finally {
      if (seq === loadSeq) loading.value = false
    }
  },
  { immediate: true }
)

function zoomIn(): void {
  imageViewerRef.value?.zoomIn()
}

function zoomOut(): void {
  imageViewerRef.value?.zoomOut()
}

function resetZoom(): void {
  imageViewerRef.value?.resetZoom()
}

onBeforeUnmount(() => {
  loadSeq += 1
  revokeObjectUrl()
})

defineExpose({ zoomIn, zoomOut, resetZoom, kind, permissionDenied })
</script>

<style scoped>
.bory-file-viewer {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 100%;
  height: 100%;
  min-height: 320px;
  overflow: hidden;
  background: var(--erp-surface-2, #f5f7fa);
}

.bory-file-viewer__state {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 10px;
  color: var(--el-text-color-secondary);
  font-size: 13px;
}
</style>
