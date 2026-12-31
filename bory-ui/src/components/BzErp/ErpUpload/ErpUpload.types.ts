export type ErpUploadFileStatus = 'ready' | 'uploading' | 'success' | 'error'

export interface ErpUploadFile {
  uid: string
  name: string
  size?: number
  type?: string
  status: ErpUploadFileStatus
  progress?: number
  url?: string
  response?: unknown
  error?: string
  raw?: File
}

export interface ErpUploadRequestContext {
  file: File
  onProgress: (percent: number) => void
  signal: AbortSignal
}

export interface ErpUploadProps {
  modelValue?: ErpUploadFile[]
  accept?: string
  multiple?: boolean
  maxCount?: number
  maxSizeMb?: number
  disabled?: boolean
  drag?: boolean
  autoUpload?: boolean
  request?: (context: ErpUploadRequestContext) => Promise<unknown>
  beforeUpload?: (file: File, files: File[]) => boolean | Promise<boolean>
  beforeRemove?: (file: ErpUploadFile) => boolean | Promise<boolean>
  showFileList?: boolean
  errorText?: string
}

export interface ErpUploadEmits {
  (e: 'update:modelValue', files: ErpUploadFile[]): void
  (e: 'success', file: ErpUploadFile, response: unknown): void
  (e: 'error', file: ErpUploadFile, error: unknown): void
  (e: 'remove', file: ErpUploadFile): void
  (e: 'exceed', files: File[], current: ErpUploadFile[]): void
}

export interface ErpUploadExpose {
  uploadAll: () => Promise<void>
  abort: (uid?: string) => void
}
