<template>
  <el-dialog
    :model-value="modelValue"
    title="上传文件"
    width="560px"
    append-to-body
    :close-on-click-modal="false"
    :close-on-press-escape="!uploading"
    :show-close="!uploading"
    @update:model-value="emit('update:modelValue', $event)"
  >
    <div v-loading="loading">
      <el-form label-width="88px" @submit.prevent>
        <el-form-item label="目标目录">
          <el-tree-select
            v-model="selectedDirectoryId"
            :data="directories"
            node-key="id"
            :props="treeProps"
            check-strictly
            default-expand-all
            clearable
            :disabled="uploading"
            placeholder="默认目录（公司文件中心）"
            style="width: 100%"
          />
          <div class="file-upload-dialog__hint">
            仅显示启用且可上传的目录；未选择时文件进入公司默认目录。
          </div>
        </el-form-item>
      </el-form>

      <el-upload
        v-model:file-list="fileList"
        drag
        multiple
        action="#"
        :auto-upload="false"
        :disabled="uploading"
      >
        <el-icon class="el-icon--upload"><UploadFilled /></el-icon>
        <div class="el-upload__text">将文件拖到此处，或<em>点击选择文件</em></div>
      </el-upload>

      <div v-if="uploading" class="file-upload-dialog__progress">
        <div class="file-upload-dialog__progress-text">{{ statusText }}</div>
        <el-progress :percentage="percent" :stroke-width="6" />
      </div>
    </div>
    <template #footer>
      <BzButton :disabled="uploading" @click="emit('update:modelValue', false)">取消</BzButton>
      <BzButton variant="primary" :loading="uploading" :disabled="loading" @click="submit">开始上传</BzButton>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
import { ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import type { UploadUserFile } from 'element-plus'
import { UploadFilled } from '@element-plus/icons-vue'

import {
  fileErrorMessage,
  listFileDirectories,
  uploadFile,
  type FileDirectoryVO
} from '@/api/common/file'

/** 管理端文件上传对话框：选择目录（默认目录可留空）并上传，成功后仅刷新台账。 */

const props = defineProps<{
  modelValue: boolean
  defaultDirectoryId?: string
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
const uploading = ref(false)
const directories = ref<FileDirectoryVO[]>([])
const selectedDirectoryId = ref('')
const fileList = ref<UploadUserFile[]>([])
const percent = ref(0)
const statusText = ref('')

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
    const preferredId = props.defaultDirectoryId ?? ''
    selectedDirectoryId.value = preferredId && findNode(directories.value, preferredId) ? preferredId : ''
  } catch (error) {
    ElMessage.error(fileErrorMessage(error, '目录树加载失败'))
    directories.value = []
    selectedDirectoryId.value = ''
  } finally {
    loading.value = false
  }
}

async function submit(): Promise<void> {
  const currentList = fileList.value as UploadUserFile[]
  const files: File[] = []
  for (const item of currentList) {
    if (item.raw) files.push(item.raw)
  }
  if (files.length === 0) {
    ElMessage.warning('请选择要上传的文件')
    return
  }
  uploading.value = true
  percent.value = 0
  const total = files.length
  const failedFiles = new Set<File>()
  const errors: string[] = []
  let successCount = 0
  const directoryId = selectedDirectoryId.value || undefined
  try {
    for (let index = 0; index < total; index++) {
      const file = files[index]
      statusText.value = `正在上传（${index + 1}/${total}）：${file.name}`
      try {
        await uploadFile(file, {
          directoryId,
          onProgress: (value) => {
            percent.value = Math.max(0, Math.min(100, Math.round(((index + value / 100) / total) * 100)))
          }
        })
        successCount++
      } catch (error) {
        failedFiles.add(file)
        errors.push(`${file.name}：${fileErrorMessage(error, '上传失败')}`)
      }
      percent.value = Math.max(0, Math.min(100, Math.round(((index + 1) / total) * 100)))
    }
    if (successCount > 0) {
      emit('success')
    }
    if (errors.length === 0) {
      ElMessage.success(`已成功上传 ${successCount} 个文件`)
      fileList.value = []
      emit('update:modelValue', false)
    } else {
      fileList.value = currentList.filter(
        (item: UploadUserFile) => Boolean(item.raw && failedFiles.has(item.raw as File))
      )
      const first = errors[0]
      const extra = errors.length > 1 ? `（另有 ${errors.length - 1} 个失败）` : ''
      ElMessage.error(`${first}${extra}`)
    }
  } finally {
    uploading.value = false
    statusText.value = ''
  }
}

watch(
  () => props.modelValue,
  (visible: boolean) => {
    if (visible) {
      fileList.value = []
      percent.value = 0
      selectedDirectoryId.value = props.defaultDirectoryId ?? ''
      void loadDirectories()
    }
  }
)
</script>

<style scoped>
.file-upload-dialog__hint {
  width: 100%;
  margin-top: 2px;
  color: var(--el-text-color-secondary);
  font-size: 12px;
  line-height: 1.4;
}

.file-upload-dialog__progress {
  margin-top: 12px;
}

.file-upload-dialog__progress-text {
  margin-bottom: 4px;
  color: var(--el-text-color-regular);
  font-size: 12px;
}
</style>
