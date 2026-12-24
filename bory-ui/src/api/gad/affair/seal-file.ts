import { fetchDownloadBlob, fetchPreviewBlob, uploadFile } from '@/api/common/file'
import type { SealUploadResult } from '@/types/gad/affair/seal'
import { saveBlob } from '@/utils/file/fileDownload'

/**
 * 印章域附件基础设施（统一文件管理适配）：
 * - 上传走 `/api/common/v1/files/upload`，按业务类型与附件用途做配置校验；
 * - 预览/下载走 `/api/common/v1/files/{fileId}/preview|download` 受控流，不暴露物理路径。
 */

type Id = string | number

interface SealUploadBinding {
  businessType: string
  attachmentType: string
}

const SEAL_BIZ_BINDINGS: Record<string, SealUploadBinding> = {
  ADM_SEAL: { businessType: 'ADM_SEAL', attachmentType: 'SEAL_PHOTO' },
  ADM_SEAL_APPLICATION: { businessType: 'ADM_SEAL_APPLICATION', attachmentType: 'SEAL_APPLICATION_ATTACHMENT' },
  ADM_SEAL_APPLICATION_DETAIL: {
    businessType: 'ADM_SEAL_APPLICATION_DETAIL',
    attachmentType: 'SEAL_APPLICATION_DOCUMENT'
  },
  ADM_SEAL_USAGE: { businessType: 'ADM_SEAL_USAGE', attachmentType: 'SEAL_USAGE_FILE' }
}

function resolveBinding(bizType: string): SealUploadBinding {
  const binding = SEAL_BIZ_BINDINGS[bizType]
  if (!binding) {
    throw new Error(`未知的印章附件业务类型：${bizType}`)
  }
  return binding
}

export async function uploadSealFile(
  file: File,
  bizType: string,
  signal?: AbortSignal
): Promise<SealUploadResult> {
  const binding = resolveBinding(bizType)
  const result = await uploadFile(file, {
    businessType: binding.businessType,
    attachmentType: binding.attachmentType,
    signal
  })
  return {
    fileId: result.fileId,
    fileName: result.originalName,
    originalFilename: result.originalName
  }
}

export async function fetchSealFileBlob(
  fileId: Id,
  download = false
): Promise<Blob> {
  const id = String(fileId)
  return download ? fetchDownloadBlob(id) : fetchPreviewBlob(id)
}

export async function downloadSealFile(
  fileId: Id,
  fileName?: string | null
): Promise<void> {
  const blob = await fetchSealFileBlob(fileId, true)
  saveBlob(blob, fileName)
}
