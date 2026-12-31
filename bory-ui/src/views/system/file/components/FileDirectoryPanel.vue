<template>
  <div class="dir-panel">
    <div class="dir-panel__header">
      <span class="dir-panel__title">文件目录</span>
      <div class="dir-panel__header-actions">
        <el-button link icon="Refresh" :loading="loading" title="刷新目录" @click="loadTree()" />
        <el-button
          v-if="canManage"
          link
          type="primary"
          icon="Plus"
          title="新增目录"
          @click="openCreate(rootNode)"
        />
      </div>
    </div>

    <div
      class="dir-panel__all"
      :class="{ 'is-active': !selectedId }"
      @click="selectAll"
    >
      <el-icon><Files /></el-icon>
      <span class="dir-panel__all-name">全部文件</span>
    </div>

    <div v-loading="loading" class="dir-panel__tree-wrap">
      <el-tree
        v-if="tree.length > 0"
        ref="treeRef"
        :data="tree"
        node-key="id"
        :props="treeProps"
        default-expand-all
        highlight-current
        :expand-on-click-node="false"
        :current-node-key="selectedId || undefined"
        @node-click="handleNodeClick"
      >
        <template #default="{ data }">
          <div
            class="dir-node"
            :class="{
              'is-disabled': data.status === 'DISABLED',
              'is-current': data.id === selectedId
            }"
          >
            <el-icon class="dir-node__icon">
              <FolderOpened v-if="data.defaultDirectory" />
              <Folder v-else />
            </el-icon>
            <span class="dir-node__name" :title="data.directoryName">{{ data.directoryName }}</span>
            <el-tag
              v-if="data.directoryType === 'SYSTEM'"
              size="small"
              type="info"
              effect="plain"
            >系统</el-tag>
            <el-tag
              v-else-if="data.directoryType === 'BUSINESS'"
              size="small"
              type="primary"
              effect="plain"
            >业务</el-tag>
            <el-tag v-if="data.status === 'DISABLED'" size="small" type="danger" effect="plain">禁用</el-tag>
            <span class="dir-node__count" :title="`文件数：${data.fileCount}`">{{ data.fileCount }}</span>
            <el-dropdown v-if="hasNodeActions(data)" trigger="click" @click.stop>
              <el-button link size="small" class="dir-node__more" @click.stop>
                <el-icon><MoreFilled /></el-icon>
              </el-button>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item v-if="canAddChild(data)" @click="openCreate(data)">
                    <el-icon><FolderAdd /></el-icon>新增子目录
                  </el-dropdown-item>
                  <el-dropdown-item v-if="canEdit(data)" @click="openEdit(data)">
                    <el-icon><Edit /></el-icon>编辑
                  </el-dropdown-item>
                  <el-dropdown-item v-if="canMove(data)" @click="openMove(data)">
                    <el-icon><Rank /></el-icon>移动
                  </el-dropdown-item>
                  <el-dropdown-item v-if="canToggle(data)" @click="handleToggleStatus(data)">
                    <el-icon><CircleCheck v-if="data.status === 'DISABLED'" /><CircleClose v-else /></el-icon>
                    {{ data.status === 'ENABLED' ? '禁用' : '启用' }}
                  </el-dropdown-item>
                  <el-dropdown-item v-if="canDelete(data)" divided @click="handleDelete(data)">
                    <el-icon><Delete /></el-icon>删除
                  </el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </div>
        </template>
      </el-tree>
      <el-empty v-else-if="!loading" :image-size="48" description="暂无目录" />
    </div>

    <div class="dir-panel__tip">
      当前选择目录及其子目录下的文件；目录只影响归档位置，不改变业务绑定关系与物理存储。
    </div>

    <!-- 新增 / 编辑目录 -->
    <el-dialog
      v-model="formVisible"
      :title="formMode === 'create' ? '新增目录' : '编辑目录'"
      width="480px"
      append-to-body
      :close-on-click-modal="false"
    >
      <el-form label-width="88px" @submit.prevent>
        <el-form-item v-if="formMode === 'create'" label="上级目录">
          <el-input :model-value="formParentName" disabled />
        </el-form-item>
        <el-form-item label="目录名称" required>
          <el-input
            v-model="formName"
            maxlength="128"
            show-word-limit
            placeholder="请输入目录名称"
            @keyup.enter="submitForm"
          />
        </el-form-item>
        <el-form-item label="目录类型">
          <el-select v-model="formType" :disabled="formMode === 'edit' || !canAdmin" style="width: 100%">
            <el-option
              v-for="item in FILE_DIRECTORY_TYPE_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
          <div v-if="!canAdmin" class="dir-panel__form-hint">普通用户仅可创建自定义目录</div>
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="formSort" :min="0" :max="9999" controls-position="right" style="width: 160px" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input
            v-model="formRemark"
            type="textarea"
            :rows="2"
            maxlength="500"
            show-word-limit
            placeholder="选填"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <BzButton @click="formVisible = false">取消</BzButton>
        <BzButton variant="primary" :loading="formSaving" @click="submitForm">保存</BzButton>
      </template>
    </el-dialog>

    <!-- 移动目录 -->
    <el-dialog
      v-model="moveVisible"
      title="移动目录"
      width="480px"
      append-to-body
      :close-on-click-modal="false"
    >
      <el-form label-width="88px" @submit.prevent>
        <el-form-item label="当前目录">
          <el-input :model-value="moveNode?.directoryName ?? ''" disabled />
        </el-form-item>
        <el-form-item label="目标上级" required>
          <el-tree-select
            v-model="moveTargetId"
            :data="moveOptions"
            node-key="id"
            :props="moveTreeProps"
            check-strictly
            default-expand-all
            placeholder="选择新的上级目录"
            style="width: 100%"
          />
          <div class="dir-panel__form-hint">仅可选择启用且可上传的目录，且不能移动到自身或子目录下。</div>
        </el-form-item>
      </el-form>
      <template #footer>
        <BzButton @click="moveVisible = false">取消</BzButton>
        <BzButton variant="primary" :loading="moveSaving" @click="submitMove">确定移动</BzButton>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  CircleCheck,
  CircleClose,
  Delete,
  Edit,
  Files,
  Folder,
  FolderAdd,
  FolderOpened,
  MoreFilled,
  Rank
} from '@element-plus/icons-vue'

