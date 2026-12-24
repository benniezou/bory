import {
  FILE_ADMIN_SCOPE_OPTIONS,
  FILE_CATEGORY_OPTIONS,
  FILE_DIRECTORY_STATUS_OPTIONS,
  FILE_DIRECTORY_TYPE_OPTIONS,
  FILE_OPERATION_TYPE_OPTIONS,
  FILE_STATUS_OPTIONS
} from '@/api/common/file/fileTypes'
import { resolveFileExt } from './fileIcon'

export { formatDateTime as formatFileTime } from '@/utils/gad/common/display'

/** 字节数格式化为可读大小（B/KB/MB/GB/TB）。 */
export function formatFileSize(bytes?: number | null): string {
  if (bytes === null || bytes === undefined || Number.isNaN(Number(bytes))) return '—'
  const value = Number(bytes)
  if (value < 0) return '—'
  if (value < 1024) return `${Math.trunc(value)} B`
  const units = ['KB', 'MB', 'GB', 'TB']
  let size = value / 1024
  let unitIndex = 0
  while (size >= 1024 && unitIndex < units.length - 1) {
    size /= 1024
    unitIndex++
  }
  return `${size.toFixed(size >= 100 ? 0 : size >= 10 ? 1 : 2)} ${units[unitIndex]}`
}

export function fileExtLabel(nameOrExt?: string | null): string {
  const ext = resolveFileExt(nameOrExt)
  return ext ? ext.toUpperCase() : '—'
}

function lookupLabel(options: Array<{ value: string; label: string }>, value?: string | null): string | null {
  if (!value) return null
  const found = options.find((item) => item.value === value)
  return found ? found.label : null
}

export function fileCategoryText(category?: string | null): string {
  return lookupLabel(FILE_CATEGORY_OPTIONS, category) ?? (category || '其他')
}

export function fileStatusText(status?: string | null): string {
  return lookupLabel(FILE_STATUS_OPTIONS, status) ?? (status || '—')
}

export type FileTagType = 'primary' | 'success' | 'info' | 'warning' | 'danger'

export function fileStatusTagType(status?: string | null): FileTagType {
  switch (status) {
    case 'ACTIVE':
      return 'success'
    case 'TEMPORARY':
      return 'info'
    case 'QUARANTINED':
      return 'danger'
    case 'DELETING':
      return 'warning'
    case 'DELETED':
      return 'info'
    default:
      return 'info'
  }
}

export function fileOperationText(operationType?: string | null): string {
  return lookupLabel(FILE_OPERATION_TYPE_OPTIONS, operationType) ?? (operationType || '—')
}

export function fileScopeText(scope?: string | null): string {
  if (!scope) return '全部'
  return lookupLabel(FILE_ADMIN_SCOPE_OPTIONS, scope) ?? scope
}

export function fileDirectoryTypeText(type?: string | null): string {
  return lookupLabel(FILE_DIRECTORY_TYPE_OPTIONS, type) ?? (type || '—')
}

export function fileDirectoryStatusText(status?: string | null): string {
  return lookupLabel(FILE_DIRECTORY_STATUS_OPTIONS, status) ?? (status || '—')
}

// ---------------------------------------------------------------- 预览类型判定

const IMAGE_EXTS = new Set(['jpg', 'jpeg', 'png', 'webp', 'gif', 'bmp'])
const PDF_EXTS = new Set(['pdf'])
const TEXT_EXTS = new Set(['txt'])
const OFFICE_EXTS = new Set(['doc', 'docx', 'xls', 'xlsx', 'xlsm', 'ppt', 'pptx'])
const ARCHIVE_EXTS = new Set(['zip', 'rar', '7z', 'tar', 'gz', 'bz2'])
const EXECUTABLE_EXTS = new Set([
  'exe', 'bat', 'cmd', 'com', 'msi', 'scr', 'ps1', 'sh', 'bash', 'dll', 'jar',
  'app', 'dmg', 'pkg', 'apk', 'ipa', 'vbs', 'vbe', 'jse', 'wsf', 'wsh', 'reg'
])

export function isImageFile(nameOrExt?: string | null): boolean {
  return IMAGE_EXTS.has(resolveFileExt(nameOrExt))
}

export function isPdfFile(nameOrExt?: string | null): boolean {
  return PDF_EXTS.has(resolveFileExt(nameOrExt))
}

export function isTextFile(nameOrExt?: string | null): boolean {
  return TEXT_EXTS.has(resolveFileExt(nameOrExt))
}

export function isOfficeFile(nameOrExt?: string | null): boolean {
  return OFFICE_EXTS.has(resolveFileExt(nameOrExt))
}

export function isArchiveFile(nameOrExt?: string | null): boolean {
  return ARCHIVE_EXTS.has(resolveFileExt(nameOrExt))
}

export function isExecutableFile(nameOrExt?: string | null): boolean {
  return EXECUTABLE_EXTS.has(resolveFileExt(nameOrExt))
}

export type FilePreviewKind = 'image' | 'pdf' | 'text' | 'office' | 'forbidden' | 'unsupported'

/** 判定文件预览方式（与后端允许的预览类型口径一致；SVG/HTML 不进入图片渲染）。 */
export function resolvePreviewKind(nameOrExt?: string | null, mimeType?: string | null): FilePreviewKind {
  const ext = resolveFileExt(nameOrExt) || resolveFileExt(mimeType || '')
  if (EXECUTABLE_EXTS.has(ext)) return 'forbidden'
  if (ext === 'svg' || ext === 'html' || ext === 'htm') return 'unsupported'
  if (IMAGE_EXTS.has(ext)) return 'image'
  if (PDF_EXTS.has(ext)) return 'pdf'
  if (TEXT_EXTS.has(ext)) return 'text'
  if (OFFICE_EXTS.has(ext)) return 'office'
  if (ARCHIVE_EXTS.has(ext)) return 'unsupported'
  const mime = (mimeType || '').toLowerCase()
  if (mime === 'application/pdf') return 'pdf'
  if (mime === 'text/plain') return 'text'
  if (mime.startsWith('image/') && mime !== 'image/svg+xml') return 'image'
  return 'unsupported'
}
