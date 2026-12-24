import { ref } from 'vue'
import { ElMessage } from 'element-plus'

import { downloadFileContent, fileErrorMessage, trimToNull } from '@/api/common/file'
import { saveUrl } from '@/utils/file/fileDownload'

/**
 * 统一文件下载状态：按 fileId 维护下载中状态，避免重复点击；下载统一走受控下载接口。
 */

export interface UseFileDownloadOptions {
  onSuccess?: (fileId: string) => void
  onError?: (error: Error, fileId: string) => void
}

export function useFileDownload(options: UseFileDownloadOptions = {}) {
  const downloadingIds = ref<Set<string>>(new Set())

  function isDownloading(fileId?: string | null): boolean {
    const id = trimToNull(fileId ?? '')
    return id ? downloadingIds.value.has(id) : false
  }

  /** 通过受控下载接口下载并保存文件；失败时给出统一提示并返回 false。 */
  async function download(fileId: string, fileName?: string | null): Promise<boolean> {
    const id = trimToNull(fileId)
    if (!id) {
      ElMessage.error('文件ID不能为空')
      return false
    }
    if (downloadingIds.value.has(id)) return false
    downloadingIds.value.add(id)
    try {
      await downloadFileContent(id, fileName)
      options.onSuccess?.(id)
      return true
    } catch (error) {
      const message = fileErrorMessage(error, '文件下载失败')
      ElMessage.error(message)
      options.onError?.(new Error(message), id)
      return false
    } finally {
      downloadingIds.value.delete(id)
    }
  }

  /** 下载本地 object URL（仅用于尚未上传或本地选择文件）。 */
  function downloadLocal(localUrl: string, fileName?: string | null): void {
    const url = trimToNull(localUrl)
    if (!url) {
      ElMessage.error('本地文件地址不可用')
      return
    }
    saveUrl(url, fileName)
  }

  return {
    downloadingIds,
    isDownloading,
    download,
    downloadLocal
  }
}
