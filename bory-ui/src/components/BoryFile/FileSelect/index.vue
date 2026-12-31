<template>
  <el-dialog
    v-model="visible"
    :title="title || '选择文件'"
    width="860px"
    top="6vh"
    append-to-body
    destroy-on-close
    class="bory-file-select"
    @closed="handleClosed"
  >
    <!-- 有管理权限：浏览文件库 -->
    <template v-if="canAdmin">
      <div class="bory-file-select__search">
        <el-input
          v-model="query.originalName"
          placeholder="按文件名搜索"
          clearable
          style="width: 220px"
          @keyup.enter="handleSearch"
        />
        <el-select
          v-model="query.fileCategory"
          placeholder="文件分类"
          clearable
          style="width: 150px"
          @change="handleSearch"
        >
          <el-option
            v-for="option in FILE_CATEGORY_OPTIONS"
            :key="option.value"
            :label="option.label"
            :value="option.value"
          />
        </el-select>
        <el-button type="primary" icon="Search" @click="handleSearch">搜索</el-button>
        <el-button icon="Refresh" @click="handleReset">重置</el-button>
      </div>

      <el-table
        v-loading="loading"
        :data="rows"
        :row-key="rowKey"
        height="360px"
        highlight-current-row
        @selection-change="handleSelectionChange"
        @row-click="handleRowClick"
      >
        <el-table-column v-if="multiple" type="selection" width="48" :selectable="rowSelectable" />
        <el-table-column label="文件名" min-width="220" show-overflow-tooltip>
          <template #default="{ row }">
            <el-icon
              class="bory-file-select__icon"
              :style="{ color: fileIconColor(row.fileCategory, row.originalName) }"
            >
              <component :is="fileIconName(row.fileCategory, row.originalName)" />
            </el-icon>
            <span>{{ row.originalName }}</span>
          </template>
        </el-table-column>
        <el-table-column label="分类" width="90">
          <template #default="{ row }">{{ fileCategoryText(row.fileCategory) }}</template>
        </el-table-column>
        <el-table-column label="大小" width="100">
          <template #default="{ row }">{{ formatFileSize(row.fileSize) }}</template>
        </el-table-column>
        <el-table-column label="上传时间" width="170">
          <template #default="{ row }">{{ formatFileTime(row.uploadTime) }}</template>
        </el-table-column>
        <el-table-column v-if="!multiple" label="选择" width="100" align="center">
          <template #default="{ row }">
            <el-button
              link
              :type="isSelected(row.fileId) ? 'success' : 'primary'"
              @click.stop="toggleSelect(row)"
            >{{ isSelected(row.fileId) ? '已选择' : '选择' }}</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="bory-file-select__pager">
        <el-pagination
          v-model:current-page="query.pageNum"
          v-model:page-size="query.pageSize"
          :total="total"
          :page-sizes="[10, 20, 50]"
          layout="total, sizes, prev, pager, next"
          @current-change="loadRows"
          @size-change="handleSizeChange"
        />
      </div>
    </template>

    <!-- 无管理权限：受控按 fileId 查询 -->
    <template v-else>
      <el-alert
        class="bory-file-select__alert"
        type="info"
        :closable="false"
        show-icon
        title="当前账号无文件库浏览权限"
        description="可直接输入文件ID，通过受控文件信息接口查询并选用已有文件。"
      />
      <div class="bory-file-select__manual">
        <el-input
          v-model="manualFileId"
          placeholder="请输入文件ID"
          clearable
          @keyup.enter="queryManualFile"
        />
        <BzButton variant="primary" :loading="manualQuerying" @click="queryManualFile">查询</BzButton>
      </div>
      <div v-if="manualError" class="bory-file-select__manual-error">{{ manualError }}</div>
    </template>

    <!-- 已选文件 -->
    <div class="bory-file-select__selected">
      <div class="bory-file-select__selected-title">
        已选文件（{{ selectedFiles.length }}<template v-if="maxCount"> / {{ maxCount }}</template>）
      </div>
      <div v-if="selectedFiles.length === 0" class="bory-file-select__selected-empty">尚未选择文件</div>
      <div v-else class="bory-file-select__tags">
        <el-tag
          v-for="item in selectedFiles"
          :key="item.fileId"
          closable
          class="bory-file-select__tag"
          @close="removeSelected(item.fileId)"
        >{{ item.originalName }}</el-tag>
      </div>
    </div>

    <template #footer>
      <BzButton @click="visible = false">取消</BzButton>
      <BzButton variant="primary" :disabled="selectedFiles.length === 0" @click="handleConfirm">
        确定（{{ selectedFiles.length }}）
      </BzButton>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
