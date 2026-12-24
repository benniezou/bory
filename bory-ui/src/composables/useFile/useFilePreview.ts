import { ref } from 'vue'

/** 统一预览目标：优先展示本地 URL（未上传/临时文件），否则按 fileId 走受控预览接口。 */
export interface FilePreviewTarget {
  fileId?: string
  fileName?: string
  mimeType?: string
  fileExtension?: string
  fileSize?: number | null
  localUrl?: string
  previewAvailable?: boolean | null
  downloadable?: boolean
}

export function useFilePreview() {
  const visible = ref(false)
  const target = ref<FilePreviewTarget | null>(null)

  function openPreview(next: FilePreviewTarget): void {
    target.value = { ...next }
    visible.value = true
  }

  function closePreview(): void {
    visible.value = false
  }

  return {
    visible,
    target,
    openPreview,
    closePreview
  }
}