import {
  changeFileDirectoryStatus,
  createFileDirectory,
  deleteFileDirectory,
  fileErrorMessage,
  listFileDirectories,
  moveFileDirectory,
  updateFileDirectory,
  type FileDirectoryType,
  type FileDirectoryVO
} from '@/api/common/file'
import { FILE_DIRECTORY_TYPE_OPTIONS } from '@/api/common/file'
import { checkPermi } from '@/utils/permission'

/**
 * 文件目录树面板（方案 C：SYSTEM / BUSINESS / CUSTOM 统一目录树）。
 * 支持新增、修改、移动、启停、删除；删除仅空目录可删除且不删除文件与物理存储。
 */

interface TreeInstance {
  setCurrentKey(key?: string | null): void
}

interface MoveOption {
  id: string
  label: string
  disabled?: boolean
  children?: MoveOption[]
}

const props = withDefaults(defineProps<{
  selectedId?: string
}>(), {
  selectedId: ''
})

const emit = defineEmits<{
  (e: 'select', directory: FileDirectoryVO | null): void
  (e: 'changed'): void
}>()

const treeProps = {
  children: 'children',
  label: 'directoryName'
}

const moveTreeProps = {
  children: 'children',
  label: 'label',
  disabled: 'disabled'
}

function hasPermi(perms: string[]): boolean {
  try {
    return checkPermi(perms)
  } catch {
    return false
  }
}

const canManage = computed(() => hasPermi(['common:file:directory']))
const canAdmin = computed(() => hasPermi(['common:file:admin']))

const loading = ref(false)
const tree = ref<FileDirectoryVO[]>([])
const treeRef = ref<TreeInstance | null>(null)

const rootNode = computed<FileDirectoryVO | null>(() => {
  const nodes = tree.value as FileDirectoryVO[]
  return nodes.find((node: FileDirectoryVO) => node.defaultDirectory) ?? nodes[0] ?? null
})

function findNode(nodes: FileDirectoryVO[], id: string): FileDirectoryVO | null {
  for (const node of nodes) {
    if (node.id === id) return node
    const found = findNode(node.children, id)
    if (found) return found
  }
  return null
}

async function loadTree(showLoading = true): Promise<void> {
  if (showLoading) loading.value = true
  try {
    tree.value = await listFileDirectories({ includeDisabled: true })
    await nextTick()
    syncCurrentKey()
  } catch (error) {
    ElMessage.error(fileErrorMessage(error, '目录树加载失败'))
  } finally {
    if (showLoading) loading.value = false
  }
}

function syncCurrentKey(): void {
  treeRef.value?.setCurrentKey(props.selectedId || null)
}

async function afterMutation(): Promise<void> {
  await loadTree(false)
  if (props.selectedId) {
    const selected = findNode(tree.value, props.selectedId)
    if (selected) {
      emit('select', selected)
    } else {
      emit('select', null)
    }
  }
  emit('changed')
}

function selectAll(): void {
  treeRef.value?.setCurrentKey(null)
  emit('select', null)
}

