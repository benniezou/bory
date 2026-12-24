import type { FileCategory } from '@/api/common/file/fileTypes'

/**
 * 文件图标与分类展示口径（统一文件管理）。
 * 图标名对应全局注册的 Element Plus 图标，可直接用于 `<component :is="...">`。
 */

export interface FileIconMeta {
  icon: string
  color: string
}

const CATEGORY_META: Record<FileCategory, FileIconMeta> = {
  IMAGE: { icon: 'Picture', color: '#409eff' },
  PDF: { icon: 'Tickets', color: '#f56c6c' },
  SPREADSHEET: { icon: 'Grid', color: '#67c23a' },
  DOCUMENT: { icon: 'Document', color: '#2f6fed' },
  VIDEO: { icon: 'VideoCamera', color: '#9b59b6' },
  AUDIO: { icon: 'Headset', color: '#e6a23c' },
  ARCHIVE: { icon: 'FolderOpened', color: '#909399' },
  OTHER: { icon: 'Files', color: '#909399' }
}

const EXT_CATEGORY_MAP: Record<string, FileCategory> = {
  jpg: 'IMAGE', jpeg: 'IMAGE', png: 'IMAGE', webp: 'IMAGE', gif: 'IMAGE', bmp: 'IMAGE', svg: 'IMAGE', tif: 'IMAGE', tiff: 'IMAGE', ico: 'IMAGE',
  pdf: 'PDF',
  xls: 'SPREADSHEET', xlsx: 'SPREADSHEET', xlsm: 'SPREADSHEET', csv: 'SPREADSHEET',
  doc: 'DOCUMENT', docx: 'DOCUMENT', ppt: 'DOCUMENT', pptx: 'DOCUMENT', txt: 'DOCUMENT', md: 'DOCUMENT', rtf: 'DOCUMENT', odt: 'DOCUMENT',
  mp4: 'VIDEO', avi: 'VIDEO', mov: 'VIDEO', wmv: 'VIDEO', mkv: 'VIDEO', webm: 'VIDEO', flv: 'VIDEO',
  mp3: 'AUDIO', wav: 'AUDIO', flac: 'AUDIO', aac: 'AUDIO', ogg: 'AUDIO', m4a: 'AUDIO',
  zip: 'ARCHIVE', rar: 'ARCHIVE', '7z': 'ARCHIVE', tar: 'ARCHIVE', gz: 'ARCHIVE', bz2: 'ARCHIVE'
}

const CATEGORY_LABEL: Record<FileCategory, string> = {
  IMAGE: '图片',
  PDF: 'PDF',
  SPREADSHEET: '表格',
  DOCUMENT: '文档',
  VIDEO: '视频',
  AUDIO: '音频',
  ARCHIVE: '压缩包',
  OTHER: '其他'
}

/** 从文件名或扩展名中提取小写扩展名（不含点）；无法识别返回空串。 */
export function resolveFileExt(nameOrExt?: string | null): string {
  if (!nameOrExt) return ''
  const text = String(nameOrExt).trim().toLowerCase()
  if (!text) return ''
  const dotIndex = text.lastIndexOf('.')
  const ext = dotIndex >= 0 ? text.slice(dotIndex + 1) : text
  return /^[a-z0-9]{1,16}$/.test(ext) ? ext : ''
}

/** 按扩展名推断文件分类（与后端 `FileTypeRegistry.categoryForExt` 口径对齐）。 */
export function resolveFileCategoryByExt(nameOrExt?: string | null): FileCategory {
  const ext = resolveFileExt(nameOrExt)
  return EXT_CATEGORY_MAP[ext] ?? 'OTHER'
}

export function fileCategoryLabel(category?: string | null): string {
  if (!category) return CATEGORY_LABEL.OTHER
  return CATEGORY_LABEL[category as FileCategory] ?? category
}

/** 按文件分类或文件名获取图标元数据（图标名 + 颜色）。 */
export function fileIconMeta(category?: string | null, nameOrExt?: string | null): FileIconMeta {
  const resolved = (category as FileCategory | undefined) && CATEGORY_META[category as FileCategory]
    ? (category as FileCategory)
    : resolveFileCategoryByExt(nameOrExt)
  return CATEGORY_META[resolved] ?? CATEGORY_META.OTHER
}

export function fileIconName(category?: string | null, nameOrExt?: string | null): string {
  return fileIconMeta(category, nameOrExt).icon
}

export function fileIconColor(category?: string | null, nameOrExt?: string | null): string {
  return fileIconMeta(category, nameOrExt).color
}
