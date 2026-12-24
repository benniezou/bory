import { computed, onScopeDispose, ref, toValue } from 'vue'
import type { Ref } from 'vue'

import {
  bindFiles,
  fileErrorMessage,
  uploadFile
} from '@/api/common/file'
import type {
  BoryFileInfo,
  FileRelationResult,
  FileUploadItem,
  FileUploadResult,
  UploadStatus
} from '@/api/common/file'
import { isAbortError } from '@/utils/file/fileDownload'
import { validateFiles } from '@/utils/file/fileValidation'
import type { FileValidationError } from '@/utils/file/fileValidation'

/**
 * 统一文件上传状态机：WAITING → UPLOADING → UPLOADED →（autoBind 时）BINDING → BOUND；
 * 任何一步失败进入 FAILED 可重试；取消/删除进入 REMOVED。
 * 上传成功仅代表文件进入临时状态，业务绑定由 `autoBind` 或调用方显式触发。
 */

type MaybeGetter<T> = T | Ref<T> | (() => T)

export interface FileUploadItemInternal extends FileUploadItem {
  info?: BoryFileInfo
  relationId?: string
  /** 本地 object URL（localPreview 开启时生成，供图片等组件即时缩略展示）。 */
  localUrl?: string
}

export interface UseFileUploadOptions {
  businessType?: MaybeGetter<string | undefined>
  businessId?: MaybeGetter<string | undefined | null>
  attachmentType?: MaybeGetter<string | undefined>
  /** 上传成功后是否自动绑定到 businessType + businessId + attachmentType。 */
  autoBind?: MaybeGetter<boolean>
  uploadPurpose?: MaybeGetter<string | undefined>
  directoryId?: MaybeGetter<string | undefined | null>
  maxCount?: MaybeGetter<number | undefined>
  maxFileSize?: MaybeGetter<number | undefined>
  accept?: MaybeGetter<string[] | undefined>
  /** 组件外部已占用的数量（如已绑定附件），与本次上传列表合计计入 maxCount。 */
  existingCount?: MaybeGetter<number | undefined>
  /** 是否为每个待上传文件生成本地 object URL（item.localUrl），组件销毁/移除时自动回收。 */
  localPreview?: MaybeGetter<boolean>
  onUploadSuccess?: (file: BoryFileInfo, item: FileUploadItemInternal) => void
  onUploadError?: (error: Error, item: FileUploadItemInternal) => void
  onBindSuccess?: (fileIds: string[], results: FileRelationResult[], item: FileUploadItemInternal) => void
  onBindError?: (error: Error, item: FileUploadItemInternal) => void
  onValidationError?: (errors: FileValidationError[]) => void
  onRemove?: (item: FileUploadItemInternal) => void
  onChange?: (items: FileUploadItemInternal[]) => void
}

let uploadUidSeed = 0

function nextUid(): string {
  uploadUidSeed += 1
  return `uf-${Date.now()}-${uploadUidSeed}`
}

function toFileInfo(result: FileUploadResult): BoryFileInfo {
  return { ...result }
}