function handleNodeClick(data: FileDirectoryVO): void {
  emit('select', data)
}

function canAddChild(node: FileDirectoryVO): boolean {
  return canManage.value && node.status === 'ENABLED'
}

function canEdit(node: FileDirectoryVO): boolean {
  if (!canManage.value) return false
  return node.directoryType === 'CUSTOM' || canAdmin.value
}

function canMove(node: FileDirectoryVO): boolean {
  if (!canManage.value) return false
  if (node.protectedDirectory || node.defaultDirectory) return false
  return node.directoryType === 'CUSTOM' || canAdmin.value
}

function canToggle(node: FileDirectoryVO): boolean {
  if (!canManage.value || node.defaultDirectory) return false
  return node.directoryType === 'CUSTOM' || canAdmin.value
}

function canDelete(node: FileDirectoryVO): boolean {
  if (!canManage.value) return false
  if (node.protectedDirectory || node.defaultDirectory) return false
  if (node.directoryType === 'CUSTOM') return true
  return node.directoryType === 'BUSINESS' && canAdmin.value
}

function hasNodeActions(node: FileDirectoryVO): boolean {
  return canAddChild(node)
    || canEdit(node)
    || canMove(node)
    || canToggle(node)
    || canDelete(node)
}

// ---------------------------------------------------------------- 新增 / 编辑

const formVisible = ref(false)
const formMode = ref<'create' | 'edit'>('create')
const editingId = ref('')
const formParentId = ref('0')
const formParentName = ref('')
const formName = ref('')
const formType = ref<FileDirectoryType>('CUSTOM')
const formSort = ref(0)
const formRemark = ref('')
const formSaving = ref(false)

function openCreate(parent: FileDirectoryVO | null): void {
  formMode.value = 'create'
  editingId.value = ''
  formParentId.value = parent?.id ?? rootNode.value?.id ?? '0'
  formParentName.value = parent?.directoryName ?? rootNode.value?.directoryName ?? '公司文件中心'
  formName.value = ''
  formType.value = 'CUSTOM'
  formSort.value = 0
  formRemark.value = ''
  formVisible.value = true
}

function openEdit(node: FileDirectoryVO): void {
  formMode.value = 'edit'
  editingId.value = node.id
  formParentId.value = node.parentId
  formParentName.value = ''
  formName.value = node.directoryName
  const type = node.directoryType
  formType.value = type === 'SYSTEM' || type === 'BUSINESS' ? type : 'CUSTOM'
  formSort.value = node.sortOrder ?? 0
  formRemark.value = node.remark ?? ''
  formVisible.value = true
}

async function submitForm(): Promise<void> {
  const name = formName.value.trim()
  if (!name) {
    ElMessage.warning('请输入目录名称')
    return
  }
  formSaving.value = true
  try {
    if (formMode.value === 'create') {
      await createFileDirectory({
        parentId: formParentId.value,
        directoryName: name,
        directoryType: formType.value,
        sortOrder: formSort.value ?? 0,
        remark: formRemark.value.trim()
      })
      ElMessage.success('目录已创建')
    } else {
      await updateFileDirectory(editingId.value, {
        directoryName: name,
        sortOrder: formSort.value ?? 0,
        remark: formRemark.value.trim()
      })
      ElMessage.success('目录已更新')
    }
    formVisible.value = false
    await afterMutation()
  } catch (error) {
    ElMessage.error(fileErrorMessage(error, formMode.value === 'create' ? '目录创建失败' : '目录更新失败'))
  } finally {
    formSaving.value = false
  }
}

// ---------------------------------------------------------------- 移动

const moveVisible = ref(false)
const moveNode = ref<FileDirectoryVO | null>(null)
const moveTargetId = ref('')
const moveSaving = ref(false)

function buildMoveOptions(nodes: FileDirectoryVO[], excludeId: string): MoveOption[] {
  const options: MoveOption[] = []
  for (const node of nodes) {
    if (node.id === excludeId) continue
    const children = buildMoveOptions(node.children, excludeId)
    options.push({
      id: node.id,
      label: node.status === 'DISABLED' ? `${node.directoryName}（已禁用）` : node.directoryName,
      disabled: !node.uploadable,
      ...(children.length > 0 ? { children } : {})
    })
  }
  return options
}

const moveOptions = computed<MoveOption[]>(() => {
  const node = moveNode.value
  return node ? buildMoveOptions(tree.value, node.id) : []
})

function openMove(node: FileDirectoryVO): void {
  moveNode.value = node
  moveTargetId.value = node.parentId
  moveVisible.value = true
}

