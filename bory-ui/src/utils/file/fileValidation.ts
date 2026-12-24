/** 统一文件上传校验工具（类型、大小、数量）。 */

export const DEFAULT_MAX_FILE_SIZE = 20 * 1024 * 1024

export interface FileValidateOptions {
  /** 允许的扩展名或 MIME（如 `['.pdf','.jpg','image/*']`），为空表示不限制。 */
  accept?: string[] | string
  maxFileSize?: number
  maxCount?: number
  currentCount?: number
}

function toAcceptList(accept?: string[] | string): string[] {
  if (!accept) return []
  const raw = Array.isArray(accept) ? accept : accept.split(',')
  return raw
    .map((item) => String(item).trim().toLowerCase())
    .filter((item) => item !== '')
}

/** 规范化 accept 列表：扩展名补前导点，MIME 原样小写。 */
export function normalizeAccept(accept?: string[] | string): string[] {
  return toAcceptList(accept).map((token) => {
    if (token.startsWith('.') || token.includes('/')) return token
    return `.${token}`
  })
}

/** 转为 `<input accept>` 可用字符串。 */
export function acceptInputString(accept?: string[] | string): string {
  if (!accept) return ''
  return normalizeAccept(accept).join(',')
}

/** 判断文件是否命中 accept 列表。 */
export function fileMatchesAccept(file: Pick<File, 'name' | 'type'>, accept?: string[] | string): boolean {
  const tokens = normalizeAccept(accept)
  if (tokens.length === 0) return true
  const name = String(file.name || '').toLowerCase()
  const mime = String(file.type || '').toLowerCase()
  const dotIndex = name.lastIndexOf('.')
  const ext = dotIndex >= 0 ? name.slice(dotIndex) : ''
  return tokens.some((token) => {
    if (token.startsWith('.')) {
      return ext === token
    }
    if (token.endsWith('/*')) {
      return mime.startsWith(token.slice(0, -1))
    }
    if (token.includes('/')) {
      return mime === token
    }
    return ext === `.${token}`
  })
}

/** 校验单个文件；通过返回 null，不通过返回错误文案。 */
export function validateFile(file: Pick<File, 'name' | 'size' | 'type'>, options: FileValidateOptions = {}): string | null {
  if (!fileMatchesAccept(file, options.accept)) {
    const acceptText = normalizeAccept(options.accept).join('、')
    return `文件「${file.name}」类型不支持${acceptText ? `，仅允许：${acceptText}` : ''}`
  }
  const maxFileSize = options.maxFileSize && options.maxFileSize > 0 ? options.maxFileSize : 0
  if (maxFileSize > 0 && file.size > maxFileSize) {
    const maxMb = (maxFileSize / 1024 / 1024).toFixed(maxFileSize % (1024 * 1024) === 0 ? 0 : 1)
    return `文件「${file.name}」超过大小限制（最大 ${maxMb} MB）`
  }
  return null
}

export interface FileValidationError {
  file: File
  message: string
}

export interface FileValidationResult {
  valid: File[]
  errors: FileValidationError[]
}

/** 批量校验（含数量上限）；超出的文件记入 errors。 */
export function validateFiles(files: File[], options: FileValidateOptions = {}): FileValidationResult {
  const valid: File[] = []
  const errors: FileValidationError[] = []
  const currentCount = options.currentCount ?? 0
  const maxCount = options.maxCount && options.maxCount > 0 ? options.maxCount : 0
  for (const file of files) {
    const message = validateFile(file, options)
    if (message) {
      errors.push({ file, message })
      continue
    }
    if (maxCount > 0 && currentCount + valid.length >= maxCount) {
      errors.push({ file, message: `最多允许上传 ${maxCount} 个文件` })
      continue
    }
    valid.push(file)
  }
  return { valid, errors }
}