export function useFileUpload(options: UseFileUploadOptions = {}) {
  const items = ref<FileUploadItemInternal[]>([])
  const rawFiles = new Map<string, File>()
  const controllers = new Map<string, AbortController>()
  const localUrls = new Map<string, string>()

  function revokeLocalUrl(uid: string): void {
    const url = localUrls.get(uid)
    if (url) {
      URL.revokeObjectURL(url)
      localUrls.delete(uid)
    }
  }

  const visibleItems = computed(() => items.value.filter((item: FileUploadItemInternal) => item.status !== 'REMOVED'))

  const activeCount = computed(() => items.value.filter(
    (item: FileUploadItemInternal) => item.status !== 'REMOVED' && item.status !== 'FAILED'
  ).length)

  function emitChange(): void {
    options.onChange?.(items.value.filter((item: FileUploadItemInternal) => item.status !== 'REMOVED'))
  }

  function findItem(uid: string): FileUploadItemInternal | undefined {
    return items.value.find((item: FileUploadItemInternal) => item.uid === uid)
  }

  function setStatus(item: FileUploadItemInternal, status: UploadStatus, errorMessage?: string): void {
    item.status = status
    item.errorMessage = errorMessage
  }

  async function runUpload(uid: string): Promise<void> {
    const item = findItem(uid)
    const file = rawFiles.get(uid)
    if (!item) return
    if (!file) {
      setStatus(item, 'FAILED', '原文件已失效，请重新选择文件')
      options.onUploadError?.(new Error(item.errorMessage ?? '上传失败'), item)
      return
    }
    const controller = new AbortController()
    controllers.set(uid, controller)
    setStatus(item, 'UPLOADING')
    item.progress = 0
    try {
      const result = await uploadFile(file, {
        uploadPurpose: toValue(options.uploadPurpose),
        businessType: toValue(options.businessType),
        attachmentType: toValue(options.attachmentType),
        directoryId: toValue(options.directoryId),
        signal: controller.signal,
        onProgress: (percent) => {
          if (controllers.get(uid) === controller) {
            item.progress = percent
          }
        }
      })
      if (!findItem(uid)) return
      controllers.delete(uid)
      item.fileId = result.fileId
      item.progress = 100
      item.info = toFileInfo(result)
      setStatus(item, 'UPLOADED')
      options.onUploadSuccess?.(item.info, item)
      emitChange()
      const autoBind = toValue(options.autoBind) ?? Boolean(toValue(options.businessId))
      if (autoBind && toValue(options.businessId)) {
        await bindItem(uid)
      }
    } catch (error) {
      controllers.delete(uid)
      if (!findItem(uid)) return
      if (isAbortError(error) || controller.signal.aborted) {
        setStatus(item, 'REMOVED')
        return
      }
      const message = fileErrorMessage(error, '文件上传失败')
      setStatus(item, 'FAILED', message)
      options.onUploadError?.(new Error(message), item)
      emitChange()
    }
  }

  async function bindItem(uid: string): Promise<boolean> {
    const item = findItem(uid)
    if (!item || !item.fileId) return false
    const businessType = toValue(options.businessType)
    const businessId = toValue(options.businessId)
    const attachmentType = toValue(options.attachmentType)
    if (!businessType || !businessId || !attachmentType) {
      const message = '缺少业务类型、业务记录或附件用途，无法绑定文件'
      setStatus(item, 'FAILED', message)
      options.onBindError?.(new Error(message), item)
      emitChange()
      return false
    }
    setStatus(item, 'BINDING')
    try {
      const results = await bindFiles({
        fileIds: [item.fileId],
        businessType,
        businessId,
        attachmentType
      })
      const matched = results.find((result) => result.fileId === item.fileId) ?? results[0]
      item.relationId = matched?.relationId
      setStatus(item, 'BOUND')
      options.onBindSuccess?.([item.fileId], results, item)
      emitChange()
      return true
    } catch (error) {
      const message = fileErrorMessage(error, '附件绑定失败')
      setStatus(item, 'FAILED', message)
      options.onBindError?.(new Error(message), item)
      emitChange()
      return false
    }
  }

  /**
   * 校验并上传一批文件；校验不通过的文件不进入列表，通过 `onValidationError` 反馈。
   * 返回被接受并开始上传的文件数量。
   */
  function upload(files: File[]): number {
    const list = (files || []).filter((file): file is File => Boolean(file))
    if (list.length === 0) return 0
    const maxCount = toValue(options.maxCount) ?? 0
    const existingCount = (toValue(options.existingCount) ?? 0) + activeCount.value
    const { valid, errors } = validateFiles(list, {
      accept: toValue(options.accept),
      maxFileSize: toValue(options.maxFileSize),
      maxCount,
      currentCount: existingCount
    })
    if (errors.length > 0) {
      options.onValidationError?.(errors)
    }
    for (const file of valid) {
      const uid = nextUid()
      rawFiles.set(uid, file)
      const item: FileUploadItemInternal = {
        uid,
        originalName: file.name || '未命名文件',
        fileSize: file.size || 0,
        progress: 0,
        status: 'WAITING'
      }
      if (toValue(options.localPreview)) {
        const url = URL.createObjectURL(file)
        localUrls.set(uid, url)
        item.localUrl = url
      }
      items.value.push(item)
      void runUpload(uid)
    }
    if (valid.length > 0) emitChange()
    return valid.length
  }

  /** 取消正在进行的上传（文件转为 REMOVED，不删除服务端临时文件）。 */
  function cancel(uid: string): void {
    const item = findItem(uid)
    if (!item) return
    const controller = controllers.get(uid)
    if (controller) {
      controller.abort()
      controllers.delete(uid)
    }
    if (item.status === 'WAITING' || item.status === 'UPLOADING') {
      setStatus(item, 'REMOVED')
      emitChange()
    }
  }

  /** 从列表移除（正在上传会先取消），触发 onRemove。 */
  function remove(uid: string): void {
    const index = items.value.findIndex((item: FileUploadItemInternal) => item.uid === uid)
    if (index < 0) return
    const [removed] = items.value.splice(index, 1)
    const controller = controllers.get(uid)
    if (controller) {
      controller.abort()
      controllers.delete(uid)
    }
    rawFiles.delete(uid)
    revokeLocalUrl(uid)
    options.onRemove?.(removed)
    emitChange()
  }

  /** 静默移除条目（用于绑定成功后由父级列表接管展示），不触发 onRemove。 */
  function discard(uid: string): void {
    const index = items.value.findIndex((item: FileUploadItemInternal) => item.uid === uid)
    if (index < 0) return
    items.value.splice(index, 1)
    controllers.delete(uid)
    rawFiles.delete(uid)
    revokeLocalUrl(uid)
    emitChange()
  }

  /** 失败重试：已上传但绑定失败只重试绑定，否则重新上传。 */
  function retry(uid: string): void {
    const item = findItem(uid)
    if (!item || item.status !== 'FAILED') return
    if (item.fileId && item.info) {
      void bindItem(uid)
    } else {
      void runUpload(uid)
    }
  }

  /** 显式绑定当前已上传未绑定的条目（autoBind=false 时由调用方触发）。 */
  async function bindPending(): Promise<FileRelationResult[]> {
    const targets = items.value.filter((item: FileUploadItemInternal) => item.status === 'UPLOADED' && item.fileId)
    const results: FileRelationResult[] = []
    for (const item of targets) {
      await bindItem(item.uid)
      if (item.status === 'BOUND' && item.fileId) {
        results.push({ relationId: item.relationId ?? '', fileId: item.fileId, idempotent: false })
      }
    }
    return results
  }

  function abortAll(): void {
    for (const controller of controllers.values()) {
      controller.abort()
    }
    controllers.clear()
  }

  function reset(): void {
    abortAll()
    for (const uid of Array.from(localUrls.keys())) {
      revokeLocalUrl(uid)
    }
    items.value = []
    rawFiles.clear()
  }

  function getBoundFileIds(): string[] {
    return items.value
      .filter((item: FileUploadItemInternal) => item.status === 'BOUND' && item.fileId)
      .map((item: FileUploadItemInternal) => item.fileId as string)
  }

  function getPendingFileIds(): string[] {
    return items.value
      .filter((item: FileUploadItemInternal) => item.status === 'UPLOADED' && item.fileId)
      .map((item: FileUploadItemInternal) => item.fileId as string)
  }

  onScopeDispose(() => {
    abortAll()
    for (const uid of Array.from(localUrls.keys())) {
      revokeLocalUrl(uid)
    }
  })

  return {
    items,
    visibleItems,
    activeCount,
    upload,
    cancel,
    remove,
    discard,
    retry,
    bindPending,
    bindItem,
    reset,
    getBoundFileIds,
    getPendingFileIds,
    findItem,
    emitChange
  }
}
