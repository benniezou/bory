<template>
  <el-dialog
    :model-value="modelValue"
    title="移动文件目录"
    width="480px"
    append-to-body
    :close-on-click-modal="false"
    @update:model-value="emit('update:modelValue', $event)"
  >
    <div v-loading="loading">
      <el-form label-width="88px" @submit.prevent>
        <el-form-item label="文件">
          <el-input :model-value="fileName" disabled />
        </el-form-item>
        <el-form-item label="当前目录">
          <el-input :model-value="currentDirectoryName || '—'" disabled />
        </el-form-item>
        <el-form-item label="目标目录" required>
          <el-tree-select
            v-model="targetDirectoryId"
            :data="directories"
            node-key="id"
            :props="treeProps"
            check-strictly
            default-expand-all
            placeholder="请选择目标目录"
            style="width: 100%"
          />
          <div class="file-move__hint">仅可选择启用且可上传的目录；未显示已禁用目录。</div>
        </el-form-item>
      </el-form>
      <el-alert
        type="info"
        :closable="false"
        show-icon
        title="移动目录只调整文件的归档位置，不改变业务绑定关系，也不变更物理存储对象。"
      />
    </div>
    <template #footer>
      <BzButton @click="emit('update:modelValue', false)">取消</BzButton>
      <BzButton variant="primary" :loading="saving" :disabled="loading" @click="submit">确定移动</BzButton>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
import { ref, watch } from 'vue'
import { ElMessage } from 'element-plus'

import {
  adminMoveFile,
  fileErrorMessage,
  listFileDirectories,
  type FileDirectoryVO
} from '@/api/common/file'

/** 管理端调整文件所属目录对话框（不改变业务绑定关系）。 */

const props = defineProps<{
  modelValue: boolean
  fileId: string
  fileName: string
  currentDirectoryId?: string | null
  currentDirectoryName?: string | null
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
  (e: 'success'): void
}>()

const treeProps = {
  children: 'children',
  label: 'directoryName'
}

const loading = ref(false)
const saving = ref(false)
const directories = ref<FileDirectoryVO[]>([])
const targetDirectoryId = ref('')

function findNode(nodes: FileDirectoryVO[], id: string): FileDirectoryVO | null {
  for (const node of nodes) {
    if (node.id === id) return node
    const found = findNode(node.children, id)
    if (found) return found
  }
  return null
}

async function loadDirectories(): Promise<void> {
  loading.value = true
  try {
    directories.value = await listFileDirectories({ includeDisabled: false })
    const currentId = props.currentDirectoryId ?? ''
    targetDirectoryId.value = currentId && findNode(directories.value, currentId) ? currentId : ''
  } catch (error) {
    ElMessage.error(fileErrorMessage(error, '目录树加载失败'))
    directories.value = []
    targetDirectoryId.value = ''
  } finally {
    loading.value = false
  }
}

async function submit(): Promise<void> {
  if (!targetDirectoryId.value) {
    ElMessage.warning('请选择目标目录')
    return
  }
  saving.value = true
  try {
    await adminMoveFile(props.fileId, targetDirectoryId.value)
    ElMessage.success('文件已移动')
    emit('update:modelValue', false)
    emit('success')
  } catch (error) {
    ElMessage.error(fileErrorMessage(error, '文件移动失败'))
  } finally {
    saving.value = false
  }
}

watch(
  () => props.modelValue,
  (visible: boolean) => {
    if (visible) {
      targetDirectoryId.value = props.currentDirectoryId ?? ''
      void loadDirectories()
    }
  }
)
</script>

<style scoped>
.file-move__hint {
  width: 100%;
  margin-top: 2px;
  color: var(--el-text-color-secondary);
  font-size: 12px;
  line-height: 1.4;
}
</style>
