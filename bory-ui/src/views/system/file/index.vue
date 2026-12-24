<template>
  <div class="app-container file-admin">
    <!-- 统计卡片 -->
    <div class="file-stats">
      <div class="file-stat-card">
        <div class="file-stat-card__icon is-primary">
          <el-icon :size="22"><Files /></el-icon>
        </div>
        <div class="file-stat-card__body">
          <div class="file-stat-card__label">文件总数</div>
          <div class="file-stat-card__value">{{ stats.totalFiles }}</div>
          <div class="file-stat-card__sub">正常 {{ stats.activeFiles }} · 已删除 {{ stats.deletedFiles }}</div>
        </div>
      </div>
      <div class="file-stat-card">
        <div class="file-stat-card__icon is-success">
          <el-icon :size="22"><Coin /></el-icon>
        </div>
        <div class="file-stat-card__body">
          <div class="file-stat-card__label">存储空间</div>
          <div class="file-stat-card__value">{{ formatFileSize(stats.totalStorageBytes) }}</div>
          <div class="file-stat-card__sub">存储对象 {{ stats.totalBlobs }} 个</div>
        </div>
      </div>
      <div class="file-stat-card">
        <div class="file-stat-card__icon is-warning">
          <el-icon :size="22"><Timer /></el-icon>
        </div>
        <div class="file-stat-card__body">
          <div class="file-stat-card__label">临时文件</div>
          <div class="file-stat-card__value">{{ stats.temporaryFiles }}</div>
          <div class="file-stat-card__sub">孤儿文件 {{ stats.orphanFiles }} 个</div>
        </div>
      </div>
      <div class="file-stat-card">
        <div class="file-stat-card__icon is-danger">
          <el-icon :size="22"><Warning /></el-icon>
        </div>
        <div class="file-stat-card__body">
          <div class="file-stat-card__label">异常文件</div>
          <div class="file-stat-card__value">{{ abnormalCount }}</div>
          <div class="file-stat-card__sub">已隔离 {{ stats.quarantinedFiles }} · 删除中 {{ stats.deletingFiles }}</div>
        </div>
      </div>
    </div>

    <div class="file-admin__layout">
      <!-- 左侧目录树 -->
      <el-card shadow="never" class="file-admin__dir-card">
        <FileDirectoryPanel
          ref="directoryPanelRef"
          :selected-id="selectedDirectoryId"
          @select="handleDirectorySelect"
          @changed="handleDirectoryChanged"
        />
      </el-card>

      <!-- 右侧主体 -->
      <div class="file-admin__main">
        <!-- 查询区 -->
        <el-card shadow="never" class="file-admin__card">
          <FileSearch v-model="query" @search="handleSearch" @reset="handleReset" />
        </el-card>

        <!-- 列表区 -->
        <el-card shadow="never" class="file-admin__card">
          <el-row :gutter="10" class="mb8">
            <el-col :span="1.5">
              <el-button type="primary" plain icon="Refresh" @click="handleRefresh">刷新</el-button>
            </el-col>
            <el-col v-if="canUpload" :span="1.5">
              <el-button type="primary" icon="Upload" @click="uploadVisible = true">上传文件</el-button>
            </el-col>
            <el-col v-if="canCleanup" :span="1.5">
              <el-button type="warning" plain icon="Delete" @click="handleCleanup">手动清理</el-button>
            </el-col>
            <el-col :span="1.5">
              <el-button plain icon="Tickets" @click="auditVisible = true">操作日志</el-button>
            </el-col>
          </el-row>

          <div v-if="selectedDirectoryId" class="file-admin__dir-filter">
            <el-tag closable type="primary" effect="plain" @close="clearDirectorySelection">
              当前目录：{{ selectedDirectoryName || selectedDirectoryId }}（含子目录）
            </el-tag>
          </div>

          <el-table v-loading="loading" :data="list" border stripe>
            <el-table-column label="文件名" min-width="220" show-overflow-tooltip>
              <template #default="{ row }">
                <el-icon
                  class="file-admin__icon"
                  :style="{ color: fileIconColor(row.fileCategory, row.originalName) }"
                >
                  <component :is="fileIconName(row.fileCategory, row.originalName)" />
                </el-icon>
                <el-button link type="primary" @click="openDetail(row)">{{ row.originalName }}</el-button>
              </template>
            </el-table-column>
            <el-table-column label="所属目录" min-width="140" show-overflow-tooltip>
              <template #default="{ row }">{{ row.directoryName || '—' }}</template>
            </el-table-column>
            <el-table-column label="分类" width="90" align="center">
              <template #default="{ row }">{{ fileCategoryText(row.fileCategory) }}</template>
            </el-table-column>
            <el-table-column label="大小" width="100" align="right">
              <template #default="{ row }">{{ formatFileSize(row.fileSize) }}</template>
            </el-table-column>
            <el-table-column label="状态" width="90" align="center">
              <template #default="{ row }">
                <el-tag size="small" :type="fileStatusTagType(row.fileStatus)">
                  {{ fileStatusText(row.fileStatus) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="引用数" width="76" align="center">
              <template #default="{ row }">{{ row.referenceCount ?? '—' }}</template>
            </el-table-column>
            <el-table-column label="上传人员" width="120" show-overflow-tooltip>
              <template #default="{ row }">{{ row.uploadUserId || '—' }}</template>
            </el-table-column>
            <el-table-column label="上传时间" width="165" align="center">
              <template #default="{ row }">{{ formatFileTime(row.uploadTime) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="330" align="center" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" icon="View" @click="openDetail(row)">详情</el-button>
                <el-button
                  v-if="row.fileStatus === 'ACTIVE' || row.fileStatus === 'TEMPORARY'"
                  link
                  type="primary"
                  icon="Download"
                  :loading="isDownloading(row.fileId)"
                  @click="handleDownload(row)"
                >下载</el-button>
                <el-button
                  v-if="canAdmin && row.fileStatus !== 'DELETED' && row.fileStatus !== 'DELETING'"
                  link
                  type="primary"
                  icon="Rank"
                  @click="openMove(row)"
                >移动</el-button>
                <el-button
                  v-if="canAdmin && (row.fileStatus === 'ACTIVE' || row.fileStatus === 'TEMPORARY')"
                  link
                  type="warning"
                  icon="Lock"
                  @click="handleQuarantine(row)"
                >隔离</el-button>
                <el-button
                  v-if="canRestore && row.fileStatus === 'QUARANTINED'"
                  link
                  type="success"
                  icon="Unlock"
                  @click="handleRestore(row)"
                >恢复</el-button>
                <el-button
                  v-if="canAdmin && row.fileStatus !== 'DELETED' && row.fileStatus !== 'DELETING'"
                  link
                  type="danger"
                  icon="Delete"
                  @click="handleDelete(row)"
                >删除</el-button>
              </template>
            </el-table-column>
          </el-table>

          <pagination
            v-show="total > 0"
            :total="total"
            v-model:page="query.pageNum"
            v-model:limit="query.pageSize"
            @pagination="loadList"
          />
        </el-card>
      </div>
    </div>

    <!-- 详情抽屉 -->
    <FileDetail v-model="detailVisible" :file-id="detailFileId" />

    <!-- 操作日志弹窗 -->
    <FileAudit v-model="auditVisible" />

    <!-- 移动文件目录 -->
    <FileMoveDialog
      v-model="moveVisible"
      :file-id="moveTarget?.fileId ?? ''"
      :file-name="moveTarget?.originalName ?? ''"
      :current-directory-id="moveTarget?.directoryId"
      :current-directory-name="moveTarget?.directoryName"
      @success="handleMoveSuccess"
    />

    <!-- 管理端上传 -->
    <FileAdminUploadDialog
      v-model="uploadVisible"
      :default-directory-id="selectedDirectoryId"
      @success="handleUploadSuccess"
    />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'

import {
  adminCleanup,
  adminDeleteFile,
  adminGetStats,
  adminPageFiles,
  adminQuarantineFile,
  adminRestoreFile,
  fileErrorMessage,
  type FileAdminStatsVO,
  type FileAdminVO,
  type FileDirectoryVO
} from '@/api/common/file'
import { useFileDownload } from '@/composables/useFile/useFileDownload'
import { checkPermi } from '@/utils/permission'
import { fileIconColor, fileIconName } from '@/utils/file/fileIcon'
import {
  fileCategoryText,
  formatFileSize,
  formatFileTime,
  fileStatusTagType,
  fileStatusText
} from '@/utils/file/fileFormat'
import FileAdminUploadDialog from './components/FileAdminUploadDialog.vue'
import FileAudit from './components/FileAudit.vue'
import FileDetail from './components/FileDetail.vue'
import FileDirectoryPanel from './components/FileDirectoryPanel.vue'
import FileMoveDialog from './components/FileMoveDialog.vue'
import FileSearch from './components/FileSearch.vue'
import type { FileQueryForm } from './types'

/**
 * 统一文件管理后台（菜单 component: system/file/index）。
 * 左侧目录树筛选、统计卡片、条件查询、文件台账、详情（元数据/引用关系/操作日志）、
 * 管理端上传、移动目录、下载、隔离、恢复、逻辑删除、手动清理与操作日志审计。
 */

function emptyStats(): FileAdminStatsVO {
  return {
    totalFiles: 0,
    activeFiles: 0,
    temporaryFiles: 0,
    quarantinedFiles: 0,
    deletingFiles: 0,
    deletedFiles: 0,
    orphanFiles: 0,
    totalBlobs: 0,
    totalStorageBytes: 0
  }
}

function hasPermi(perms: string[]): boolean {
  try {
    return checkPermi(perms)
  } catch {
    return false
  }
}

const canAdmin = computed(() => hasPermi(['common:file:admin']))
const canRestore = computed(() => hasPermi(['common:file:restore']))
const canCleanup = computed(() => hasPermi(['common:file:cleanup']))
const canUpload = computed(() => hasPermi(['common:file:upload']))

const query = ref<FileQueryForm>({
  originalName: undefined,
  fileCategory: undefined,
  fileStatus: undefined,
  uploadUserId: undefined,
  businessType: undefined,
  scope: undefined,
  beginTime: undefined,
  endTime: undefined,
  directoryId: undefined,
  includeSubdirectories: undefined,
  pageNum: 1,
  pageSize: 10
})

const loading = ref(false)
const list = ref<FileAdminVO[]>([])
const total = ref(0)
const stats = ref<FileAdminStatsVO>(emptyStats())

const detailVisible = ref(false)
const detailFileId = ref('')
const auditVisible = ref(false)

const directoryPanelRef = ref<InstanceType<typeof FileDirectoryPanel> | null>(null)
const selectedDirectoryId = ref('')
const selectedDirectoryName = ref('')

const moveVisible = ref(false)
const moveTarget = ref<FileAdminVO | null>(null)
const uploadVisible = ref(false)

const { download, isDownloading } = useFileDownload()

const abnormalCount = computed(() => stats.value.quarantinedFiles + stats.value.deletingFiles)

async function loadList(): Promise<void> {
  loading.value = true
  try {
    const page = await adminPageFiles(query.value)
    list.value = page.rows
    total.value = page.total
  } catch (error) {
    ElMessage.error(fileErrorMessage(error, '文件列表加载失败'))
    list.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

async function loadStats(): Promise<void> {
  try {
    stats.value = await adminGetStats()
  } catch {
    // 统计失败不阻塞列表；保留上次数据
  }
}

async function refreshAll(): Promise<void> {
  await Promise.all([loadList(), loadStats()])
}

async function refreshAfterMutation(): Promise<void> {
  await Promise.all([
    loadList(),
    loadStats(),
    directoryPanelRef.value?.refresh() ?? Promise.resolve()
  ])
}

function handleRefresh(): void {
  void refreshAfterMutation()
}

function handleDirectorySelect(directory: FileDirectoryVO | null): void {
  selectedDirectoryId.value = directory?.id ?? ''
  selectedDirectoryName.value = directory?.directoryName ?? ''
  query.value.directoryId = directory?.id
  query.value.includeSubdirectories = directory ? true : undefined
  query.value.pageNum = 1
  void loadList()
}

function handleDirectoryChanged(): void {
  void refreshAll()
}

function clearDirectorySelection(): void {
  selectedDirectoryId.value = ''
  selectedDirectoryName.value = ''
  query.value.directoryId = undefined
  query.value.includeSubdirectories = undefined
  query.value.pageNum = 1
  void loadList()
}

function handleSearch(): void {
  query.value.pageNum = 1
  void loadList()
}

function handleReset(): void {
  query.value.pageNum = 1
  if (selectedDirectoryId.value) {
    selectedDirectoryId.value = ''
    selectedDirectoryName.value = ''
    query.value.directoryId = undefined
    query.value.includeSubdirectories = undefined
  }
  void loadList()
}

function openDetail(row: FileAdminVO): void {
  detailFileId.value = row.fileId
  detailVisible.value = true
}

function openMove(row: FileAdminVO): void {
  moveTarget.value = row
  moveVisible.value = true
}

function handleMoveSuccess(): void {
  void refreshAfterMutation()
}

function handleUploadSuccess(): void {
  void refreshAfterMutation()
}

async function handleDownload(row: FileAdminVO): Promise<void> {
  await download(row.fileId, row.originalName)
}

async function confirmAction(message: string, confirmButtonText: string): Promise<boolean> {
  try {
    await ElMessageBox.confirm(message, '提示', {
      type: 'warning',
      confirmButtonText,
      cancelButtonText: '取消'
    })
    return true
  } catch {
    return false
  }
}

async function handleQuarantine(row: FileAdminVO): Promise<void> {
  const ok = await confirmAction(`确定隔离文件「${row.originalName}」吗？隔离后业务将无法访问该文件。`, '隔离')
  if (!ok) return
  try {
    await adminQuarantineFile(row.fileId)
    ElMessage.success('文件已隔离')
    await refreshAfterMutation()
  } catch (error) {
    ElMessage.error(fileErrorMessage(error, '文件隔离失败'))
  }
}

async function handleRestore(row: FileAdminVO): Promise<void> {
  const ok = await confirmAction(`确定恢复文件「${row.originalName}」吗？`, '恢复')
  if (!ok) return
  try {
    await adminRestoreFile(row.fileId)
    ElMessage.success('文件已恢复')
    await refreshAfterMutation()
  } catch (error) {
    ElMessage.error(fileErrorMessage(error, '文件恢复失败'))
  }
}

async function handleDelete(row: FileAdminVO): Promise<void> {
  const ok = await confirmAction(
    `确定逻辑删除文件「${row.originalName}」吗？删除后文件将不可用，相关绑定关系会被解除。`,
    '删除'
  )
  if (!ok) return
  try {
    await adminDeleteFile(row.fileId)
    ElMessage.success('文件已删除')
    await refreshAfterMutation()
  } catch (error) {
    ElMessage.error(fileErrorMessage(error, '文件删除失败'))
  }
}

async function handleCleanup(): Promise<void> {
  const ok = await confirmAction(
    '将清理过期的临时文件、无有效引用的孤儿文件及无引用存储对象，并回收过期上传会话与预览缓存。是否继续？',
    '执行清理'
  )
  if (!ok) return
  try {
    const result = await adminCleanup()
    await refreshAfterMutation()
    await ElMessageBox.alert(
      `临时文件清理：${result.temporaryDeleted}；孤儿文件清理：${result.orphanDeleted}；` +
        `待删除重试：${result.deletingRetried}；物理对象清理：${result.blobsCleaned}；` +
        `过期会话清理：${result.sessionsExpired}；预览缓存清理：${result.previewCacheCleaned}。`,
      '清理完成',
      { confirmButtonText: '知道了', type: 'success' }
    )
  } catch (error) {
    if (error === 'cancel' || error === 'close') return
    ElMessage.error(fileErrorMessage(error, '手动清理失败'))
  }
}

onMounted(() => {
  void refreshAll()
})
</script>

<style scoped>
.file-admin__card {
  margin-bottom: 12px;
}

.file-admin__layout {
  display: flex;
  align-items: flex-start;
  gap: 12px;
}

.file-admin__dir-card {
  flex-shrink: 0;
  width: 300px;
  position: sticky;
  top: 12px;
}

.file-admin__main {
  flex: 1;
  min-width: 0;
}

@media (max-width: 960px) {
  .file-admin__layout {
    flex-direction: column;
  }

  .file-admin__dir-card {
    position: static;
    width: 100%;
  }
}

.file-admin__dir-filter {
  margin-bottom: 8px;
}

.file-admin__icon {
  margin-right: 6px;
  vertical-align: -2px;
}

.file-stats {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
  margin-bottom: 12px;
}

@media (max-width: 1200px) {
  .file-stats {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

.file-stat-card {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 14px 16px;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 8px;
  background: var(--el-bg-color);
}

.file-stat-card__icon {
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  width: 44px;
  height: 44px;
  border-radius: 10px;
}

.file-stat-card__icon.is-primary {
  color: var(--el-color-primary);
  background: var(--el-color-primary-light-9);
}

.file-stat-card__icon.is-success {
  color: var(--el-color-success);
  background: var(--el-color-success-light-9);
}

.file-stat-card__icon.is-warning {
  color: var(--el-color-warning);
  background: var(--el-color-warning-light-9);
}

.file-stat-card__icon.is-danger {
  color: var(--el-color-danger);
  background: var(--el-color-danger-light-9);
}

.file-stat-card__body {
  min-width: 0;
}

.file-stat-card__label {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.file-stat-card__value {
  margin-top: 2px;
  font-size: 20px;
  font-weight: 600;
  color: var(--el-text-color-primary);
  line-height: 1.3;
}

.file-stat-card__sub {
  margin-top: 2px;
  overflow: hidden;
  font-size: 12px;
  color: var(--el-text-color-placeholder);
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>