import { computed, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'

import {
  FILE_CATEGORY_OPTIONS,
  adminPageFiles,
  fileErrorMessage,
  getBatchFileInfo,
  getFileInfo,
  toIdString,
  type BoryFileInfo,
  type FileAdminVO
} from '@/api/common/file'
import { checkPermi } from '@/utils/permission'
import { fileIconColor, fileIconName } from '@/utils/file/fileIcon'
import { fileCategoryText, formatFileSize, formatFileTime } from '@/utils/file/fileFormat'

/**
 * FE-05 统一文件选择组件（复用已有文件）。
 * - 具有 `common:file:admin` 权限时可分页浏览文件库（仅 ACTIVE 状态可选）；
 * - 无该权限时提供按 fileId 的受控查询入口（getFileInfo），不暴露文件库列表。
 */

interface SelectedFileSummary {
  fileId: string
  originalName: string
  fileCategory?: string | null
  fileSize?: number | null
  contentType?: string | null
  fileExt?: string | null
  uploadTime?: string | null
}

const props = withDefaults(defineProps<{
  modelValue?: string[] | string
  multiple?: boolean
  maxCount?: number
  businessType?: string
  fileCategory?: string
  accept?: string[]
  title?: string
}>(), {
  multiple: false,
  title: '选择文件'
})

const emit = defineEmits<{
  (e: 'update:modelValue', value: string[] | string): void
  (e: 'confirm', fileIds: string[], files: SelectedFileSummary[]): void
}>()

const visible = ref(false)
const loading = ref(false)
const rows = ref<FileAdminVO[]>([])
const total = ref(0)
const selectedMap = ref<Map<string, SelectedFileSummary>>(new Map())

const query = reactive({
  originalName: '',
  fileCategory: props.fileCategory ?? '',
  pageNum: 1,
  pageSize: 10
})

const manualFileId = ref('')
const manualQuerying = ref(false)
const manualError = ref('')

const canAdmin = computed(() => {
  try {
    return checkPermi(['common:file:admin'])
  } catch {
    return false
  }
})

const selectedFiles = computed(() => Array.from(selectedMap.value.values()))

function rowKey(row: FileAdminVO): string {
  return row.fileId
}

function isSelected(fileId: string): boolean {
  return selectedMap.value.has(fileId)
}

function rowSelectable(row: FileAdminVO): boolean {
  if (isSelected(row.fileId)) return true
  if (props.maxCount && props.maxCount > 0 && selectedMap.value.size >= props.maxCount) return false
  return true
}

function summaryFromAdmin(row: FileAdminVO): SelectedFileSummary {
  return {
    fileId: row.fileId,
    originalName: row.originalName,
    fileCategory: row.fileCategory,
    fileSize: row.fileSize,
    contentType: row.contentType,
    fileExt: row.fileExt,
    uploadTime: row.uploadTime
  }
}

function summaryFromInfo(info: BoryFileInfo): SelectedFileSummary {
  return {
    fileId: info.fileId,
    originalName: info.originalName,
    fileCategory: info.fileCategory,
    fileSize: info.fileSize,
    contentType: info.contentType,
    fileExt: info.fileExt,
    uploadTime: info.uploadTime
  }
}

function addSelected(summary: SelectedFileSummary): void {
  if (!props.multiple) {
    selectedMap.value.clear()
  } else if (props.maxCount && props.maxCount > 0 && selectedMap.value.size >= props.maxCount && !selectedMap.value.has(summary.fileId)) {
    ElMessage.warning(`最多选择 ${props.maxCount} 个文件`)
    return
  }
  selectedMap.value.set(summary.fileId, summary)
}

function removeSelected(fileId: string): void {
  selectedMap.value.delete(fileId)
}

function toggleSelect(row: FileAdminVO): void {
  if (isSelected(row.fileId)) {
    removeSelected(row.fileId)
  } else {
    addSelected(summaryFromAdmin(row))
  }
}

function handleRowClick(row: FileAdminVO): void {
  if (props.multiple) return
  if (!rowSelectable(row)) return
  if (isSelected(row.fileId)) return
  addSelected(summaryFromAdmin(row))
}

function handleSelectionChange(selection: FileAdminVO[]): void {
  if (!props.multiple) return
  const next = new Map<string, SelectedFileSummary>()
  for (const row of selection) {
    next.set(row.fileId, summaryFromAdmin(row))
  }
  selectedMap.value = next
}

async function loadRows(): Promise<void> {
  if (!canAdmin.value) return
  loading.value = true
  try {
    const page = await adminPageFiles({
      originalName: query.originalName || undefined,
      fileCategory: query.fileCategory || undefined,
      businessType: props.businessType || undefined,
      fileStatus: 'ACTIVE',
      pageNum: query.pageNum,
      pageSize: query.pageSize
    })
    // 仅保留正常状态文件供选择
    rows.value = page.rows.filter((row) => row.fileStatus === 'ACTIVE')
    total.value = page.total
  } catch (error) {
    ElMessage.error(fileErrorMessage(error, '文件列表加载失败'))
    rows.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

function handleSearch(): void {
  query.pageNum = 1
  void loadRows()
}

function handleReset(): void {
  query.originalName = ''
  query.fileCategory = props.fileCategory ?? ''
  query.pageNum = 1
  void loadRows()
}

function handleSizeChange(): void {
  query.pageNum = 1
  void loadRows()
}

async function queryManualFile(): Promise<void> {
  const id = manualFileId.value.trim()
  manualError.value = ''
  if (!id) {
    manualError.value = '请输入文件ID'
    return
  }
  manualQuerying.value = true
  try {
    const info = await getFileInfo(id)
    if (!['ACTIVE', 'TEMPORARY'].includes(info.fileStatus)) {
      manualError.value = '该文件已隔离或已删除，无法选用'
      return
    }
    addSelected(summaryFromInfo(info))
    manualFileId.value = ''
  } catch (error) {
    manualError.value = fileErrorMessage(error, '文件查询失败')
  } finally {
    manualQuerying.value = false
  }
}

function parseModelIds(): string[] {
  const value = props.modelValue
  if (Array.isArray(value)) {
    return value.map((id) => toIdString(id)).filter(Boolean)
  }
  const single = toIdString(value)
  return single ? [single] : []
}

async function resolveInitialNames(ids: string[]): Promise<void> {
  if (ids.length === 0) return
  const map = selectedMap.value
  for (const id of ids) {
    if (!map.has(id)) {
      map.set(id, { fileId: id, originalName: id })
    }
  }
  try {
    const infos = await getBatchFileInfo(ids)
    for (const info of infos) {
      if (map.has(info.fileId)) {
        map.set(info.fileId, summaryFromInfo(info))
      }
    }
  } catch {
    // 名称补全失败时保留 fileId 占位
  }
}

function open(): void {
  selectedMap.value = new Map()
  manualError.value = ''
  manualFileId.value = ''
  query.originalName = ''
  query.fileCategory = props.fileCategory ?? ''
  query.pageNum = 1
  visible.value = true
  const ids = parseModelIds()
  if (!props.multiple && ids.length > 1) {
    ids.splice(1)
  }
  void resolveInitialNames(ids)
  if (canAdmin.value) {
    void loadRows()
  }
}

function handleClosed(): void {
  rows.value = []
  total.value = 0
  loading.value = false
}

function handleConfirm(): void {
  const files = selectedFiles.value
  const ids = files.map((item: SelectedFileSummary) => item.fileId)
  if (ids.length === 0) return
  if (props.multiple) {
    emit('update:modelValue', ids)
    emit('confirm', ids, files)
  } else {
    emit('update:modelValue', ids[0])
    emit('confirm', [ids[0]], [files[0]])
  }
  visible.value = false
}

defineExpose({ open, close: () => { visible.value = false } })
</script>

<style scoped>
.bory-file-select__search {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 10px;
}

.bory-file-select__icon {
  margin-right: 6px;
  vertical-align: -2px;
}

.bory-file-select__pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 10px;
}

.bory-file-select__alert {
  margin-bottom: 10px;
}

.bory-file-select__manual {
  display: flex;
  gap: 8px;
}

.bory-file-select__manual-error {
  margin-top: 6px;
  color: var(--el-color-danger);
  font-size: 12px;
}

.bory-file-select__selected {
  margin-top: 12px;
  padding-top: 10px;
  border-top: 1px solid var(--el-border-color-lighter);
}

.bory-file-select__selected-title {
  margin-bottom: 6px;
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.bory-file-select__selected-empty {
  color: var(--el-text-color-placeholder);
  font-size: 12px;
}

.bory-file-select__tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  max-height: 88px;
  overflow-y: auto;
}

.bory-file-select__tag {
  max-width: 260px;
}
</style>
