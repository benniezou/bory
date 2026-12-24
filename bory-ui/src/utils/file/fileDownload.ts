import { saveAs } from 'file-saver'

/** 统一文件下载辅助：Blob 保存、本地 URL 触发下载、取消错误判定。 */

/** 保存二进制内容为文件。 */
export function saveBlob(blob: Blob, fileName?: string | null): void {
  saveAs(blob, fileName && fileName.trim() ? fileName.trim() : 'file')
}

/**
 * 通过 URL（如本地 object URL）触发浏览器下载。
 * 不主动 revoke：object URL 的生命周期由创建方管理。
 */
export function saveUrl(url: string, fileName?: string | null): void {
  const link = document.createElement('a')
  link.href = url
  link.download = fileName && fileName.trim() ? fileName.trim() : 'file'
  link.rel = 'noopener'
  link.style.display = 'none'
  document.body.appendChild(link)
  link.click()
  document.body.removeChild(link)
}

/** 判断是否为请求取消 / Abort 错误。 */
export function isAbortError(error: unknown): boolean {
  if (!error || typeof error !== 'object') return false
  const candidate = error as { name?: string; code?: string; message?: string }
  return candidate.name === 'AbortError' ||
    candidate.name === 'CanceledError' ||
    candidate.code === 'ERR_CANCELED' ||
    candidate.message === 'canceled'
}
