import { computed, ref, toValue } from 'vue'
import type { Ref } from 'vue'

import {
  bindFiles,
  commitFileSaveChanges,
  fileErrorMessage,
  getBusinessRelations,
  unbindFiles
} from '@/api/common/file'
import type {
  FileAttachmentVO,
  FileBindCommand,
  FileRelationCommand,
  FileRelationResult,
  FileSaveChanges
} from '@/api/common/file'

/**
 * 业务附件关系状态管理：
 * - 加载当前业务记录的绑定附件（ACTIVE）；
 * - 解绑支持即时（立即调用后端）与暂存（deferred：记录在待解绑区，可撤销，保存时统一提交）；
 * - 绑定上传后自动刷新列表。
 */

type MaybeGetter<T> = T | Ref<T> | (() => T)

export interface UseFileRelationOptions {
  businessType: MaybeGetter<string | undefined>
  businessId?: MaybeGetter<string | undefined | null>
  attachmentType?: MaybeGetter<string | undefined | null>
  onUnbind?: (relation: FileAttachmentVO) => void
  onError?: (error: Error) => void
}

function sortByOrder(list: FileAttachmentVO[]): FileAttachmentVO[] {
  return [...list].sort((a, b) => (a.sortOrder ?? 0) - (b.sortOrder ?? 0))
}

export function useFileRelation(options: UseFileRelationOptions) {
  const relations = ref<FileAttachmentVO[]>([])
  const pendingRemovals = ref<FileAttachmentVO[]>([])
  const loading = ref(false)
  const error = ref<string | null>(null)

  const activeRelationIds = computed(() => new Set(relations.value.map((item: FileAttachmentVO) => item.relationId)))

  function resolveScope(override?: { businessType?: string; businessId?: string; attachmentType?: string }) {
    return {
      businessType: override?.businessType ?? toValue(options.businessType) ?? '',
      businessId: override?.businessId ?? toValue(options.businessId) ?? '',
      attachmentType: override?.attachmentType ?? toValue(options.attachmentType) ?? ''
    }
  }

  /** 加载绑定附件；范围参数缺失时清空列表。加载失败记录 error 并返回空数组。 */
  async function load(override?: { businessType?: string; businessId?: string; attachmentType?: string }): Promise<FileAttachmentVO[]> {
    const scope = resolveScope(override)
    if (!scope.businessType || !scope.businessId) {
      relations.value = []
      pendingRemovals.value = []
      return []
    }
    loading.value = true
    error.value = null
    try {
      const list = await getBusinessRelations({
        businessType: scope.businessType,
        businessId: scope.businessId,
        attachmentType: scope.attachmentType || undefined,
        includePreview: true
      })
      // 保留调用方已暂存待解绑的条目，避免刷新时“复活”
      const pendingIds = new Set(pendingRemovals.value.map((item: FileAttachmentVO) => item.relationId))
      relations.value = sortByOrder(list).filter((item: FileAttachmentVO) => !pendingIds.has(item.relationId))
      return relations.value
    } catch (err) {
      const message = fileErrorMessage(err, '附件加载失败')
      error.value = message
      options.onError?.(new Error(message))
      return []
    } finally {
      loading.value = false
    }
  }

  /** 绑定一批文件到当前业务记录，并刷新列表。 */
  async function bind(fileIds: string[], extra?: Partial<FileBindCommand>): Promise<FileRelationResult[]> {
    const scope = resolveScope()
    const ids = (fileIds || []).map((id) => String(id ?? '').trim()).filter(Boolean)
    if (ids.length === 0) return []
    const command: FileBindCommand = {
      fileIds: ids,
      businessType: extra?.businessType ?? scope.businessType,
      businessId: extra?.businessId ?? scope.businessId,
      attachmentType: extra?.attachmentType ?? scope.attachmentType,
      attachmentName: extra?.attachmentName,
      sortOrder: extra?.sortOrder,
      isPrimary: extra?.isPrimary
    }
    const results = await bindFiles(command)
    await load()
    return results
  }

  /** 立即解绑单个关系（调用后端）；失败抛错由调用方提示。 */
  async function unbindNow(relationId: string, reason?: string): Promise<void> {
    const id = String(relationId ?? '').trim()
    if (!id) return
    const target = relations.value.find((item: FileAttachmentVO) => item.relationId === id) ??
      pendingRemovals.value.find((item: FileAttachmentVO) => item.relationId === id)
    await unbindFiles({ relationIds: [id], reason: reason ?? null })
    relations.value = relations.value.filter((item: FileAttachmentVO) => item.relationId !== id)
    pendingRemovals.value = pendingRemovals.value.filter((item: FileAttachmentVO) => item.relationId !== id)
    if (target) options.onUnbind?.(target)
  }

  /** 暂存待解绑（不请求后端），保存时由 buildSaveChanges / commitChanges 统一提交。 */
  function stageRemoval(relationId: string): void {
    const id = String(relationId ?? '').trim()
    const index = relations.value.findIndex((item: FileAttachmentVO) => item.relationId === id)
    if (index < 0) return
    const [removed] = relations.value.splice(index, 1)
    pendingRemovals.value.push(removed)
  }

  /** 撤销暂存解绑。 */
  function restoreRemoval(relationId: string): void {
    const id = String(relationId ?? '').trim()
    const index = pendingRemovals.value.findIndex((item: FileAttachmentVO) => item.relationId === id)
    if (index < 0) return
    const [restored] = pendingRemovals.value.splice(index, 1)
    relations.value = sortByOrder([...relations.value, restored])
  }

  function isPendingRemoval(relationId: string): boolean {
    return pendingRemovals.value.some((item: FileAttachmentVO) => item.relationId === relationId)
  }

  /** 生成业务保存契约（解绑暂存的关系 + 额外绑定命令）。 */
  function buildSaveChanges(extraBind: FileRelationCommand[] = []): FileSaveChanges {
    return {
      bind: extraBind,
      unbindRelationIds: pendingRemovals.value.map((item: FileAttachmentVO) => item.relationId)
    }
  }

  /** 提交暂存变更（先解绑后绑定），成功后重新加载。 */
  async function commitChanges(extraBind: FileRelationCommand[] = []): Promise<FileRelationResult[]> {
    const changes = buildSaveChanges(extraBind)
    if (changes.unbindRelationIds.length === 0 && changes.bind.length === 0) {
      return []
    }
    const results = await commitFileSaveChanges(changes)
    pendingRemovals.value = []
    await load()
    return results
  }

  function reset(): void {
    relations.value = []
    pendingRemovals.value = []
    error.value = null
  }

  return {
    relations,
    pendingRemovals,
    loading,
    error,
    activeRelationIds,
    load,
    refresh: load,
    bind,
    unbindNow,
    stageRemoval,
    restoreRemoval,
    isPendingRemoval,
    buildSaveChanges,
    commitChanges,
    reset
  }
}