async function submitMove(): Promise<void> {
  const node = moveNode.value
  if (!node) return
  if (!moveTargetId.value) {
    ElMessage.warning('请选择目标上级目录')
    return
  }
  moveSaving.value = true
  try {
    await moveFileDirectory(node.id, { parentId: moveTargetId.value })
    ElMessage.success('目录已移动')
    moveVisible.value = false
    await afterMutation()
  } catch (error) {
    ElMessage.error(fileErrorMessage(error, '目录移动失败'))
  } finally {
    moveSaving.value = false
  }
}

// ---------------------------------------------------------------- 启停 / 删除

async function handleToggleStatus(node: FileDirectoryVO): Promise<void> {
  const nextStatus = node.status === 'ENABLED' ? 'DISABLED' : 'ENABLED'
  const isDisable = nextStatus === 'DISABLED'
  try {
    await ElMessageBox.confirm(
      isDisable
        ? `确定禁用目录「${node.directoryName}」吗？禁用后禁止向该目录及子目录上传新文件；历史文件仍可查询和下载（仍受业务权限校验）。`
        : `确定启用目录「${node.directoryName}」吗？启用后允许继续向该目录上传新文件。`,
      '提示',
      {
        type: 'warning',
        confirmButtonText: isDisable ? '禁用' : '启用',
        cancelButtonText: '取消'
      }
    )
  } catch {
    return
  }
  try {
    await changeFileDirectoryStatus(node.id, { status: nextStatus })
    ElMessage.success(isDisable ? '目录已禁用' : '目录已启用')
    await afterMutation()
  } catch (error) {
    ElMessage.error(fileErrorMessage(error, isDisable ? '目录禁用失败' : '目录启用失败'))
  }
}

async function handleDelete(node: FileDirectoryVO): Promise<void> {
  try {
    await ElMessageBox.confirm(
      `确定删除目录「${node.directoryName}」吗？仅空目录可删除；删除目录不会删除文件及物理存储。`,
      '提示',
      {
        type: 'warning',
        confirmButtonText: '删除',
        cancelButtonText: '取消'
      }
    )
  } catch {
    return
  }
  try {
    await deleteFileDirectory(node.id)
    ElMessage.success('目录已删除')
    await afterMutation()
  } catch (error) {
    ElMessage.error(fileErrorMessage(error, '目录删除失败'))
  }
}

watch(
  () => props.selectedId,
  async () => {
    await nextTick()
    syncCurrentKey()
  }
)

onMounted(() => {
  void loadTree()
})

defineExpose({
  refresh: () => loadTree()
})
</script>

<style scoped>
.dir-panel {
  display: flex;
  flex-direction: column;
  min-height: 0;
}

.dir-panel__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
}

.dir-panel__title {
  font-size: 14px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.dir-panel__header-actions {
  display: flex;
  align-items: center;
  gap: 4px;
}

.dir-panel__all {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 6px 8px;
  margin-bottom: 4px;
  border-radius: 4px;
  color: var(--el-text-color-regular);
  cursor: pointer;
  transition: background-color 0.2s, color 0.2s;
}

.dir-panel__all:hover {
  background-color: var(--el-fill-color-light);
}

.dir-panel__all.is-active {
  background-color: var(--el-color-primary-light-9);
  color: var(--el-color-primary);
  font-weight: 600;
}

.dir-panel__all-name {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.dir-panel__tree-wrap {
  min-height: 120px;
  max-height: calc(100vh - 320px);
  overflow: auto;
}

.dir-panel__tree-wrap :deep(.el-tree-node__content) {
  height: 32px;
}

.dir-node {
  display: flex;
  align-items: center;
  gap: 4px;
  flex: 1;
  min-width: 0;
  padding-right: 4px;
  font-size: 13px;
}

.dir-node.is-disabled {
  opacity: 0.6;
}

.dir-node__icon {
  flex-shrink: 0;
  color: var(--el-color-warning);
}

.dir-node__name {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.dir-node__count {
  flex-shrink: 0;
  min-width: 18px;
  padding: 0 4px;
  border-radius: 8px;
  background-color: var(--el-fill-color);
  color: var(--el-text-color-secondary);
  font-size: 11px;
  line-height: 16px;
  text-align: center;
}

.dir-node__more {
  flex-shrink: 0;
  padding: 0;
}

.dir-panel__tip {
  margin-top: 8px;
  padding-top: 8px;
  border-top: 1px solid var(--el-border-color-lighter);
  color: var(--el-text-color-placeholder);
  font-size: 12px;
  line-height: 1.5;
}

.dir-panel__form-hint {
  width: 100%;
  margin-top: 2px;
  color: var(--el-text-color-secondary);
  font-size: 12px;
  line-height: 1.4;
}
</style>
